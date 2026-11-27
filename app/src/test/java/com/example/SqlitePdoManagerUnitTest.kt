package com.example

import com.example.ui.sqlite.PdoQueryTemplate
import com.example.ui.sqlite.SqliteColumnInfo
import com.example.ui.sqlite.SqliteInspectorHelper
import com.example.ui.sqlite.SqliteTableInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SqlitePdoManagerUnitTest {

    @Test
    fun validatesSqliteIdentifiersSafely() {
        assertTrue(SqliteInspectorHelper.isValidIdentifier("users"))
        assertTrue(SqliteInspectorHelper.isValidIdentifier("order_items_2"))
        assertFalse(SqliteInspectorHelper.isValidIdentifier("users; DROP TABLE x"))
        assertFalse(SqliteInspectorHelper.isValidIdentifier("123table"))
        assertFalse(SqliteInspectorHelper.isValidIdentifier(""))
    }

    @Test
    fun generatesTailoredPdoPhpSnippetsForTableSchema() {
        val table = SqliteTableInfo(
            name = "products",
            rowCount = 5,
            columns = listOf(
                SqliteColumnInfo("id", "INTEGER", notNull = true, isPrimaryKey = true),
                SqliteColumnInfo("title", "TEXT", notNull = true, isPrimaryKey = false),
                SqliteColumnInfo("price", "REAL", notNull = false, isPrimaryKey = false),
            ),
        )

        val selectCode = SqliteInspectorHelper.buildPdoPhpCode("shop.db", PdoQueryTemplate.SELECT, table)
        assertTrue(selectCode.contains("new PDO('sqlite:' . __DIR__ . '/shop.db')"))
        assertTrue(selectCode.contains("FROM \"products\""))
        assertTrue(selectCode.contains("PDO::FETCH_ASSOC"))

        val insertCode = SqliteInspectorHelper.buildPdoPhpCode("shop.db", PdoQueryTemplate.INSERT, table)
        assertTrue(insertCode.contains("prepare('INSERT INTO \"products\" (title, price) VALUES (:title, :price)')"))
        assertTrue(insertCode.contains("lastInsertId()"))

        val updateCode = SqliteInspectorHelper.buildPdoPhpCode("shop.db", PdoQueryTemplate.UPDATE, table)
        assertTrue(updateCode.contains("UPDATE \"products\" SET title = :val WHERE id = :id"))

        val deleteCode = SqliteInspectorHelper.buildPdoPhpCode("shop.db", PdoQueryTemplate.DELETE, table)
        assertTrue(deleteCode.contains("DELETE FROM \"products\" WHERE id = :id"))
    }
}
