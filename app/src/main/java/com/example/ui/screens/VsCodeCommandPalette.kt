package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ProjectFileNode
import com.example.ui.editor.EditorThemeId
import com.example.ui.editor.EditorThemePalette
import com.example.ui.theme.JetBrainsMonoFamily

private data class PaletteAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val onExecute: () -> Unit,
)

@Composable
fun VsCodeCommandPaletteDialog(
    fileTree: List<ProjectFileNode>,
    theme: EditorThemePalette,
    onDismiss: () -> Unit,
    onOpenFile: (String) -> Unit,
    onFormatCode: () -> Unit,
    onSaveAll: () -> Unit,
    onSaveAndRun: () -> Unit,
    onToggleWrap: () -> Unit,
    onToggleMinimap: () -> Unit,
    onSelectTheme: (EditorThemeId) -> Unit,
    onGoToLine: () -> Unit,
    onNewFile: () -> Unit,
    onNewFolder: () -> Unit,
    onCloseOtherTabs: () -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onOpenSnippets: () -> Unit,
    onOpenOutline: () -> Unit = {},
    onOpenProblems: () -> Unit = {},
    onOpenExtensions: () -> Unit = {},
    onToggleCommentLine: () -> Unit = {},
    onDuplicateLine: () -> Unit = {},
    onDeleteLine: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }

    val commands = remember(theme.id) {
        listOf(
            PaletteAction("fmt", "تنسيق الكود تلقائياً (Format Document)", "إعادة ترتيب المسافات البادئة للغة الملف", "CMD", Icons.Default.AutoFixHigh, onFormatCode),
            PaletteAction("save_all", "حفظ جميع الملفات المفتوحة (Save All)", "كتابة كل التبويبات المعدّلة إلى القرص", "CMD", Icons.Default.Save, onSaveAll),
            PaletteAction("run", "حفظ وتشغيل المشروع (Run Server)", "تشغيل الخادم المحلي وفتح المعاينة", "CMD", Icons.Default.PlayArrow, onSaveAndRun),
            PaletteAction("outline", "فتح مخطط رموز الملف (Go to Symbol / Outline)", "التنقل السريع بين الدوال والكلاسات والأقسام", "VIEW", Icons.Default.AccountTree, onOpenOutline),
            PaletteAction("problems", "فتح لوح الأخطاء والفحص الفوري (Problems)", "عرض أخطاء وتحذيرات اللغات بالملف الحالي", "VIEW", Icons.Default.BugReport, onOpenProblems),
            PaletteAction("extensions", "إدارة حزم وإضافات اللغات (Extensions)", "تفعيل أو تعطيل PHP/HTML/CSS/JS/SQL Packs", "VIEW", Icons.Default.Extension, onOpenExtensions),
            PaletteAction("comment", "تعليق / إلغاء تعليق السطر الحالي", "Toggle Line Comment للغة الملف", "LINE", Icons.Default.Code, onToggleCommentLine),
            PaletteAction("dup_line", "تكرار السطر الحالي (Duplicate Line)", "نسخ السطر مباشرة للأسفل", "LINE", Icons.Default.ContentCopy, onDuplicateLine),
            PaletteAction("del_line", "حذف السطر الحالي (Delete Line)", "إزالة السطر المحدد بالكامل", "LINE", Icons.Default.DeleteSweep, onDeleteLine),
            PaletteAction("new_file", "إنشاء ملف جديد...", "إضافة ملف PHP أو HTML أو CSS أو JS", "CMD", Icons.Default.NoteAdd, onNewFile),
            PaletteAction("new_dir", "إنشاء مجلد جديد...", "تنظيم هيكل المشروع بمجلد فرعي", "CMD", Icons.Default.CreateNewFolder, onNewFolder),
            PaletteAction("goto", "الانتقال إلى سطر محدد (Go to Line)", "قفز مباشر برقم السطر", "CMD", Icons.Default.FormatListNumbered, onGoToLine),
            PaletteAction("gsearch", "البحث الشامل في كل ملفات المشروع", "فتح لوح البحث عبر المشروع", "CMD", Icons.Default.Search, onOpenGlobalSearch),
            PaletteAction("snips", "فتح مكتبة الاختصارات وEmmet", "استعراض قصاصات PHP/HTML/CSS/JS", "CMD", Icons.Default.AutoAwesome, onOpenSnippets),
            PaletteAction("minimap", "إظهار / إخفاء الخريطة المصغرة (Minimap)", "تبديل شريط المعاينة المصغرة", "CMD", Icons.Default.Map, onToggleMinimap),
            PaletteAction("wrap", "تبديل التفاف الأسطر (Word Wrap)", "تفعيل أو إلغاء التفاف السطور الطويلة", "CMD", Icons.AutoMirrored.Filled.WrapText, onToggleWrap),
            PaletteAction("close_others", "إغلاق باقي التبويبات", "الإبقاء على التبويب الحالي فقط", "CMD", Icons.Default.Tab, onCloseOtherTabs),
            PaletteAction("t_dark", "تغيير السمة: VS Code Dark+", "ألوان Visual Studio Code الكلاسيكية", "THEME", Icons.Default.Palette) { onSelectTheme(EditorThemeId.DARK_PLUS) },
            PaletteAction("t_one", "تغيير السمة: One Dark Pro", "سمة Atom / One Dark الداكنة", "THEME", Icons.Default.Palette) { onSelectTheme(EditorThemeId.ONE_DARK_PRO) },
            PaletteAction("t_mono", "تغيير السمة: Monokai Pro", "سمة عالية التباين للمطورين", "THEME", Icons.Default.Palette) { onSelectTheme(EditorThemeId.MONOKAI_PRO) },
        )
    }

    val fileItems = remember(fileTree) {
        fileTree.filter { !it.isDirectory }.map { node ->
            PaletteAction(
                id = "file_${node.relativePath}",
                title = node.name,
                subtitle = node.relativePath,
                badge = "FILE",
                icon = fileExtensionIcon(node.name, false, false),
                onExecute = { onOpenFile(node.relativePath) },
            )
        }
    }

    val filtered = remember(query, commands, fileItems) {
        val clean = query.trim()
        val onlyCommands = clean.startsWith(">")
        val term = clean.removePrefix(">").trim()
        val pool = if (onlyCommands) commands else commands + fileItems
        if (term.isEmpty()) pool.take(18)
        else pool.filter {
            it.title.contains(term, ignoreCase = true) || it.subtitle.contains(term, ignoreCase = true)
        }.take(24)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = theme.sidebarBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .testTag("vscode_command_palette"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("لوحة الأوامر والتنقل السريع (⌘)", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = theme.textMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onDismiss),
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("اكتب اسم أمر أو ملف... (ابدأ بـ > للأوامر فقط)", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("command_palette_input"),
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary),
                )

                HorizontalDivider(color = theme.border, modifier = Modifier.padding(top = 6.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(filtered, key = { it.id }) { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    action.onExecute()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = if (action.badge == "FILE") fileExtensionColor(action.title, false, theme) else theme.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = action.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = theme.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (action.badge == "FILE") LayoutDirection.Ltr else LayoutDirection.Rtl,
                                ) {
                                    Text(
                                        text = action.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = if (action.badge == "FILE") JetBrainsMonoFamily else MaterialTheme.typography.labelSmall.fontFamily,
                                        color = theme.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                color = theme.editorBg,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, theme.border),
                            ) {
                                Text(
                                    text = action.badge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = theme.textSecondary,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = theme.border.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}
