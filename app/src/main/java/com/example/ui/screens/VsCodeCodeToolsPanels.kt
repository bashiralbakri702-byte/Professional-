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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.DocumentSymbol
import com.example.ui.editor.EditorDiagnostic
import com.example.ui.editor.EditorExtensionId
import com.example.ui.editor.EditorThemePalette
import com.example.ui.editor.SymbolKind
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import com.example.ui.theme.PhpIndigo
import com.example.ui.theme.ServerCyan
import com.example.ui.theme.ServerEmerald

@Composable
fun VsCodeOutlinePanel(
    filePath: String?,
    symbols: List<DocumentSymbol>,
    theme: EditorThemePalette,
    onJumpToLine: (Int) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(symbols, query) {
        val q = query.trim()
        if (q.isEmpty()) symbols
        else symbols.filter { it.name.contains(q, ignoreCase = true) || it.detail.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .testTag("vscode_outline_panel"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("مخطط الرموز (Outline)", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
                Text(
                    text = filePath?.substringAfterLast('/') ?: "لا يوجد ملف مفتوح",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق المخطط", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("ابحث عن دالة أو كلاس أو قسم...", style = MaterialTheme.typography.bodySmall, color = theme.textMuted) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = theme.textPrimary, fontFamily = JetBrainsMonoFamily),
        )

        HorizontalDivider(color = theme.border, modifier = Modifier.padding(top = 4.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (symbols.isEmpty()) "لم يتم العثور على دوال أو كلاسات أو أقسام في هذا الملف" else "لا توجد رموز مطابقة",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(filtered, key = { "${it.kind}_${it.name}_${it.lineNumber}" }) { sym ->
                    val badgeColor = when (sym.kind) {
                        SymbolKind.CLASS -> theme.syntaxClass
                        SymbolKind.FUNCTION -> theme.syntaxFunction
                        SymbolKind.VARIABLE -> theme.syntaxVariable
                        SymbolKind.TAG -> theme.syntaxTag
                        SymbolKind.SELECTOR -> ServerCyan
                        SymbolKind.TABLE -> ServerEmerald
                        SymbolKind.KEY -> theme.syntaxAttribute
                    }
                    Surface(
                        color = theme.editorBg,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJumpToLine(sym.lineNumber) },
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    color = badgeColor.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp),
                                ) {
                                    Text(
                                        text = sym.kind.badge,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sym.name,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = theme.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = sym.detail,
                                        fontSize = 10.sp,
                                        color = theme.textMuted,
                                    )
                                }
                                Text(
                                    text = ":${sym.lineNumber}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = theme.accent,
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
fun VsCodeProblemsPanel(
    filePath: String?,
    diagnostics: List<EditorDiagnostic>,
    theme: EditorThemePalette,
    onJumpToLine: (Int) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    val errCount = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
    val warnCount = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
    val infoCount = diagnostics.count { it.severity == DiagnosticSeverity.INFO }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .testTag("vscode_problems_panel"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("فحص الأخطاء الفوري (Problems)", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
                Text(
                    text = filePath ?: "لا يوجد ملف مفتوح",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق المشكلات", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DiagnosticCounterChip("أخطاء $errCount", LogError)
            DiagnosticCounterChip("تحذيرات $warnCount", LogWarning)
            DiagnosticCounterChip("ملاحظات $infoCount", PhpIndigo)
        }

        HorizontalDivider(color = theme.border, modifier = Modifier.padding(top = 6.dp))

        if (diagnostics.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = ServerEmerald,
                    modifier = Modifier.size(32.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("لا توجد أخطاء أو تحذيرات في هذا الملف", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                Text("يتم الفحص تلقائياً أثناء الكتابة لكل اللغات المفعّلة", style = MaterialTheme.typography.bodySmall, color = theme.textMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(diagnostics) { diag ->
                    val tint = when (diag.severity) {
                        DiagnosticSeverity.ERROR -> LogError
                        DiagnosticSeverity.WARNING -> LogWarning
                        DiagnosticSeverity.INFO -> PhpIndigo
                    }
                    val icon = when (diag.severity) {
                        DiagnosticSeverity.ERROR -> Icons.Default.ErrorOutline
                        DiagnosticSeverity.WARNING -> Icons.Default.WarningAmber
                        DiagnosticSeverity.INFO -> Icons.Default.Info
                    }
                    Surface(
                        color = theme.editorBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJumpToLine(diag.line) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = diag.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = theme.textPrimary,
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Ln ${diag.line}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = theme.accent,
                                        )
                                        Text(
                                            text = diag.source,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.5.sp,
                                            color = theme.textMuted,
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
}

@Composable
private fun DiagnosticCounterChip(label: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun VsCodeExtensionsPanel(
    enabledExtensions: Set<EditorExtensionId>,
    theme: EditorThemePalette,
    onToggleExtension: (EditorExtensionId) -> Unit,
    onClosePanel: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.sidebarBg)
            .testTag("vscode_extensions_panel"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("حزم وإضافات اللغات (Extensions)", style = MaterialTheme.typography.titleSmall, color = theme.textPrimary)
                Text(
                    text = "${enabledExtensions.size} / ${EditorExtensionId.entries.size} إضافة مفعّلة",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted,
                )
            }
            if (onClosePanel != null) {
                IconButton(onClick = onClosePanel, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق الإضافات", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        HorizontalDivider(color = theme.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(EditorExtensionId.entries, key = { it.name }) { ext ->
                val enabled = ext in enabledExtensions
                val badgeTint = when (ext) {
                    EditorExtensionId.PHP_INTELEPHENSE -> Color(0xFF8993BE)
                    EditorExtensionId.HTML_EMMET_PACK -> Color(0xFFE44D26)
                    EditorExtensionId.CSS_INTELLISENSE -> Color(0xFF38BDF8)
                    EditorExtensionId.JS_ES6_PACK -> Color(0xFFFACC15)
                    EditorExtensionId.JSON_SQL_PACK -> ServerEmerald
                    EditorExtensionId.BRACKET_COLORIZER -> ServerCyan
                }
                Surface(
                    color = theme.editorBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (enabled) badgeTint.copy(alpha = 0.45f) else theme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extension_card_${ext.name.lowercase()}"),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = badgeTint.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Extension,
                                        contentDescription = null,
                                        tint = badgeTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = ext.title,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = theme.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ext.publisher} • v${ext.version}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = theme.textMuted,
                                    )
                                }
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { onToggleExtension(ext) },
                                modifier = Modifier.testTag("extension_switch_${ext.name.lowercase()}"),
                            )
                        }
                        Text(
                            text = ext.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

data class SymbolKeySpec(
    val label: String,
    val insert: String,
    val cursorBack: Int = 0,
)

private val CORE_PROGRAMMING_SYMBOLS: List<SymbolKeySpec> = listOf(
    SymbolKeySpec(";", ";"),
    SymbolKeySpec("$", "$"),
    SymbolKeySpec("()", "()", cursorBack = 1),
    SymbolKeySpec("(", "("),
    SymbolKeySpec(")", ")"),
    SymbolKeySpec("\"\"", "\"\"", cursorBack = 1),
    SymbolKeySpec("''", "''", cursorBack = 1),
    SymbolKeySpec("{}", "{}", cursorBack = 1),
    SymbolKeySpec("{", "{"),
    SymbolKeySpec("}", "}"),
    SymbolKeySpec("[]", "[]", cursorBack = 1),
    SymbolKeySpec("[", "["),
    SymbolKeySpec("]", "]"),
    SymbolKeySpec("<>", "<>", cursorBack = 1),
    SymbolKeySpec("<", "<"),
    SymbolKeySpec(">", ">"),
    SymbolKeySpec("/", "/"),
    SymbolKeySpec("=", "="),
    SymbolKeySpec(":", ":"),
    SymbolKeySpec("_", "_"),
    SymbolKeySpec("-", "-"),
    SymbolKeySpec("+", "+"),
    SymbolKeySpec("*", "*"),
    SymbolKeySpec("!", "!"),
    SymbolKeySpec("&", "&"),
    SymbolKeySpec("|", "|"),
    SymbolKeySpec("?", "?"),
    SymbolKeySpec("->", "->"),
    SymbolKeySpec("=>", " => "),
    SymbolKeySpec("\\", "\\"),
    SymbolKeySpec("`", "``", cursorBack = 1),
)

private fun languageShortcutChips(language: CodeLanguage): List<SymbolKeySpec> = when (language) {
    CodeLanguage.PHP -> listOf(
        SymbolKeySpec("<?php", "<?php\n"),
        SymbolKeySpec("<?=", "<?=  ?>", cursorBack = 3),
        SymbolKeySpec("::", "::"),
        SymbolKeySpec("??", " ?? "),
        SymbolKeySpec("echo", "echo "),
    )
    CodeLanguage.HTML -> listOf(
        SymbolKeySpec("!", "!"),
        SymbolKeySpec("<div>", "<div></div>", cursorBack = 6),
        SymbolKeySpec("class=", "class=\"\"", cursorBack = 1),
        SymbolKeySpec("id=", "id=\"\"", cursorBack = 1),
        SymbolKeySpec("href=", "href=\"\"", cursorBack = 1),
    )
    CodeLanguage.CSS -> listOf(
        SymbolKeySpec("df", "df"),
        SymbolKeySpec("dg", "dg"),
        SymbolKeySpec("var()", "var(--)", cursorBack = 1),
        SymbolKeySpec("px", "px"),
        SymbolKeySpec("rem", "rem"),
    )
    CodeLanguage.JAVASCRIPT -> listOf(
        SymbolKeySpec("const", "const "),
        SymbolKeySpec("async", "async "),
        SymbolKeySpec("await", "await "),
        SymbolKeySpec("clg", "clg"),
        SymbolKeySpec("fetch", "fetch"),
    )
    CodeLanguage.SQL -> listOf(
        SymbolKeySpec("SELECT", "SELECT * FROM "),
        SymbolKeySpec("WHERE", "WHERE "),
        SymbolKeySpec("ORDER", "ORDER BY "),
        SymbolKeySpec("LIMIT", "LIMIT "),
    )
    else -> emptyList()
}

/**
 * Sticky keyboard-floating symbol & line-editing bar designed to ride cleanly above the IME
 * via `imePadding()` on the parent editor layout.
 */
@Composable
fun StickyKeyboardSymbolBar(
    language: CodeLanguage,
    theme: EditorThemePalette,
    onMoveCursorLeft: () -> Unit,
    onMoveCursorRight: () -> Unit,
    onTabOrEmmet: () -> Unit,
    onInsertSymbol: (SymbolKeySpec) -> Unit,
    onToggleComment: () -> Unit,
    onDuplicateLine: () -> Unit,
    onMoveLineUp: () -> Unit,
    onMoveLineDown: () -> Unit,
    onDeleteLine: () -> Unit,
) {
    val langChips = remember(language) { languageShortcutChips(language) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.activityBarBg)
            .testTag("sticky_symbol_bar"),
    ) {
        HorizontalDivider(color = theme.border)

        // Row 1: Cursor Arrows + Tab/Emmet + Core Symbols ; $ ) ( " ' } { ] [ < > ...
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Pinned Cursor Navigation (Left / Right)
                Surface(
                    onClick = onMoveCursorLeft,
                    color = theme.editorBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, theme.border),
                    modifier = Modifier.testTag("cursor_left_btn"),
                ) {
                    Box(modifier = Modifier.size(34.dp, 32.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "تحريك المؤشر لليسار",
                            tint = ServerCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Surface(
                    onClick = onMoveCursorRight,
                    color = theme.editorBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, theme.border),
                    modifier = Modifier.testTag("cursor_right_btn"),
                ) {
                    Box(modifier = Modifier.size(34.dp, 32.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "تحريك المؤشر لليمين",
                            tint = ServerCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Pinned Tab / Emmet Expand
                Surface(
                    onClick = onTabOrEmmet,
                    color = theme.accent.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, theme.accent),
                    modifier = Modifier.testTag("emmet_expand_btn"),
                ) {
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Tab",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = theme.accent,
                        )
                    }
                }

                Spacer(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(theme.border),
                )

                // Scrollable Programming Symbols Strip
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(CORE_PROGRAMMING_SYMBOLS, key = { it.label }) { spec ->
                        Surface(
                            onClick = { onInsertSymbol(spec) },
                            color = theme.editorBg,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, theme.border),
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .padding(horizontal = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = spec.label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = theme.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Row 2: Compact Line Operations + Language Triggers
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.sidebarBg)
                    .padding(bottom = 3.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    LineToolPill(
                        label = "//",
                        icon = Icons.Default.Code,
                        tint = theme.syntaxComment,
                        theme = theme,
                        testTag = "line_comment_btn",
                        onClick = onToggleComment,
                    )
                }
                item {
                    LineToolPill(
                        label = "Dup",
                        icon = Icons.Default.ContentCopy,
                        tint = ServerCyan,
                        theme = theme,
                        testTag = "line_duplicate_btn",
                        onClick = onDuplicateLine,
                    )
                }
                item {
                    LineToolPill(
                        label = "↑",
                        icon = Icons.Default.ArrowUpward,
                        tint = theme.textSecondary,
                        theme = theme,
                        testTag = "line_move_up_btn",
                        onClick = onMoveLineUp,
                    )
                }
                item {
                    LineToolPill(
                        label = "↓",
                        icon = Icons.Default.ArrowDownward,
                        tint = theme.textSecondary,
                        theme = theme,
                        testTag = "line_move_down_btn",
                        onClick = onMoveLineDown,
                    )
                }
                item {
                    LineToolPill(
                        label = "Del",
                        icon = Icons.Default.DeleteSweep,
                        tint = LogError,
                        theme = theme,
                        testTag = "line_delete_btn",
                        onClick = onDeleteLine,
                    )
                }

                if (langChips.isNotEmpty()) {
                    item {
                        Spacer(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(theme.border),
                        )
                    }
                    items(langChips, key = { "lang_${it.label}" }) { spec ->
                        Surface(
                            onClick = { onInsertSymbol(spec) },
                            color = theme.editorBg,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, theme.border),
                        ) {
                            Text(
                                text = spec.label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = theme.syntaxKeyword,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LineToolPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    theme: EditorThemePalette,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = theme.editorBg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, theme.border),
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = theme.textSecondary,
            )
        }
    }
}
