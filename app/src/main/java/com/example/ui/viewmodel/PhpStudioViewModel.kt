package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.BlankProjectStarter
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectFileNode
import com.example.data.local.ProjectRunMode
import com.example.data.local.ProjectSearchMatch
import com.example.data.local.ProjectStorageManager
import com.example.data.local.RemoteServerProfileEntity
import com.example.data.local.RemoteServerType
import com.example.data.local.StarterTemplate
import com.example.data.repository.PhpStudioRepository
import com.example.data.repository.RemoteProbeResult
import com.example.php.engine.LocalPhpHttpServer
import com.example.php.engine.ServerRuntimeState
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.DocumentOutlineExtractor
import com.example.ui.editor.DocumentSymbol
import com.example.ui.editor.EditorDiagnostic
import com.example.ui.editor.EditorExtensionId
import com.example.ui.editor.EditorPreferencesStore
import com.example.ui.editor.MultiLanguageLinter
import com.example.ui.sqlite.SqliteInspectorHelper
import com.example.ui.sqlite.SqliteQueryResult
import com.example.ui.sqlite.SqliteTableInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class WorkspaceTab(val label: String) {
    EDITOR("المحرر"),
    PREVIEW("المعاينة"),
    CONSOLE("السجل"),
    DATABASE("SQLite"),
    SETTINGS("الإعدادات"),
}

data class EditorTabBuffer(
    val relativePath: String,
    val content: String,
    val isDirty: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
)

enum class FileClipboardOp { COPY, CUT }

data class FileClipboardItem(
    val relativePath: String,
    val op: FileClipboardOp,
)

data class WorkspaceUiState(
    val project: PhpProjectEntity? = null,
    val activeTab: WorkspaceTab = WorkspaceTab.EDITOR,
    val fileTree: List<ProjectFileNode> = emptyList(),
    val openTabs: List<String> = emptyList(),
    val tabBuffers: Map<String, EditorTabBuffer> = emptyMap(),
    val activeFilePath: String? = null,
    val editorText: String = "",
    val isDirty: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
    val collapsedFolders: Set<String> = emptySet(),
    val fileClipboard: FileClipboardItem? = null,
    val globalSearchQuery: String = "",
    val globalSearchResults: List<ProjectSearchMatch> = emptyList(),
    val isGlobalSearching: Boolean = false,
    val editorConfig: CodeEditorConfig = CodeEditorConfig(),
    val diagnostics: List<EditorDiagnostic> = emptyList(),
    val documentSymbols: List<DocumentSymbol> = emptyList(),
    val targetScrollLine: Int? = null,
    val previewUrl: String = "",
    val previewReloadNonce: Int = 0,
    val sqliteFiles: List<String> = emptyList(),
    val selectedSqliteFile: String? = null,
    val sqliteTables: List<SqliteTableInfo> = emptyList(),
    val selectedSqliteTable: String? = null,
    val sqlInput: String = "",
    val pdoCodeInput: String = "",
    val sqlResult: SqliteQueryResult? = null,
)

class PhpStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    val storage = ProjectStorageManager(application)
    private val editorPrefs = EditorPreferencesStore(application)
    private val repository = PhpStudioRepository(db, storage)
    private val httpServer = LocalPhpHttpServer()

    val projects: StateFlow<List<PhpProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val remoteProfiles: StateFlow<List<RemoteServerProfileEntity>> = repository.allRemoteProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serverState: StateFlow<ServerRuntimeState> = httpServer.state

    private val _workspace = MutableStateFlow(WorkspaceUiState(editorConfig = editorPrefs.loadConfig()))
    val workspace: StateFlow<WorkspaceUiState> = _workspace.asStateFlow()

    private val _workspaceLogs = MutableStateFlow<List<ExecutionLogEntity>>(emptyList())
    val workspaceLogs: StateFlow<List<ExecutionLogEntity>> = _workspaceLogs.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _remoteProbeResult = MutableStateFlow<Pair<String, RemoteProbeResult>?>(null)
    val remoteProbeResult: StateFlow<Pair<String, RemoteProbeResult>?> = _remoteProbeResult.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private var logsObserveJob: Job? = null
    private var projectObserveJob: Job? = null
    private var globalSearchJob: Job? = null
    private var analysisJob: Job? = null

    fun createBlankProject(
        name: String,
        starter: BlankProjectStarter,
        port: Int,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val safePort = port.coerceIn(1024, 65535)
                val project = repository.createBlankProject(name, starter, safePort)
                _toastEvents.tryEmit("تم إنشاء المشروع الفارغ '${project.name}'")
                onCreated(project.id)
            } catch (e: Exception) {
                _toastEvents.tryEmit("تعذر إنشاء المشروع الفارغ: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun createFromTemplate(name: String, template: StarterTemplate, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val port = 8080 + (projects.value.size % 50)
                val project = repository.createStarterProject(name, template, port)
                _toastEvents.tryEmit("تم إنشاء المشروع '${project.name}'")
                onCreated(project.id)
            } catch (e: Exception) {
                _toastEvents.tryEmit("تعذر إنشاء المشروع: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun importFolder(treeUri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            val port = 8080 + (projects.value.size % 50)
            repository.importFolderProject(treeUri, port)
                .onSuccess { project ->
                    _toastEvents.tryEmit("تم استيراد المجلد '${project.name}' (${project.fileCount} ملف)")
                    onImported(project.id)
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "فشل استيراد المجلد")
                }
            _isImporting.value = false
        }
    }

    fun importZip(zipUri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            val displayName = resolveUriDisplayName(zipUri)
            val port = 8080 + (projects.value.size % 50)
            repository.importZipProject(zipUri, displayName, port)
                .onSuccess { project ->
                    _toastEvents.tryEmit("تم فك واستيراد '${project.name}' (${project.fileCount} ملف)")
                    onImported(project.id)
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "فشل استيراد ملف ZIP")
                }
            _isImporting.value = false
        }
    }

    fun deleteProject(project: PhpProjectEntity) {
        viewModelScope.launch {
            val running = serverState.value
            if (running is ServerRuntimeState.Running && running.projectId == project.id) {
                httpServer.stop()
            }
            repository.deleteProject(project)
            _toastEvents.tryEmit("تم حذف المشروع '${project.name}'")
        }
    }

    fun exportProjectZip(project: PhpProjectEntity, onReady: (File) -> Unit) {
        viewModelScope.launch {
            storage.exportProjectToZip(project)
                .onSuccess { file -> onReady(file) }
                .onFailure { err -> _toastEvents.tryEmit("فشل تصدير ZIP: ${err.message}") }
        }
    }

    fun openWorkspace(projectId: String, initialTab: WorkspaceTab = WorkspaceTab.EDITOR) {
        projectObserveJob?.cancel()
        logsObserveJob?.cancel()

        logsObserveJob = viewModelScope.launch {
            repository.observeLogs(projectId).collect { logs ->
                _workspaceLogs.value = logs
            }
        }

        projectObserveJob = viewModelScope.launch {
            val loaded = repository.getProject(projectId) ?: return@launch
            val tree = repository.listTree(loaded.rootPath)
            val firstFile = tree.firstOrNull { !it.isDirectory && it.relativePath == loaded.entryFile }?.relativePath
                ?: tree.firstOrNull { !it.isDirectory }?.relativePath
            val initialText = if (firstFile != null) storage.readFileText(loaded.rootPath, firstFile) else ""
            val initialTabs = if (firstFile != null) listOf(firstFile) else emptyList()
            val initialBuffers = if (firstFile != null) {
                mapOf(firstFile to EditorTabBuffer(relativePath = firstFile, content = initialText))
            } else {
                emptyMap()
            }

            _workspace.value = WorkspaceUiState(
                project = loaded,
                activeTab = initialTab,
                fileTree = tree,
                openTabs = initialTabs,
                tabBuffers = initialBuffers,
                activeFilePath = firstFile,
                editorText = initialText,
                isDirty = false,
                editorConfig = editorPrefs.loadConfig(),
            )

            scheduleCodeAnalysis(immediate = true)
            refreshSqliteFiles()

            // Start or attach server automatically when entering workspace
            if (loaded.runMode == ProjectRunMode.LOCAL_ENGINE.name) {
                val cur = serverState.value
                if (cur !is ServerRuntimeState.Running || cur.projectId != loaded.id) {
                    startLocalServer(loaded)
                } else {
                    _workspace.update { it.copy(previewUrl = "${cur.baseUrl}/${loaded.entryFile}") }
                }
            } else {
                val remote = loaded.remoteProfileId?.let { repository.getRemoteProfile(it) }
                if (remote != null) {
                    _workspace.update {
                        it.copy(previewUrl = "${remote.baseUrl}/${loaded.entryFile.trimStart('/')}")
                    }
                }
            }

            repository.observeProject(projectId).collect { updated ->
                if (updated != null) {
                    _workspace.update { it.copy(project = updated) }
                }
            }
        }
    }

    fun selectTab(tab: WorkspaceTab) {
        _workspace.update { it.copy(activeTab = tab) }
        if (tab == WorkspaceTab.DATABASE) {
            refreshSqliteFiles()
        }
    }

    fun openFileInEditor(relativePath: String, jumpToLine: Int? = null) {
        val state = _workspace.value
        val project = state.project ?: return

        // Persist current active tab's buffer in memory before switching tabs
        val updatedBuffers = state.tabBuffers.toMutableMap()
        state.activeFilePath?.let { curPath ->
            updatedBuffers[curPath] = EditorTabBuffer(
                relativePath = curPath,
                content = state.editorText,
                isDirty = state.isDirty,
                undoStack = state.undoStack,
                redoStack = state.redoStack,
            )
        }

        val targetBuffer = updatedBuffers[relativePath] ?: EditorTabBuffer(
            relativePath = relativePath,
            content = storage.readFileText(project.rootPath, relativePath),
        ).also { updatedBuffers[relativePath] = it }

        val updatedTabs = if (relativePath in state.openTabs) state.openTabs else state.openTabs + relativePath

        _workspace.update {
            it.copy(
                openTabs = updatedTabs,
                tabBuffers = updatedBuffers,
                activeFilePath = relativePath,
                editorText = targetBuffer.content,
                isDirty = targetBuffer.isDirty,
                undoStack = targetBuffer.undoStack,
                redoStack = targetBuffer.redoStack,
                targetScrollLine = jumpToLine,
                activeTab = WorkspaceTab.EDITOR,
            )
        }
        scheduleCodeAnalysis(immediate = true)
    }

    fun closeTab(relativePath: String) {
        val state = _workspace.value
        val project = state.project ?: return
        if (relativePath !in state.openTabs) return

        // Auto-save closing tab if dirty so no user work is silently lost
        if (state.activeFilePath == relativePath && state.isDirty) {
            storage.writeFileText(project.rootPath, relativePath, state.editorText)
        } else {
            val buf = state.tabBuffers[relativePath]
            if (buf != null && buf.isDirty) {
                storage.writeFileText(project.rootPath, relativePath, buf.content)
            }
        }

        val closedIdx = state.openTabs.indexOf(relativePath)
        val remainingTabs = state.openTabs.filterNot { it == relativePath }
        val remainingBuffers = state.tabBuffers - relativePath

        if (state.activeFilePath != relativePath) {
            _workspace.update {
                it.copy(openTabs = remainingTabs, tabBuffers = remainingBuffers)
            }
            return
        }

        val nextPath = remainingTabs.getOrNull((closedIdx - 1).coerceAtLeast(0)) ?: remainingTabs.firstOrNull()
        val nextBuffer = nextPath?.let { remainingBuffers[it] ?: EditorTabBuffer(it, storage.readFileText(project.rootPath, it)) }

        _workspace.update {
            it.copy(
                openTabs = remainingTabs,
                tabBuffers = if (nextPath != null && nextBuffer != null) remainingBuffers + (nextPath to nextBuffer) else remainingBuffers,
                activeFilePath = nextPath,
                editorText = nextBuffer?.content ?: "",
                isDirty = nextBuffer?.isDirty ?: false,
                undoStack = nextBuffer?.undoStack ?: emptyList(),
                redoStack = nextBuffer?.redoStack ?: emptyList(),
            )
        }
        scheduleCodeAnalysis(immediate = true)
    }

    fun closeOtherTabs(keepPath: String) {
        val state = _workspace.value
        val project = state.project ?: return
        state.openTabs.filter { it != keepPath }.forEach { path ->
            val buf = if (path == state.activeFilePath) {
                EditorTabBuffer(path, state.editorText, state.isDirty)
            } else {
                state.tabBuffers[path]
            }
            if (buf != null && buf.isDirty) {
                storage.writeFileText(project.rootPath, path, buf.content)
            }
        }
        val keepBuf = if (keepPath == state.activeFilePath) {
            EditorTabBuffer(keepPath, state.editorText, state.isDirty, state.undoStack, state.redoStack)
        } else {
            state.tabBuffers[keepPath] ?: EditorTabBuffer(keepPath, storage.readFileText(project.rootPath, keepPath))
        }
        _workspace.update {
            it.copy(
                openTabs = listOf(keepPath),
                tabBuffers = mapOf(keepPath to keepBuf),
                activeFilePath = keepPath,
                editorText = keepBuf.content,
                isDirty = keepBuf.isDirty,
                undoStack = keepBuf.undoStack,
                redoStack = keepBuf.redoStack,
            )
        }
    }

    fun clearTargetScrollLine() {
        _workspace.update { it.copy(targetScrollLine = null) }
    }

    fun onEditorTextChange(newText: String) {
        val cur = _workspace.value
        if (newText == cur.editorText) return
        val newUndo = (cur.undoStack + cur.editorText).takeLast(50)
        val path = cur.activeFilePath
        val nextBuffers = if (path != null) {
            cur.tabBuffers + (
                path to EditorTabBuffer(
                    relativePath = path,
                    content = newText,
                    isDirty = true,
                    undoStack = newUndo,
                    redoStack = emptyList(),
                )
            )
        } else {
            cur.tabBuffers
        }
        _workspace.update {
            it.copy(
                editorText = newText,
                isDirty = true,
                undoStack = newUndo,
                redoStack = emptyList(),
                tabBuffers = nextBuffers,
            )
        }
        scheduleCodeAnalysis(immediate = false)
    }

    fun undoEdit() {
        val cur = _workspace.value
        val prev = cur.undoStack.lastOrNull() ?: return
        val newUndo = cur.undoStack.dropLast(1)
        val newRedo = (cur.redoStack + cur.editorText).takeLast(50)
        val path = cur.activeFilePath
        val nextBuffers = if (path != null) {
            cur.tabBuffers + (path to EditorTabBuffer(path, prev, true, newUndo, newRedo))
        } else {
            cur.tabBuffers
        }
        _workspace.update {
            it.copy(
                editorText = prev,
                isDirty = true,
                undoStack = newUndo,
                redoStack = newRedo,
                tabBuffers = nextBuffers,
            )
        }
        scheduleCodeAnalysis(immediate = true)
    }

    fun redoEdit() {
        val cur = _workspace.value
        val next = cur.redoStack.lastOrNull() ?: return
        val newUndo = (cur.undoStack + cur.editorText).takeLast(50)
        val newRedo = cur.redoStack.dropLast(1)
        val path = cur.activeFilePath
        val nextBuffers = if (path != null) {
            cur.tabBuffers + (path to EditorTabBuffer(path, next, true, newUndo, newRedo))
        } else {
            cur.tabBuffers
        }
        _workspace.update {
            it.copy(
                editorText = next,
                isDirty = true,
                undoStack = newUndo,
                redoStack = newRedo,
                tabBuffers = nextBuffers,
            )
        }
        scheduleCodeAnalysis(immediate = true)
    }

    fun formatActiveFile() {
        val cur = _workspace.value
        val path = cur.activeFilePath ?: return
        val lang = CodeLanguage.fromFilePath(path)
        val formatted = CodeIntelligenceEngine.formatCode(cur.editorText, lang, cur.editorConfig.tabSize)
        if (formatted != cur.editorText) {
            onEditorTextChange(formatted)
            _toastEvents.tryEmit("تم تنسيق الكود تلقائياً ($path)")
        } else {
            _toastEvents.tryEmit("الكود منسّق بالفعل")
        }
    }

    fun updateEditorConfig(transform: (CodeEditorConfig) -> CodeEditorConfig) {
        val next = transform(_workspace.value.editorConfig)
        editorPrefs.saveConfig(next)
        _workspace.update { it.copy(editorConfig = next) }
        scheduleCodeAnalysis(immediate = true)
    }

    fun toggleExtension(extensionId: EditorExtensionId) {
        updateEditorConfig { cfg ->
            val updated = if (extensionId in cfg.enabledExtensions) {
                cfg.enabledExtensions - extensionId
            } else {
                cfg.enabledExtensions + extensionId
            }
            cfg.copy(enabledExtensions = updated)
        }
    }

    private fun scheduleCodeAnalysis(immediate: Boolean = false) {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            if (!immediate) delay(160)
            val snap = _workspace.value
            val path = snap.activeFilePath
            if (path == null) {
                _workspace.update { it.copy(diagnostics = emptyList(), documentSymbols = emptyList()) }
                return@launch
            }
            val lang = CodeLanguage.fromFilePath(path)
            val text = snap.editorText
            val exts = snap.editorConfig.enabledExtensions
            val (diags, syms) = withContext(Dispatchers.Default) {
                MultiLanguageLinter.analyze(text, lang, exts) to DocumentOutlineExtractor.extract(text, lang)
            }
            _workspace.update { it.copy(diagnostics = diags, documentSymbols = syms) }
        }
    }

    fun saveCurrentFile(showToast: Boolean = true) {
        val state = _workspace.value
        val project = state.project ?: return
        val path = state.activeFilePath ?: return
        val ok = storage.writeFileText(project.rootPath, path, state.editorText)
        if (ok) {
            val updatedBuf = EditorTabBuffer(path, state.editorText, false, state.undoStack, state.redoStack)
            _workspace.update {
                it.copy(
                    isDirty = false,
                    tabBuffers = it.tabBuffers + (path to updatedBuf),
                )
            }
            if (showToast) _toastEvents.tryEmit("تم حفظ $path")
        }
    }

    fun saveAllOpenFiles(showToast: Boolean = true) {
        val state = _workspace.value
        val project = state.project ?: return
        var savedCount = 0
        val updatedBuffers = state.tabBuffers.toMutableMap()

        state.activeFilePath?.let { path ->
            if (state.isDirty && storage.writeFileText(project.rootPath, path, state.editorText)) {
                updatedBuffers[path] = EditorTabBuffer(path, state.editorText, false, state.undoStack, state.redoStack)
                savedCount++
            }
        }
        state.tabBuffers.forEach { (path, buf) ->
            if (path != state.activeFilePath && buf.isDirty) {
                if (storage.writeFileText(project.rootPath, path, buf.content)) {
                    updatedBuffers[path] = buf.copy(isDirty = false)
                    savedCount++
                }
            }
        }
        _workspace.update { it.copy(isDirty = false, tabBuffers = updatedBuffers) }
        if (showToast) {
            _toastEvents.tryEmit(if (savedCount > 0) "تم حفظ $savedCount ملف" else "جميع الملفات محفوظة")
        }
    }

    fun saveAndRun() {
        saveAllOpenFiles(showToast = false)
        val state = _workspace.value
        val project = state.project ?: return
        viewModelScope.launch {
            repository.touchLastRun(project)
            if (project.runMode == ProjectRunMode.LOCAL_ENGINE.name) {
                val running = serverState.value
                val url = if (running is ServerRuntimeState.Running && running.projectId == project.id) {
                    httpServer.updateProjectConfig(project.entryFile, project.displayErrors)
                    "${running.baseUrl}/${project.entryFile}"
                } else {
                    val started = startLocalServer(project)
                    if (started is ServerRuntimeState.Running) "${started.baseUrl}/${project.entryFile}" else ""
                }
                _workspace.update {
                    it.copy(
                        activeTab = WorkspaceTab.PREVIEW,
                        previewUrl = url.ifBlank { it.previewUrl },
                        previewReloadNonce = it.previewReloadNonce + 1,
                    )
                }
            } else {
                val remote = project.remoteProfileId?.let { repository.getRemoteProfile(it) }
                if (remote != null) {
                    _workspace.update {
                        it.copy(
                            activeTab = WorkspaceTab.PREVIEW,
                            previewUrl = "${remote.baseUrl}/${project.entryFile.trimStart('/')}",
                            previewReloadNonce = it.previewReloadNonce + 1,
                        )
                    }
                } else {
                    _toastEvents.tryEmit("اختر خادماً خارجياً من الإعدادات أولاً")
                }
            }
        }
    }

    fun toggleServerRunning() {
        val project = _workspace.value.project ?: return
        val cur = serverState.value
        if (cur is ServerRuntimeState.Running && cur.projectId == project.id) {
            httpServer.stop()
            _toastEvents.tryEmit("تم إيقاف الخادم المحلي")
        } else {
            startLocalServer(project)
        }
    }

    private fun startLocalServer(project: PhpProjectEntity): ServerRuntimeState {
        val res = httpServer.start(
            projectId = project.id,
            projectRoot = File(project.rootPath),
            entryFile = project.entryFile,
            preferredPort = project.port,
            displayErrors = project.displayErrors,
            onLog = { entry ->
                viewModelScope.launch(Dispatchers.IO) {
                    repository.appendLog(entry)
                }
            },
        )
        if (res is ServerRuntimeState.Running) {
            val baseUrl = "${res.baseUrl}/${project.entryFile}"
            _workspace.update {
                it.copy(
                    previewUrl = baseUrl,
                    previewReloadNonce = it.previewReloadNonce + 1,
                )
            }
        }
        return res
    }

    fun createFileOrFolder(relativePath: String, isFolder: Boolean) {
        val project = _workspace.value.project ?: return
        val clean = relativePath.trim().trimStart('/')
        if (clean.isBlank()) return
        val ok = if (isFolder) {
            storage.createNewFolder(project.rootPath, clean)
        } else {
            storage.createNewFile(project.rootPath, clean)
        }
        if (ok) {
            refreshFileTree(project)
            if (!isFolder) openFileInEditor(clean)
        } else {
            _toastEvents.tryEmit("تعذر الإنشاء — قد يكون الاسم موجوداً بالفعل")
        }
    }

    fun renameItem(oldRelativePath: String, newName: String) {
        val project = _workspace.value.project ?: return
        val newRel = storage.renameRelativePath(project.rootPath, oldRelativePath, newName)
        if (newRel != null) {
            refreshFileTree(project)
            _workspace.update { cur ->
                val updatedTabs = cur.openTabs.map { if (it == oldRelativePath) newRel else it }
                val updatedBuffers = cur.tabBuffers.mapKeys { (k, _) -> if (k == oldRelativePath) newRel else k }
                    .mapValues { (k, v) -> if (k == newRel) v.copy(relativePath = newRel) else v }
                cur.copy(
                    openTabs = updatedTabs,
                    tabBuffers = updatedBuffers,
                    activeFilePath = if (cur.activeFilePath == oldRelativePath) newRel else cur.activeFilePath,
                )
            }
            _toastEvents.tryEmit("تمت إعادة التسمية إلى $newRel")
        } else {
            _toastEvents.tryEmit("تعذر إعادة التسمية")
        }
    }

    fun deleteItem(relativePath: String) {
        val project = _workspace.value.project ?: return
        if (storage.deleteRelativePath(project.rootPath, relativePath)) {
            refreshFileTree(project)
            val cur = _workspace.value
            val remainingTabs = cur.openTabs.filterNot { it == relativePath || it.startsWith("$relativePath/") }
            val remainingBuffers = cur.tabBuffers.filterKeys { it != relativePath && !it.startsWith("$relativePath/") }
            val needNewActive = cur.activeFilePath == relativePath || cur.activeFilePath?.startsWith("$relativePath/") == true
            if (needNewActive) {
                val next = remainingTabs.firstOrNull() ?: cur.fileTree.firstOrNull { !it.isDirectory }?.relativePath
                val nextBuf = next?.let { remainingBuffers[it] ?: EditorTabBuffer(it, storage.readFileText(project.rootPath, it)) }
                _workspace.update {
                    it.copy(
                        openTabs = if (next != null && next !in remainingTabs) remainingTabs + next else remainingTabs,
                        tabBuffers = if (next != null && nextBuf != null) remainingBuffers + (next to nextBuf) else remainingBuffers,
                        activeFilePath = next,
                        editorText = nextBuf?.content ?: "",
                        isDirty = nextBuf?.isDirty ?: false,
                        undoStack = nextBuf?.undoStack ?: emptyList(),
                        redoStack = nextBuf?.redoStack ?: emptyList(),
                    )
                }
            } else {
                _workspace.update { it.copy(openTabs = remainingTabs, tabBuffers = remainingBuffers) }
            }
            _toastEvents.tryEmit("تم حذف $relativePath")
        }
    }

    fun duplicateItem(relativePath: String) {
        val project = _workspace.value.project ?: return
        val duplicated = storage.duplicateRelativePath(project.rootPath, relativePath)
        if (duplicated != null) {
            refreshFileTree(project)
            if (!File(project.rootPath, duplicated).isDirectory) {
                openFileInEditor(duplicated)
            }
            _toastEvents.tryEmit("تم تكرار العنصر: $duplicated")
        } else {
            _toastEvents.tryEmit("تعذر تكرار العنصر")
        }
    }

    fun copyItemToClipboard(relativePath: String) {
        _workspace.update { it.copy(fileClipboard = FileClipboardItem(relativePath, FileClipboardOp.COPY)) }
        _toastEvents.tryEmit("تم نسخ $relativePath — اختر مجلداً للصق")
    }

    fun cutItemToClipboard(relativePath: String) {
        _workspace.update { it.copy(fileClipboard = FileClipboardItem(relativePath, FileClipboardOp.CUT)) }
        _toastEvents.tryEmit("تم قص $relativePath — اختر مجلداً للنقل")
    }

    fun clearClipboard() {
        _workspace.update { it.copy(fileClipboard = null) }
    }

    fun pasteClipboardInto(targetFolderRelPath: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val clip = state.fileClipboard ?: return
        val resultPath = when (clip.op) {
            FileClipboardOp.COPY -> storage.copyRelativePath(project.rootPath, clip.relativePath, targetFolderRelPath)
            FileClipboardOp.CUT -> storage.moveRelativePath(project.rootPath, clip.relativePath, targetFolderRelPath)
        }
        if (resultPath != null) {
            refreshFileTree(project)
            if (clip.op == FileClipboardOp.CUT) {
                _workspace.update { cur ->
                    val updatedTabs = cur.openTabs.map { if (it == clip.relativePath) resultPath else it }
                    val updatedBuffers = cur.tabBuffers.mapKeys { (k, _) -> if (k == clip.relativePath) resultPath else k }
                        .mapValues { (k, v) -> if (k == resultPath) v.copy(relativePath = resultPath) else v }
                    cur.copy(
                        fileClipboard = null,
                        openTabs = updatedTabs,
                        tabBuffers = updatedBuffers,
                        activeFilePath = if (cur.activeFilePath == clip.relativePath) resultPath else cur.activeFilePath,
                    )
                }
                _toastEvents.tryEmit("تم النقل إلى $resultPath")
            } else {
                _toastEvents.tryEmit("تم اللصق في $resultPath")
            }
        } else {
            _toastEvents.tryEmit("تعذر تنفيذ اللصق في هذا المجلد")
        }
    }

    fun toggleFolderCollapsed(relativePath: String) {
        _workspace.update { cur ->
            val next = if (relativePath in cur.collapsedFolders) {
                cur.collapsedFolders - relativePath
            } else {
                cur.collapsedFolders + relativePath
            }
            cur.copy(collapsedFolders = next)
        }
    }

    fun collapseAllFolders() {
        val allDirs = _workspace.value.fileTree.filter { it.isDirectory }.map { it.relativePath }.toSet()
        _workspace.update { it.copy(collapsedFolders = allDirs) }
    }

    fun expandAllFolders() {
        _workspace.update { it.copy(collapsedFolders = emptySet()) }
    }

    fun importAssetUris(targetFolderRelPath: String, uris: List<Uri>) {
        val project = _workspace.value.project ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var importedCount = 0
            var lastTextFile: String? = null
            for (uri in uris) {
                val name = resolveUriDisplayName(uri)
                storage.importFileUri(project.rootPath, targetFolderRelPath, uri, name)
                    .onSuccess { rel ->
                        importedCount++
                        val ext = rel.substringAfterLast('.', "").lowercase()
                        if (ext in setOf("php", "html", "htm", "css", "js", "json", "sql", "txt", "md", "svg")) {
                            lastTextFile = rel
                        }
                    }
            }
            refreshFileTree(project)
            if (importedCount > 0) {
                lastTextFile?.let { openFileInEditor(it) }
                _toastEvents.tryEmit("تم استيراد $importedCount ملف داخل المشروع")
            } else {
                _toastEvents.tryEmit("تعذر استيراد الملفات المحددة")
            }
        }
    }

    fun updateGlobalSearchQuery(query: String) {
        _workspace.update { it.copy(globalSearchQuery = query) }
        globalSearchJob?.cancel()
        val project = _workspace.value.project ?: return
        if (query.trim().length < 2) {
            _workspace.update { it.copy(globalSearchResults = emptyList(), isGlobalSearching = false) }
            return
        }
        globalSearchJob = viewModelScope.launch {
            _workspace.update { it.copy(isGlobalSearching = true) }
            val results = withContext(Dispatchers.IO) {
                storage.searchInProject(project.rootPath, query)
            }
            _workspace.update { it.copy(globalSearchResults = results, isGlobalSearching = false) }
        }
    }

    private fun refreshFileTree(project: PhpProjectEntity) {
        val tree = repository.listTree(project.rootPath)
        _workspace.update { it.copy(fileTree = tree) }
        viewModelScope.launch { repository.updateProject(project) }
    }

    fun updatePreviewUrl(url: String) {
        _workspace.update {
            it.copy(
                previewUrl = url,
                previewReloadNonce = it.previewReloadNonce + 1,
            )
        }
    }

    fun reloadPreview() {
        _workspace.update { it.copy(previewReloadNonce = it.previewReloadNonce + 1) }
    }

    fun clearWorkspaceLogs() {
        val projectId = _workspace.value.project?.id ?: return
        viewModelScope.launch { repository.clearLogs(projectId) }
    }

    fun refreshSqliteFiles() {
        val project = _workspace.value.project ?: return
        viewModelScope.launch {
            val dbs = storage.findSqliteFiles(project.rootPath)
            val chosen = _workspace.value.selectedSqliteFile?.takeIf { it in dbs } ?: dbs.firstOrNull()
            _workspace.update { it.copy(sqliteFiles = dbs, selectedSqliteFile = chosen) }
            if (chosen != null) {
                loadSqliteTables(File(project.rootPath, chosen), chosen)
            } else {
                _workspace.update {
                    it.copy(
                        sqliteTables = emptyList(),
                        selectedSqliteTable = null,
                        sqlResult = null,
                        pdoCodeInput = "",
                    )
                }
            }
        }
    }

    fun selectSqliteFile(relPath: String) {
        val project = _workspace.value.project ?: return
        _workspace.update { it.copy(selectedSqliteFile = relPath, selectedSqliteTable = null, sqlResult = null) }
        viewModelScope.launch {
            loadSqliteTables(File(project.rootPath, relPath), relPath)
        }
    }

    private suspend fun loadSqliteTables(dbFile: File, dbRelPath: String) {
        val tables = SqliteInspectorHelper.listTables(dbFile)
        val currentSelected = _workspace.value.selectedSqliteTable?.takeIf { sel -> tables.any { it.name == sel } }
            ?: tables.firstOrNull()?.name
        val activeTable = tables.firstOrNull { it.name == currentSelected }
        _workspace.update { state ->
            val defaultPdo = if (state.pdoCodeInput.isBlank()) {
                SqliteInspectorHelper.buildPdoPhpCode(
                    dbRelPath,
                    com.example.ui.sqlite.PdoQueryTemplate.SELECT,
                    activeTable,
                )
            } else {
                state.pdoCodeInput
            }
            val defaultSql = if (state.sqlInput.isBlank() && activeTable != null) {
                "SELECT * FROM \"${activeTable.name}\" LIMIT 50;"
            } else {
                state.sqlInput
            }
            state.copy(
                sqliteTables = tables,
                selectedSqliteTable = currentSelected,
                sqlInput = defaultSql,
                pdoCodeInput = defaultPdo,
            )
        }
    }

    fun createNewSqliteDatabase(fileName: String, createStarterTable: Boolean) {
        val project = _workspace.value.project ?: return
        val cleanBase = fileName.trim().trimStart('/').replace("..", "")
        if (cleanBase.isBlank()) return
        val finalName = if (cleanBase.endsWith(".db", true) || cleanBase.endsWith(".sqlite", true)) {
            cleanBase
        } else {
            "$cleanBase.db"
        }
        viewModelScope.launch {
            val target = File(project.rootPath, finalName)
            SqliteInspectorHelper.createDatabase(target)
                .onSuccess {
                    if (createStarterTable) {
                        SqliteInspectorHelper.executeQuery(
                            target,
                            "CREATE TABLE IF NOT EXISTS items (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP);",
                        )
                    }
                    refreshFileTree(project)
                    _workspace.update { it.copy(selectedSqliteFile = finalName, sqlInput = "", pdoCodeInput = "") }
                    refreshSqliteFiles()
                    _toastEvents.tryEmit("تم إنشاء قاعدة البيانات $finalName")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit("تعذر إنشاء قاعدة البيانات: ${err.message}")
                }
        }
    }

    fun deleteSelectedSqliteDatabase() {
        val state = _workspace.value
        val project = state.project ?: return
        val relPath = state.selectedSqliteFile ?: return
        if (storage.deleteRelativePath(project.rootPath, relPath)) {
            refreshFileTree(project)
            _workspace.update { it.copy(selectedSqliteFile = null, selectedSqliteTable = null, sqlResult = null) }
            refreshSqliteFiles()
            _toastEvents.tryEmit("تم حذف قاعدة البيانات $relPath")
        }
    }

    fun selectSqliteTable(tableName: String) {
        val state = _workspace.value
        val dbRel = state.selectedSqliteFile ?: return
        val table = state.sqliteTables.firstOrNull { it.name == tableName }
        val sql = "SELECT * FROM \"$tableName\" LIMIT 50;"
        val pdo = SqliteInspectorHelper.buildPdoPhpCode(dbRel, com.example.ui.sqlite.PdoQueryTemplate.SELECT, table)
        _workspace.update {
            it.copy(
                selectedSqliteTable = tableName,
                sqlInput = sql,
                pdoCodeInput = pdo,
            )
        }
        runSqliteQuery(sql)
    }

    fun applyPdoTemplate(template: com.example.ui.sqlite.PdoQueryTemplate) {
        val state = _workspace.value
        val dbRel = state.selectedSqliteFile ?: return
        val table = state.sqliteTables.firstOrNull { it.name == state.selectedSqliteTable }
        _workspace.update {
            it.copy(
                sqlInput = SqliteInspectorHelper.buildSqlForTemplate(template, table),
                pdoCodeInput = SqliteInspectorHelper.buildPdoPhpCode(dbRel, template, table),
            )
        }
    }

    fun createSqliteTable(tableName: String, columns: List<com.example.ui.sqlite.SqliteColumnInfo>) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        viewModelScope.launch {
            val dbFile = File(project.rootPath, relDb)
            val result = SqliteInspectorHelper.createTable(dbFile, tableName, columns)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _workspace.update { it.copy(selectedSqliteTable = tableName.trim()) }
                _toastEvents.tryEmit("تم إنشاء الجدول $tableName")
            }
        }
    }

    fun dropSqliteTable(tableName: String) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        viewModelScope.launch {
            val dbFile = File(project.rootPath, relDb)
            val result = SqliteInspectorHelper.dropTable(dbFile, tableName)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                _toastEvents.tryEmit("تم حذف الجدول $tableName")
            }
        }
    }

    fun insertSqliteRow(tableName: String, values: Map<String, String>) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        viewModelScope.launch {
            val dbFile = File(project.rootPath, relDb)
            val result = SqliteInspectorHelper.insertRow(dbFile, tableName, values)
            _workspace.update { it.copy(sqlResult = result) }
            if (!result.isError) {
                loadSqliteTables(dbFile, relDb)
                runSqliteQuery("SELECT * FROM \"$tableName\" LIMIT 50;")
            }
        }
    }

    fun onSqlInputChange(sql: String) {
        _workspace.update { it.copy(sqlInput = sql) }
    }

    fun onPdoCodeInputChange(code: String) {
        _workspace.update { it.copy(pdoCodeInput = code) }
    }

    fun runSqliteQuery(overrideSql: String? = null) {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val sql = overrideSql ?: state.sqlInput
        viewModelScope.launch {
            val dbFile = File(project.rootPath, relDb)
            val result = SqliteInspectorHelper.executeQuery(dbFile, sql)
            _workspace.update { it.copy(sqlResult = result) }
            loadSqliteTables(dbFile, relDb)
        }
    }

    fun runPhpPdoQuery() {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val code = state.pdoCodeInput
        viewModelScope.launch {
            val result = SqliteInspectorHelper.executePhpPdoSnippet(File(project.rootPath), code)
            _workspace.update { it.copy(sqlResult = result) }
            loadSqliteTables(File(project.rootPath, relDb), relDb)
        }
    }

    fun generatePdoConnectionFile() {
        val state = _workspace.value
        val project = state.project ?: return
        val relDb = state.selectedSqliteFile ?: return
        val d = "$"
        val filePath = "pdo_db.php"
        val content = """<?php
// ملف اتصال PDO تلقائي لقاعدة البيانات $relDb
${d}dsn = 'sqlite:' . __DIR__ . '/$relDb';
try {
    ${d}pdo = new PDO(${d}dsn);
    ${d}pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
    ${d}pdo->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC);
} catch (PDOException ${d}e) {
    http_response_code(500);
    die('فشل الاتصال بقاعدة البيانات: ' . ${d}e->getMessage());
}
""".trimIndent()
        if (storage.writeFileText(project.rootPath, filePath, content)) {
            refreshFileTree(project)
            openFileInEditor(filePath)
            _toastEvents.tryEmit("تم إنشاء $filePath وفتحه في المحرر")
        }
    }

    fun updateProjectSettings(
        name: String,
        entryFile: String,
        port: Int,
        displayErrors: Boolean,
        runMode: ProjectRunMode,
        remoteProfileId: String?,
    ) {
        val cur = _workspace.value.project ?: return
        val updated = cur.copy(
            name = name.ifBlank { cur.name },
            entryFile = entryFile.trim().trimStart('/').ifBlank { "index.php" },
            port = port.coerceIn(1024, 65535),
            displayErrors = displayErrors,
            runMode = runMode.name,
            remoteProfileId = remoteProfileId,
        )
        viewModelScope.launch {
            repository.updateProject(updated)
            _toastEvents.tryEmit("تم حفظ إعدادات المشروع")
            if (runMode == ProjectRunMode.LOCAL_ENGINE) {
                startLocalServer(updated)
            } else {
                httpServer.stop()
                val remote = remoteProfileId?.let { repository.getRemoteProfile(it) }
                if (remote != null) {
                    _workspace.update {
                        it.copy(previewUrl = "${remote.baseUrl}/${updated.entryFile}")
                    }
                }
            }
        }
    }

    fun saveRemoteServerProfile(
        id: String?,
        name: String,
        baseUrl: String,
        type: RemoteServerType,
        authHeader: String,
    ) {
        viewModelScope.launch {
            val saved = repository.saveRemoteProfile(id, name, baseUrl, type, authHeader)
            _toastEvents.tryEmit("تم حفظ الخادم '${saved.name}'")
        }
    }

    fun deleteRemoteServerProfile(id: String) {
        viewModelScope.launch {
            repository.deleteRemoteProfile(id)
            _toastEvents.tryEmit("تم حذف الخادم الخارجي")
        }
    }

    fun testRemoteServer(profile: RemoteServerProfileEntity) {
        viewModelScope.launch {
            val res = repository.testRemoteServer(profile)
            _remoteProbeResult.value = profile.id to res
        }
    }

    private fun resolveUriDisplayName(uri: Uri): String? {
        return getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    override fun onCleared() {
        super.onCleared()
        httpServer.stop()
    }
}
