package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.BlankProjectStarter
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectRunMode
import com.example.data.local.StarterTemplate
import com.example.php.engine.ServerRuntimeState
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PhpIndigo
import com.example.ui.theme.ServerCyan
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsHubScreen(
    viewModel: PhpStudioViewModel,
    projects: List<PhpProjectEntity>,
    serverState: ServerRuntimeState,
    isImporting: Boolean,
    onOpenWorkspace: (String, WorkspaceTab) -> Unit,
    onOpenRemoteServers: () -> Unit,
) {
    val context = LocalContext.current
    var showCreateSheet by remember { mutableStateOf(false) }
    var showBlankProjectDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf<StarterTemplate?>(null) }
    var projectToDelete by remember { mutableStateOf<PhpProjectEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredProjects = remember(projects, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) projects
        else projects.filter {
            it.name.contains(q, ignoreCase = true) || it.entryFile.contains(q, ignoreCase = true)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.importFolder(uri) { id -> onOpenWorkspace(id, WorkspaceTab.EDITOR) }
        }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importZip(uri) { id -> onOpenWorkspace(id, WorkspaceTab.EDITOR) }
        }
    }

    Scaffold(
        containerColor = IdeBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = IdeSurface,
                        titleContentColor = IdeTextPrimary,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_professional_logo_1795741943095),
                                contentDescription = "شعار تطبيق professional",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .border(1.dp, IdeOutline, RoundedCornerShape(9.dp)),
                            )
                            Column {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = "professional",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = IdeTextPrimary,
                                    )
                                }
                                Text(
                                    text = "بيئة تطوير PHP 8.3 • Web • SQLite",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IdeTextSecondary,
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            onClick = onOpenRemoteServers,
                            color = IdeSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, IdeOutline),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .testTag("remote_servers_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudQueue,
                                    contentDescription = "الخوادم الخارجية",
                                    tint = ServerCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "XAMPP / VPS",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IdeTextPrimary,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(color = IdeOutline)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = PhpIndigo,
                contentColor = Color.White,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_project_fab"),
                icon = { Icon(Icons.Default.Add, contentDescription = "إضافة مشروع") },
                text = { Text("مشروع جديد", fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp),
            ) {
                AnimatedVisibility(visible = isImporting) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = ServerCyan,
                        trackColor = IdeSurfaceElevated,
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        WorkspaceCommandDeck(
                            serverState = serverState,
                            projectCount = projects.size,
                            onCreateBlank = { showBlankProjectDialog = true },
                            onNewTemplate = { showCreateSheet = true },
                            onImportFolder = { folderPicker.launch(null) },
                            onImportZip = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                        )
                    }

                    if (projects.isEmpty()) {
                        item {
                            EmptyProjectsCard(
                                onCreateBlank = { showBlankProjectDialog = true },
                                onSelectTemplate = { tmpl -> showTemplateDialog = tmpl },
                            )
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "مساحات العمل المحلية (${projects.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IdeTextPrimary,
                                    )
                                    Surface(
                                        color = ServerEmerald.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, ServerEmerald.copy(alpha = 0.35f)),
                                    ) {
                                        Text(
                                            text = "Offline Ready",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ServerEmerald,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                if (projects.size >= 2) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("ابحث في مشاريعك...", style = MaterialTheme.typography.bodySmall, color = IdeTextMuted) },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = IdeTextMuted, modifier = Modifier.size(18.dp)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("projects_search_input"),
                                    )
                                }
                            }
                        }

                        items(filteredProjects, key = { it.id }) { project ->
                            val isRunning = serverState is ServerRuntimeState.Running &&
                                serverState.projectId == project.id
                            val runningPort = (serverState as? ServerRuntimeState.Running)?.port ?: project.port
                            ProjectCard(
                                project = project,
                                isRunning = isRunning,
                                activePort = runningPort,
                                onRun = { onOpenWorkspace(project.id, WorkspaceTab.PREVIEW) },
                                onEdit = { onOpenWorkspace(project.id, WorkspaceTab.EDITOR) },
                                onExportZip = {
                                    viewModel.exportProjectZip(project) { zipFile ->
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            zipFile,
                                        )
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/zip"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة أرشيف المشروع"))
                                    }
                                },
                                onDelete = { projectToDelete = project },
                            )
                        }
                    }
                }
            }
        }
    }

    // Create / Import Bottom Sheet
    if (showCreateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            containerColor = IdeSurface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "إنشاء مساحة عمل جديدة",
                    style = MaterialTheme.typography.titleLarge,
                    color = IdeTextPrimary,
                )

                // Featured Blank Project from Scratch Entry
                Surface(
                    onClick = {
                        showCreateSheet = false
                        showBlankProjectDialog = true
                    },
                    color = PhpIndigo.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PhpIndigo.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_blank_project_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PhpIndigo),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مشروع فارغ من الصفر", style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                            Text(
                                "ابدأ بمجلد فارغ تماماً أو ملف index.php / index.html نظيف",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showCreateSheet = false
                            folderPicker.launch(null)
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, IdeOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_import_folder_btn"),
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد مجلد")
                    }
                    OutlinedButton(
                        onClick = {
                            showCreateSheet = false
                            zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, IdeOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_import_zip_btn"),
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد ZIP")
                    }
                }

                HorizontalDivider(color = IdeOutline, modifier = Modifier.padding(vertical = 4.dp))
                Text("أو ابدأ من قالب جاهز", style = MaterialTheme.typography.labelMedium, color = IdeTextSecondary)

                StarterTemplate.entries.forEach { template ->
                    Surface(
                        color = IdeSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, IdeOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showCreateSheet = false
                                showTemplateDialog = template
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = when (template) {
                                    StarterTemplate.SQLITE_PDO_TASKS -> Icons.Default.Storage
                                    StarterTemplate.JSON_REST_API -> Icons.Default.Code
                                    StarterTemplate.HELLO_PHP_SITE -> Icons.Default.Terminal
                                    StarterTemplate.PHP_FULLSTACK_MVC -> Icons.Default.FolderOpen
                                    StarterTemplate.HTML_CSS_JS_SITE -> Icons.Default.Code
                                    StarterTemplate.LANDING_PAGE -> Icons.Default.PlayArrow
                                },
                                contentDescription = null,
                                tint = ServerCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(template.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Blank Project from Scratch Dialog
    if (showBlankProjectDialog) {
        val suggestedPort = 8080 + (projects.size % 50)
        var projectName by remember { mutableStateOf("") }
        var selectedStarter by remember { mutableStateOf(BlankProjectStarter.EMPTY_FOLDER) }
        var portText by remember { mutableStateOf(suggestedPort.toString()) }

        AlertDialog(
            onDismissRequest = { showBlankProjectDialog = false },
            containerColor = IdeSurface,
            shape = RoundedCornerShape(12.dp),
            title = { Text("إنشاء مشروع فارغ من الصفر", color = IdeTextPrimary) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = projectName,
                        onValueChange = { projectName = it },
                        label = { Text("اسم المشروع") },
                        placeholder = { Text("مثال: متجري أو app-core") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blank_project_name_input"),
                    )

                    Text("هيكل البداية", style = MaterialTheme.typography.labelMedium, color = IdeTextSecondary)

                    BlankProjectStarter.entries.forEach { starter ->
                        val isSelected = selectedStarter == starter
                        Surface(
                            color = if (isSelected) PhpIndigo.copy(alpha = 0.14f) else IdeSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSelected) PhpIndigo else IdeOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedStarter = starter }
                                .testTag("blank_starter_${starter.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedStarter = starter },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(starter.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                    Text(starter.subtitle, style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                                }
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Local HTTP Port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalPort = portText.toIntOrNull() ?: suggestedPort
                        showBlankProjectDialog = false
                        viewModel.createBlankProject(projectName, selectedStarter, finalPort) { id ->
                            onOpenWorkspace(id, WorkspaceTab.EDITOR)
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("confirm_blank_project_btn"),
                ) {
                    Text("إنشاء وفتح المحرر")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlankProjectDialog = false }) { Text("إلغاء") }
            },
        )
    }

    showTemplateDialog?.let { template ->
        var nameInput by remember(template) { mutableStateOf(template.defaultName) }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = null },
            containerColor = IdeSurface,
            shape = RoundedCornerShape(12.dp),
            title = { Text("تسمية المشروع", color = IdeTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(template.title, style = MaterialTheme.typography.bodySmall, color = ServerCyan)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("اسم المشروع") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = template
                        showTemplateDialog = null
                        viewModel.createFromTemplate(nameInput, chosen) { id ->
                            onOpenWorkspace(id, WorkspaceTab.EDITOR)
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("إنشاء وفتح")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateDialog = null }) { Text("إلغاء") }
            },
        )
    }

    projectToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            containerColor = IdeSurface,
            shape = RoundedCornerShape(12.dp),
            title = { Text("حذف المشروع", color = IdeTextPrimary) },
            text = { Text("هل تريد حذف '${target.name}' وجميع ملفاته المحلية نهائياً؟", color = IdeTextSecondary) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(8.dp),
                    onClick = {
                        viewModel.deleteProject(target)
                        projectToDelete = null
                    },
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun WorkspaceCommandDeck(
    serverState: ServerRuntimeState,
    projectCount: Int,
    onCreateBlank: () -> Unit,
    onNewTemplate: () -> Unit,
    onImportFolder: () -> Unit,
    onImportZip: () -> Unit,
) {
    val isRunning = serverState is ServerRuntimeState.Running
    Surface(
        color = IdeSurface,
        border = BorderStroke(1.dp, if (isRunning) ServerEmerald.copy(alpha = 0.5f) else IdeOutline),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) ServerEmerald else ServerCyan),
                    )
                    Column {
                        Text(
                            text = if (isRunning) "الخادم المحلي نشط" else "محرك التطوير جاهز",
                            style = MaterialTheme.typography.titleSmall,
                            color = IdeTextPrimary,
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = if (isRunning && serverState is ServerRuntimeState.Running) {
                                    serverState.baseUrl
                                } else {
                                    "PHP 8.3 • HTML5 • CSS3 • ES6 • SQLite PDO"
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = if (isRunning) ServerEmerald else IdeTextSecondary,
                            )
                        }
                    }
                }
                Surface(
                    color = IdeSurfaceElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, IdeOutline),
                ) {
                    Text(
                        text = "$projectCount مشروع",
                        style = MaterialTheme.typography.labelSmall,
                        color = IdeTextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Primary Action: Blank Project from Scratch
            Button(
                onClick = onCreateBlank,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PhpIndigo,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("create_blank_project_btn"),
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("إنشاء مشروع فارغ من الصفر", fontWeight = FontWeight.SemiBold)
            }

            // Secondary Row: Templates / Folder / ZIP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompactActionTile(
                    icon = Icons.Default.NoteAdd,
                    label = "قالب جاهز",
                    tint = ServerCyan,
                    onClick = onNewTemplate,
                    modifier = Modifier.weight(1f).testTag("hero_new_template_btn"),
                )
                CompactActionTile(
                    icon = Icons.Default.FolderOpen,
                    label = "مجلد",
                    tint = PhpIndigo,
                    onClick = onImportFolder,
                    modifier = Modifier.weight(1f).testTag("hero_import_folder_btn"),
                )
                CompactActionTile(
                    icon = Icons.Default.Archive,
                    label = "ملف ZIP",
                    tint = ServerEmerald,
                    onClick = onImportZip,
                    modifier = Modifier.weight(1f).testTag("hero_import_zip_btn"),
                )
            }
        }
    }
}

@Composable
private fun CompactActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        color = IdeSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, IdeOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = IdeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyProjectsCard(
    onCreateBlank: () -> Unit,
    onSelectTemplate: (StarterTemplate) -> Unit,
) {
    Surface(
        color = IdeSurface,
        border = BorderStroke(1.dp, IdeOutline),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "ابدأ مساحة عملك الأولى",
                style = MaterialTheme.typography.titleMedium,
                color = IdeTextPrimary,
            )
            Text(
                text = "يمكنك البدء بمشروع فارغ بالكامل أو اختيار أحد القوالب الجاهزة مع SQLite وPHP 8.3:",
                style = MaterialTheme.typography.bodySmall,
                color = IdeTextSecondary,
            )
            OutlinedButton(
                onClick = onCreateBlank,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, PhpIndigo),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = PhpIndigo, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("بدء مشروع فارغ من الصفر", color = PhpIndigo, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(color = IdeOutline)
            StarterTemplate.entries.forEach { template ->
                Surface(
                    onClick = { onSelectTemplate(template) },
                    color = IdeSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, IdeOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(template.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                            Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.PlayArrow, contentDescription = "إنشاء", tint = ServerCyan, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: PhpProjectEntity,
    isRunning: Boolean,
    activePort: Int,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onExportZip: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isRemote = project.runMode == ProjectRunMode.REMOTE_SERVER.name

    Surface(
        color = IdeSurface,
        border = BorderStroke(1.dp, if (isRunning) ServerEmerald.copy(alpha = 0.65f) else IdeOutline),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("project_card_${project.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isRunning) ServerEmerald.copy(alpha = 0.16f) else IdeSurfaceElevated)
                            .border(1.dp, if (isRunning) ServerEmerald.copy(alpha = 0.5f) else IdeOutline, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = if (isRunning) ServerEmerald else ServerCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = IdeTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = if (isRemote) {
                                    "XAMPP/VPS • ${project.entryFile}"
                                } else {
                                    "127.0.0.1:$activePort/${project.entryFile} • ${project.fileCount} files"
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = if (isRunning) ServerEmerald else IdeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "خيارات المشروع", tint = IdeTextSecondary)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = IdeSurfaceElevated,
                    ) {
                        DropdownMenuItem(
                            text = { Text("تصدير كملف ZIP", color = IdeTextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = ServerCyan) },
                            onClick = {
                                menuExpanded = false
                                onExportZip()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("حذف المشروع", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PhpIndigo,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("فتح المحرر", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onRun,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (isRunning) ServerEmerald else IdeOutline),
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (isRunning) ServerEmerald else IdeTextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isRunning) "معاينة حية" else "تشغيل",
                        color = if (isRunning) ServerEmerald else IdeTextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
