package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EditorWarningLine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import kotlinx.coroutines.launch

data class CodeEditorConfig(
    val fontSizeSp: Float = 13.5f,
    val showLineNumbers: Boolean = true,
    val wordWrap: Boolean = false,
    val autoIndent: Boolean = true,
    val tabSize: Int = 4,
    val highlightActiveLine: Boolean = true,
    val showStatusBar: Boolean = true,
    val themeId: EditorThemeId = EditorThemeId.DARK_PLUS,
    val showMinimap: Boolean = true,
    val autoClosePairs: Boolean = true,
    val enableIntelliSense: Boolean = true,
    val enabledExtensions: Set<EditorExtensionId> = EditorExtensionId.entries.toSet(),
)

data class CursorPosition(
    val line: Int,
    val column: Int,
)

object CodeEditorUtils {

    fun calculateCursorPosition(text: String, offset: Int): CursorPosition {
        val safeOffset = offset.coerceIn(0, text.length)
        var line = 1
        var lastNewline = -1
        for (i in 0 until safeOffset) {
            if (text[i] == '\n') {
                line++
                lastNewline = i
            }
        }
        val column = safeOffset - lastNewline
        return CursorPosition(line = line, column = column)
    }

    fun lineStartOffset(text: String, oneBasedLine: Int): Int {
        if (oneBasedLine <= 1) return 0
        var currentLine = 1
        for (i in text.indices) {
            if (text[i] == '\n') {
                currentLine++
                if (currentLine == oneBasedLine) return (i + 1).coerceAtMost(text.length)
            }
        }
        return text.length
    }

    fun findAllMatches(text: String, query: String): List<IntRange> {
        if (query.isEmpty()) return emptyList()
        val matches = mutableListOf<IntRange>()
        var idx = 0
        while (idx < text.length) {
            val found = text.indexOf(query, idx, ignoreCase = true)
            if (found < 0) break
            val endExclusive = found + query.length
            matches += found until endExclusive
            idx = endExclusive
        }
        return matches
    }

    fun applySmartAutoIndent(
        previous: TextFieldValue,
        next: TextFieldValue,
        tabSize: Int,
    ): TextFieldValue {
        if (next.text.length != previous.text.length + 1) return next
        val cursor = next.selection.start
        if (!next.selection.collapsed || cursor <= 0 || next.text[cursor - 1] != '\n') return next

        val prevLineStart = next.text.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
        val prevLine = next.text.substring(prevLineStart, cursor - 1)
        val leadingSpaces = prevLine.takeWhile { it == ' ' || it == '\t' }
        val trimmedPrev = prevLine.trimEnd()
        val extraIndent = if (trimmedPrev.endsWith("{") || trimmedPrev.endsWith(":")) {
            " ".repeat(tabSize)
        } else {
            ""
        }
        val indent = leadingSpaces + extraIndent
        if (indent.isEmpty()) return next

        // If cursor sits right between `{` and `}`, split nicely into 3 lines like VS Code
        val charAfter = next.text.getOrNull(cursor)
        if (trimmedPrev.endsWith("{") && charAfter == '}') {
            val updatedText = next.text.substring(0, cursor) + indent + "\n" + leadingSpaces + next.text.substring(cursor)
            return TextFieldValue(
                text = updatedText,
                selection = TextRange(cursor + indent.length),
            )
        }

        val updatedText = next.text.substring(0, cursor) + indent + next.text.substring(cursor)
        return TextFieldValue(
            text = updatedText,
            selection = TextRange(cursor + indent.length),
        )
    }
}

/**
 * VS Code-inspired Jetpack Compose CodeEditorView with:
 * - Multi-theme syntax highlighting (Dark+, One Dark Pro, Monokai Pro)
 * - Synchronized line-number gutter with active-line & error-line markers
 * - Auto-close brackets/quotes/HTML tags and smart auto-indentation
 * - Interactive Canvas Code Minimap with viewport indicator & drag-to-scroll
 * - Classic VS Code status bar with clickable Go-To-Line and Wrap controls
 */
@Composable
fun CodeEditorView(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    language: CodeLanguage,
    modifier: Modifier = Modifier,
    config: CodeEditorConfig = CodeEditorConfig(),
    errorLines: Set<Int> = emptySet(),
    warningLines: Set<Int> = emptySet(),
    diagnosticsCount: Pair<Int, Int> = 0 to 0,
    targetScrollLine: Int? = null,
    onScrolledToLine: () -> Unit = {},
    searchQuery: String = "",
    activeMatchRange: IntRange? = null,
    onStatusBarGoToLineClick: (() -> Unit)? = null,
    onStatusBarToggleWrap: (() -> Unit)? = null,
    onStatusBarThemeClick: (() -> Unit)? = null,
    onStatusBarProblemsClick: (() -> Unit)? = null,
) {
    val theme = remember(config.themeId) { EditorThemeRegistry.paletteFor(config.themeId) }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val lineHeightSp = remember(config.fontSizeSp) { config.fontSizeSp * 1.48f }
    val density = LocalDensity.current
    val bracketColorizerEnabled = EditorExtensionId.BRACKET_COLORIZER in config.enabledExtensions

    val activeBracketPair = remember(value.text, value.selection.start, bracketColorizerEnabled) {
        if (bracketColorizerEnabled) {
            BracketPairAnalyzer.findMatchingBracket(value.text, value.selection.start)
        } else {
            null
        }
    }

    val visualTransformation = remember(
        language,
        searchQuery,
        activeMatchRange,
        theme,
        bracketColorizerEnabled,
        activeBracketPair,
    ) {
        PhpSyntaxHighlighter.visualTransformation(
            language = language,
            searchQuery = searchQuery,
            activeMatchRange = activeMatchRange,
            theme = theme,
            bracketColorizerEnabled = bracketColorizerEnabled,
            activeBracketPair = activeBracketPair,
        )
    }

    val cursorPos by remember(value.text, value.selection) {
        derivedStateOf { CodeEditorUtils.calculateCursorPosition(value.text, value.selection.start) }
    }

    val logicalLineCount by remember(value.text) {
        derivedStateOf { value.text.count { it == '\n' } + 1 }
    }

    LaunchedEffect(targetScrollLine, value.text.length) {
        val target = targetScrollLine ?: return@LaunchedEffect
        val offset = CodeEditorUtils.lineStartOffset(value.text, target)
        onValueChange(value.copy(selection = TextRange(offset)))
        val layout = textLayoutResult
        val scrollTargetPx = if (layout != null && offset <= value.text.length) {
            val visualLine = layout.getLineForOffset(offset)
            (layout.getLineTop(visualLine).toInt() - 80).coerceAtLeast(0)
        } else {
            val linePx = with(density) { lineHeightSp.sp.toPx() }
            (((target - 1).coerceAtLeast(0) * linePx).toInt() - 80).coerceAtLeast(0)
        }
        verticalScroll.animateScrollTo(scrollTargetPx)
        onScrolledToLine()
    }

    LaunchedEffect(activeMatchRange) {
        val range = activeMatchRange ?: return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        val safeOffset = range.first.coerceIn(0, value.text.length)
        val visualLine = layout.getLineForOffset(safeOffset)
        val y = (layout.getLineTop(visualLine).toInt() - 120).coerceAtLeast(0)
        verticalScroll.animateScrollTo(y)
    }

    val logicalLineOffsets by remember(value.text) {
        derivedStateOf {
            val offsets = ArrayList<Int>(logicalLineCount)
            offsets.add(0)
            for (i in value.text.indices) {
                if (value.text[i] == '\n') offsets.add(i + 1)
            }
            offsets
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.editorBg)
            .testTag("code_editor_view"),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                // Scrollable Gutter + Code Surface
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(verticalScroll),
                ) {
                    if (config.showLineNumbers) {
                        val gutterWidth = remember(logicalLineCount) {
                            val digits = logicalLineCount.toString().length.coerceAtLeast(2)
                            (22 + digits * 9).dp
                        }

                        Box(
                            modifier = Modifier
                                .width(gutterWidth)
                                .background(theme.gutterBg)
                                .padding(vertical = 12.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.End,
                            ) {
                                val layout = textLayoutResult
                                for (lineIdx in 0 until logicalLineCount) {
                                    val lineNumber = lineIdx + 1
                                    val isActive = config.highlightActiveLine && lineNumber == cursorPos.line
                                    val isError = lineNumber in errorLines
                                    val isWarning = !isError && lineNumber in warningLines

                                    val lineHeightDp = if (layout != null && lineIdx < logicalLineOffsets.size) {
                                        val startOff = logicalLineOffsets[lineIdx].coerceIn(0, value.text.length)
                                        val endOff = if (lineIdx + 1 < logicalLineOffsets.size) {
                                            (logicalLineOffsets[lineIdx + 1] - 1).coerceIn(startOff, value.text.length)
                                        } else {
                                            value.text.length
                                        }
                                        val topPx = layout.getLineTop(layout.getLineForOffset(startOff))
                                        val bottomPx = layout.getLineBottom(layout.getLineForOffset(endOff))
                                        with(density) { (bottomPx - topPx).coerceAtLeast(1f).toDp() }
                                    } else {
                                        with(density) { lineHeightSp.sp.toDp() }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(lineHeightDp)
                                            .background(
                                                when {
                                                    isError -> theme.errorLineBg
                                                    isWarning -> EditorWarningLine
                                                    isActive -> theme.activeLineBg
                                                    else -> Color.Transparent
                                                },
                                            )
                                            .padding(end = 8.dp, start = 4.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        if (isError || isWarning) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 5.dp, end = 4.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isError) LogError else LogWarning),
                                            )
                                        }
                                        Text(
                                            text = lineNumber.toString(),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = (config.fontSizeSp - 1f).coerceAtLeast(10f).sp,
                                            lineHeight = lineHeightSp.sp,
                                            fontWeight = if (isActive || isError || isWarning) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isError -> LogError
                                                isWarning -> LogWarning
                                                isActive -> theme.gutterActiveText
                                                else -> theme.gutterText
                                            },
                                        )
                                    }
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

                    val codeContainerModifier = if (config.wordWrap) {
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    } else {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    }

                    Box(modifier = codeContainerModifier) {
                        BasicTextField(
                            value = value,
                            onValueChange = { next ->
                                var processed = next
                                if (config.autoIndent) {
                                    processed = CodeEditorUtils.applySmartAutoIndent(value, processed, config.tabSize)
                                }
                                if (config.autoClosePairs && processed.text == next.text) {
                                    processed = CodeIntelligenceEngine.applyAutoClose(value, processed, language)
                                }
                                onValueChange(processed)
                            },
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = config.fontSizeSp.sp,
                                lineHeight = lineHeightSp.sp,
                                color = theme.textPrimary,
                            ),
                            cursorBrush = SolidColor(theme.accent),
                            visualTransformation = visualTransformation,
                            onTextLayout = { textLayoutResult = it },
                            modifier = Modifier
                                .then(if (config.wordWrap) Modifier.fillMaxWidth() else Modifier.width(1200.dp))
                                .drawBehind {
                                    val layout = textLayoutResult ?: return@drawBehind
                                    for (warnLine in warningLines) {
                                        if (warnLine in errorLines) continue
                                        val idx = warnLine - 1
                                        if (idx in logicalLineOffsets.indices) {
                                            val startOff = logicalLineOffsets[idx].coerceIn(0, value.text.length)
                                            val endOff = if (idx + 1 < logicalLineOffsets.size) {
                                                (logicalLineOffsets[idx + 1] - 1).coerceIn(startOff, value.text.length)
                                            } else {
                                                value.text.length
                                            }
                                            val top = layout.getLineTop(layout.getLineForOffset(startOff))
                                            val bottom = layout.getLineBottom(layout.getLineForOffset(endOff))
                                            drawRect(
                                                color = EditorWarningLine,
                                                topLeft = Offset(-12.dp.toPx(), top),
                                                size = Size(size.width + 24.dp.toPx(), bottom - top),
                                            )
                                        }
                                    }
                                    for (errLine in errorLines) {
                                        val idx = errLine - 1
                                        if (idx in logicalLineOffsets.indices) {
                                            val startOff = logicalLineOffsets[idx].coerceIn(0, value.text.length)
                                            val endOff = if (idx + 1 < logicalLineOffsets.size) {
                                                (logicalLineOffsets[idx + 1] - 1).coerceIn(startOff, value.text.length)
                                            } else {
                                                value.text.length
                                            }
                                            val top = layout.getLineTop(layout.getLineForOffset(startOff))
                                            val bottom = layout.getLineBottom(layout.getLineForOffset(endOff))
                                            drawRect(
                                                color = theme.errorLineBg,
                                                topLeft = Offset(-12.dp.toPx(), top),
                                                size = Size(size.width + 24.dp.toPx(), bottom - top),
                                            )
                                        }
                                    }
                                    if (config.highlightActiveLine) {
                                        val safeCursor = value.selection.start.coerceIn(0, value.text.length)
                                        val vLine = layout.getLineForOffset(safeCursor)
                                        val top = layout.getLineTop(vLine)
                                        val bottom = layout.getLineBottom(vLine)
                                        drawRect(
                                            color = theme.activeLineBg,
                                            topLeft = Offset(-12.dp.toPx(), top),
                                            size = Size(size.width + 24.dp.toPx(), bottom - top),
                                        )
                                    }
                                }
                                .testTag("code_editor_input"),
                        )
                    }
                }

                // Interactive Canvas Code Minimap (VS Code-style)
                if (config.showMinimap) {
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(theme.border),
                    )
                    CodeMinimapStrip(
                        text = value.text,
                        theme = theme,
                        errorLines = errorLines,
                        activeLine = cursorPos.line,
                        scrollFraction = if (verticalScroll.maxValue > 0) {
                            verticalScroll.value.toFloat() / verticalScroll.maxValue.toFloat()
                        } else {
                            0f
                        },
                        onJumpFraction = { fraction ->
                            scope.launch {
                                val target = (fraction.coerceIn(0f, 1f) * verticalScroll.maxValue).toInt()
                                verticalScroll.scrollTo(target)
                            }
                        },
                    )
                }
            }

            if (config.showStatusBar) {
                HorizontalDivider(color = theme.border)
                Surface(color = theme.statusBarBg) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Ln ${cursorPos.line}, Col ${cursorPos.column}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText,
                                modifier = Modifier
                                    .then(
                                        if (onStatusBarGoToLineClick != null) {
                                            Modifier.clickable(onClick = onStatusBarGoToLineClick)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("editor_cursor_status"),
                            )
                            Text(
                                text = "$logicalLineCount ln",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText.copy(alpha = 0.8f),
                            )
                            val errTotal = diagnosticsCount.first.coerceAtLeast(errorLines.size)
                            val warnTotal = diagnosticsCount.second.coerceAtLeast(warningLines.size)
                            Text(
                                text = "✕$errTotal ⚠$warnTotal",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (errTotal > 0 || warnTotal > 0) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    errTotal > 0 -> Color(0xFFFFD4D4)
                                    warnTotal > 0 -> Color(0xFFFDE68A)
                                    else -> theme.statusBarText.copy(alpha = 0.85f)
                                },
                                modifier = Modifier
                                    .then(
                                        if (onStatusBarProblemsClick != null) {
                                            Modifier.clickable(onClick = onStatusBarProblemsClick)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("editor_problems_status"),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (config.wordWrap) "WRAP" else "NOWRAP",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText.copy(alpha = 0.85f),
                                modifier = if (onStatusBarToggleWrap != null) {
                                    Modifier.clickable(onClick = onStatusBarToggleWrap)
                                } else {
                                    Modifier
                                },
                            )
                            Text(
                                text = config.themeId.displayName.removePrefix("VS Code "),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText.copy(alpha = 0.85f),
                                modifier = if (onStatusBarThemeClick != null) {
                                    Modifier.clickable(onClick = onStatusBarThemeClick)
                                } else {
                                    Modifier
                                },
                            )
                            Text(
                                text = language.badge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeMinimapStrip(
    text: String,
    theme: EditorThemePalette,
    errorLines: Set<Int>,
    activeLine: Int,
    scrollFraction: Float,
    onJumpFraction: (Float) -> Unit,
) {
    val previewLines = remember(text) {
        text.lines().take(240)
    }

    Canvas(
        modifier = Modifier
            .width(46.dp)
            .fillMaxHeight()
            .background(theme.sidebarBg.copy(alpha = 0.72f))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.height > 0) {
                        onJumpFraction(offset.y / size.height.toFloat())
                    }
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    if (size.height > 0) {
                        onJumpFraction(change.position.y / size.height.toFloat())
                    }
                }
            }
            .testTag("code_minimap"),
    ) {
        val total = previewLines.size.coerceAtLeast(1)
        val rowPitch = (size.height / total.coerceAtLeast(45)).coerceIn(2.2f, 5.5f)
        val barHeight = (rowPitch * 0.62f).coerceAtLeast(1.4f)
        val horizontalPad = 5.dp.toPx()
        val usableWidth = (size.width - horizontalPad * 2).coerceAtLeast(8f)

        previewLines.forEachIndexed { idx, rawLine ->
            val y = idx * rowPitch + 4f
            if (y > size.height) return@forEachIndexed
            val lineNum = idx + 1
            if (lineNum in errorLines) {
                drawRect(
                    color = LogError.copy(alpha = 0.45f),
                    topLeft = Offset(0f, y - 0.5f),
                    size = Size(size.width, rowPitch),
                )
            } else if (lineNum == activeLine) {
                drawRect(
                    color = theme.accent.copy(alpha = 0.25f),
                    topLeft = Offset(0f, y - 0.5f),
                    size = Size(size.width, rowPitch),
                )
            }

            val trimmed = rawLine.trimStart()
            if (trimmed.isNotEmpty()) {
                val indentRatio = ((rawLine.length - trimmed.length).coerceAtMost(24) / 60f)
                val lengthRatio = (trimmed.length.coerceAtMost(64) / 64f).coerceAtLeast(0.12f)
                val startX = horizontalPad + indentRatio * usableWidth
                val width = (lengthRatio * usableWidth).coerceAtMost(size.width - startX - 3f)
                val tint = when {
                    trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("/*") || trimmed.startsWith("<!--") ->
                        theme.syntaxComment
                    trimmed.startsWith("<?") || trimmed.startsWith("<") -> theme.syntaxTag
                    trimmed.startsWith("function") || trimmed.startsWith("class") || trimmed.startsWith("const") ->
                        theme.syntaxKeyword
                    trimmed.startsWith("$") -> theme.syntaxVariable
                    else -> theme.textMuted
                }
                drawRect(
                    color = tint.copy(alpha = 0.72f),
                    topLeft = Offset(startX, y),
                    size = Size(width.coerceAtLeast(2f), barHeight),
                )
            }
        }

        // Viewport highlight frame
        val viewportHeight = (size.height * 0.24f).coerceIn(28f, size.height)
        val viewportTop = ((size.height - viewportHeight) * scrollFraction).coerceIn(0f, size.height - viewportHeight)
        drawRect(
            color = theme.accent.copy(alpha = 0.16f),
            topLeft = Offset(0f, viewportTop),
            size = Size(size.width, viewportHeight),
        )
        drawRect(
            color = theme.accent.copy(alpha = 0.6f),
            topLeft = Offset(0f, viewportTop),
            size = Size(2.dp.toPx(), viewportHeight),
        )
    }
}
