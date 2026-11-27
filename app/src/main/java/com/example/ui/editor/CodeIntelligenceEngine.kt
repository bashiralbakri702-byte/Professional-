package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

enum class CompletionKind(val badge: String) {
    EMMET("EMMET"),
    SNIPPET("SNIP"),
    VARIABLE("VAR"),
    FUNCTION("FN"),
    KEYWORD("KW"),
    TAG("TAG"),
    PROPERTY("PROP"),
    CLASS("CLS"),
}

data class CompletionItem(
    val label: String,
    val detail: String,
    val kind: CompletionKind,
    val insertText: String,
    val cursorOffsetInInsert: Int = insertText.length,
    val replaceLength: Int,
)

object CodeIntelligenceEngine {

    private val PHP_FUNCTIONS = listOf(
        "echo" to "طباعة نص إلى المخرجات",
        "htmlspecialchars(" to "تشفير رموز HTML للحماية من XSS",
        "json_encode(" to "تحويل مصفوفة إلى نص JSON",
        "json_decode(" to "تحويل نص JSON إلى مصفوفة PHP",
        "var_dump(" to "عرض تفاصيل المتغير والنوع",
        "print_r(" to "طباعة مصفوفة بصورة مقروءة",
        "isset(" to "فحص وجود متغير أو مفتاح",
        "empty(" to "فحص إن كان المتغير فارغاً",
        "count(" to "حساب عدد عناصر المصفوفة",
        "array_map(" to "تطبيق دالة على كل عنصر بالمصفوفة",
        "array_filter(" to "تصفية عناصر المصفوفة",
        "array_merge(" to "دمج مصفوفتين أو أكثر",
        "in_array(" to "التحقق من وجود قيمة داخل مصفوفة",
        "explode(" to "تقسيم نص إلى مصفوفة",
        "implode(" to "دمج مصفوفة إلى نص",
        "str_contains(" to "التحقق من احتواء النص",
        "str_replace(" to "استبدال جزء من النص",
        "trim(" to "إزالة الفراغات من الطرفين",
        "strlen(" to "طول النص بالبايت",
        "header(" to "إرسال ترويسة HTTP",
        "http_response_code(" to "تعيين رمز حالة HTTP",
        "session_start()" to "بدء الجلسة",
        "require_once " to "تضمين ملف PHP مرة واحدة",
        "include_once " to "إدراج ملف PHP اختيارياً",
        "file_get_contents(" to "قراءة محتوى ملف أو جسم الطلب",
        "file_put_contents(" to "كتابة نص إلى ملف",
        "date('Y-m-d H:i:s')" to "التاريخ والوقت الحالي",
        "password_hash(" to "تشفير كلمة مرور بأمان",
        "password_verify(" to "التحقق من كلمة المرور",
        "PDO::FETCH_ASSOC" to "جلب الصفوف كمصفوفة ترابطية",
        "PDO::ATTR_ERRMODE" to "نمط أخطاء PDO",
        "PDO::ERRMODE_EXCEPTION" to "رمي استثناء عند خطأ SQL",
        "prepare(" to "تجهيز استعلام PDO آمن",
        "execute([" to "تنفيذ الاستعلام المجهز",
        "fetchAll(PDO::FETCH_ASSOC)" to "جلب كل الصفوف",
        "fetch(PDO::FETCH_ASSOC)" to "جلب صف واحد",
        "lastInsertId()" to "آخر معرف صف مضاف",
        "\$_POST['" to "بيانات نموذج POST",
        "\$_GET['" to "معاملات رابط GET",
        "\$_SESSION['" to "متغيرات الجلسة",
        "\$_SERVER['REQUEST_METHOD']" to "طريقة الطلب HTTP",
    )

    private val HTML_TAGS_AND_ATTRS = listOf(
        "div" to "حاوية بلوك عامة",
        "section" to "قسم دلالي في الصفحة",
        "header" to "ترويسة الصفحة أو القسم",
        "footer" to "تذييل الصفحة",
        "main" to "المحتوى الرئيسي",
        "nav" to "شريط التنقل",
        "article" to "مقال أو بطاقة مستقلة",
        "form" to "نموذج إدخال بيانات",
        "input" to "حقل إدخال",
        "button" to "زر تفاعلي",
        "select" to "قائمة منسدلة",
        "textarea" to "مربع نص متعدد الأسطر",
        "table" to "جدول بيانات",
        "ul" to "قائمة نقطية",
        "li" to "عنصر قائمة",
        "a" to "رابط تشعبي",
        "img" to "عنصر صورة",
        "script" to "كود أو ملف JavaScript",
        "style" to "أنماط CSS مضمنة",
        "link" to "ربط ورقة أنماط خارجية",
        "class=\"" to "تحديد أصناف CSS",
        "id=\"" to "معرّف فريد للعنصر",
        "href=\"" to "وجهة الرابط",
        "src=\"" to "مسار الملف أو الصورة",
        "placeholder=\"" to "نص إرشادي داخل الحقل",
        "method=\"POST\"" to "إرسال النموذج عبر POST",
    )

    private val CSS_PROPERTIES = listOf(
        "display: " to "نوع عرض العنصر (flex, grid, block)",
        "flex-direction: " to "اتجاه عناصر Flex",
        "justify-content: " to "المحاذاة الأفقية",
        "align-items: " to "المحاذاة العمودية",
        "grid-template-columns: " to "أعمدة الشبكة CSS Grid",
        "gap: " to "المسافة بين العناصر",
        "background: " to "خلفية العنصر أو التدرج",
        "background-color: " to "لون الخلفية",
        "color: " to "لون النص",
        "font-size: " to "حجم الخط",
        "font-weight: " to "سُمك الخط",
        "padding: " to "الحشوة الداخلية",
        "margin: " to "الهامش الخارجي",
        "border: " to "الإطار الخارجي",
        "border-radius: " to "استدارة الزوايا",
        "box-shadow: " to "ظل العنصر",
        "width: " to "العرض",
        "max-width: " to "الحد الأقصى للعرض",
        "height: " to "الارتفاع",
        "position: " to "موضع العنصر",
        "transition: " to "حركة انتقال سلسة",
        "transform: " to "تحويل وتكبير العنصر",
        "backdrop-filter: blur(12px);" to "تأثير التمويه الزجاجي",
        "cursor: pointer;" to "مؤشر اليد عند التمرير",
    )

    private val JS_SYMBOLS = listOf(
        "document.querySelector('" to "اختيار أول عنصر مطابق",
        "document.querySelectorAll('" to "اختيار كل العناصر المطابقة",
        "document.getElementById('" to "اختيار عنصر بالمعرّف",
        "addEventListener('" to "إضافة مستمع حدث",
        "fetch('" to "إرسال طلب HTTP غير متزامن",
        "console.log(" to "طباعة في وحدة التحكم",
        "JSON.stringify(" to "تحويل كائن إلى JSON",
        "JSON.parse(" to "تحويل JSON إلى كائن",
        "localStorage.getItem('" to "قراءة من التخزين المحلي",
        "localStorage.setItem('" to "حفظ في التخزين المحلي",
        "async function " to "دالة غير متزامنة",
        "const " to "تعريف ثابت ES6",
        "let " to "تعريف متغير قابل للتعديل",
        "classList.toggle('" to "تبديل صنف CSS",
        "classList.add('" to "إضافة صنف CSS",
        "preventDefault()" to "منع السلوك الافتراضي للحدث",
        "setTimeout(() => {\n    \n}, 300);" to "مؤقت تأخير",
    )

    private val VOID_HTML_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr",
    )

    fun extractTokenBeforeCursor(text: String, cursorOffset: Int): String {
        val safe = cursorOffset.coerceIn(0, text.length)
        var start = safe
        while (start > 0) {
            val ch = text[start - 1]
            if (ch.isLetterOrDigit() || ch in setOf('_', '$', '-', '.', '#', '>', '+', '*', ':', '!', '{', '}')) {
                start--
            } else {
                break
            }
        }
        return text.substring(start, safe)
    }

    fun getCompletions(
        text: String,
        cursorOffset: Int,
        language: CodeLanguage,
        maxItems: Int = 10,
    ): List<CompletionItem> {
        val token = extractTokenBeforeCursor(text, cursorOffset)
        if (token.isEmpty()) return emptyList()

        val lineStart = text.lastIndexOf('\n', (cursorOffset - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val baseIndent = text.substring(lineStart, cursorOffset.coerceIn(lineStart, text.length))
            .takeWhile { it == ' ' || it == '\t' }

        val results = mutableListOf<CompletionItem>()
        val seenLabels = hashSetOf<String>()

        // 1. Live Emmet expansion preview if applicable
        val emmetExp = EmmetExpander.expand(token, language, baseIndent)
        if (emmetExp != null && emmetExp.text != token) {
            val preview = emmetExp.text.lines().firstOrNull()?.take(36).orEmpty()
            results += CompletionItem(
                label = token,
                detail = "Emmet → $preview",
                kind = CompletionKind.EMMET,
                insertText = emmetExp.text,
                cursorOffsetInInsert = emmetExp.cursorOffsetInText,
                replaceLength = token.length,
            )
            seenLabels += "emmet:$token"
        }

        // 2. Matching VS Code Snippets for current language
        val snippets = VsCodeSnippetLibrary.snippetsForLanguage(language)
            .filter { it.prefix.startsWith(token, ignoreCase = true) }
        for (snip in snippets) {
            val key = "snip:${snip.prefix}"
            if (seenLabels.add(key)) {
                val expanded = VsCodeSnippetLibrary.resolveExpansion(snip.body, baseIndent)
                results += CompletionItem(
                    label = snip.prefix,
                    detail = snip.title,
                    kind = CompletionKind.SNIPPET,
                    insertText = expanded.text,
                    cursorOffsetInInsert = expanded.cursorOffsetInText,
                    replaceLength = token.length,
                )
            }
        }

        // 3. Live document symbols (variables, functions, classes, CSS vars)
        val docSymbols = extractDocumentSymbols(text, language)
        for ((sym, kind) in docSymbols) {
            if (sym != token && sym.startsWith(token, ignoreCase = true) && seenLabels.add(sym)) {
                results += CompletionItem(
                    label = sym,
                    detail = if (kind == CompletionKind.VARIABLE) "متغير في الملف" else "معرّف في الملف",
                    kind = kind,
                    insertText = sym,
                    replaceLength = token.length,
                )
            }
        }

        // 4. Language built-in dictionaries
        val dict: List<Triple<String, String, CompletionKind>> = when (language) {
            CodeLanguage.PHP -> PHP_FUNCTIONS.map { Triple(it.first, it.second, CompletionKind.FUNCTION) } +
                HTML_TAGS_AND_ATTRS.map { Triple(it.first, it.second, CompletionKind.TAG) }
            CodeLanguage.HTML -> HTML_TAGS_AND_ATTRS.map { Triple(it.first, it.second, CompletionKind.TAG) }
            CodeLanguage.CSS -> CSS_PROPERTIES.map { Triple(it.first, it.second, CompletionKind.PROPERTY) }
            CodeLanguage.JAVASCRIPT -> JS_SYMBOLS.map { Triple(it.first, it.second, CompletionKind.FUNCTION) }
            CodeLanguage.SQL -> listOf(
                Triple("SELECT ", "استعلام قراءة", CompletionKind.KEYWORD),
                Triple("INSERT INTO ", "إدراج صف", CompletionKind.KEYWORD),
                Triple("UPDATE ", "تحديث بيانات", CompletionKind.KEYWORD),
                Triple("DELETE FROM ", "حذف صفوف", CompletionKind.KEYWORD),
                Triple("CREATE TABLE IF NOT EXISTS ", "إنشاء جدول", CompletionKind.KEYWORD),
                Triple("WHERE ", "شرط التصفية", CompletionKind.KEYWORD),
                Triple("ORDER BY ", "ترتيب النتائج", CompletionKind.KEYWORD),
                Triple("INNER JOIN ", "ربط جدولين", CompletionKind.KEYWORD),
            )
            else -> emptyList()
        }

        for ((label, detail, kind) in dict) {
            if (label.startsWith(token, ignoreCase = true) && seenLabels.add(label)) {
                val isTagName = kind == CompletionKind.TAG && !label.contains('=')
                val insert = if (isTagName && language == CodeLanguage.HTML && !text.substring(0, cursorOffset.coerceIn(0, text.length)).endsWith("<$token")) {
                    if (label in VOID_HTML_TAGS) "<$label >" else "<$label></$label>"
                } else {
                    label
                }
                val offset = if (insert.contains("></")) insert.indexOf("></") + 1 else insert.length
                results += CompletionItem(
                    label = label,
                    detail = detail,
                    kind = kind,
                    insertText = insert,
                    cursorOffsetInInsert = offset,
                    replaceLength = token.length,
                )
            }
        }

        return results.take(maxItems)
    }

    fun applyCompletion(current: TextFieldValue, item: CompletionItem): TextFieldValue {
        val cursor = current.selection.start.coerceIn(0, current.text.length)
        val replaceStart = (cursor - item.replaceLength).coerceAtLeast(0)
        val updated = current.text.substring(0, replaceStart) + item.insertText + current.text.substring(cursor)
        val newCursor = (replaceStart + item.cursorOffsetInInsert).coerceIn(0, updated.length)
        return TextFieldValue(text = updated, selection = TextRange(newCursor))
    }

    private fun extractDocumentSymbols(text: String, language: CodeLanguage): List<Pair<String, CompletionKind>> {
        val out = linkedMapOf<String, CompletionKind>()
        if (text.length > 35_000) return emptyList()
        when (language) {
            CodeLanguage.PHP -> {
                Regex("""\$[a-zA-Z_][a-zA-Z0-9_]*""").findAll(text).forEach {
                    out.putIfAbsent(it.value, CompletionKind.VARIABLE)
                }
                Regex("""function\s+([a-zA-Z_][a-zA-Z0-9_]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1] + "(", CompletionKind.FUNCTION)
                }
                Regex("""class\s+([A-Z][a-zA-Z0-9_]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1], CompletionKind.CLASS)
                }
            }
            CodeLanguage.JAVASCRIPT -> {
                Regex("""\b(?:const|let|var)\s+([a-zA-Z_$][a-zA-Z0-9_$]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1], CompletionKind.VARIABLE)
                }
                Regex("""function\s+([a-zA-Z_$][a-zA-Z0-9_$]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1] + "(", CompletionKind.FUNCTION)
                }
            }
            CodeLanguage.CSS -> {
                Regex("""--[a-zA-Z0-9_-]+""").findAll(text).forEach {
                    out.putIfAbsent("var(${it.value})", CompletionKind.VARIABLE)
                }
            }
            else -> Unit
        }
        return out.entries.map { it.key to it.value }
    }

    /**
     * Auto-closes brackets, quotes, and HTML tags when typing a single character.
     */
    fun applyAutoClose(
        previous: TextFieldValue,
        next: TextFieldValue,
        language: CodeLanguage,
    ): TextFieldValue {
        if (next.text.length != previous.text.length + 1) return next
        val cursor = next.selection.start
        if (!next.selection.collapsed || cursor <= 0 || cursor > next.text.length) return next

        val inserted = next.text[cursor - 1]
        val charAfter = next.text.getOrNull(cursor)

        // 1. Pair auto-close: (), {}, [], "", '', ``
        val pair = when (inserted) {
            '(' -> ')'
            '{' -> '}'
            '[' -> ']'
            '"' -> '"'
            '\'' -> '\''
            '`' -> '`'
            else -> null
        }
        if (pair != null) {
            // Avoid doubling quotes right next to alphanumeric chars or an existing closing quote
            if ((inserted == '"' || inserted == '\'' || inserted == '`') &&
                (charAfter == inserted || (cursor >= 2 && next.text[cursor - 2].isLetterOrDigit()))
            ) {
                return next
            }
            val updated = next.text.substring(0, cursor) + pair + next.text.substring(cursor)
            return TextFieldValue(text = updated, selection = TextRange(cursor))
        }

        // 2. HTML / PHP-HTML closing tag auto-insert when typing '>'
        if (inserted == '>' && (language == CodeLanguage.HTML || language == CodeLanguage.PHP)) {
            val before = next.text.substring(0, cursor)
            // Skip PHP closing tag ?>, arrow operators -> / =>, and self-closing />
            if (before.endsWith("?>") || before.endsWith("->") || before.endsWith("=>") || before.endsWith("/>")) {
                return next
            }
            val openIdx = before.lastIndexOf('<')
            if (openIdx >= 0) {
                val tagHeader = before.substring(openIdx + 1, cursor - 1)
                if (tagHeader.startsWith("/") || tagHeader.startsWith("!") || tagHeader.startsWith("?")) {
                    return next
                }
                val tagName = Regex("""^([a-zA-Z][a-zA-Z0-9-]*)""").find(tagHeader)?.groupValues?.get(1)?.lowercase()
                if (tagName != null && tagName !in VOID_HTML_TAGS) {
                    val closing = "</$tagName>"
                    if (!next.text.substring(cursor).startsWith(closing)) {
                        val updated = next.text.substring(0, cursor) + closing + next.text.substring(cursor)
                        return TextFieldValue(text = updated, selection = TextRange(cursor))
                    }
                }
            }
        }

        return next
    }

    /**
     * Deterministic multi-language code formatter (PHP, HTML, CSS, JS, JSON, SQL).
     */
    fun formatCode(code: String, language: CodeLanguage, tabSize: Int = 4): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        val normalized = code.replace("\r\n", "\n").replace("\r", "\n")
        return when (language) {
            CodeLanguage.JSON -> formatJson(normalized, indentUnit)
            CodeLanguage.HTML -> formatHtml(normalized, indentUnit)
            CodeLanguage.CSS, CodeLanguage.JAVASCRIPT, CodeLanguage.PHP -> formatBraceLanguage(normalized, indentUnit)
            CodeLanguage.SQL -> normalized.lines().joinToString("\n") { it.trimEnd() }.trimEnd() + "\n"
            CodeLanguage.PLAIN -> normalized.lines().joinToString("\n") { it.trimEnd() }
        }
    }

    private fun formatBraceLanguage(code: String, indentUnit: String): String {
        val out = mutableListOf<String>()
        var depth = 0
        for (rawLine in code.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (out.lastOrNull()?.isNotEmpty() == true) out += ""
                continue
            }
            val leadingClose = trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")") ||
                trimmed.startsWith("<?php end") || trimmed.startsWith("<?php else")
            if (leadingClose && depth > 0) depth--

            out += indentUnit.repeat(depth) + trimmed

            val opens = countUnquotedChar(trimmed, '{')
            val closes = countUnquotedChar(trimmed, '}')
            val net = opens - closes
            depth = if (leadingClose) {
                (depth + net + 1).coerceAtLeast(0)
            } else {
                (depth + net).coerceAtLeast(0)
            }
        }
        return out.joinToString("\n").trimEnd() + "\n"
    }

    private fun formatHtml(code: String, indentUnit: String): String {
        val out = mutableListOf<String>()
        var depth = 0
        for (rawLine in code.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (out.lastOrNull()?.isNotEmpty() == true) out += ""
                continue
            }
            val isClosingLine = trimmed.startsWith("</")
            if (isClosingLine && depth > 0) depth--

            out += indentUnit.repeat(depth) + trimmed

            val openMatch = Regex("""^<([a-zA-Z][a-zA-Z0-9-]*)\b[^>]*>$""").matchEntire(trimmed)
            if (openMatch != null) {
                val tag = openMatch.groupValues[1].lowercase()
                val selfClosing = trimmed.endsWith("/>") || tag in VOID_HTML_TAGS
                if (!selfClosing) depth++
            }
        }
        return out.joinToString("\n").trimEnd() + "\n"
    }

    private fun formatJson(code: String, indentUnit: String): String {
        val sb = StringBuilder()
        var depth = 0
        var inString = false
        var escaped = false
        for (ch in code) {
            if (inString) {
                sb.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> {
                    inString = true
                    sb.append(ch)
                }
                '{', '[' -> {
                    depth++
                    sb.append(ch).append('\n').append(indentUnit.repeat(depth))
                }
                '}', ']' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    sb.append('\n').append(indentUnit.repeat(depth)).append(ch)
                }
                ',' -> sb.append(",\n").append(indentUnit.repeat(depth))
                ':' -> sb.append(": ")
                ' ', '\t', '\n', '\r' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim() + "\n"
    }

    private fun countUnquotedChar(line: String, target: Char): Int {
        var inSingle = false
        var inDouble = false
        var count = 0
        for (i in line.indices) {
            val c = line[i]
            val prev = if (i > 0) line[i - 1] else ' '
            if (c == '\'' && !inDouble && prev != '\\') inSingle = !inSingle
            else if (c == '"' && !inSingle && prev != '\\') inDouble = !inDouble
            else if (!inSingle && !inDouble && c == target) count++
        }
        return count
    }
}
