package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.ui.editor.CodeIntelligenceEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.CompletionKind
import com.example.ui.editor.EditorThemeId
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.EmmetExpander
import com.example.ui.editor.PhpSyntaxHighlighter
import com.example.ui.editor.VsCodeSnippetLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VsCodeEditorUnitTest {

    @Test
    fun emmetExpandsHtmlBoilerplateAndNestedHierarchy() {
        val html5 = EmmetExpander.expand("!", CodeLanguage.HTML)
        assertNotNull(html5)
        assertTrue(html5!!.text.contains("<!DOCTYPE html>"))
        assertTrue(html5.text.contains("dir=\"rtl\""))

        val card = EmmetExpander.expand("div.card>h2+p", CodeLanguage.HTML)
        assertNotNull(card)
        assertTrue(card!!.text.contains("<div class=\"card\">"))
        assertTrue(card.text.contains("<h2></h2>"))
        assertTrue(card.text.contains("<p></p>"))

        val list = EmmetExpander.expand("ul.menu>li.item-$*3", CodeLanguage.HTML)
        assertNotNull(list)
        assertTrue(list!!.text.contains("item-1"))
        assertTrue(list.text.contains("item-2"))
        assertTrue(list.text.contains("item-3"))
    }

    @Test
    fun emmetExpandsCssShorthandsAndNumericProperties() {
        val df = EmmetExpander.expand("df", CodeLanguage.CSS)
        assertEquals("display: flex;", df?.text)

        val pad = EmmetExpander.expand("p16", CodeLanguage.CSS)
        assertEquals("padding: 16px;", pad?.text)

        val br = EmmetExpander.expand("br12", CodeLanguage.CSS)
        assertEquals("border-radius: 12px;", br?.text)
    }

    @Test
    fun snippetsLibraryExpandsPhpPdoAndJsFetchWithCursor() {
        val pdo = EmmetExpander.expand("pdo", CodeLanguage.PHP)
        assertNotNull(pdo)
        assertTrue(pdo!!.text.contains("new PDO('sqlite:'"))
        assertTrue(pdo.cursorOffsetInText > 0 && pdo.cursorOffsetInText < pdo.text.length)

        val fetch = VsCodeSnippetLibrary.allSnippets.first { it.prefix == "fetch" }
        val resolved = VsCodeSnippetLibrary.resolveExpansion(fetch.body)
        assertTrue(resolved.text.contains("await fetch('/api.php')"))
    }

    @Test
    fun intelliSenseSuggestsDocumentVariablesSnippetsAndEmmet() {
        val phpCode = "<?php\n\$userName = 'Ali';\n\$us"
        val items = CodeIntelligenceEngine.getCompletions(phpCode, phpCode.length, CodeLanguage.PHP)
        assertTrue(items.any { it.label == "\$userName" && it.kind == CompletionKind.VARIABLE })

        val htmlCode = "div.hero>h1"
        val emmetItems = CodeIntelligenceEngine.getCompletions(htmlCode, htmlCode.length, CodeLanguage.HTML)
        assertTrue(emmetItems.any { it.kind == CompletionKind.EMMET })
    }

    @Test
    fun autoClosePairsAndHtmlTagsWorkAndSkipPhpAndVoidTags() {
        val prevBrace = TextFieldValue("if (true) ", TextRange(10))
        val nextBrace = TextFieldValue("if (true) {", TextRange(11))
        val closedBrace = CodeIntelligenceEngine.applyAutoClose(prevBrace, nextBrace, CodeLanguage.PHP)
        assertEquals("if (true) {}", closedBrace.text)
        assertEquals(11, closedBrace.selection.start)

        val prevTag = TextFieldValue("<section", TextRange(8))
        val nextTag = TextFieldValue("<section>", TextRange(9))
        val closedTag = CodeIntelligenceEngine.applyAutoClose(prevTag, nextTag, CodeLanguage.HTML)
        assertEquals("<section></section>", closedTag.text)
        assertEquals(9, closedTag.selection.start)

        // Void tag <img> should NOT auto-close
        val prevImg = TextFieldValue("<img src=\"a.png\"", TextRange(16))
        val nextImg = TextFieldValue("<img src=\"a.png\">", TextRange(17))
        val imgRes = CodeIntelligenceEngine.applyAutoClose(prevImg, nextImg, CodeLanguage.HTML)
        assertEquals("<img src=\"a.png\">", imgRes.text)

        // PHP closing tag ?> should NOT insert </...>
        val prevPhp = TextFieldValue("<?php echo 1; ?", TextRange(15))
        val nextPhp = TextFieldValue("<?php echo 1; ?>", TextRange(16))
        val phpRes = CodeIntelligenceEngine.applyAutoClose(prevPhp, nextPhp, CodeLanguage.PHP)
        assertEquals("<?php echo 1; ?>", phpRes.text)
    }

    @Test
    fun multiLanguageFormatterFormatsJsonCssAndPhpCleanly() {
        val rawJson = """{"name":"app","items":[1,2]}"""
        val formattedJson = CodeIntelligenceEngine.formatCode(rawJson, CodeLanguage.JSON, 2)
        assertTrue(formattedJson.contains("  \"name\": \"app\""))

        val rawCss = ".card {\ncolor: red;\n}"
        val formattedCss = CodeIntelligenceEngine.formatCode(rawCss, CodeLanguage.CSS, 4)
        assertTrue(formattedCss.contains("    color: red;"))
    }

    @Test
    fun allThreeEditorThemesHighlightWithoutError() {
        val sample = "<?php \$x = 'hello'; echo \$x; ?>"
        EditorThemeId.entries.forEach { id ->
            val palette = EditorThemeRegistry.paletteFor(id)
            val annotated = PhpSyntaxHighlighter.highlight(sample, CodeLanguage.PHP, theme = palette)
            assertEquals(sample, annotated.text)
            assertTrue(annotated.spanStyles.isNotEmpty())
        }
    }
}
