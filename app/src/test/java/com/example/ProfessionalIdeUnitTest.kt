package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.ui.editor.BracketPairAnalyzer
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.DocumentOutlineExtractor
import com.example.ui.editor.EditorExtensionId
import com.example.ui.editor.LineEditOperations
import com.example.ui.editor.MultiLanguageLinter
import com.example.ui.editor.SymbolKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfessionalIdeUnitTest {

    @Test
    fun linterDetectsPhpSyntaxErrorAndValidPhpPasses() {
        val validPhp = "<?php\n${'$'}name = 'professional';\necho ${'$'}name;\n"
        val validDiags = MultiLanguageLinter.analyze(validPhp, CodeLanguage.PHP)
        assertTrue(validDiags.none { it.severity == DiagnosticSeverity.ERROR })

        val brokenPhp = "<?php\nfunction bad( {\n    echo 'oops';\n}\n"
        val errDiags = MultiLanguageLinter.analyze(brokenPhp, CodeLanguage.PHP)
        assertTrue(errDiags.any { it.severity == DiagnosticSeverity.ERROR })
    }

    @Test
    fun linterDetectsHtmlMismatchedAndUnclosedTags() {
        val mismatched = "<div>\n<span>hello</div>"
        val mismatchDiags = MultiLanguageLinter.analyze(mismatched, CodeLanguage.HTML)
        assertTrue(mismatchDiags.any { it.severity == DiagnosticSeverity.ERROR })

        val unclosed = "<section>\n<p>open paragraph"
        val unclosedDiags = MultiLanguageLinter.analyze(unclosed, CodeLanguage.HTML)
        assertTrue(unclosedDiags.any { it.severity == DiagnosticSeverity.WARNING })
    }

    @Test
    fun linterDetectsCssMissingSemicolonAndJsVarHint() {
        val css = ".card {\n    color: #fff\n    padding: 12px;\n}"
        val cssDiags = MultiLanguageLinter.analyze(css, CodeLanguage.CSS)
        assertTrue(cssDiags.any { it.severity == DiagnosticSeverity.WARNING })

        val js = "var legacy = 42;\nconst modern = () => legacy;"
        val jsDiags = MultiLanguageLinter.analyze(js, CodeLanguage.JAVASCRIPT)
        assertTrue(jsDiags.any { it.severity == DiagnosticSeverity.INFO && it.source == "JS" })
    }

    @Test
    fun linterDetectsJsonTrailingCommaAndRespectsDisabledExtensions() {
        val json = "{\n  \"name\": \"professional\",\n}"
        val diags = MultiLanguageLinter.analyze(json, CodeLanguage.JSON)
        assertTrue(diags.any { it.severity == DiagnosticSeverity.ERROR })

        val disabled = EditorExtensionId.entries.toSet() - EditorExtensionId.JSON_SQL_PACK
        val suppressed = MultiLanguageLinter.analyze(json, CodeLanguage.JSON, disabled)
        assertTrue(suppressed.isEmpty())
    }

    @Test
    fun outlineExtractorFindsSymbolsAcrossLanguages() {
        val php = "<?php\nclass UserService {\n    public function findAll() {}\n}\n"
        val phpSyms = DocumentOutlineExtractor.extract(php, CodeLanguage.PHP)
        assertTrue(phpSyms.any { it.kind == SymbolKind.CLASS && it.name == "UserService" })
        assertTrue(phpSyms.any { it.kind == SymbolKind.FUNCTION && it.name.startsWith("findAll") })

        val html = "<header id=\"top\"></header>\n<main class=\"grid\"></main>"
        val htmlSyms = DocumentOutlineExtractor.extract(html, CodeLanguage.HTML)
        assertEquals(2, htmlSyms.size)
        assertEquals("<header>#top", htmlSyms[0].name)

        val sql = "CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY);"
        val sqlSyms = DocumentOutlineExtractor.extract(sql, CodeLanguage.SQL)
        assertTrue(sqlSyms.any { it.kind == SymbolKind.TABLE && it.name == "users" })
    }

    @Test
    fun bracketPairAnalyzerMatchesNestedBrackets() {
        val code = "function demo(a, b) { return [1, (2 + 3)]; }"
        val openBrace = code.indexOf('{')
        val closeBrace = code.lastIndexOf('}')
        val pair = BracketPairAnalyzer.findMatchingBracket(code, openBrace + 1)
        assertNotNull(pair)
        assertEquals(openBrace to closeBrace, pair)

        val depths = BracketPairAnalyzer.computeBracketDepths("({[]})")
        assertEquals(6, depths.size)
        assertEquals(0, depths[0].second)
        assertEquals(1, depths[1].second)
        assertEquals(2, depths[2].second)
    }

    @Test
    fun lineEditOperationsCommentDuplicateMoveAndDelete() {
        val initial = TextFieldValue("line1\nline2\nline3", TextRange(8))

        val movedCursor = LineEditOperations.moveCursorBy(initial, -2)
        assertEquals(6, movedCursor.selection.start)

        val commented = LineEditOperations.toggleLineComment(initial, CodeLanguage.PHP)
        assertTrue(commented.text.contains("// line2"))
        val uncommented = LineEditOperations.toggleLineComment(commented, CodeLanguage.PHP)
        assertEquals("line1\nline2\nline3", uncommented.text)

        val duplicated = LineEditOperations.duplicateCurrentLine(initial)
        assertEquals("line1\nline2\nline2\nline3", duplicated.text)

        val movedUp = LineEditOperations.moveCurrentLine(initial, moveUp = true)
        assertEquals("line2\nline1\nline3", movedUp.text)

        val deleted = LineEditOperations.deleteCurrentLine(initial)
        assertEquals("line1\nline3", deleted.text)
    }
}
