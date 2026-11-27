package com.example.php.engine

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File

object PdoConstants {
    val constants: Map<String, PhpValue> = mapOf(
        "ATTR_ERRMODE" to PhpInt(3),
        "ERRMODE_SILENT" to PhpInt(0),
        "ERRMODE_WARNING" to PhpInt(1),
        "ERRMODE_EXCEPTION" to PhpInt(2),
        "ATTR_DEFAULT_FETCH_MODE" to PhpInt(19),
        "FETCH_ASSOC" to PhpInt(2),
        "FETCH_NUM" to PhpInt(3),
        "FETCH_BOTH" to PhpInt(4),
        "FETCH_OBJ" to PhpInt(5),
        "PARAM_NULL" to PhpInt(0),
        "PARAM_INT" to PhpInt(1),
        "PARAM_STR" to PhpInt(2),
        "PARAM_BOOL" to PhpInt(5),
    )
}

internal class NativePdoHandle(
    val db: SQLiteDatabase,
    var errorMode: Int = 2,
    var defaultFetchMode: Int = 4,
    var lastError: String = "",
    val onSqlLog: (String) -> Unit,
)

internal class NativePdoStatement(
    val handle: NativePdoHandle,
    val sql: String,
) {
    private val boundParams = linkedMapOf<String, PhpValue>()
    private var rows: List<Map<String, PhpValue>> = emptyList()
    private var columnNames: List<String> = emptyList()
    private var cursorIndex = 0
    private var affectedRows: Long = 0L

    fun bind(param: PhpValue, value: PhpValue) {
        val key = when (param) {
            is PhpInt -> param.value.toString()
            else -> param.toPhpString()
        }
        boundParams[key] = value
    }

    fun execute(inputParams: PhpArray?, file: String, line: Int): Boolean {
        val paramsMap = linkedMapOf<String, PhpValue>()
        paramsMap.putAll(boundParams)
        if (inputParams != null) {
            var pos = 1
            for ((k, v) in inputParams.entries) {
                val num = k.toLongOrNull()
                if (num != null) {
                    paramsMap[pos.toString()] = v
                    pos++
                } else {
                    paramsMap[k] = v
                    if (!k.startsWith(":")) paramsMap[":$k"] = v
                }
            }
        }

        val (rewrittenSql, orderedArgs) = rewriteNamedParameters(sql, paramsMap)
        val trimmed = rewrittenSql.trimStart()
        val isQuery = trimmed.startsWith("SELECT", ignoreCase = true) ||
            trimmed.startsWith("PRAGMA", ignoreCase = true) ||
            trimmed.startsWith("WITH", ignoreCase = true) ||
            trimmed.startsWith("EXPLAIN", ignoreCase = true)

        handle.onSqlLog(rewrittenSql.take(180))
        return try {
            if (isQuery) {
                val cursor = executeRawQueryWithTypedArgs(handle.db, rewrittenSql, orderedArgs)
                cursor.use { c ->
                    columnNames = c.columnNames.toList()
                    val list = mutableListOf<Map<String, PhpValue>>()
                    while (c.moveToNext()) {
                        val row = linkedMapOf<String, PhpValue>()
                        for (i in 0 until c.columnCount) {
                            row[c.getColumnName(i)] = readCursorValue(c, i)
                        }
                        list += row
                    }
                    rows = list
                    cursorIndex = 0
                    affectedRows = list.size.toLong()
                }
                true
            } else {
                val stmt = handle.db.compileStatement(rewrittenSql)
                stmt.use { s ->
                    orderedArgs.forEachIndexed { index, value ->
                        val bindIdx = index + 1
                        when (value) {
                            null, PhpNull -> s.bindNull(bindIdx)
                            is PhpInt -> s.bindLong(bindIdx, value.value)
                            is PhpBool -> s.bindLong(bindIdx, if (value.value) 1L else 0L)
                            is PhpFloat -> s.bindDouble(bindIdx, value.value)
                            else -> s.bindString(bindIdx, value.toPhpString())
                        }
                    }
                    if (trimmed.startsWith("INSERT", ignoreCase = true)) {
                        s.executeInsert()
                        affectedRows = 1L
                    } else {
                        affectedRows = s.executeUpdateDelete().toLong()
                    }
                }
                rows = emptyList()
                cursorIndex = 0
                true
            }
        } catch (e: Exception) {
            handle.lastError = e.message ?: "SQLite error"
            if (handle.errorMode == 2) {
                throw ThrowSignal(
                    PhpObject(
                        "PDOException",
                        linkedMapOf(
                            "message" to PhpString("SQLSTATE[HY000]: ${e.message}"),
                            "code" to PhpInt(0),
                        ),
                    ),
                    file,
                    line,
                )
            }
            false
        }
    }

    fun fetch(mode: Int): PhpValue {
        if (cursorIndex >= rows.size) return PhpBool(false)
        val row = rows[cursorIndex++]
        return formatRow(row, mode)
    }

    fun fetchAll(mode: Int): PhpArray {
        val arr = PhpArray()
        while (cursorIndex < rows.size) {
            arr.push(formatRow(rows[cursorIndex++], mode))
        }
        return arr
    }

    fun fetchColumn(colIndex: Int): PhpValue {
        if (cursorIndex >= rows.size) return PhpBool(false)
        val row = rows[cursorIndex++]
        val vals = row.values.toList()
        return vals.getOrElse(colIndex) { PhpBool(false) }
    }

    fun rowCount(): Long = affectedRows
    fun columnCount(): Int = columnNames.size

    private fun formatRow(row: Map<String, PhpValue>, mode: Int): PhpValue {
        return when (mode) {
            5 -> { // FETCH_OBJ
                val props = LinkedHashMap<String, PhpValue>()
                row.forEach { (k, v) -> props[k] = v }
                PhpObject("stdClass", props)
            }
            3 -> { // FETCH_NUM
                val arr = PhpArray()
                row.values.forEachIndexed { idx, v -> arr.set(idx.toString(), v) }
                arr
            }
            2 -> { // FETCH_ASSOC
                val arr = PhpArray()
                row.forEach { (k, v) -> arr.set(k, v) }
                arr
            }
            else -> { // FETCH_BOTH
                val arr = PhpArray()
                var idx = 0
                row.forEach { (k, v) ->
                    arr.set(k, v)
                    arr.set(idx.toString(), v)
                    idx++
                }
                arr
            }
        }
    }

    private fun executeRawQueryWithTypedArgs(
        db: SQLiteDatabase,
        sql: String,
        args: List<PhpValue?>,
    ): Cursor {
        return db.rawQueryWithFactory(
            { _, masterQuery, editTable, query ->
                args.forEachIndexed { index, value ->
                    val bindIdx = index + 1
                    when (value) {
                        null, PhpNull -> query.bindNull(bindIdx)
                        is PhpInt -> query.bindLong(bindIdx, value.value)
                        is PhpBool -> query.bindLong(bindIdx, if (value.value) 1L else 0L)
                        is PhpFloat -> query.bindDouble(bindIdx, value.value)
                        else -> query.bindString(bindIdx, value.toPhpString())
                    }
                }
                android.database.sqlite.SQLiteCursor(masterQuery, editTable, query)
            },
            sql,
            null,
            "",
        )
    }

    private fun readCursorValue(c: Cursor, idx: Int): PhpValue {
        return when (c.getType(idx)) {
            Cursor.FIELD_TYPE_NULL -> PhpNull
            Cursor.FIELD_TYPE_INTEGER -> PhpInt(c.getLong(idx))
            Cursor.FIELD_TYPE_FLOAT -> PhpFloat(c.getDouble(idx))
            Cursor.FIELD_TYPE_BLOB -> PhpString(String(c.getBlob(idx)))
            else -> PhpString(c.getString(idx) ?: "")
        }
    }

    private fun rewriteNamedParameters(
        rawSql: String,
        params: Map<String, PhpValue>,
    ): Pair<String, List<PhpValue?>> {
        val out = StringBuilder()
        val ordered = mutableListOf<PhpValue?>()
        var posIdx = 1
        var i = 0
        var inSingle = false
        var inDouble = false

        while (i < rawSql.length) {
            val ch = rawSql[i]
            if (ch == '\'' && !inDouble) {
                inSingle = !inSingle
                out.append(ch); i++; continue
            }
            if (ch == '"' && !inSingle) {
                inDouble = !inDouble
                out.append(ch); i++; continue
            }
            if (!inSingle && !inDouble) {
                if (ch == '?') {
                    out.append('?')
                    ordered += params[posIdx.toString()]
                    posIdx++
                    i++
                    continue
                }
                if (ch == ':' && i + 1 < rawSql.length && (rawSql[i + 1].isLetter() || rawSql[i + 1] == '_')) {
                    var j = i + 1
                    while (j < rawSql.length && (rawSql[j].isLetterOrDigit() || rawSql[j] == '_')) j++
                    val nameWithColon = rawSql.substring(i, j)
                    val nameWithout = rawSql.substring(i + 1, j)
                    out.append('?')
                    ordered += params[nameWithColon] ?: params[nameWithout]
                    i = j
                    continue
                }
            }
            out.append(ch)
            i++
        }
        return out.toString() to ordered
    }
}

object PhpPdoBridge {

    fun openPdo(
        dsn: String,
        projectRoot: File,
        onSqlLog: (String) -> Unit,
        file: String,
        line: Int,
    ): PhpObject {
        val db = openDatabaseFromDsn(dsn, projectRoot, file, line)
        val handle = NativePdoHandle(db = db, onSqlLog = onSqlLog)
        return PhpObject("PDO", nativeTag = handle)
    }

    fun openSqlite3(
        path: String,
        projectRoot: File,
        onSqlLog: (String) -> Unit,
        file: String,
        line: Int,
    ): PhpObject {
        val db = openDatabaseFromDsn("sqlite:$path", projectRoot, file, line)
        val handle = NativePdoHandle(db = db, onSqlLog = onSqlLog)
        return PhpObject("SQLite3", nativeTag = handle)
    }

    private fun openDatabaseFromDsn(dsn: String, projectRoot: File, file: String, line: Int): SQLiteDatabase {
        if (!dsn.startsWith("sqlite:", ignoreCase = true)) {
            throw PhpRuntimeException(
                "يدعم المحرك المحلي sqlite: فقط في PDO (تم تمرير: $dsn). لتشغيل قواعد MySQL استخدم وضع الخادم الخارجي XAMPP/VPS.",
                file,
                line,
            )
        }
        val pathPart = dsn.substringAfter("sqlite:").trim()
        if (pathPart == ":memory:" || pathPart.isBlank()) {
            return SQLiteDatabase.create(null)
        }
        val target = resolveSafeDbFile(projectRoot, pathPart, file, line)
        target.parentFile?.mkdirs()
        return SQLiteDatabase.openOrCreateDatabase(target, null)
    }

    private fun resolveSafeDbFile(projectRoot: File, rawPath: String, file: String, line: Int): File {
        val baseCanonical = projectRoot.canonicalFile
        val candidate = File(rawPath)
        val resolved = if (candidate.isAbsolute) candidate.canonicalFile else File(baseCanonical, rawPath).canonicalFile
        if (!resolved.path.startsWith(baseCanonical.path)) {
            throw PhpRuntimeException("مسار قاعدة البيانات خارج مجلد المشروع غير مسموح: $rawPath", file, line)
        }
        return resolved
    }

    fun callPdoMethod(
        obj: PhpObject,
        methodName: String,
        args: List<PhpValue>,
        file: String,
        line: Int,
    ): PhpValue {
        val handle = obj.nativeTag as? NativePdoHandle
            ?: throw PhpRuntimeException("Invalid PDO instance", file, line)
        return when (methodName.lowercase()) {
            "setattribute" -> {
                val attr = args.getOrNull(0)?.toInt()?.toInt() ?: 0
                val v = args.getOrNull(1)?.toInt()?.toInt() ?: 0
                if (attr == 3) handle.errorMode = v
                if (attr == 19) handle.defaultFetchMode = v
                PhpBool(true)
            }
            "exec" -> {
                val sql = args.getOrNull(0)?.toPhpString() ?: ""
                val stmt = NativePdoStatement(handle, sql)
                stmt.execute(null, file, line)
                PhpInt(stmt.rowCount())
            }
            "prepare" -> {
                val sql = args.getOrNull(0)?.toPhpString() ?: ""
                val nativeStmt = NativePdoStatement(handle, sql)
                PhpObject("PDOStatement", nativeTag = nativeStmt)
            }
            "query" -> {
                val sql = args.getOrNull(0)?.toPhpString() ?: ""
                val nativeStmt = NativePdoStatement(handle, sql)
                nativeStmt.execute(null, file, line)
                PhpObject("PDOStatement", nativeTag = nativeStmt)
            }
            "lastinsertid" -> {
                handle.db.rawQuery("SELECT last_insert_rowid()", null).use { c ->
                    if (c.moveToFirst()) PhpString(c.getLong(0).toString()) else PhpString("0")
                }
            }
            "begintransaction" -> { handle.db.beginTransaction(); PhpBool(true) }
            "commit" -> { handle.db.setTransactionSuccessful(); handle.db.endTransaction(); PhpBool(true) }
            "rollback" -> { if (handle.db.inTransaction()) handle.db.endTransaction(); PhpBool(true) }
            "intransaction" -> PhpBool(handle.db.inTransaction())
            "errorinfo" -> PhpArray(mapOf("0" to PhpString("00000"), "2" to PhpString(handle.lastError)))
            "close" -> { handle.db.close(); PhpBool(true) }
            else -> throw PhpRuntimeException("Call to undefined method PDO::$methodName()", file, line)
        }
    }

    fun callStatementMethod(
        obj: PhpObject,
        methodName: String,
        args: List<PhpValue>,
        file: String,
        line: Int,
    ): PhpValue {
        val stmt = obj.nativeTag as? NativePdoStatement
            ?: throw PhpRuntimeException("Invalid PDOStatement instance", file, line)
        return when (methodName.lowercase()) {
            "bindvalue", "bindparam" -> {
                val p = args.getOrNull(0) ?: PhpInt(1)
                val v = args.getOrNull(1) ?: PhpNull
                stmt.bind(p, v)
                PhpBool(true)
            }
            "execute" -> {
                val arr = args.getOrNull(0) as? PhpArray
                PhpBool(stmt.execute(arr, file, line))
            }
            "fetch" -> {
                val mode = args.getOrNull(0)?.toInt()?.toInt() ?: stmt.handle.defaultFetchMode
                stmt.fetch(mode)
            }
            "fetchall" -> {
                val mode = args.getOrNull(0)?.toInt()?.toInt() ?: stmt.handle.defaultFetchMode
                stmt.fetchAll(mode)
            }
            "fetchcolumn" -> {
                val col = args.getOrNull(0)?.toInt()?.toInt() ?: 0
                stmt.fetchColumn(col)
            }
            "rowcount" -> PhpInt(stmt.rowCount())
            "columncount" -> PhpInt(stmt.columnCount().toLong())
            else -> throw PhpRuntimeException("Call to undefined method PDOStatement::$methodName()", file, line)
        }
    }
}
