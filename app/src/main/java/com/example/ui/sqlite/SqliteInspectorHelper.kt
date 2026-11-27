package com.example.ui.sqlite

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.php.engine.PhpHttpRequest
import com.example.php.engine.PhpInterpreter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class SqliteColumnInfo(
    val name: String,
    val type: String,
    val notNull: Boolean,
    val isPrimaryKey: Boolean,
    val defaultValue: String? = null,
)

data class SqliteTableInfo(
    val name: String,
    val rowCount: Long,
    val columns: List<SqliteColumnInfo> = emptyList(),
    val createSql: String = "",
)

data class SqliteQueryResult(
    val columns: List<String>,
    val rows: List<List<String>>,
    val message: String,
    val isError: Boolean = false,
    val durationMs: Long = 0L,
    val rawPdoOutput: String? = null,
)

enum class PdoQueryTemplate(val label: String) {
    SELECT("SELECT (جلب)"),
    INSERT("INSERT (إضافة)"),
    UPDATE("UPDATE (تعديل)"),
    DELETE("DELETE (حذف)"),
    CREATE_TABLE("CREATE TABLE"),
}

object SqliteInspectorHelper {

    private val identifierRegex = Regex("^[a-zA-Z_][a-zA-Z0-9_]*$")

    fun isValidIdentifier(name: String): Boolean = identifierRegex.matches(name.trim())

    suspend fun createDatabase(dbFile: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            dbFile.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
                db.execSQL("PRAGMA user_version = 1;")
            }
            dbFile
        }
    }

    suspend fun listTables(dbFile: File): List<SqliteTableInfo> = withContext(Dispatchers.IO) {
        if (!dbFile.exists()) return@withContext emptyList()
        runCatching {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = mutableListOf<SqliteTableInfo>()
                db.rawQuery(
                    "SELECT name, sql FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name",
                    null,
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val tableName = cursor.getString(0)
                        val createSql = cursor.getString(1) ?: ""
                        val count = runCatching {
                            db.rawQuery("SELECT COUNT(*) FROM \"$tableName\"", null).use { c2 ->
                                if (c2.moveToFirst()) c2.getLong(0) else 0L
                            }
                        }.getOrDefault(0L)
                        val cols = readTableColumns(db, tableName)
                        tables += SqliteTableInfo(
                            name = tableName,
                            rowCount = count,
                            columns = cols,
                            createSql = createSql,
                        )
                    }
                }
                tables
            }
        }.getOrDefault(emptyList())
    }

    private fun readTableColumns(db: SQLiteDatabase, tableName: String): List<SqliteColumnInfo> {
        val cols = mutableListOf<SqliteColumnInfo>()
        runCatching {
            db.rawQuery("PRAGMA table_info(\"$tableName\")", null).use { c ->
                while (c.moveToNext()) {
                    cols += SqliteColumnInfo(
                        name = c.getString(1) ?: "",
                        type = (c.getString(2) ?: "TEXT").ifBlank { "TEXT" },
                        notNull = c.getInt(3) == 1,
                        defaultValue = c.getString(4),
                        isPrimaryKey = c.getInt(5) > 0,
                    )
                }
            }
        }
        return cols
    }

    suspend fun createTable(
        dbFile: File,
        tableName: String,
        columns: List<SqliteColumnInfo>,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        val cleanTable = tableName.trim()
        if (!isValidIdentifier(cleanTable)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول غير صالح (استخدم أحرف إنجليزية وأرقام و _ فقط).", isError = true)
        }
        val validCols = columns.filter { isValidIdentifier(it.name) }
        if (validCols.isEmpty()) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "أضف عموداً واحداً صالحاً على الأقل.", isError = true)
        }
        val colDefs = validCols.joinToString(", ") { col ->
            buildString {
                append("\"${col.name.trim()}\" ${col.type.uppercase()}")
                if (col.isPrimaryKey) {
                    append(" PRIMARY KEY")
                    if (col.type.equals("INTEGER", true)) append(" AUTOINCREMENT")
                }
                if (col.notNull && !col.isPrimaryKey) append(" NOT NULL")
            }
        }
        val sql = "CREATE TABLE IF NOT EXISTS \"$cleanTable\" ($colDefs);"
        executeQuery(dbFile, sql)
    }

    suspend fun dropTable(dbFile: File, tableName: String): SqliteQueryResult {
        if (!isValidIdentifier(tableName)) {
            return SqliteQueryResult(emptyList(), emptyList(), "اسم الجدول غير صالح.", isError = true)
        }
        return executeQuery(dbFile, "DROP TABLE IF EXISTS \"$tableName\";")
    }

    suspend fun insertRow(
        dbFile: File,
        tableName: String,
        values: Map<String, String>,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        if (!dbFile.exists() || !isValidIdentifier(tableName)) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "تعذر الإدراج في الجدول.", isError = true)
        }
        val start = System.currentTimeMillis()
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val cv = ContentValues()
                values.forEach { (col, rawVal) ->
                    if (isValidIdentifier(col) && rawVal.isNotEmpty()) {
                        cv.put(col, rawVal)
                    }
                }
                val rowId = db.insertOrThrow("\"$tableName\"", null, cv)
                val elapsed = System.currentTimeMillis() - start
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "تم إدراج صف جديد بنجاح (rowid = $rowId) خلال ${elapsed}ms",
                    durationMs = elapsed,
                )
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "خطأ أثناء الإدراج: ${e.message}",
                isError = true,
            )
        }
    }

    suspend fun executeQuery(dbFile: File, sql: String): SqliteQueryResult = withContext(Dispatchers.IO) {
        if (!dbFile.exists()) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "ملف قاعدة البيانات غير موجود.", isError = true)
        }
        val trimmed = sql.trim()
        if (trimmed.isEmpty()) {
            return@withContext SqliteQueryResult(emptyList(), emptyList(), "أدخل استعلام SQL للتنفيذ.", isError = true)
        }
        val start = System.currentTimeMillis()
        try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val isSelect = trimmed.startsWith("SELECT", true) ||
                    trimmed.startsWith("PRAGMA", true) ||
                    trimmed.startsWith("EXPLAIN", true) ||
                    trimmed.startsWith("WITH", true)
                if (isSelect) {
                    db.rawQuery(trimmed, null).use { cursor ->
                        val cols = cursor.columnNames.toList()
                        val rows = mutableListOf<List<String>>()
                        var guard = 0
                        while (cursor.moveToNext() && guard++ < 200) {
                            val row = mutableListOf<String>()
                            for (i in cols.indices) {
                                val v = when (cursor.getType(i)) {
                                    Cursor.FIELD_TYPE_NULL -> "NULL"
                                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i).toString()
                                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i).toString()
                                    Cursor.FIELD_TYPE_BLOB -> "[BLOB]"
                                    else -> cursor.getString(i) ?: ""
                                }
                                row += v
                            }
                            rows += row
                        }
                        val elapsed = System.currentTimeMillis() - start
                        SqliteQueryResult(
                            columns = cols,
                            rows = rows,
                            message = "تم جلب ${rows.size} صفاً خلال ${elapsed}ms",
                            durationMs = elapsed,
                        )
                    }
                } else {
                    db.execSQL(trimmed)
                    val elapsed = System.currentTimeMillis() - start
                    SqliteQueryResult(
                        columns = emptyList(),
                        rows = emptyList(),
                        message = "تم تنفيذ الاستعلام بنجاح خلال ${elapsed}ms",
                        durationMs = elapsed,
                    )
                }
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "خطأ SQL: ${e.message}",
                isError = true,
            )
        }
    }

    /**
     * Executes real PHP PDO code against the project's SQLite database using the built-in PHP interpreter.
     */
    suspend fun executePhpPdoSnippet(
        projectRoot: File,
        phpCode: String,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val tempScript = File(projectRoot, ".pdo_console_tmp.php")
        try {
            tempScript.writeText(phpCode)
            val interpreter = PhpInterpreter(ConcurrentHashMap())
            val req = PhpHttpRequest(
                method = "GET",
                requestUri = "/.pdo_console_tmp.php",
                scriptPath = tempScript.absolutePath,
                queryParams = emptyMap(),
                postParams = emptyMap(),
                cookies = emptyMap(),
                headers = emptyMap(),
                rawBody = "",
                serverPort = 8080,
            )
            val exec = interpreter.executeScript(
                projectRoot = projectRoot,
                entryScript = tempScript,
                request = req,
                displayErrors = false,
            )
            val elapsed = System.currentTimeMillis() - start
            if (exec.errors.isNotEmpty()) {
                val errText = exec.errors.joinToString("\n") { it.message }
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "خطأ PDO: $errText",
                    isError = true,
                    durationMs = elapsed,
                    rawPdoOutput = exec.body.takeIf { it.isNotBlank() },
                )
            } else {
                SqliteQueryResult(
                    columns = emptyList(),
                    rows = emptyList(),
                    message = "تم تنفيذ كود PHP PDO بنجاح خلال ${elapsed}ms",
                    isError = false,
                    durationMs = elapsed,
                    rawPdoOutput = exec.body.ifBlank { "(تم التنفيذ بدون مخرجات نصية)" },
                )
            }
        } catch (e: Exception) {
            SqliteQueryResult(
                columns = emptyList(),
                rows = emptyList(),
                message = "فشل تنفيذ PDO: ${e.message}",
                isError = true,
            )
        } finally {
            runCatching { tempScript.delete() }
        }
    }

    fun buildSqlForTemplate(template: PdoQueryTemplate, table: SqliteTableInfo?): String {
        val tbl = table?.name ?: "items"
        val editableCols = table?.columns?.filterNot { it.isPrimaryKey }?.takeIf { it.isNotEmpty() }
            ?: listOf(SqliteColumnInfo("name", "TEXT", true, false))
        val pkCol = table?.columns?.firstOrNull { it.isPrimaryKey }?.name ?: "id"

        return when (template) {
            PdoQueryTemplate.SELECT -> "SELECT * FROM \"$tbl\" ORDER BY \"$pkCol\" DESC LIMIT 50;"
            PdoQueryTemplate.INSERT -> {
                val names = editableCols.joinToString(", ") { "\"${it.name}\"" }
                val vals = editableCols.joinToString(", ") { col ->
                    if (col.type.equals("INTEGER", true) || col.type.equals("REAL", true)) "1" else "'قيمة تجريبية'"
                }
                "INSERT INTO \"$tbl\" ($names) VALUES ($vals);"
            }
            PdoQueryTemplate.UPDATE -> {
                val firstCol = editableCols.first()
                val sampleVal = if (firstCol.type.equals("INTEGER", true)) "1" else "'قيمة محدثة'"
                "UPDATE \"$tbl\" SET \"${firstCol.name}\" = $sampleVal WHERE \"$pkCol\" = 1;"
            }
            PdoQueryTemplate.DELETE -> "DELETE FROM \"$tbl\" WHERE \"$pkCol\" = 1;"
            PdoQueryTemplate.CREATE_TABLE -> """CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    email TEXT UNIQUE,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
);"""
        }
    }

    fun buildPdoPhpCode(
        dbRelativePath: String,
        template: PdoQueryTemplate,
        table: SqliteTableInfo?,
    ): String {
        val d = "$"
        val tbl = table?.name ?: "items"
        val editableCols = table?.columns?.filterNot { it.isPrimaryKey }?.takeIf { it.isNotEmpty() }
            ?: listOf(SqliteColumnInfo("name", "TEXT", true, false))
        val pkCol = table?.columns?.firstOrNull { it.isPrimaryKey }?.name ?: "id"
        val header = """<?php
${d}pdo = new PDO('sqlite:' . __DIR__ . '/$dbRelativePath');
${d}pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
"""

        return when (template) {
            PdoQueryTemplate.SELECT -> header + """
${d}stmt = ${d}pdo->query('SELECT * FROM "$tbl" ORDER BY "$pkCol" DESC LIMIT 20');
${d}rows = ${d}stmt->fetchAll(PDO::FETCH_ASSOC);
echo json_encode(${d}rows, JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);
"""
            PdoQueryTemplate.INSERT -> {
                val names = editableCols.joinToString(", ") { it.name }
                val placeholders = editableCols.joinToString(", ") { ":${it.name}" }
                val binds = editableCols.joinToString(",\n") { col ->
                    val sample = if (col.type.equals("INTEGER", true)) "1" else "'عنصر جديد'"
                    "    ':${col.name}' => $sample"
                }
                header + """
${d}stmt = ${d}pdo->prepare('INSERT INTO "$tbl" ($names) VALUES ($placeholders)');
${d}stmt->execute([
$binds
]);
echo "تم الإدراج بنجاح! ID = " . ${d}pdo->lastInsertId();
"""
            }
            PdoQueryTemplate.UPDATE -> {
                val firstCol = editableCols.first()
                val sample = if (firstCol.type.equals("INTEGER", true)) "1" else "'قيمة محدثة'"
                header + """
${d}stmt = ${d}pdo->prepare('UPDATE "$tbl" SET ${firstCol.name} = :val WHERE $pkCol = :id');
${d}stmt->execute([
    ':val' => $sample,
    ':id' => 1
]);
echo "الصفوف المعدّلة: " . ${d}stmt->rowCount();
"""
            }
            PdoQueryTemplate.DELETE -> header + """
${d}stmt = ${d}pdo->prepare('DELETE FROM "$tbl" WHERE $pkCol = :id');
${d}stmt->execute([':id' => 1]);
echo "الصفوف المحذوفة: " . ${d}stmt->rowCount();
"""
            PdoQueryTemplate.CREATE_TABLE -> header + """
${d}pdo->exec("
    CREATE TABLE IF NOT EXISTS users (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL,
        email TEXT,
        created_at TEXT DEFAULT CURRENT_TIMESTAMP
    )
");
echo "تم إنشاء جدول users بنجاح عبر PDO.";
"""
        }.trimIndent()
    }
}
