package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.php.engine.PhpLexer
import com.example.php.engine.PhpParser

enum class EditorExtensionId(
    val title: String,
    val publisher: String,
    val version: String,
    val description: String,
    val languageBadge: String,
) {
    PHP_INTELEPHENSE(
        title = "PHP 8.3 Intelephense & PDO",
        publisher = "professional.php",
        version = "2.4.0",
        description = "فحص صياغة PHP الحقيقي، إكمال الدوال وPDO والمتغيرات، ومخطط الكلاسات",
        languageBadge = "PHP",
    ),
    HTML_EMMET_PACK(
        title = "HTML5 & Emmet Toolkit",
        publisher = "professional.web",
        version = "3.1.0",
        description = "توسيع اختصارات Emmet، فحص توازن وسوم HTML، وإغلاق الوسوم تلقائياً",
        languageBadge = "HTML",
    ),
    CSS_INTELLISENSE(
        title = "CSS3 & Flexbox/Grid Pack",
        publisher = "professional.style",
        version = "2.0.0",
        description = "فحص أقواس وخصائص CSS، اختصارات Flexbox/Grid، وإكمال متغيرات --var",
        languageBadge = "CSS",
    ),
    JS_ES6_PACK(
        title = "JavaScript ES6+ & DOM Pack",
        publisher = "professional.js",
        version = "2.2.0",
        description = "فحص صياغة JS، إكمال DOM وFetch API، وتحذيرات التحديث للـ ES6",
        languageBadge = "JS",
    ),
    JSON_SQL_PACK(
        title = "JSON & SQLite Validator",
        publisher = "professional.data",
        version = "1.8.0",
        description = "مدقق JSON صارم مع كشف الفواصل الزائدة وفاحص استعلامات SQLite",
        languageBadge = "DATA",
    ),
    BRACKET_COLORIZER(
        title = "Bracket Pair Colorizer",
        publisher = "professional.core",
        version = "1.5.0",
        description = "تلوين مستويات الأقواس المتداخلة وإبراز القوس المطابق عند المؤشر",
        languageBadge = "CORE",
    ),
}

enum class DiagnosticSeverity { ERROR, WARNING, INFO }

data class EditorDiagnostic(
    val line: Int,
    val column: Int = 1,
    val message: String,
    val severity: DiagnosticSeverity,
    val source: String,
)

enum class SymbolKind(val badge: String) {
    CLASS("CLS"),
    FUNCTION("FN"),
    VARIABLE("VAR"),
    TAG("TAG"),
    SELECTOR("CSS"),
    TABLE("TBL"),
    KEY("KEY"),
}

data class DocumentSymbol(
    val name: String,
    val detail: String,
    val kind: SymbolKind,
    val lineNumber: Int,
)

object MultiLanguageLinter {

    private val HTML_VOID_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr", "!doctype",
    )

    fun analyze(
        code: String,
        language: CodeLanguage,
        enabledExtensions: Set<EditorExtensionId> = EditorExtensionId.entries.toSet(),
    ): List<EditorDiagnostic> {
        if (code.isBlank() || code.length > 45_000) return emptyList()
        return when (language) {
            CodeLanguage.PHP -> if (EditorExtensionId.PHP_INTELEPHENSE in enabledExtensions) lintPhp(code) else emptyList()
            CodeLanguage.HTML -> if (EditorExtensionId.HTML_EMMET_PACK in enabledExtensions) lintHtml(code) else emptyList()
            CodeLanguage.CSS -> if (EditorExtensionId.CSS_INTELLISENSE in enabledExtensions) lintCss(code) else emptyList()
            CodeLanguage.JAVASCRIPT -> if (EditorExtensionId.JS_ES6_PACK in enabledExtensions) lintJs(code) else emptyList()
            CodeLanguage.JSON -> if (EditorExtensionId.JSON_SQL_PACK in enabledExtensions) lintJson(code) else emptyList()
            CodeLanguage.SQL -> if (EditorExtensionId.JSON_SQL_PACK in enabledExtensions) lintSql(code) else emptyList()
            CodeLanguage.PLAIN -> emptyList()
        }
    }

    private fun lintPhp(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        // 1. Real PHP Lexer & Parser syntax verification
        val parseErr = runCatching {
            val tokens = PhpLexer(code, "editor.php").tokenize()
            PhpParser(tokens, "editor.php").parseProgram()
        }.exceptionOrNull()

        if (parseErr != null) {
            val msg = parseErr.message ?: "خطأ في صياغة PHP"
            val lineMatch = Regex("""line\s+(\d+)""", RegexOption.IGNORE_CASE).find(msg)
            val lineNum = lineMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
            out += EditorDiagnostic(
                line = lineNum,
                message = msg,
                severity = DiagnosticSeverity.ERROR,
                source = "PHP",
            )
        }

        // 2. Check missing <?php when raw PHP syntax appears outside tags
        if (!code.contains("<?") && Regex("""^\s*(\$[a-zA-Z_]|function\s+|class\s+|echo\s+)""", RegexOption.MULTILINE).containsMatchIn(code)) {
            out += EditorDiagnostic(
                line = 1,
                message = "يبدو أن الملف يحتوي على كود PHP بدون وسم البداية <?php",
                severity = DiagnosticSeverity.WARNING,
                source = "PHP",
            )
        }

        // 3. Check bracket balance inside PHP blocks if parser didn't already flag it
        if (out.none { it.severity == DiagnosticSeverity.ERROR }) {
            out += checkBracketBalance(code, "PHP", skipHtmlTags = true)
        }
        return out.distinctBy { it.line to it.message }
    }

    private fun lintHtml(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        // Remove comments, script, and style bodies preserving line counts
        val cleaned = code
            .replace(Regex("""<!--[\s\S]*?-->""")) { m -> "\n".repeat(m.value.count { it == '\n' }) }
            .replace(Regex("""<script\b[^>]*>[\s\S]*?</script>""", RegexOption.IGNORE_CASE)) { m ->
                "\n".repeat(m.value.count { it == '\n' })
            }
            .replace(Regex("""<style\b[^>]*>[\s\S]*?</style>""", RegexOption.IGNORE_CASE)) { m ->
                "\n".repeat(m.value.count { it == '\n' })
            }

        val stack = ArrayDeque<Pair<String, Int>>()
        val tagRegex = Regex("""<(/?)([a-zA-Z!][a-zA-Z0-9-]*)([^>]*?)(/?)>""")
        for (m in tagRegex.findAll(cleaned)) {
            val isClosing = m.groupValues[1] == "/"
            val tagName = m.groupValues[2].lowercase()
            val selfClosing = m.groupValues[4] == "/"
            if (tagName in HTML_VOID_TAGS || selfClosing || tagName.startsWith("!")) continue
            val lineNum = cleaned.substring(0, m.range.first).count { it == '\n' } + 1

            if (!isClosing) {
                stack.addLast(tagName to lineNum)
            } else {
                if (stack.isEmpty()) {
                    out += EditorDiagnostic(
                        line = lineNum,
                        message = "وسم إغلاق </$tagName> بدون وسم فتح مطابق",
                        severity = DiagnosticSeverity.ERROR,
                        source = "HTML",
                    )
                } else if (stack.last().first == tagName) {
                    stack.removeLast()
                } else {
                    val expected = stack.last()
                    out += EditorDiagnostic(
                        line = lineNum,
                        message = "وسم الإغلاق </$tagName> لا يطابق <${expected.first}> المفتوح في السطر ${expected.second}",
                        severity = DiagnosticSeverity.ERROR,
                        source = "HTML",
                    )
                    // Recover stack if tag exists deeper
                    val idx = stack.indexOfLast { it.first == tagName }
                    if (idx >= 0) {
                        while (stack.size > idx) stack.removeLast()
                    }
                }
            }
        }
        while (stack.isNotEmpty()) {
            val (tag, line) = stack.removeLast()
            out += EditorDiagnostic(
                line = line,
                message = "الوسم <$tag> غير مغلق",
                severity = DiagnosticSeverity.WARNING,
                source = "HTML",
            )
        }
        return out.take(25)
    }

    private fun lintCss(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        val noComments = code.replace(Regex("""/\*[\s\S]*?\*/""")) { m -> "\n".repeat(m.value.count { it == '\n' }) }
        out += checkBracketBalance(noComments, "CSS")

        // Warn on property lines missing a trailing semicolon inside a block
        var depth = 0
        noComments.lines().forEachIndexed { idx, raw ->
            val line = raw.trim()
            val lineNum = idx + 1
            if (depth > 0 && line.contains(':') && !line.endsWith(";") && !line.endsWith("{") && !line.endsWith("}") && !line.startsWith("@")) {
                out += EditorDiagnostic(
                    line = lineNum,
                    message = "يُنصح بإنهاء خاصية CSS بفاصلة منقوطة ';'",
                    severity = DiagnosticSeverity.WARNING,
                    source = "CSS",
                )
            }
            depth += line.count { it == '{' } - line.count { it == '}' }
            if (depth < 0) depth = 0
        }
        return out.take(25)
    }

    private fun lintJs(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        out += checkBracketBalance(code, "JS")

        code.lines().forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
            if (Regex("""\bvar\s+[a-zA-Z_$]""").containsMatchIn(trimmed)) {
                out += EditorDiagnostic(
                    line = idx + 1,
                    message = "استخدم const أو let بدلاً من var وفق معيار ES6+",
                    severity = DiagnosticSeverity.INFO,
                    source = "JS",
                )
            }
        }
        return out.take(25)
    }

    private fun lintJson(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        out += checkBracketBalance(code, "JSON")

        // Detect trailing comma before } or ]
        Regex(""",\s*([}\]])""").findAll(code).forEach { m ->
            val lineNum = code.substring(0, m.range.first).count { it == '\n' } + 1
            out += EditorDiagnostic(
                line = lineNum,
                message = "فاصلة زائدة غير صالحة قبل '${m.groupValues[1]}' في ملف JSON",
                severity = DiagnosticSeverity.ERROR,
                source = "JSON",
            )
        }
        // Detect single-quoted strings in JSON
        Regex("""'(?:\\.|[^'\\])*'""").findAll(code).forEach { m ->
            val lineNum = code.substring(0, m.range.first).count { it == '\n' } + 1
            out += EditorDiagnostic(
                line = lineNum,
                message = "ملفات JSON تتطلب علامات تنصيص مزدوجة \"...\" بدلاً من الفردية",
                severity = DiagnosticSeverity.ERROR,
                source = "JSON",
            )
        }
        return out.take(20)
    }

    private fun lintSql(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        out += checkBracketBalance(code, "SQL")
        val trimmed = code.trim()
        if (trimmed.isNotEmpty() && !trimmed.endsWith(";") && !trimmed.startsWith("--")) {
            val lastLine = code.lines().size
            out += EditorDiagnostic(
                line = lastLine,
                message = "يفضل إنهاء استعلام SQL بفاصلة منقوطة ';'",
                severity = DiagnosticSeverity.INFO,
                source = "SQL",
            )
        }
        return out
    }

    private fun checkBracketBalance(
        code: String,
        source: String,
        skipHtmlTags: Boolean = false,
    ): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        val stack = ArrayDeque<Pair<Char, Int>>()
        var inSingle = false
        var inDouble = false
        var inLineComment = false
        var inBlockComment = false
        var line = 1

        var i = 0
        while (i < code.length) {
            val c = code[i]
            val next = code.getOrNull(i + 1)
            if (c == '\n') {
                line++
                inLineComment = false
                i++
                continue
            }
            if (inLineComment) {
                i++; continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false; i += 2
                } else i++
                continue
            }
            if (inSingle) {
                if (c == '\\') { i += 2; continue }
                if (c == '\'') inSingle = false
                i++; continue
            }
            if (inDouble) {
                if (c == '\\') { i += 2; continue }
                if (c == '"') inDouble = false
                i++; continue
            }

            if (c == '/' && next == '/') { inLineComment = true; i += 2; continue }
            if (c == '/' && next == '*') { inBlockComment = true; i += 2; continue }
            if (c == '-' && next == '-' && source == "SQL") { inLineComment = true; i += 2; continue }
            if (c == '\'' && !skipHtmlTags) { inSingle = true; i++; continue }
            if (c == '\'') { inSingle = true; i++; continue }
            if (c == '"') { inDouble = true; i++; continue }

            when (c) {
                '(', '{', '[' -> stack.addLast(c to line)
                ')', '}', ']' -> {
                    val expected = when (c) {
                        ')' -> '('
                        '}' -> '{'
                        else -> '['
                    }
                    if (stack.isEmpty() || stack.last().first != expected) {
                        out += EditorDiagnostic(
                            line = line,
                            message = "قوس إغلاق '$c' بدون قوس فتح مطابق",
                            severity = DiagnosticSeverity.ERROR,
                            source = source,
                        )
                    } else {
                        stack.removeLast()
                    }
                }
            }
            i++
        }

        if (inSingle || inDouble) {
            out += EditorDiagnostic(
                line = line,
                message = "سلسلة نصية غير مغلقة",
                severity = DiagnosticSeverity.ERROR,
                source = source,
            )
        }
        while (stack.isNotEmpty()) {
            val (ch, openLine) = stack.removeLast()
            out += EditorDiagnostic(
                line = openLine,
                message = "القوس '$ch' غير مغلق",
                severity = DiagnosticSeverity.ERROR,
                source = source,
            )
        }
        return out
    }
}

object DocumentOutlineExtractor {

    fun extract(code: String, language: CodeLanguage): List<DocumentSymbol> {
        if (code.isBlank() || code.length > 45_000) return emptyList()
        val symbols = mutableListOf<DocumentSymbol>()
        val lines = code.lines()

        when (language) {
            CodeLanguage.PHP -> {
                val clsRegex = Regex("""\b(?:class|interface|trait|enum)\s+([A-Za-z_][A-Za-z0-9_]*)""")
                val fnRegex = Regex("""\bfunction\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(([^)]*)\)""")
                lines.forEachIndexed { idx, line ->
                    clsRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "Class / Type", SymbolKind.CLASS, idx + 1)
                    }
                    fnRegex.find(line)?.let {
                        symbols += DocumentSymbol(
                            name = "${it.groupValues[1]}(${it.groupValues[2].trim().take(24)})",
                            detail = "PHP Function",
                            kind = SymbolKind.FUNCTION,
                            lineNumber = idx + 1,
                        )
                    }
                }
            }
            CodeLanguage.HTML -> {
                val landmarkRegex = Regex("""<(header|nav|main|section|article|form|footer|table)\b([^>]*)>""", RegexOption.IGNORE_CASE)
                val idRegex = Regex("""id\s*=\s*["']([^"']+)["']""")
                val clsRegex = Regex("""class\s*=\s*["']([^"']+)["']""")
                lines.forEachIndexed { idx, line ->
                    landmarkRegex.find(line)?.let { m ->
                        val tag = m.groupValues[1].lowercase()
                        val attrs = m.groupValues[2]
                        val idVal = idRegex.find(attrs)?.groupValues?.get(1)
                        val clsVal = clsRegex.find(attrs)?.groupValues?.get(1)?.split(' ')?.firstOrNull()
                        val label = buildString {
                            append("<$tag>")
                            if (idVal != null) append("#$idVal")
                            else if (!clsVal.isNullOrBlank()) append(".$clsVal")
                        }
                        symbols += DocumentSymbol(label, "HTML Landmark", SymbolKind.TAG, idx + 1)
                    }
                }
            }
            CodeLanguage.CSS -> {
                val selRegex = Regex("""^\s*([.#@:][^{]+?)\s*\{""")
                lines.forEachIndexed { idx, line ->
                    selRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1].trim().take(40), "CSS Rule", SymbolKind.SELECTOR, idx + 1)
                    }
                }
            }
            CodeLanguage.JAVASCRIPT -> {
                val clsRegex = Regex("""\bclass\s+([A-Za-z_$][A-Za-z0-9_$]*)""")
                val fnRegex = Regex("""\b(?:async\s+)?function\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*\(""")
                val arrowRegex = Regex("""\b(?:const|let)\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*=\s*(?:async\s*)?\([^)]*\)\s*=>""")
                lines.forEachIndexed { idx, line ->
                    clsRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "ES6 Class", SymbolKind.CLASS, idx + 1)
                    }
                    fnRegex.find(line)?.let {
                        symbols += DocumentSymbol("${it.groupValues[1]}()", "Function", SymbolKind.FUNCTION, idx + 1)
                    }
                    arrowRegex.find(line)?.let {
                        symbols += DocumentSymbol("${it.groupValues[1]}()", "Arrow Function", SymbolKind.FUNCTION, idx + 1)
                    }
                }
            }
            CodeLanguage.JSON -> {
                val keyRegex = Regex("""^\s{0,4}"([^"]+)"\s*:""")
                lines.forEachIndexed { idx, line ->
                    keyRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "JSON Key", SymbolKind.KEY, idx + 1)
                    }
                }
            }
            CodeLanguage.SQL -> {
                val tblRegex = Regex("""CREATE\s+(?:TABLE|VIEW|INDEX)\s+(?:IF\s+NOT\s+EXISTS\s+)?["`]?([A-Za-z_][A-Za-z0-9_]*)""", RegexOption.IGNORE_CASE)
                lines.forEachIndexed { idx, line ->
                    tblRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "SQLite Object", SymbolKind.TABLE, idx + 1)
                    }
                }
            }
            CodeLanguage.PLAIN -> Unit
        }
        return symbols
    }
}

object BracketPairAnalyzer {

    private val OPEN_TO_CLOSE = mapOf('(' to ')', '{' to '}', '[' to ']')
    private val CLOSE_TO_OPEN = mapOf(')' to '(', '}' to '{', ']' to '[')

    fun findMatchingBracket(text: String, cursorOffset: Int): Pair<Int, Int>? {
        if (text.isEmpty() || text.length > 45_000) return null
        val candidates = listOf(cursorOffset - 1, cursorOffset).filter { it in text.indices }
        for (pos in candidates) {
            val ch = text[pos]
            if (ch in OPEN_TO_CLOSE) {
                val target = OPEN_TO_CLOSE[ch]!!
                var depth = 0
                for (i in pos until text.length) {
                    if (text[i] == ch) depth++
                    else if (text[i] == target) {
                        depth--
                        if (depth == 0) return pos to i
                    }
                }
            } else if (ch in CLOSE_TO_OPEN) {
                val target = CLOSE_TO_OPEN[ch]!!
                var depth = 0
                for (i in pos downTo 0) {
                    if (text[i] == ch) depth++
                    else if (text[i] == target) {
                        depth--
                        if (depth == 0) return i to pos
                    }
                }
            }
        }
        return null
    }

    fun computeBracketDepths(text: String): List<Pair<Int, Int>> {
        if (text.length > 35_000) return emptyList()
        val out = mutableListOf<Pair<Int, Int>>()
        var depth = 0
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inSingle) {
                if (c == '\\') { i += 2; continue }
                if (c == '\'') inSingle = false
                i++; continue
            }
            if (inDouble) {
                if (c == '\\') { i += 2; continue }
                if (c == '"') inDouble = false
                i++; continue
            }
            when (c) {
                '\'' -> inSingle = true
                '"' -> inDouble = true
                '(', '{', '[' -> {
                    out += i to (depth % 3)
                    depth++
                }
                ')', '}', ']' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    out += i to (depth % 3)
                }
            }
            i++
        }
        return out
    }
}

object LineEditOperations {

    fun moveCursorBy(value: TextFieldValue, delta: Int): TextFieldValue {
        val next = (value.selection.start + delta).coerceIn(0, value.text.length)
        return value.copy(selection = TextRange(next))
    }

    fun toggleLineComment(value: TextFieldValue, language: CodeLanguage): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val body = line.substring(indent.length)

        val newLine = when (language) {
            CodeLanguage.HTML -> {
                if (body.startsWith("<!-- ") && body.endsWith(" -->")) {
                    indent + body.removePrefix("<!-- ").removeSuffix(" -->")
                } else if (body.startsWith("<!--") && body.endsWith("-->")) {
                    indent + body.removePrefix("<!--").removeSuffix("-->")
                } else {
                    "$indent<!-- $body -->"
                }
            }
            CodeLanguage.CSS -> {
                if (body.startsWith("/* ") && body.endsWith(" */")) {
                    indent + body.removePrefix("/* ").removeSuffix(" */")
                } else {
                    "$indent/* $body */"
                }
            }
            CodeLanguage.SQL -> {
                if (body.startsWith("-- ")) indent + body.removePrefix("-- ")
                else if (body.startsWith("--")) indent + body.removePrefix("--")
                else "$indent-- $body"
            }
            else -> {
                if (body.startsWith("// ")) indent + body.removePrefix("// ")
                else if (body.startsWith("//")) indent + body.removePrefix("//")
                else "$indent// $body"
            }
        }

        val updated = text.substring(0, lineStart) + newLine + text.substring(lineEnd)
        val newCursor = (lineStart + newLine.length).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(newCursor))
    }

    fun duplicateCurrentLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val updated = text.substring(0, lineEnd) + "\n" + line + text.substring(lineEnd)
        val newCursor = (lineEnd + 1 + (cursor - lineStart)).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(newCursor))
    }

    fun moveCurrentLine(value: TextFieldValue, moveUp: Boolean): TextFieldValue {
        val lines = value.text.split('\n').toMutableList()
        if (lines.size <= 1) return value
        val cursor = value.selection.start.coerceIn(0, value.text.length)
        val pos = CodeEditorUtils.calculateCursorPosition(value.text, cursor)
        val idx = (pos.line - 1).coerceIn(0, lines.lastIndex)
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in lines.indices) return value

        val tmp = lines[idx]
        lines[idx] = lines[targetIdx]
        lines[targetIdx] = tmp

        val updated = lines.joinToString("\n")
        val targetStart = CodeEditorUtils.lineStartOffset(updated, targetIdx + 1)
        val newCursor = (targetStart + (pos.column - 1).coerceAtMost(lines[targetIdx].length)).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(newCursor))
    }

    fun deleteCurrentLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        if (text.isEmpty()) return value
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor)
        val updated = when {
            lineEnd >= 0 -> text.removeRange(lineStart, lineEnd + 1)
            lineStart > 0 -> text.removeRange(lineStart - 1, text.length)
            else -> ""
        }
        return TextFieldValue(updated, TextRange(lineStart.coerceIn(0, updated.length)))
    }
}
