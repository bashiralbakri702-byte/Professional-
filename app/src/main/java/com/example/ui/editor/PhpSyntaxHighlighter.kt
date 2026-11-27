package com.example.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

enum class CodeLanguage(val badge: String) {
    PHP("PHP"),
    HTML("HTML"),
    CSS("CSS"),
    JAVASCRIPT("JS"),
    JSON("JSON"),
    SQL("SQL"),
    PLAIN("TEXT");

    companion object {
        fun fromFilePath(path: String?): CodeLanguage {
            val ext = path?.substringAfterLast('.', "")?.lowercase().orEmpty()
            return when (ext) {
                "php", "phtml", "inc" -> PHP
                "html", "htm", "xml", "svg" -> HTML
                "css", "scss", "less" -> CSS
                "js", "mjs", "cjs", "ts", "jsx", "tsx" -> JAVASCRIPT
                "json" -> JSON
                "sql" -> SQL
                else -> PLAIN
            }
        }
    }
}

object PhpSyntaxHighlighter {

    private val phpTagsRegex = Regex("""<\?php|<\?=|\?>""")
    private val phpCommentRegex = Regex("""//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/""")
    private val htmlCommentRegex = Regex("""<!--[\s\S]*?-->""")
    private val cssJsCommentRegex = Regex("""//[^\n]*|/\*[\s\S]*?\*/""")
    private val sqlCommentRegex = Regex("""--[^\n]*|/\*[\s\S]*?\*/""")
    private val stringRegex = Regex("""'(?:\\.|[^'\\])*'|"(?:\\.|[^"\\])*"|`(?:\\.|[^`\\])*`""")
    private val superglobalRegex = Regex("""\${'$'}_(?:GET|POST|SERVER|SESSION|COOKIE|FILES|REQUEST|ENV)\b|\${'$'}GLOBALS\b""")
    private val variableRegex = Regex("""\$[a-zA-Z_\x80-\xff][a-zA-Z0-9_\x80-\xff]*""")
    private val magicConstantRegex = Regex("""__(?:DIR|FILE|LINE|FUNCTION|CLASS|TRAIT|METHOD|NAMESPACE)__\b""")
    private val upperConstRegex = Regex("""\b[A-Z][A-Z0-9_]{2,}\b""")
    private val numberRegex = Regex("""\b(?:0x[0-9a-fA-F]+|\d+(?:\.\d+)?)(?:px|rem|em|vh|vw|%)?\b""")
    private val operatorRegex = Regex("""\?->|->|=>|::|\?\?=|\?\?|===|!==|<=>|\.\.\.""")
    private val classTypeRegex = Regex("""\b(?:PDO|PDOStatement|PDOException|SQLite3|Exception|Throwable|RuntimeException|DateTime|stdClass|Closure)\b|(?<=\b(?:new|extends|implements|instanceof)\s)[A-Z][a-zA-Z0-9_\\]*""")
    private val phpKeywordRegex = Regex(
        """\b(?:if|else|elseif|endif|while|endwhile|do|for|endfor|foreach|endforeach|as|switch|case|default|endswitch|match|break|continue|return|function|fn|use|namespace|class|trait|interface|enum|abstract|final|readonly|extends|implements|public|private|protected|static|const|new|clone|throw|try|catch|finally|echo|print|require|require_once|include|include_once|global|isset|unset|empty|die|exit|array|list|callable|iterable|true|false|null|and|or|xor|instanceof|declare|yield)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val jsKeywordRegex = Regex(
        """\b(?:const|let|var|function|return|if|else|for|while|do|switch|case|default|break|continue|async|await|try|catch|finally|throw|new|class|extends|import|export|from|true|false|null|undefined|typeof|instanceof|fetch|document|window|console|Promise|Array|Object|JSON|localStorage)\b""",
    )
    private val sqlKeywordRegex = Regex(
        """\b(?:SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|SET|DELETE|CREATE|ALTER|DROP|TABLE|INDEX|VIEW|IF|NOT|EXISTS|PRIMARY|FOREIGN|KEY|AUTOINCREMENT|INTEGER|TEXT|REAL|BLOB|NULL|DEFAULT|UNIQUE|ORDER|GROUP|BY|ASC|DESC|LIMIT|OFFSET|JOIN|LEFT|RIGHT|INNER|ON|AND|OR|IN|LIKE|AS|COUNT|SUM|AVG|MIN|MAX|CURRENT_TIMESTAMP|PRAGMA)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val cssAtRuleRegex = Regex("""@[a-zA-Z-]+""")
    private val cssSelectorRegex = Regex("""(?:^|[\s,{])([.#][a-zA-Z_-][a-zA-Z0-9_-]*)""")
    private val cssPropertyRegex = Regex("""\b([a-zA-Z-]+)\s*(?=:)""")
    private val cssVarRegex = Regex("""--[a-zA-Z0-9_-]+""")
    private val cssColorRegex = Regex("""#[0-9a-fA-F]{3,8}\b""")
    private val funcCallRegex = Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s*(?=\()""")
    private val doctypeRegex = Regex("""<!DOCTYPE\s+[^>]+>""", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("""</?[a-zA-Z][a-zA-Z0-9-]*|(?<=[\s\w"'/])/?>""")
    private val htmlAttrRegex = Regex("""\b([a-zA-Z_:][a-zA-Z0-9_.:-]*)(?=\s*=)""")
    private val jsonKeyRegex = Regex(""""(?:\\.|[^"\\])*"(?=\s*:)""")

    fun highlight(
        code: String,
        language: CodeLanguage = CodeLanguage.PHP,
        searchQuery: String = "",
        activeMatchRange: IntRange? = null,
        theme: EditorThemePalette = EditorThemeRegistry.darkPlus,
        bracketColorizerEnabled: Boolean = true,
        activeBracketPair: Pair<Int, Int>? = null,
    ): AnnotatedString {
        if (code.length > 45_000) {
            return buildAnnotatedString {
                append(code)
                addStyle(SpanStyle(color = theme.textPrimary), 0, code.length)
                applySearchHighlights(code, searchQuery, activeMatchRange, theme)
            }
        }

        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = theme.textPrimary), 0, code.length)

            when (language) {
                CodeLanguage.PHP -> applyPhpHighlighting(code, theme)
                CodeLanguage.HTML -> applyHtmlHighlighting(code, theme)
                CodeLanguage.CSS -> applyCssHighlighting(code, theme)
                CodeLanguage.JAVASCRIPT -> applyJsHighlighting(code, theme)
                CodeLanguage.JSON -> applyJsonHighlighting(code, theme)
                CodeLanguage.SQL -> applySqlHighlighting(code, theme)
                CodeLanguage.PLAIN -> Unit
            }

            if (bracketColorizerEnabled && language != CodeLanguage.PLAIN) {
                applyBracketHighlights(code, activeBracketPair)
            }

            applySearchHighlights(code, searchQuery, activeMatchRange, theme)
        }
    }

    private fun AnnotatedString.Builder.applyBracketHighlights(
        code: String,
        activeBracketPair: Pair<Int, Int>?,
    ) {
        val depthColors = listOf(
            com.example.ui.theme.BracketDepth0,
            com.example.ui.theme.BracketDepth1,
            com.example.ui.theme.BracketDepth2,
        )
        BracketPairAnalyzer.computeBracketDepths(code).forEach { (idx, depth) ->
            if (idx in code.indices) {
                addStyle(SpanStyle(color = depthColors[depth % depthColors.size], fontWeight = FontWeight.Medium), idx, idx + 1)
            }
        }
        if (activeBracketPair != null) {
            val (a, b) = activeBracketPair
            if (a in code.indices) {
                addStyle(
                    SpanStyle(background = com.example.ui.theme.BracketMatchHighlight, fontWeight = FontWeight.Bold),
                    a,
                    a + 1,
                )
            }
            if (b in code.indices) {
                addStyle(
                    SpanStyle(background = com.example.ui.theme.BracketMatchHighlight, fontWeight = FontWeight.Bold),
                    b,
                    b + 1,
                )
            }
        }
    }

    private fun AnnotatedString.Builder.applyPhpHighlighting(code: String, t: EditorThemePalette) {
        doctypeRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        htmlTagRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxTag), m.range.first, m.range.last + 1)
        }
        htmlAttrRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = t.syntaxAttribute), g.range.first, g.range.last + 1)
        }
        operatorRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxOperator, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        numberRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxNumber), m.range.first, m.range.last + 1)
        }
        upperConstRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxConstant), m.range.first, m.range.last + 1)
        }
        funcCallRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = t.syntaxFunction), g.range.first, g.range.last + 1)
        }
        classTypeRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxClass, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        phpKeywordRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        magicConstantRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxConstant, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        variableRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxVariable), m.range.first, m.range.last + 1)
        }
        superglobalRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxSuperglobal, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        phpTagsRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxTag, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxString), m.range.first, m.range.last + 1)
            if (m.value.startsWith("\"") && m.value.contains('$')) {
                variableRegex.findAll(m.value).forEach { vm ->
                    val start = m.range.first + vm.range.first
                    val end = m.range.first + vm.range.last + 1
                    addStyle(SpanStyle(color = t.syntaxVariable), start, end)
                }
            }
        }
        phpCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
        htmlCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applyHtmlHighlighting(code: String, t: EditorThemePalette) {
        doctypeRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        htmlTagRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxTag, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        htmlAttrRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = t.syntaxAttribute), g.range.first, g.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxString), m.range.first, m.range.last + 1)
        }
        htmlCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applyCssHighlighting(code: String, t: EditorThemePalette) {
        cssAtRuleRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        cssSelectorRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = t.syntaxClass, fontWeight = FontWeight.Medium), g.range.first, g.range.last + 1)
        }
        cssPropertyRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = t.syntaxVariable), g.range.first, g.range.last + 1)
        }
        cssVarRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxSuperglobal), m.range.first, m.range.last + 1)
        }
        numberRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxNumber), m.range.first, m.range.last + 1)
        }
        cssColorRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxConstant, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxString), m.range.first, m.range.last + 1)
        }
        cssJsCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applyJsHighlighting(code: String, t: EditorThemePalette) {
        operatorRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxOperator), m.range.first, m.range.last + 1)
        }
        numberRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxNumber), m.range.first, m.range.last + 1)
        }
        funcCallRegex.findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = t.syntaxFunction), g.range.first, g.range.last + 1)
        }
        jsKeywordRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxString), m.range.first, m.range.last + 1)
        }
        cssJsCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applyJsonHighlighting(code: String, t: EditorThemePalette) {
        numberRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxNumber), m.range.first, m.range.last + 1)
        }
        Regex("""\b(?:true|false|null)\b""").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxString), m.range.first, m.range.last + 1)
        }
        jsonKeyRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxVariable), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applySqlHighlighting(code: String, t: EditorThemePalette) {
        numberRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxNumber), m.range.first, m.range.last + 1)
        }
        sqlKeywordRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxString), m.range.first, m.range.last + 1)
        }
        sqlCommentRegex.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applySearchHighlights(
        code: String,
        searchQuery: String,
        activeMatchRange: IntRange?,
        t: EditorThemePalette,
    ) {
        if (searchQuery.isNotEmpty()) {
            var startIndex = 0
            while (startIndex < code.length) {
                val found = code.indexOf(searchQuery, startIndex, ignoreCase = true)
                if (found < 0) break
                val end = (found + searchQuery.length).coerceAtMost(code.length)
                addStyle(SpanStyle(background = t.searchMatchBg), found, end)
                startIndex = end
            }
        }
        if (activeMatchRange != null && activeMatchRange.first >= 0 && activeMatchRange.last < code.length) {
            addStyle(
                SpanStyle(background = t.activeMatchBg, fontWeight = FontWeight.Bold),
                activeMatchRange.first,
                activeMatchRange.last + 1,
            )
        }
    }

    fun visualTransformation(
        language: CodeLanguage = CodeLanguage.PHP,
        searchQuery: String = "",
        activeMatchRange: IntRange? = null,
        theme: EditorThemePalette = EditorThemeRegistry.darkPlus,
        bracketColorizerEnabled: Boolean = true,
        activeBracketPair: Pair<Int, Int>? = null,
    ): VisualTransformation = VisualTransformation { text ->
        TransformedText(
            highlight(text.text, language, searchQuery, activeMatchRange, theme, bracketColorizerEnabled, activeBracketPair),
            OffsetMapping.Identity,
        )
    }
}
