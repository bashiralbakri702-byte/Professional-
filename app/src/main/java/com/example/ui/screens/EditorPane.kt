package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProjectFileNode
import com.example.ui.editor.CodeEditorUtils
import com.example.ui.editor.CodeEditorView
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.CodeSnippetItem
import com.example.ui.editor.CompletionItem
import com.example.ui.editor.CompletionKind
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.EditorExtensionId
import com.example.ui.editor.EditorThemePalette
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.EmmetExpander
import com.example.ui.editor.LineEditOperations
import com.example.ui.editor.VsCodeSnippetLibrary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceUiState

private fun isLanguagePackEnabled(language: CodeLanguage, enabled: Set<EditorExtensionId>): Boolean = when (language) {
    CodeLanguage.PHP -> EditorExtensionId.PHP_INTELEPHENSE in enabled
    CodeLanguage.HTML -> EditorExtensionId.HTML_EMMET_PACK in enabled
    CodeLanguage.CSS -> EditorExtensionId.CSS_INTELLISENSE in enabled
    CodeLanguage.JAVASCRIPT -> EditorExtensionId.JS_ES6_PACK in enabled
    CodeLanguage.JSON, CodeLanguage.SQL -> EditorExtensionId.JSON_SQL_PACK in enabled
    CodeLanguage.PLAIN -> true
}

@Composable
fun EditorPane(
    viewModel: PhpStudioViewModel,
    state: WorkspaceUiState,
    showPersistentTree: Boolean,
    errorLines: Set<Int> = emptySet(),
) {
    val config = state.editorConfig
    val theme = remember(config.themeId) { EditorThemeRegistry.paletteFor(config.themeId) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var activeSidePanel by remember(showPersistentTree) {
        mutableStateOf(if (showPersistentTree) VsCodeActivityPanel.EXPLORER else null)
    }

    if (!showPersistentTree && activeSidePanel != null) {
        BackHandler { activeSidePanel = null }
    }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showGoToLineDialog by remember { mutableStateOf(false) }
    var localJumpLine by remember { mutableStateOf<Int?>(null) }

    // File operations dialog state
    var newItemDialog by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // (isFolder, parentDir)
    var renameTarget by remember { mutableStateOf<ProjectFileNode?>(null) }
    var importTargetDir by remember { mutableStateOf("") }

    // Find & Replace state
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    // Zero-permission SAF multi-file importer (CSS/JS/PHP/HTML/JSON/SVG/etc.)
    val docImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAssetUris(importTargetDir, uris)
        }
    }

    // Zero-permission Android Photo Picker for importing images
    val imageImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAssetUris(importTargetDir, uris)
        }
    }

    var tfv by remember(state.activeFilePath) {
        mutableStateOf(TextFieldValue(state.editorText))
    }

    LaunchedEffect(state.editorText) {
        if (tfv.text != state.editorText) {
            val sel = TextRange(tfv.selection.start.coerceIn(0, state.editorText.length))
            tfv = TextFieldValue(state.editorText, selection = sel)
        }
    }

    val language = remember(state.activeFilePath) {
        CodeLanguage.fromFilePath(state.activeFilePath)
    }

    val languagePackActive = remember(language, config.enabledExtensions) {
        isLanguagePackEnabled(language, config.enabledExtensions)
    }

    val mergedErrorLines = remember(errorLines, state.diagnostics) {
        errorLines + state.diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }.map { it.line }.toSet()
    }
    val warningLines = remember(state.diagnostics) {
        state.diagnostics.filter { it.severity == DiagnosticSeverity.WARNING }.map { it.line }.toSet()
    }
    val diagSummary = remember(state.diagnostics, errorLines) {
        val errs = state.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }.coerceAtLeast(errorLines.size)
        val warns = state.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
        errs to warns
    }

    val completions = remember(tfv.text, tfv.selection.start, language, config.enableIntelliSense, languagePackActive) {
        if (config.enableIntelliSense && languagePackActive && state.activeFilePath != null) {
            CodeIntelligenceEngine.getCompletions(tfv.text, tfv.selection.start, language)
        } else {
            emptyList()
        }
    }

    val searchMatches = remember(tfv.text, searchQuery, showSearchBar) {
        if (showSearchBar && searchQuery.isNotEmpty()) {
            CodeEditorUtils.findAllMatches(tfv.text, searchQuery)
        } else {
            emptyList()
        }
    }

    val currentMatchRange = remember(searchMatches, activeMatchIdx) {
        if (searchMatches.isEmpty()) null
        else searchMatches[activeMatchIdx.coerceIn(0, searchMatches.lastIndex)]
    }

    fun insertSnippetAtCursor(snippet: CodeSnippetItem) {
        val cursor = tfv.selection.start.coerceIn(0, tfv.text.length)
        val end = tfv.selection.end.coerceIn(0, tfv.text.length)
        val lineStart = tfv.text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val baseIndent = tfv.text.substring(lineStart, cursor).takeWhile { it == ' ' || it == '\t' }
        val expanded = VsCodeSnippetLibrary.resolveExpansion(snippet.body, baseIndent)
        val updated = tfv.text.substring(0, cursor) + expanded.text + tfv.text.substring(end)
        tfv = TextFieldValue(updated, TextRange((cursor + expanded.cursorOffsetInText).coerceIn(0, updated.length)))
        viewModel.onEditorTextChange(updated)
    }

    fun tryExpandEmmetOrInsertTab() {
        val cursor = tfv.selection.start.coerceIn(0, tfv.text.length)
        val end = tfv.selection.end.coerceIn(0, tfv.text.length)
        if (cursor == end) {
            val token = CodeIntelligenceEngine.extractTokenBeforeCursor(tfv.text, cursor)
            if (token.isNotEmpty()) {
                val lineStart = tfv.text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
                val baseIndent = tfv.text.substring(lineStart, cursor).takeWhile { it == ' ' || it == '\t' }
                val expanded = EmmetExpander.expand(token, language, baseIndent)
                if (expanded != null) {
                    val replaceStart = (cursor - token.length).coerceAtLeast(0)
                    val updated = tfv.text.substring(0, replaceStart) + expanded.text + tfv.text.substring(cursor)
                    val nextCursor = (replaceStart + expanded.cursorOffsetInText).coerceIn(0, updated.length)
                    tfv = TextFieldValue(updated, TextRange(nextCursor))
                    viewModel.onEditorTextChange(updated)
                    return
                }
            }
        }
        val indent = " ".repeat(config.tabSize)
        val updated = tfv.text.substring(0, cursor) + indent + tfv.text.substring(end)
        tfv = TextFieldValue(updated, TextRange(cursor + indent.length))
        viewModel.onEditorTextChange(updated)
    }

    fun openSidePanel(panel: VsCodeActivityPanel?) {
        activeSidePanel = panel
        if (panel != null && !showPersistentTree) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(theme.editorBg),
    ) {
        // VS Code Activity Bar (always visible on the start edge)
        VsCodeActivityBar(
            activePanel = activeSidePanel,
            theme = theme,
            problemsCount = diagSummary.first + diagSummary.second,
            onSelectPanel = { panel ->
                val next = if (activeSidePanel == panel) null else panel
                openSidePanel(next)
            },
            onOpenCommandPalette = {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                showCommandPalette = true
            },
        )

        Spacer(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(theme.border),
        )

        // Pinned sidebar on tablets/wide screens
        if (showPersistentTree && activeSidePanel != null) {
            Box(
                modifier = Modifier
                    .width(270.dp)
                    .fillMaxHeight(),
            ) {
                EditorSidePanelContent(
                    panel = activeSidePanel!!,
                    state = state,
                    theme = theme,
                    viewModel = viewModel,
                    onJumpToLine = { line -> localJumpLine = line },
                    onInsertSnippet = { snip -> insertSnippetAtCursor(snip) },
                    onCreateFileIn = { dir -> newItemDialog = false to dir },
                    onCreateFolderIn = { dir -> newItemDialog = true to dir },
                    onImportDocsTo = { dir ->
                        importTargetDir = dir
                        docImporter.launch(arrayOf("*/*"))
                    },
                    onImportImagesTo = { dir ->
                        importTargetDir = dir
                        imageImporter.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRenameItem = { renameTarget = it },
                    onAfterMobileSelection = {},
                    onClose = { activeSidePanel = null },
                )
            }
            Spacer(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(theme.border),
            )
        }

        // Main VS Code Editor Area + In-Window Overlay Drawer for Compact Screens
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(theme.editorBg),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.editorBg),
            ) {
            // 1. Multi-File Tab Strip
            VsCodeMultiFileTabBar(
                openTabs = state.openTabs,
                activeFilePath = state.activeFilePath,
                tabBuffers = state.tabBuffers,
                activeIsDirty = state.isDirty,
                theme = theme,
                onSelectTab = { viewModel.openFileInEditor(it) },
                onCloseTab = { viewModel.closeTab(it) },
                onNewFile = { newItemDialog = false to "" },
            )
            HorizontalDivider(color = theme.border)

            // 2. Breadcrumbs + Compact Action Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.editorBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val segments = remember(state.activeFilePath) {
                        state.activeFilePath?.split('/')?.filter { it.isNotBlank() } ?: emptyList()
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { openSidePanel(VsCodeActivityPanel.EXPLORER) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (segments.isEmpty()) {
                            Text("لا يوجد ملف مفتوح", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                        } else {
                            segments.forEachIndexed { index, seg ->
                                val isLast = index == segments.lastIndex
                                Text(
                                    text = seg,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isLast) theme.textPrimary else theme.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!isLast) {
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = theme.textMuted,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.undoEdit() },
                        enabled = state.undoStack.isNotEmpty(),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "تراجع", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { viewModel.redoEdit() },
                        enabled = state.redoStack.isNotEmpty(),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "إعادة", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { viewModel.formatActiveFile() },
                        enabled = state.activeFilePath != null,
                        modifier = Modifier.size(34.dp).testTag("format_code_btn"),
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = "تنسيق الكود تلقائياً", tint = theme.accent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        enabled = state.activeFilePath != null,
                        modifier = Modifier.size(34.dp).testTag("editor_search_toggle_btn"),
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "بحث واستبدال",
                            tint = if (showSearchBar) theme.accent else theme.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { viewModel.saveCurrentFile() },
                        enabled = state.activeFilePath != null,
                        modifier = Modifier.size(34.dp).testTag("save_file_btn"),
                    ) {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = "حفظ الملف",
                            tint = if (state.isDirty) ServerEmerald else theme.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            showCommandPalette = true
                        },
                        modifier = Modifier.size(34.dp).testTag("editor_command_palette_btn"),
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = "لوحة الأوامر", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            HorizontalDivider(color = theme.border)

            // 3. Collapsible Find & Replace Bar
            AnimatedVisibility(visible = showSearchBar && state.activeFilePath != null) {
                Surface(color = theme.sidebarBg) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it; activeMatchIdx = 0 },
                                    placeholder = { Text("بحث في الملف...", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary, fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier.weight(1f).testTag("editor_find_input"),
                                )
                                Text(
                                    text = if (searchMatches.isEmpty()) "0/0" else "${activeMatchIdx + 1}/${searchMatches.size}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.textSecondary,
                                )
                                IconButton(
                                    onClick = {
                                        if (searchMatches.isNotEmpty()) {
                                            activeMatchIdx = (activeMatchIdx - 1 + searchMatches.size) % searchMatches.size
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "السابق", tint = theme.textPrimary)
                                }
                                IconButton(
                                    onClick = {
                                        if (searchMatches.isNotEmpty()) {
                                            activeMatchIdx = (activeMatchIdx + 1) % searchMatches.size
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "التالي", tint = theme.textPrimary)
                                }
                                IconButton(onClick = { showSearchBar = false }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "إغلاق البحث", tint = theme.textMuted)
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = replaceQuery,
                                    onValueChange = { replaceQuery = it },
                                    placeholder = { Text("استبدال بـ...", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary, fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier.weight(1f).testTag("editor_replace_input"),
                                )
                                TextButton(
                                    enabled = currentMatchRange != null,
                                    onClick = {
                                        val range = currentMatchRange ?: return@TextButton
                                        val updated = tfv.text.replaceRange(range.first, range.last + 1, replaceQuery)
                                        tfv = TextFieldValue(updated, TextRange(range.first + replaceQuery.length))
                                        viewModel.onEditorTextChange(updated)
                                    },
                                ) {
                                    Text("استبدال", color = theme.accent)
                                }
                                TextButton(
                                    enabled = searchMatches.isNotEmpty(),
                                    onClick = {
                                        val updated = tfv.text.replace(searchQuery, replaceQuery, ignoreCase = true)
                                        tfv = TextFieldValue(updated, TextRange(0))
                                        viewModel.onEditorTextChange(updated)
                                    },
                                ) {
                                    Text("الكل", color = theme.accent)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = theme.border)
            }

            // 4. Editor Surface or Empty Welcome View
            if (state.activeFilePath == null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(theme.editorBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text("محرر professional", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                        Text("افتح ملفاً من المستكشف أو أنشئ ملفاً جديداً للبدء في البرمجة", style = MaterialTheme.typography.bodySmall, color = theme.textMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { openSidePanel(VsCodeActivityPanel.EXPLORER) }) {
                                Text("مستكشف الملفات")
                            }
                            TextButton(onClick = { newItemDialog = false to "" }) {
                                Text("ملف جديد", color = theme.accent)
                            }
                        }
                    }
                }
            } else {
                CodeEditorView(
                    value = tfv,
                    onValueChange = { next ->
                        tfv = next
                        viewModel.onEditorTextChange(next.text)
                    },
                    language = language,
                    config = config,
                    errorLines = mergedErrorLines,
                    warningLines = warningLines,
                    diagnosticsCount = diagSummary,
                    targetScrollLine = state.targetScrollLine ?: localJumpLine,
                    onScrolledToLine = {
                        viewModel.clearTargetScrollLine()
                        localJumpLine = null
                    },
                    searchQuery = if (showSearchBar) searchQuery else "",
                    activeMatchRange = currentMatchRange,
                    onStatusBarGoToLineClick = { showGoToLineDialog = true },
                    onStatusBarToggleWrap = { viewModel.updateEditorConfig { it.copy(wordWrap = !it.wordWrap) } },
                    onStatusBarThemeClick = { openSidePanel(VsCodeActivityPanel.THEMES) },
                    onStatusBarProblemsClick = { openSidePanel(VsCodeActivityPanel.PROBLEMS) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )

                // 5. Live IntelliSense & Emmet Autocomplete Strip
                AnimatedVisibility(visible = completions.isNotEmpty()) {
                    IntelliSenseStrip(
                        completions = completions,
                        theme = theme,
                        onPickCompletion = { item ->
                            val updated = CodeIntelligenceEngine.applyCompletion(tfv, item)
                            tfv = updated
                            viewModel.onEditorTextChange(updated.text)
                        },
                    )
                }

                // 6. Sticky Keyboard Code Symbol Bar + Cursor Arrows + Line Operations
                StickyKeyboardSymbolBar(
                    language = language,
                    theme = theme,
                    onMoveCursorLeft = {
                        tfv = LineEditOperations.moveCursorBy(tfv, -1)
                    },
                    onMoveCursorRight = {
                        tfv = LineEditOperations.moveCursorBy(tfv, 1)
                    },
                    onTabOrEmmet = { tryExpandEmmetOrInsertTab() },
                    onInsertSymbol = { spec ->
                        val start = tfv.selection.start.coerceIn(0, tfv.text.length)
                        val end = tfv.selection.end.coerceIn(0, tfv.text.length)
                        val newText = tfv.text.substring(0, start) + spec.insert + tfv.text.substring(end)
                        val cursor = (start + spec.insert.length - spec.cursorBack).coerceIn(0, newText.length)
                        tfv = TextFieldValue(newText, TextRange(cursor))
                        viewModel.onEditorTextChange(newText)
                    },
                    onToggleComment = {
                        val updated = LineEditOperations.toggleLineComment(tfv, language)
                        tfv = updated
                        viewModel.onEditorTextChange(updated.text)
                    },
                    onDuplicateLine = {
                        val updated = LineEditOperations.duplicateCurrentLine(tfv)
                        tfv = updated
                        viewModel.onEditorTextChange(updated.text)
                    },
                    onMoveLineUp = {
                        val updated = LineEditOperations.moveCurrentLine(tfv, moveUp = true)
                        tfv = updated
                        viewModel.onEditorTextChange(updated.text)
                    },
                    onMoveLineDown = {
                        val updated = LineEditOperations.moveCurrentLine(tfv, moveUp = false)
                        tfv = updated
                        viewModel.onEditorTextChange(updated.text)
                    },
                    onDeleteLine = {
                        val updated = LineEditOperations.deleteCurrentLine(tfv)
                        tfv = updated
                        viewModel.onEditorTextChange(updated.text)
                    },
                )
            }
            }

            // Compact-screen Native In-Window Slide-In VS Code Side Drawer (zero DialogWindow ANR!)
            if (!showPersistentTree && activeSidePanel != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { activeSidePanel = null },
                        ),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.88f)
                        .widthIn(max = 330.dp)
                        .fillMaxHeight()
                        .background(theme.sidebarBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        EditorSidePanelContent(
                            panel = activeSidePanel!!,
                            state = state,
                            theme = theme,
                            viewModel = viewModel,
                            onJumpToLine = { line -> localJumpLine = line },
                            onInsertSnippet = { snip -> insertSnippetAtCursor(snip) },
                            onCreateFileIn = { dir -> newItemDialog = false to dir },
                            onCreateFolderIn = { dir -> newItemDialog = true to dir },
                            onImportDocsTo = { dir ->
                                importTargetDir = dir
                                docImporter.launch(arrayOf("*/*"))
                            },
                            onImportImagesTo = { dir ->
                                importTargetDir = dir
                                imageImporter.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onRenameItem = { renameTarget = it },
                            onAfterMobileSelection = { activeSidePanel = null },
                            onClose = { activeSidePanel = null },
                        )
                    }
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(theme.border),
                    )
                }
            }
        }
    }

    // Command Palette Dialog
    if (showCommandPalette) {
        VsCodeCommandPaletteDialog(
            fileTree = state.fileTree,
            theme = theme,
            onDismiss = { showCommandPalette = false },
            onOpenFile = { viewModel.openFileInEditor(it) },
            onFormatCode = { viewModel.formatActiveFile() },
            onSaveAll = { viewModel.saveAllOpenFiles() },
            onSaveAndRun = { viewModel.saveAndRun() },
            onToggleWrap = { viewModel.updateEditorConfig { it.copy(wordWrap = !it.wordWrap) } },
            onToggleMinimap = { viewModel.updateEditorConfig { it.copy(showMinimap = !it.showMinimap) } },
            onSelectTheme = { id -> viewModel.updateEditorConfig { it.copy(themeId = id) } },
            onGoToLine = { showGoToLineDialog = true },
            onNewFile = { newItemDialog = false to "" },
            onNewFolder = { newItemDialog = true to "" },
            onCloseOtherTabs = { state.activeFilePath?.let { viewModel.closeOtherTabs(it) } },
            onOpenGlobalSearch = { openSidePanel(VsCodeActivityPanel.SEARCH) },
            onOpenSnippets = { openSidePanel(VsCodeActivityPanel.SNIPPETS) },
            onOpenOutline = { openSidePanel(VsCodeActivityPanel.OUTLINE) },
            onOpenProblems = { openSidePanel(VsCodeActivityPanel.PROBLEMS) },
            onOpenExtensions = { openSidePanel(VsCodeActivityPanel.EXTENSIONS) },
            onToggleCommentLine = {
                val updated = LineEditOperations.toggleLineComment(tfv, language)
                tfv = updated
                viewModel.onEditorTextChange(updated.text)
            },
            onDuplicateLine = {
                val updated = LineEditOperations.duplicateCurrentLine(tfv)
                tfv = updated
                viewModel.onEditorTextChange(updated.text)
            },
            onDeleteLine = {
                val updated = LineEditOperations.deleteCurrentLine(tfv)
                tfv = updated
                viewModel.onEditorTextChange(updated.text)
            },
        )
    }

    // Go To Line Dialog
    if (showGoToLineDialog) {
        var lineInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGoToLineDialog = false },
            containerColor = theme.sidebarBg,
            title = { Text("الانتقال إلى سطر", color = theme.textPrimary) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = lineInput,
                        onValueChange = { lineInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Line number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        lineInput.toIntOrNull()?.let { localJumpLine = it }
                        showGoToLineDialog = false
                    },
                ) { Text("انتقال") }
            },
            dismissButton = {
                TextButton(onClick = { showGoToLineDialog = false }) { Text("إلغاء") }
            },
        )
    }

    // New File / New Folder Dialog with quick web extension presets
    newItemDialog?.let { (isFolder, parentDir) ->
        val prefix = if (parentDir.isBlank()) "" else "$parentDir/"
        var pathInput by remember(isFolder, parentDir) {
            mutableStateOf(prefix + if (isFolder) "components" else "page.php")
        }
        AlertDialog(
            onDismissRequest = { newItemDialog = null },
            containerColor = theme.sidebarBg,
            title = { Text(if (isFolder) "مجلد جديد" else "ملف جديد", color = theme.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isFolder) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(".php", ".html", ".css", ".js", ".json", ".sql")) { ext ->
                                FilterChip(
                                    selected = pathInput.endsWith(ext, ignoreCase = true),
                                    onClick = {
                                        val base = pathInput.substringBeforeLast('.', pathInput).ifBlank { "${prefix}file" }
                                        pathInput = base + ext
                                    },
                                    label = { Text(ext, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = pathInput,
                            onValueChange = { pathInput = it },
                            label = { Text(if (isFolder) "Folder path" else "File path (e.g. js/app.js)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createFileOrFolder(pathInput, isFolder)
                        newItemDialog = null
                    },
                ) { Text("إنشاء") }
            },
            dismissButton = {
                TextButton(onClick = { newItemDialog = null }) { Text("إلغاء") }
            },
        )
    }

    // Rename Dialog
    renameTarget?.let { node ->
        var newName by remember(node) { mutableStateOf(node.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = theme.sidebarBg,
            title = { Text("إعادة التسمية", color = theme.textPrimary) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameItem(node.relativePath, newName)
                        renameTarget = null
                    },
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun EditorSidePanelContent(
    panel: VsCodeActivityPanel,
    state: WorkspaceUiState,
    theme: EditorThemePalette,
    viewModel: PhpStudioViewModel,
    onJumpToLine: (Int) -> Unit,
    onInsertSnippet: (CodeSnippetItem) -> Unit,
    onCreateFileIn: (String) -> Unit,
    onCreateFolderIn: (String) -> Unit,
    onImportDocsTo: (String) -> Unit,
    onImportImagesTo: (String) -> Unit,
    onRenameItem: (ProjectFileNode) -> Unit,
    onAfterMobileSelection: () -> Unit,
    onClose: (() -> Unit)?,
) {
    when (panel) {
        VsCodeActivityPanel.EXPLORER -> VsCodeExplorerPanel(
            projectName = state.project?.name ?: "المشروع",
            fileTree = state.fileTree,
            activeFilePath = state.activeFilePath,
            collapsedFolders = state.collapsedFolders,
            clipboard = state.fileClipboard,
            theme = theme,
            onSelectFile = {
                viewModel.openFileInEditor(it)
                onAfterMobileSelection()
            },
            onToggleFolder = { viewModel.toggleFolderCollapsed(it) },
            onCollapseAll = { viewModel.collapseAllFolders() },
            onExpandAll = { viewModel.expandAllFolders() },
            onCreateFileIn = onCreateFileIn,
            onCreateFolderIn = onCreateFolderIn,
            onImportDocsTo = onImportDocsTo,
            onImportImagesTo = onImportImagesTo,
            onCopyItem = { viewModel.copyItemToClipboard(it.relativePath) },
            onCutItem = { viewModel.cutItemToClipboard(it.relativePath) },
            onPasteInto = { viewModel.pasteClipboardInto(it) },
            onClearClipboard = { viewModel.clearClipboard() },
            onDuplicateItem = { viewModel.duplicateItem(it.relativePath) },
            onRenameItem = onRenameItem,
            onDeleteItem = { viewModel.deleteItem(it.relativePath) },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.SEARCH -> VsCodeGlobalSearchPanel(
            query = state.globalSearchQuery,
            results = state.globalSearchResults,
            isSearching = state.isGlobalSearching,
            theme = theme,
            onQueryChange = { viewModel.updateGlobalSearchQuery(it) },
            onSelectMatch = { match ->
                viewModel.openFileInEditor(match.relativePath, jumpToLine = match.lineNumber)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.OUTLINE -> VsCodeOutlinePanel(
            filePath = state.activeFilePath,
            symbols = state.documentSymbols,
            theme = theme,
            onJumpToLine = { line ->
                onJumpToLine(line)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.PROBLEMS -> VsCodeProblemsPanel(
            filePath = state.activeFilePath,
            diagnostics = state.diagnostics,
            theme = theme,
            onJumpToLine = { line ->
                onJumpToLine(line)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.EXTENSIONS -> VsCodeExtensionsPanel(
            enabledExtensions = state.editorConfig.enabledExtensions,
            theme = theme,
            onToggleExtension = { viewModel.toggleExtension(it) },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.SNIPPETS -> VsCodeSnippetsPanel(
            theme = theme,
            onInsertSnippet = { snip ->
                onInsertSnippet(snip)
                onAfterMobileSelection()
            },
            onClosePanel = onClose,
        )
        VsCodeActivityPanel.THEMES -> VsCodeThemesPanel(
            config = state.editorConfig,
            theme = theme,
            onUpdateConfig = { viewModel.updateEditorConfig(it) },
            onClosePanel = onClose,
        )
    }
}

@Composable
private fun VsCodeMultiFileTabBar(
    openTabs: List<String>,
    activeFilePath: String?,
    tabBuffers: Map<String, com.example.ui.viewmodel.EditorTabBuffer>,
    activeIsDirty: Boolean,
    theme: EditorThemePalette,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewFile: () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(theme.tabBarBg)
                .testTag("vscode_tab_bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(openTabs, key = { it }) { tabPath ->
                    val isActive = tabPath == activeFilePath
                    val isTabDirty = if (isActive) activeIsDirty else (tabBuffers[tabPath]?.isDirty == true)
                    val fileName = tabPath.substringAfterLast('/')
                    val extColor = fileExtensionColor(fileName, false, theme)

                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(if (isActive) theme.tabActiveBg else theme.tabInactiveBg)
                            .clickable { onSelectTab(tabPath) }
                            .testTag("editor_tab_$fileName"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isActive) theme.tabActiveTopBorder else Color.Transparent),
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(extColor),
                            )
                            Text(
                                text = fileName,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isActive) theme.textPrimary else theme.textMuted,
                                maxLines = 1,
                            )
                            if (isTabDirty) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(ServerEmerald),
                                )
                            }
                            IconButton(
                                onClick = { onCloseTab(tabPath) },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "إغلاق $fileName",
                                    tint = theme.textMuted,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(theme.border),
                    )
                }
            }
            IconButton(
                onClick = onNewFile,
                modifier = Modifier.size(36.dp).testTag("tab_bar_new_file_btn"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "ملف جديد", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun IntelliSenseStrip(
    completions: List<CompletionItem>,
    theme: EditorThemePalette,
    onPickCompletion: (CompletionItem) -> Unit,
) {
    HorizontalDivider(color = theme.border)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.sidebarBg)
                .testTag("intellisense_strip"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(completions, key = { "${it.kind}_${it.label}" }) { item ->
                val badgeColor = when (item.kind) {
                    CompletionKind.EMMET -> Color(0xFF34D399)
                    CompletionKind.SNIPPET -> theme.accent
                    CompletionKind.VARIABLE -> theme.syntaxVariable
                    CompletionKind.FUNCTION -> theme.syntaxFunction
                    CompletionKind.TAG -> theme.syntaxTag
                    CompletionKind.PROPERTY -> theme.syntaxAttribute
                    CompletionKind.CLASS -> theme.syntaxClass
                    CompletionKind.KEYWORD -> theme.syntaxKeyword
                }
                Surface(
                    onClick = { onPickCompletion(item) },
                    color = theme.editorBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = badgeColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                text = item.kind.badge,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        Column {
                            Text(
                                text = item.label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.textPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = item.detail,
                                fontSize = 10.sp,
                                color = theme.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
