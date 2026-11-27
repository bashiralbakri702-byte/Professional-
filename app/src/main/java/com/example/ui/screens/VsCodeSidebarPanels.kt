package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProjectFileNode
import com.example.data.local.ProjectSearchMatch
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.CodeSnippetItem
import com.example.ui.editor.EditorThemeId
import com.example.ui.editor.EditorThemePalette
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.SnippetCategory
import com.example.ui.editor.VsCodeSnippetLibrary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.viewmodel.FileClipboardItem
import com.example.ui.viewmodel.FileClipboardOp

enum class VsCodeActivityPanel(val title: String) {
    EXPLORER("المستكشف"),
    SEARCH("بحث المشروع"),
    OUTLINE("مخطط الرموز"),
    PROBLEMS("الأخطاء والفحص"),
    EXTENSIONS("الإضافات"),
    SNIPPETS("الاختصارات وEmmet"),
    THEMES("السمات والمحرر"),
}

fun fileExtensionColor(fileName: String, isDirectory: Boolean, theme: EditorThemePalette): Color {
    if (isDirectory) return Color(0xFFE5C07B)
    return when (fileName.substringAfterLast('.', "").lowercase()) {
        "php", "phtml" -> Color(0xFF8993BE)
        "html", "htm" -> Color(0xFFE44D26)
        "css", "scss", "less" -> Color(0xFF42A5F5)
        "js", "mjs", "ts" -> Color(0xFFF7DF1E)
        "json" -> Color(0xFF4CAF50)
        "sql", "db", "sqlite", "sqlite3" -> Color(0xFFAB9DF2)
        "png", "jpg", "jpeg", "webp", "gif", "svg" -> Color(0xFFF472B6)
        else -> theme.textSecondary
    }
}

fun fileExtensionIcon(fileName: String, isDirectory: Boolean, isExpanded: Boolean): ImageVector {
    if (isDirectory) return if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder
    return when (fileName.substringAfterLast('.', "").lowercase()) {
        "php", "html", "htm", "css", "js", "ts", "json" -> Icons.Default.Code
        "sql", "db", "sqlite", "sqlite3" -> Icons.Default.Storage
        "png", "jpg", "jpeg", "webp", "gif", "svg" -> Icons.Default.Image
        else -> Icons.Default.Description
    }
}

@Composable
fun VsCodeActivityBar(
    activePanel: VsCodeActivityPanel?,
    theme: EditorThemePalette,
    problemsCount: Int = 0,
    onSelectPanel: (VsCodeActivityPanel) -> Unit,
    onOpenCommandPalette: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .fillMaxHeight()
            .background(theme.activityBarBg)
            .testTag("vscode_activity_bar"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
                .verticalScroll(rememberScrollState())
                .padding(top = 4.dp),
        ) {
            ActivityBarIconItem(
                icon = Icons.Default.FolderOpen,
                contentDescription = "مستكشف الملفات",
                selected = activePanel == VsCodeActivityPanel.EXPLORER,
                theme = theme,
                testTag = "activity_explorer_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.EXPLORER) },
            )
            ActivityBarIconItem(
                icon = Icons.Default.Search,
                contentDescription = "البحث الشامل في المشروع",
                selected = activePanel == VsCodeActivityPanel.SEARCH,
                theme = theme,
                testTag = "activity_search_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.SEARCH) },
            )
            ActivityBarIconItem(
                icon = Icons.Default.AccountTree,
                contentDescription = "مخطط رموز الملف (Outline)",
                selected = activePanel == VsCodeActivityPanel.OUTLINE,
                theme = theme,
                testTag = "activity_outline_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.OUTLINE) },
            )
            ActivityBarIconItem(
                icon = Icons.Default.BugReport,
                contentDescription = "فحص الأخطاء الفوري (Problems)",
                selected = activePanel == VsCodeActivityPanel.PROBLEMS,
                theme = theme,
                badgeCount = problemsCount,
                testTag = "activity_problems_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.PROBLEMS) },
            )
            ActivityBarIconItem(
                icon = Icons.Default.Extension,
                contentDescription = "إضافات وحزم اللغات (Extensions)",
                selected = activePanel == VsCodeActivityPanel.EXTENSIONS,
                theme = theme,
                testTag = "activity_extensions_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.EXTENSIONS) },
            )
            ActivityBarIconItem(
                icon = Icons.Default.AutoAwesome,
                contentDescription = "مكتبة الاختصارات وEmmet",
                selected = activePanel == VsCodeActivityPanel.SNIPPETS,
                theme = theme,
                testTag = "activity_snippets_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.SNIPPETS) },
            )
            ActivityBarIconItem(
                icon = Icons.Default.Palette,
                contentDescription = "سمات وإعدادات المحرر",
                selected = activePanel == VsCodeActivityPanel.THEMES,
                theme = theme,
                testTag = "activity_themes_btn",
                onClick = { onSelectPanel(VsCodeActivityPanel.THEMES) },
            )
        }

        HorizontalDivider(color = theme.border)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 2.dp),
        ) {
            IconButton(
                onClick = onOpenCommandPalette,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("activity_command_palette_btn"),
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = "لوحة الأوامر السريعة",
                    tint = theme.accent,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun ActivityBarIconItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    theme: EditorThemePalette,
    badgeCount: Int = 0,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(26.dp)
                    .background(theme.accent, RoundedCornerShape(2.dp)),
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) theme.textPrimary else theme.textMuted,
            modifier = Modifier.size(21.dp),
        )
        if (badgeCount > 0) {
            Surface(
                color = LogError,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp),
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp),
                )
            }
        }
    }
}

@Composable
fun VsCodeExplorerPanel(
    projectName: String,
    fileTree: List<ProjectFileNode>,
    activeFilePath: String?,
    collapsedFolders: Set<String>,
    clipboard: FileClipboardItem?,
    theme: EditorThemePalette,
    onSelectFile: (String) -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAll: () -> Unit,
    onExpandAll: () -> Unit,
    onCreateFileIn: (String) -> Unit,
    onCreateFolderIn: (String) -> Unit,
    onImportDocsTo: (String) -> Unit,
    onImportImagesTo: (String) -> Unit,
    onCopyItem: (ProjectFileNode) -> Unit,
    onCutItem: (ProjectFileNode) -> Unit,
    onPasteInto: (String) -> Unit,
    onClearClipboard: () -> Unit,
    onDuplicateItem: (ProjectFileNode) -> Unit,
    onRenameItem: (ProjectFileNode) -> Unit,
    onDeleteItem: (ProjectFileNode) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    var filterQuery by remember { mutableStateOf("") }

    val visibleNodes = remember(fileTree, collapsedFolders, filterQuery) {
        val q = filterQuery.trim()
        if (q.isNotEmpty()) {
            fileTree.filter { it.name.contains(q, ignoreCase = true) || it.relativePath.contains(q, ignoreCase = true) }
        } else {
            fileTree.filter { node ->
                collapsedFolders.none { folder ->
                    node.relativePath.startsWith("$folder/")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .testTag("vscode_explorer_panel"),
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مستكشف الملفات",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                )
                Text(
                    text = projectName,
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق اللوح", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Quick Actions Strip (New File, New Folder, Import Code/Files, Import Images, Collapse/Expand)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onCreateFileIn("") },
                modifier = Modifier.size(36.dp).testTag("create_file_btn"),
            ) {
                Icon(Icons.Default.NoteAdd, contentDescription = "ملف جديد", tint = theme.accent, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = { onCreateFolderIn("") },
                modifier = Modifier.size(36.dp).testTag("create_folder_btn"),
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "مجلد جديد", tint = Color(0xFFE5C07B), modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = { onImportDocsTo("") },
                modifier = Modifier.size(36.dp).testTag("import_files_btn"),
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = "استيراد ملفات (CSS/JS/PHP)", tint = theme.syntaxClass, modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = { onImportImagesTo("") },
                modifier = Modifier.size(36.dp).testTag("import_images_btn"),
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "استيراد صور للمشروع", tint = Color(0xFFF472B6), modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { if (collapsedFolders.isEmpty()) onCollapseAll() else onExpandAll() },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (collapsedFolders.isEmpty()) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                    contentDescription = if (collapsedFolders.isEmpty()) "طي كل المجلدات" else "توسيع كل المجلدات",
                    tint = theme.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Quick file filter
        OutlinedTextField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            placeholder = { Text("تصفية الملفات...", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("explorer_filter_input"),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary, fontFamily = JetBrainsMonoFamily),
        )

        // Clipboard Paste Banner when copy/cut active
        if (clipboard != null) {
            Surface(
                color = theme.accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = (if (clipboard.op == FileClipboardOp.CUT) "قص: " else "نسخ: ") +
                            clipboard.relativePath.substringAfterLast('/'),
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onPasteInto("") },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("لصق بالجذر", style = MaterialTheme.typography.labelSmall, color = theme.accent)
                    }
                    IconButton(onClick = onClearClipboard, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إلغاء الحافظة", tint = theme.textMuted, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        HorizontalDivider(color = theme.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(visibleNodes, key = { it.relativePath }) { node ->
                val isSelected = node.relativePath == activeFilePath
                val isExpanded = node.isDirectory && node.relativePath !in collapsedFolders
                var menuOpen by remember(node.relativePath) { mutableStateOf(false) }

                Surface(
                    color = if (isSelected) theme.activeLineBg else Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (node.isDirectory) onToggleFolder(node.relativePath)
                            else onSelectFile(node.relativePath)
                        },
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = (6 + node.depth * 14).dp,
                                    end = 2.dp,
                                    top = 5.dp,
                                    bottom = 5.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (node.isDirectory) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = theme.textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Spacer(Modifier.width(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = fileExtensionIcon(node.name, node.isDirectory, isExpanded),
                                contentDescription = null,
                                tint = fileExtensionColor(node.name, node.isDirectory, theme),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = node.name,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) theme.accent else theme.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "إجراءات ${node.name}",
                                        tint = theme.textMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    containerColor = theme.sidebarBg,
                                ) {
                                    if (node.isDirectory) {
                                        DropdownMenuItem(
                                            text = { Text("ملف جديد هنا", color = theme.textPrimary) },
                                            leadingIcon = { Icon(Icons.Default.NoteAdd, null, tint = theme.accent) },
                                            onClick = { menuOpen = false; onCreateFileIn(node.relativePath) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("مجلد فرعي جديد", color = theme.textPrimary) },
                                            leadingIcon = { Icon(Icons.Default.CreateNewFolder, null, tint = Color(0xFFE5C07B)) },
                                            onClick = { menuOpen = false; onCreateFolderIn(node.relativePath) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("استيراد ملفات هنا", color = theme.textPrimary) },
                                            leadingIcon = { Icon(Icons.Default.UploadFile, null, tint = theme.syntaxClass) },
                                            onClick = { menuOpen = false; onImportDocsTo(node.relativePath) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("استيراد صور هنا", color = theme.textPrimary) },
                                            leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, null, tint = Color(0xFFF472B6)) },
                                            onClick = { menuOpen = false; onImportImagesTo(node.relativePath) },
                                        )
                                        if (clipboard != null) {
                                            DropdownMenuItem(
                                                text = { Text("لصق هنا", color = theme.accent, fontWeight = FontWeight.Bold) },
                                                leadingIcon = { Icon(Icons.Default.ContentPaste, null, tint = theme.accent) },
                                                onClick = { menuOpen = false; onPasteInto(node.relativePath) },
                                            )
                                        }
                                    }
                                    DropdownMenuItem(
                                        text = { Text("نسخ (Copy)", color = theme.textPrimary) },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = theme.textSecondary) },
                                        onClick = { menuOpen = false; onCopyItem(node) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("قص / نقل (Move)", color = theme.textPrimary) },
                                        leadingIcon = { Icon(Icons.Default.ContentCut, null, tint = theme.textSecondary) },
                                        onClick = { menuOpen = false; onCutItem(node) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("تكرار (Duplicate)", color = theme.textPrimary) },
                                        leadingIcon = { Icon(Icons.Default.FileCopy, null, tint = theme.textSecondary) },
                                        onClick = { menuOpen = false; onDuplicateItem(node) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("إعادة التسمية", color = theme.textPrimary) },
                                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null, tint = theme.textSecondary) },
                                        onClick = { menuOpen = false; onRenameItem(node) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("حذف", color = LogError) },
                                        leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = LogError) },
                                        onClick = { menuOpen = false; onDeleteItem(node) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VsCodeGlobalSearchPanel(
    query: String,
    results: List<ProjectSearchMatch>,
    isSearching: Boolean,
    theme: EditorThemePalette,
    onQueryChange: (String) -> Unit,
    onSelectMatch: (ProjectSearchMatch) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    val grouped = remember(results) { results.groupBy { it.relativePath } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .testTag("vscode_global_search_panel"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("البحث الشامل في المشروع", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق البحث", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("ابحث في جميع ملفات المشروع...", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("global_search_input"),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary, fontFamily = JetBrainsMonoFamily),
        )

        if (isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = theme.accent)
        }

        Text(
            text = when {
                query.trim().length < 2 -> "اكتب حرفين على الأقل للبحث في كل الملفات"
                results.isEmpty() -> "لا توجد نتائج مطابقة"
                else -> "${results.size} نتيجة في ${grouped.size} ملف"
            },
            style = MaterialTheme.typography.labelSmall,
            color = theme.textMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
        HorizontalDivider(color = theme.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            grouped.forEach { (filePath, fileMatches) ->
                item(key = "hdr_$filePath") {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                        ) {
                            Icon(
                                imageVector = fileExtensionIcon(filePath, false, false),
                                contentDescription = null,
                                tint = fileExtensionColor(filePath, false, theme),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "$filePath (${fileMatches.size})",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                items(fileMatches, key = { "${it.relativePath}:${it.lineNumber}:${it.column}" }) { match ->
                    Surface(
                        color = theme.editorBg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMatch(match) },
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ":${match.lineNumber}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = theme.accent,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = match.preview,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = theme.textSecondary,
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
}

@Composable
fun VsCodeSnippetsPanel(
    theme: EditorThemePalette,
    onInsertSnippet: (CodeSnippetItem) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    var selectedCategory by remember { mutableStateOf<SnippetCategory?>(null) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(selectedCategory, search) {
        VsCodeSnippetLibrary.allSnippets.filter { item ->
            val catOk = selectedCategory == null || item.category == selectedCategory
            val q = search.trim()
            val qOk = q.isEmpty() ||
                item.prefix.contains(q, ignoreCase = true) ||
                item.title.contains(q, ignoreCase = true) ||
                item.description.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .testTag("vscode_snippets_panel"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("مكتبة الاختصارات وEmmet", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
                Text("اضغط للإدراج أو اكتب البادئة ثم اضغط Tab", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
            }
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق المكتبة", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("ابحث عن اختصار (pdo, flex, !, fetch)...", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("الكل", style = MaterialTheme.typography.labelSmall) },
                )
            }
            items(SnippetCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        HorizontalDivider(color = theme.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.id }) { snippet ->
                Surface(
                    color = theme.editorBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, theme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onInsertSnippet(snippet) },
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = theme.accent.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = snippet.prefix,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.accent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = snippet.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textMuted,
                            )
                        }
                        Text(snippet.title, style = MaterialTheme.typography.labelLarge, color = theme.textPrimary)
                        Text(snippet.description, style = MaterialTheme.typography.bodySmall, color = theme.textSecondary)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = snippet.body.replace("\${CURSOR}", "|").lines().take(3).joinToString("\n"),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.5.sp,
                                color = theme.syntaxString,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(theme.sidebarBg, RoundedCornerShape(6.dp))
                                    .padding(6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VsCodeThemesPanel(
    config: CodeEditorConfig,
    theme: EditorThemePalette,
    onUpdateConfig: ((CodeEditorConfig) -> CodeEditorConfig) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("vscode_themes_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("سمات وإعدادات المحرر", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق الإعدادات", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        Text("سمة ألوان الكود", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)

        EditorThemeId.entries.forEach { themeId ->
            val palette = EditorThemeRegistry.paletteFor(themeId)
            val isSelected = config.themeId == themeId
            Surface(
                color = palette.editorBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) palette.accent else palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateConfig { it.copy(themeId = themeId) } }
                    .testTag("theme_option_${themeId.name.lowercase()}"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(themeId.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "مفعّل", tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(themeId.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            palette.syntaxKeyword,
                            palette.syntaxFunction,
                            palette.syntaxString,
                            palette.syntaxVariable,
                            palette.syntaxClass,
                            palette.syntaxComment,
                        ).forEach { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(swatch),
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = theme.border)
        Text("تخصيص المحرر", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)

        // Font size stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("حجم الخط (${config.fontSizeSp.toInt()}sp)", style = MaterialTheme.typography.bodySmall, color = theme.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onUpdateConfig { it.copy(fontSizeSp = (it.fontSizeSp - 1.5f).coerceAtLeast(10f)) } }) {
                    Icon(Icons.Default.TextDecrease, contentDescription = "تصغير الخط", tint = theme.textPrimary)
                }
                IconButton(onClick = { onUpdateConfig { it.copy(fontSizeSp = (it.fontSizeSp + 1.5f).coerceAtMost(22f)) } }) {
                    Icon(Icons.Default.TextIncrease, contentDescription = "تكبير الخط", tint = theme.textPrimary)
                }
            }
        }

        EditorToggleRow("الخريطة المصغرة (Minimap)", config.showMinimap, theme) { v ->
            onUpdateConfig { it.copy(showMinimap = v) }
        }
        EditorToggleRow("الإكمال التلقائي الذكي (IntelliSense)", config.enableIntelliSense, theme) { v ->
            onUpdateConfig { it.copy(enableIntelliSense = v) }
        }
        EditorToggleRow("إغلاق الأقواس والوسوم تلقائياً", config.autoClosePairs, theme) { v ->
            onUpdateConfig { it.copy(autoClosePairs = v) }
        }
        EditorToggleRow("الإزاحة التلقائية للأسطر", config.autoIndent, theme) { v ->
            onUpdateConfig { it.copy(autoIndent = v) }
        }
        EditorToggleRow("التفاف الأسطر (Word Wrap)", config.wordWrap, theme) { v ->
            onUpdateConfig { it.copy(wordWrap = v) }
        }
        EditorToggleRow("إظهار أرقام الأسطر", config.showLineNumbers, theme) { v ->
            onUpdateConfig { it.copy(showLineNumbers = v) }
        }
    }
}

@Composable
private fun EditorToggleRow(
    label: String,
    checked: Boolean,
    theme: EditorThemePalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = theme.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
