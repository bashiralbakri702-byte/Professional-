package com.example

import com.example.php.engine.PhpHttpRequest
import com.example.php.engine.PhpInterpreter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

class PhpEngineUnitTest {

    @Test
    fun executesMixedHtmlTemplatesLoopsClassesAndJson() {
        val tempDir = Files.createTempDirectory("php_test").toFile()
        try {
            File(tempDir, "helper.php").writeText(
                """<?php
                class Greeter {
                    private ${'$'}prefix;
                    public function __construct(${'$'}prefix = 'مرحبا') {
                        ${'$'}this->prefix = ${'$'}prefix;
                    }
                    public function greet(${'$'}name) {
                        return "${'$'}this->prefix، ${'$'}name!";
                    }
                }
                """.trimIndent(),
            )

            val indexFile = File(tempDir, "index.php")
            indexFile.writeText(
                """<?php
                require_once __DIR__ . '/helper.php';
                session_start();
                ${'$'}_SESSION['count'] = (${'$'}_SESSION['count'] ?? 0) + 1;
                ${'$'}g = new Greeter('أهلاً');
                ${'$'}items = [1, 2, 3];
                ${'$'}doubled = array_map(fn(${'$'}x) => ${'$'}x * 2, ${'$'}items);
                ?><div><?= htmlspecialchars(${'$'}g->greet(${'$'}_GET['user'] ?? 'عالم')) ?>|<?= implode(',', ${'$'}doubled) ?>|<?= ${'$'}_SESSION['count'] ?></div>""".trimIndent(),
            )

            val interpreter = PhpInterpreter(ConcurrentHashMap())
            val req = PhpHttpRequest(
                method = "GET",
                requestUri = "/index.php?user=أحمد",
                scriptPath = indexFile.absolutePath,
                queryParams = mapOf("user" to "أحمد"),
                postParams = emptyMap(),
                cookies = emptyMap(),
                headers = emptyMap(),
                rawBody = "",
                serverPort = 8080,
            )

            val result = interpreter.executeScript(tempDir, indexFile, req, displayErrors = true)
            assertEquals(200, result.statusCode)
            assertTrue(result.errors.isEmpty())
            assertEquals("<div>أهلاً، أحمد!|2,4,6|1</div>", result.body)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
