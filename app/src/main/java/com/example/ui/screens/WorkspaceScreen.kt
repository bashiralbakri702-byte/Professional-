package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.LogLevel
import com.example.data.local.RemoteServerProfileEntity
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
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceTab
import com.example.ui.viewmodel.WorkspaceUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    projectId: String,
    initialTab: WorkspaceTab,
    viewModel: PhpStudioViewModel,
    workspaceState: WorkspaceUiState,
    logs: List<ExecutionLogEntity>,
    remoteProfiles: List<RemoteServerProfileEntity>,
    serverState: ServerRuntimeState,
    onBackToProjects: () -> Unit,
    onOpenRemoteManager: () -> Unit,
) {
    val context = LocalContext.current

    LaunchedEffect(projectId) {
        viewModel.openWorkspace(projectId, initialTab)
    }

    BackHandler {
        onBackToProjects()
    }

    val project = workspaceState.project
    val isRunningHere = project != null &&
        serverState is ServerRuntimeState.Running &&
        serverState.projectId == project.id
    val errorCount = logs.count { it.level == LogLevel.PHP_ERROR.name }

    fun tabIcon(tab: WorkspaceTab): ImageVector = when (tab) {
        WorkspaceTab.EDITOR -> Icons.Default.Code
        WorkspaceTab.PREVIEW -> Icons.Default.Web
        WorkspaceTab.CONSOLE -> Icons.Default.Terminal
        WorkspaceTab.DATABASE -> Icons.Default.Storage
        WorkspaceTab.SETTINGS -> Icons.Default.Settings
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp
        val density = LocalDensity.current
        val isImeVisible = WindowInsets.ime.getBottom(density) > 0
        val hideBottomBarForKeyboard = !isWide &&
            workspaceState.activeTab == WorkspaceTab.EDITOR &&
            isImeVisible

        Scaffold(
            containerColor = IdeBackground,
            contentWindowInsets = WindowInsets.systemBars,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = IdeSurface,
                            titleContentColor = IdeTextPrimary,
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onBackToProjects,
                                modifier = Modifier.testTag("workspace_back_btn"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "رجوع للمشاريع",
                                    tint = IdeTextPrimary,
                                )
                            }
                        },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = project?.name ?: "...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IdeTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Surface(
                                    onClick = { viewModel.toggleServerRunning() },
                                    color = if (isRunningHere) ServerEmerald.copy(alpha = 0.12f) else IdeSurfaceElevated,
                                    shape = RoundedCornerShape(5.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isRunningHere) ServerEmerald.copy(alpha = 0.45f) else IdeOutline,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (isRunningHere) ServerEmerald else IdeTextMuted),
                                        )
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = if (isRunningHere && serverState is ServerRuntimeState.Running) {
                                                    "127.0.0.1:${serverState.port}"
                                                } else {
                                                    "Server Stopped"
                                                },
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.5.sp,
                                                color = if (isRunningHere) ServerEmerald else IdeTextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            if (isRunningHere) {
                                IconButton(
                                    onClick = { viewModel.toggleServerRunning() },
                                    modifier = Modifier.testTag("stop_server_btn"),
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "إيقاف الخادم", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = { viewModel.saveAndRun() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PhpIndigo,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("save_and_run_btn"),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تشغيل", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                            }
                        },
                    )
                    HorizontalDivider(color = IdeOutline)
                }
            },
            bottomBar = {
                if (!isWide && !hideBottomBarForKeyboard) {
                    Column {
                        HorizontalDivider(color = IdeOutline)
                        NavigationBar(
                            containerColor = IdeSurface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            WorkspaceTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = workspaceState.activeTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PhpIndigo,
                                        selectedTextColor = IdeTextPrimary,
                                        indicatorColor = PhpIndigo.copy(alpha = 0.16f),
                                        unselectedIconColor = IdeTextMuted,
                                        unselectedTextColor = IdeTextMuted,
                                    ),
                                    icon = {
                                        if (tab == WorkspaceTab.CONSOLE && errorCount > 0) {
                                            BadgedBox(badge = { Badge { Text(errorCount.coerceAtMost(99).toString()) } }) {
                                                Icon(tabIcon(tab), contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tabIcon(tab), contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (isWide) {
                    NavigationRail(containerColor = IdeSurface) {
                        WorkspaceTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = workspaceState.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PhpIndigo,
                                    selectedTextColor = IdeTextPrimary,
                                    indicatorColor = PhpIndigo.copy(alpha = 0.16f),
                                    unselectedIconColor = IdeTextMuted,
                                    unselectedTextColor = IdeTextMuted,
                                ),
                                icon = {
                                    if (tab == WorkspaceTab.CONSOLE && errorCount > 0) {
                                        BadgedBox(badge = { Badge { Text(errorCount.coerceAtMost(99).toString()) } }) {
                                            Icon(tabIcon(tab), contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(tabIcon(tab), contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(IdeOutline),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (workspaceState.activeTab) {
                        WorkspaceTab.EDITOR -> {
                            val activeFileErrorLines = logs
                                .filter {
                                    it.level == LogLevel.PHP_ERROR.name &&
                                        it.filePath == workspaceState.activeFilePath &&
                                        it.lineNumber != null
                                }
                                .mapNotNull { it.lineNumber }
                                .toSet()
                            EditorPane(
                                viewModel = viewModel,
                                state = workspaceState,
                                showPersistentTree = isWide,
                                errorLines = activeFileErrorLines,
                            )
                        }
                        WorkspaceTab.PREVIEW -> PreviewPane(
                            state = workspaceState,
                            onNavigateUrl = { viewModel.updatePreviewUrl(it) },
                            onReload = { viewModel.reloadPreview() },
                            onStartServer = { viewModel.saveAndRun() },
                        )
                        WorkspaceTab.CONSOLE -> ConsolePane(
                            logs = logs,
                            onClearLogs = { viewModel.clearWorkspaceLogs() },
                            onJumpToFileLine = { file, line ->
                                viewModel.openFileInEditor(file, jumpToLine = line)
                            },
                        )
                        WorkspaceTab.DATABASE -> DatabasePane(
                            viewModel = viewModel,
                            state = workspaceState,
                        )
                        WorkspaceTab.SETTINGS -> if (project != null) {
                            ProjectSettingsPane(
                                project = project,
                                remoteProfiles = remoteProfiles,
                                onSaveSettings = { n, e, p, d, m, r ->
                                    viewModel.updateProjectSettings(n, e, p, d, m, r)
                                },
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
                                onOpenRemoteManager = onOpenRemoteManager,
                            )
                        }
                    }
                }
            }
        }
    }
}
