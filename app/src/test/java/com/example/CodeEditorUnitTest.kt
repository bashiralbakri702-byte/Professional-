package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.ui.editor.CodeEditorUtils
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.PhpSyntaxHighlighter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeEditorUnitTest {

    @Test
    fun detectsLanguagesFromFilePaths() {
        assertEquals(CodeLanguage.PHP, CodeLanguage.fromFilePath("index.php"))
        assertEquals(CodeLanguage.CSS, CodeLanguage.fromFilePath("assets/style.css"))
        assertEquals(CodeLanguage.JAVASCRIPT, CodeLanguage.fromFilePath("app.js"))
        assertEquals(CodeLanguage.JSON, CodeLanguage.fromFilePath("composer.json"))
        assertEquals(CodeLanguage.SQL, CodeLanguage.fromFilePath("schema.sql"))
        assertEquals(CodeLanguage.HTML, CodeLanguage.fromFilePath("views/home.html"))
        assertEquals(CodeLanguage.PLAIN, CodeLanguage.fromFilePath("README.md"))
    }

    @Test
    fun highlightsPhpTokensAndSearchMatches() {
        val code = "<?php\n\$user = \$_GET['name'] ?? 'guest';\necho \"Hello \$user\";"
        val highlighted = PhpSyntaxHighlighter.highlight(
            code = code,
            language = CodeLanguage.PHP,
            searchQuery = "user",
            activeMatchRange = 7..10,
        )
        assertEquals(code, highlighted.text)
        assertTrue(highlighted.spanStyles.size >= 6)
    }

    @Test
    fun calculatesCursorLineColumnAndLineOffsets() {
        val text = "<?php\n\$a = 1;\n\$b = 2;"
        assertEquals(1, CodeEditorUtils.calculateCursorPosition(text, 0).line)
        assertEquals(1, CodeEditorUtils.calculateCursorPosition(text, 0).column)
        assertEquals(2, CodeEditorUtils.calculateCursorPosition(text, 6).line)
        assertEquals(1, CodeEditorUtils.calculateCursorPosition(text, 6).column)
        assertEquals(3, CodeEditorUtils.calculateCursorPosition(text, 16).line)
        assertEquals(3, CodeEditorUtils.calculateCursorPosition(text, 16).column)
        assertEquals(14, CodeEditorUtils.lineStartOffset(text, 3))
    }

    @Test
    fun appliesSmartAutoIndentAfterOpeningBrace() {
        val prev = TextFieldValue("if (\$ok) {", TextRange(10))
        val afterEnter = TextFieldValue("if (\$ok) {\n", TextRange(11))
        val indented = CodeEditorUtils.applySmartAutoIndent(prev, afterEnter, tabSize = 4)
        assertEquals("if (\$ok) {\n    ", indented.text)
        assertEquals(TextRange(15), indented.selection)
    }

    @Test
    fun findsCaseInsensitiveSearchMatches() {
        val matches = CodeEditorUtils.findAllMatches("echo \$pdo; \$PDO->query();", "pdo")
        assertEquals(listOf(6..8, 12..14), matches)
    }
}
