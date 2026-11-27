package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ProjectFileNode(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val depth: Int,
)

data class ProjectSearchMatch(
    val relativePath: String,
    val lineNumber: Int,
    val column: Int,
    val preview: String,
)

enum class BlankProjectStarter(
    val title: String,
    val subtitle: String,
    val entryFile: String,
) {
    EMPTY_FOLDER(
        title = "فارغ تماماً (بدون ملفات)",
        subtitle = "مجلد مشروع نظيف تبدأ فيه بإنشاء ملفاتك ومجلداتك بحرية كاملة",
        entryFile = "index.php",
    ),
    BLANK_PHP(
        title = "ملف index.php فارغ",
        subtitle = "يبدأ بوسم <?php فقط دون أي أكواد إضافية",
        entryFile = "index.php",
    ),
    BLANK_HTML(
        title = "ملف index.html فارغ",
        subtitle = "ملف HTML فارغ جاهز للكتابة من الصفر أو باستخدام Emmet (!)",
        entryFile = "index.html",
    ),
}

class ProjectStorageManager(private val context: Context) {

    private val projectsBaseDir: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    fun createProjectDir(projectId: String = UUID.randomUUID().toString()): File {
        return File(projectsBaseDir, projectId).apply { mkdirs() }
    }

    suspend fun createBlankProject(
        name: String,
        starter: BlankProjectStarter,
        port: Int,
    ): PhpProjectEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val rootDir = createProjectDir(id)
        when (starter) {
            BlankProjectStarter.EMPTY_FOLDER -> Unit
            BlankProjectStarter.BLANK_PHP -> File(rootDir, "index.php").writeText("<?php\n\n")
            BlankProjectStarter.BLANK_HTML -> File(rootDir, "index.html").writeText("")
        }
        val count = countFiles(rootDir)
        PhpProjectEntity(
            id = id,
            name = name.trim().ifBlank { "مشروع فارغ" },
            rootPath = rootDir.absolutePath,
            entryFile = starter.entryFile,
            port = port.coerceIn(1024, 65535),
            fileCount = count,
            lastRunAt = System.currentTimeMillis(),
        )
    }

    suspend fun createFromTemplate(
        name: String,
        template: StarterTemplate,
        port: Int,
    ): PhpProjectEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val rootDir = createProjectDir(id)
        ProjectTemplates.populateTemplate(rootDir, template)
        val count = countFiles(rootDir)
        PhpProjectEntity(
            id = id,
            name = name.ifBlank { template.defaultName },
            rootPath = rootDir.absolutePath,
            entryFile = template.entryFile,
            port = port,
            fileCount = count,
            lastRunAt = System.currentTimeMillis(),
        )
    }

    suspend fun importFromFolderUri(
        treeUri: Uri,
        port: Int,
    ): Result<PhpProjectEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val docTree = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalArgumentException("تعذّر الوصول إلى المجلد المحدد.")
            val projectId = UUID.randomUUID().toString()
            val rootDir = createProjectDir(projectId)
            val folderName = docTree.name?.takeIf { it.isNotBlank() } ?: "مشروع مستورد"

            copyDocumentTree(docTree, rootDir)

            val entry = detectEntryFile(rootDir)
            val count = countFiles(rootDir)
            if (count == 0) {
                rootDir.deleteRecursively()
                throw IllegalStateException("المجلد المحدد فارغ ولا يحتوي على ملفات.")
            }

            PhpProjectEntity(
                id = projectId,
                name = folderName,
                rootPath = rootDir.absolutePath,
                entryFile = entry,
                port = port,
                fileCount = count,
                lastRunAt = System.currentTimeMillis(),
            )
        }
    }

    private fun copyDocumentTree(source: DocumentFile, targetDir: File) {
        for (child in source.listFiles()) {
            val childName = child.name ?: continue
            if (childName.startsWith(".") && childName != ".htaccess") continue
            if (child.isDirectory) {
                if (childName == "node_modules" || childName == ".git") continue
                val subDir = File(targetDir, sanitizeSegment(childName)).apply { mkdirs() }
                copyDocumentTree(child, subDir)
            } else if (child.isFile) {
                val outFile = resolveSafeChild(targetDir, sanitizeSegment(childName)) ?: continue
                context.contentResolver.openInputStream(child.uri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
    }

    suspend fun importFromZipUri(
        zipUri: Uri,
        displayName: String?,
        port: Int,
    ): Result<PhpProjectEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val projectId = UUID.randomUUID().toString()
            val rootDir = createProjectDir(projectId)
            val canonicalRoot = rootDir.canonicalFile

            context.contentResolver.openInputStream(zipUri)?.use { rawStream ->
                ZipInputStream(BufferedInputStream(rawStream)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name.replace('\\', '/').trimStart('/')
                        if (name.isNotBlank() && !name.contains("__MACOSX")) {
                            val outFile = File(canonicalRoot, name)
                            val canonicalOut = outFile.canonicalPath
                            if (!canonicalOut.startsWith(canonicalRoot.canonicalPath + File.separator) &&
                                canonicalOut != canonicalRoot.canonicalPath
                            ) {
                                throw SecurityException("مسار غير آمن داخل الأرشيف: $name")
                            }
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos ->
                                    zis.copyTo(fos)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: throw IllegalArgumentException("تعذّر فتح ملف ZIP المحدد.")

            unwrapSingleRootFolderIfNeeded(rootDir)
            val count = countFiles(rootDir)
            if (count == 0) {
                rootDir.deleteRecursively()
                throw IllegalStateException("ملف ZIP فارغ.")
            }

            val cleanName = displayName
                ?.removeSuffix(".zip")
                ?.removeSuffix(".ZIP")
                ?.takeIf { it.isNotBlank() }
                ?: "مشروع ZIP مستورد"

            PhpProjectEntity(
                id = projectId,
                name = cleanName,
                rootPath = rootDir.absolutePath,
                entryFile = detectEntryFile(rootDir),
                port = port,
                fileCount = count,
                lastRunAt = System.currentTimeMillis(),
            )
        }
    }

    private fun unwrapSingleRootFolderIfNeeded(rootDir: File) {
        val children = rootDir.listFiles()?.filter { it.name != "__MACOSX" } ?: return
        if (children.size == 1 && children[0].isDirectory) {
            val singleDir = children[0]
            val innerFiles = singleDir.listFiles() ?: return
            for (inner in innerFiles) {
                val dest = File(rootDir, inner.name)
                if (!inner.renameTo(dest)) {
                    inner.copyRecursively(dest, overwrite = true)
                    inner.deleteRecursively()
                }
            }
            singleDir.deleteRecursively()
        }
    }

    suspend fun exportProjectToZip(project: PhpProjectEntity): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDir = File(project.rootPath)
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = project.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "php_project" }
            val zipFile = File(exportsDir, "${safeName}.zip")
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                zipDirectory(rootDir, rootDir, zos)
            }
            zipFile
        }
    }

    private fun zipDirectory(root: File, current: File, zos: ZipOutputStream) {
        val files = current.listFiles() ?: return
        for (file in files) {
            val rel = file.relativeTo(root).path.replace(File.separatorChar, '/')
            if (file.isDirectory) {
                zos.putNextEntry(ZipEntry("$rel/"))
                zos.closeEntry()
                zipDirectory(root, file, zos)
            } else {
                zos.putNextEntry(ZipEntry(rel))
                FileInputStream(file).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    fun listProjectTree(rootPath: String): List<ProjectFileNode> {
        val root = File(rootPath)
        if (!root.exists()) return emptyList()
        val result = mutableListOf<ProjectFileNode>()
        fun walk(dir: File, depth: Int) {
            val children = dir.listFiles()?.sortedWith(
                compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() },
            ) ?: return
            for (child in children) {
                val rel = child.relativeTo(root).path.replace(File.separatorChar, '/')
                result += ProjectFileNode(
                    relativePath = rel,
                    name = child.name,
                    isDirectory = child.isDirectory,
                    sizeBytes = if (child.isFile) child.length() else 0L,
                    depth = depth,
                )
                if (child.isDirectory) {
                    walk(child, depth + 1)
                }
            }
        }
        walk(root, 0)
        return result
    }

    fun readFileText(rootPath: String, relativePath: String): String {
        val file = resolveSafeChild(File(rootPath), relativePath) ?: return ""
        if (!file.exists() || !file.isFile) return ""
        return runCatching { file.readText() }.getOrDefault("")
    }

    fun writeFileText(rootPath: String, relativePath: String, content: String): Boolean {
        val file = resolveSafeChild(File(rootPath), relativePath) ?: return false
        return runCatching {
            file.parentFile?.mkdirs()
            file.writeText(content)
            true
        }.getOrDefault(false)
    }

    fun createNewFile(rootPath: String, relativePath: String): Boolean {
        val file = resolveSafeChild(File(rootPath), relativePath) ?: return false
        if (file.exists()) return false
        return runCatching {
            file.parentFile?.mkdirs()
            val ext = relativePath.substringAfterLast('.', "").lowercase()
            val initial = when (ext) {
                "php" -> "<?php\n\n"
                "html", "htm" -> """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>صفحة جديدة</title>
</head>
<body>
    
</body>
</html>
"""
                "css" -> "/* أنماط CSS */\n:root {\n    --primary: #6366f1;\n}\n"
                "js" -> "// JavaScript\ndocument.addEventListener('DOMContentLoaded', () => {\n    \n});\n"
                "json" -> "{\n    \"name\": \"project\"\n}\n"
                "sql" -> "-- استعلام SQLite\nSELECT 1;\n"
                else -> ""
            }
            file.writeText(initial)
            true
        }.getOrDefault(false)
    }

    fun createNewFolder(rootPath: String, relativePath: String): Boolean {
        val dir = resolveSafeChild(File(rootPath), relativePath) ?: return false
        return dir.mkdirs()
    }

    fun deleteRelativePath(rootPath: String, relativePath: String): Boolean {
        val target = resolveSafeChild(File(rootPath), relativePath) ?: return false
        if (target.canonicalPath == File(rootPath).canonicalPath) return false
        return target.deleteRecursively()
    }

    fun renameRelativePath(rootPath: String, oldRelativePath: String, newName: String): String? {
        val oldFile = resolveSafeChild(File(rootPath), oldRelativePath) ?: return null
        val sanitized = sanitizeSegment(newName)
        if (sanitized.isBlank()) return null
        val parent = oldFile.parentFile ?: return null
        val newFile = resolveSafeChild(parent, sanitized) ?: return null
        if (newFile.exists()) return null
        return if (oldFile.renameTo(newFile)) {
            newFile.relativeTo(File(rootPath)).path.replace(File.separatorChar, '/')
        } else {
            null
        }
    }

    fun duplicateRelativePath(rootPath: String, relativePath: String): String? {
        val root = File(rootPath)
        val source = resolveSafeChild(root, relativePath) ?: return null
        if (!source.exists()) return null
        val parent = source.parentFile ?: return null
        val baseName = if (source.isFile && source.name.contains('.')) {
            source.name.substringBeforeLast('.')
        } else {
            source.name
        }
        val ext = if (source.isFile && source.name.contains('.')) {
            "." + source.name.substringAfterLast('.')
        } else {
            ""
        }
        var dest = File(parent, "${baseName}_copy$ext")
        var counter = 2
        while (dest.exists()) {
            dest = File(parent, "${baseName}_copy_${counter++}$ext")
        }
        return runCatching {
            source.copyRecursively(dest, overwrite = false)
            dest.relativeTo(root).path.replace(File.separatorChar, '/')
        }.getOrNull()
    }

    fun copyRelativePath(rootPath: String, sourceRelPath: String, targetFolderRelPath: String): String? {
        val root = File(rootPath).canonicalFile
        val source = resolveSafeChild(root, sourceRelPath) ?: return null
        if (!source.exists()) return null
        val targetDir = if (targetFolderRelPath.isBlank()) {
            root
        } else {
            resolveSafeChild(root, targetFolderRelPath)?.takeIf { it.isDirectory } ?: return null
        }
        // Prevent copying a folder into itself
        if (source.isDirectory && (targetDir.canonicalPath == source.canonicalPath ||
                targetDir.canonicalPath.startsWith(source.canonicalPath + File.separator))
        ) {
            return null
        }
        val dest = resolveUniqueDestination(targetDir, source.name)
        return runCatching {
            source.copyRecursively(dest, overwrite = false)
            dest.relativeTo(root).path.replace(File.separatorChar, '/')
        }.getOrNull()
    }

    fun moveRelativePath(rootPath: String, sourceRelPath: String, targetFolderRelPath: String): String? {
        val root = File(rootPath).canonicalFile
        val source = resolveSafeChild(root, sourceRelPath) ?: return null
        if (!source.exists()) return null
        val targetDir = if (targetFolderRelPath.isBlank()) {
            root
        } else {
            resolveSafeChild(root, targetFolderRelPath)?.takeIf { it.isDirectory } ?: return null
        }
        if (source.parentFile?.canonicalPath == targetDir.canonicalPath) return sourceRelPath
        if (source.isDirectory && (targetDir.canonicalPath == source.canonicalPath ||
                targetDir.canonicalPath.startsWith(source.canonicalPath + File.separator))
        ) {
            return null
        }
        val dest = resolveUniqueDestination(targetDir, source.name)
        return runCatching {
            if (!source.renameTo(dest)) {
                source.copyRecursively(dest, overwrite = false)
                source.deleteRecursively()
            }
            dest.relativeTo(root).path.replace(File.separatorChar, '/')
        }.getOrNull()
    }

    suspend fun importFileUri(
        rootPath: String,
        targetFolderRelPath: String,
        sourceUri: Uri,
        displayName: String?,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = File(rootPath).canonicalFile
            val targetDir = if (targetFolderRelPath.isBlank()) {
                root
            } else {
                resolveSafeChild(root, targetFolderRelPath)?.apply { mkdirs() } ?: root
            }
            val safeName = sanitizeSegment(displayName?.takeIf { it.isNotBlank() } ?: "imported_${System.currentTimeMillis()}")
            val dest = resolveUniqueDestination(targetDir, safeName)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("تعذّر قراءة الملف المحدد")
            dest.relativeTo(root).path.replace(File.separatorChar, '/')
        }
    }

    fun searchInProject(
        rootPath: String,
        query: String,
        maxMatches: Int = 200,
    ): List<ProjectSearchMatch> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val root = File(rootPath)
        if (!root.exists()) return emptyList()
        val binaryExts = setOf("db", "sqlite", "sqlite3", "png", "jpg", "jpeg", "webp", "gif", "ico", "zip", "pdf", "woff", "woff2", "ttf")
        val matches = mutableListOf<ProjectSearchMatch>()

        root.walkTopDown()
            .filter { it.isFile && it.length() <= 512_000L && it.extension.lowercase() !in binaryExts }
            .sortedBy { it.path }
            .forEach { file ->
                if (matches.size >= maxMatches) return@forEach
                val rel = file.relativeTo(root).path.replace(File.separatorChar, '/')
                runCatching {
                    file.readLines().forEachIndexed { idx, line ->
                        if (matches.size >= maxMatches) return@forEachIndexed
                        val col = line.indexOf(trimmed, ignoreCase = true)
                        if (col >= 0) {
                            matches += ProjectSearchMatch(
                                relativePath = rel,
                                lineNumber = idx + 1,
                                column = col + 1,
                                preview = line.trim().take(120),
                            )
                        }
                    }
                }
            }
        return matches
    }

    private fun resolveUniqueDestination(targetDir: File, fileName: String): File {
        val candidate = File(targetDir, sanitizeSegment(fileName))
        if (!candidate.exists()) return candidate
        val hasDot = fileName.contains('.')
        val base = if (hasDot) fileName.substringBeforeLast('.') else fileName
        val ext = if (hasDot) "." + fileName.substringAfterLast('.') else ""
        var counter = 2
        while (true) {
            val next = File(targetDir, "${sanitizeSegment(base)}_$counter$ext")
            if (!next.exists()) return next
            counter++
        }
    }

    fun deleteProjectDirectory(rootPath: String) {
        runCatching { File(rootPath).deleteRecursively() }
    }

    fun countFiles(rootDir: File): Int {
        if (!rootDir.exists()) return 0
        return rootDir.walkTopDown().count { it.isFile }
    }

    fun findSqliteFiles(rootPath: String): List<String> {
        val root = File(rootPath)
        if (!root.exists()) return emptyList()
        return root.walkTopDown()
            .filter { it.isFile && (it.extension.equals("db", true) || it.extension.equals("sqlite", true) || it.extension.equals("sqlite3", true)) }
            .map { it.relativeTo(root).path.replace(File.separatorChar, '/') }
            .sorted()
            .toList()
    }

    fun detectEntryFile(rootDir: File): String {
        val candidates = listOf("index.php", "public/index.php", "index.html", "app.php")
        for (c in candidates) {
            if (File(rootDir, c).isFile) return c
        }
        val firstPhp = rootDir.walkTopDown().firstOrNull { it.isFile && it.extension.equals("php", true) }
        return firstPhp?.relativeTo(rootDir)?.path?.replace(File.separatorChar, '/') ?: "index.php"
    }

    private fun resolveSafeChild(baseDir: File, relativePath: String): File? {
        val clean = relativePath.trimStart('/', '\\')
        if (clean.isBlank()) return null
        val baseCanonical = baseDir.canonicalFile
        val target = File(baseCanonical, clean).canonicalFile
        return if (target.path.startsWith(baseCanonical.path + File.separator)) target else null
    }

    private fun sanitizeSegment(name: String): String {
        return name.replace("/", "_").replace("\\", "_").replace("..", "").trim()
    }
}
