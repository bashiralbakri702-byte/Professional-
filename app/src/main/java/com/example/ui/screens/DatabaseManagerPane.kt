package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.CodeEditorView
import com.example.ui.editor.CodeLanguage
import com.example.ui.sqlite.PdoQueryTemplate
import com.example.ui.sqlite.SqliteColumnInfo
import com.example.ui.sqlite.SqliteTableInfo
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceBright
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import com.example.ui.theme.PhpIndigo
import com.example.ui.theme.ServerCyan
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceUiState
import java.io.File

private enum class QueryRunnerMode {
    PHP_PDO,
    DIRECT_SQL,
}

@Composable
fun DatabasePane(
    viewModel: PhpStudioViewModel,
    state: WorkspaceUiState,
) {
    val clipboard = LocalClipboardManager.current
    var runnerMode by remember { mutableStateOf(QueryRunnerMode.PHP_PDO) }
    var showCreateDbDialog by remember { mutableStateOf(false) }
    var showCreateTableDialog by remember { mutableStateOf(false) }
    var showInsertRowTable by remember { mutableStateOf<SqliteTableInfo?>(null) }
    var tableToDrop by remember { mutableStateOf<String?>(null) }
    var confirmDeleteDb by remember { mutableStateOf(false) }

    val selectedTable = remember(state.sqliteTables, state.selectedSqliteTable) {
        state.sqliteTables.firstOrNull { it.name == state.selectedSqliteTable }
    }

    // Synced TextFieldValues for syntax-highlighted SQL and PHP PDO editors
    var sqlTfv by remember(state.selectedSqliteFile) { mutableStateOf(TextFieldValue(state.sqlInput)) }
    LaunchedEffect(state.sqlInput) {
        if (sqlTfv.text != state.sqlInput) {
            sqlTfv = TextFieldValue(state.sqlInput, TextRange(state.sqlInput.length))
        }
    }

    var pdoTfv by remember(state.selectedSqliteFile) { mutableStateOf(TextFieldValue(state.pdoCodeInput)) }
    LaunchedEffect(state.pdoCodeInput) {
        if (pdoTfv.text != state.pdoCodeInput) {
            pdoTfv = TextFieldValue(state.pdoCodeInput, TextRange(state.pdoCodeInput.length))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IdeBackground)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("إدارة قواعد بيانات SQLite و PDO", style = MaterialTheme.typography.titleMedium)
                Text(
                    "عرض الجداول، البنية، وتنفيذ استعلامات PDO مباشرة",
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalButton(
                    onClick = { showCreateDbDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("create_sqlite_db_btn"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("قاعدة جديدة", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(
                    onClick = { viewModel.refreshSqliteFiles() },
                    modifier = Modifier.testTag("refresh_sqlite_btn"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "تحديث قواعد البيانات", tint = ServerCyan)
                }
            }
        }

        if (state.sqliteFiles.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = IdeSurface),
                border = BorderStroke(1.dp, IdeOutline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = PhpIndigo, modifier = Modifier.size(32.dp))
                    Text("لا توجد قواعد بيانات SQLite في المشروع حالياً", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "أنشئ قاعدة بيانات جديدة الآن أو شغّل مشروع PHP يستخدم new PDO('sqlite:' . __DIR__ . '/data.db') لتظهر هنا تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                    Button(
                        onClick = { showCreateDbDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("empty_create_db_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إنشاء قاعدة بيانات SQLite جديدة")
                    }
                }
            }
        } else {
            // Database Selector + Actions Card
            Card(
                colors = CardDefaults.cardColors(containerColor = IdeSurface),
                border = BorderStroke(1.dp, IdeOutline),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.sqliteFiles) { dbPath ->
                            val sizeKb = remember(state.project?.rootPath, dbPath) {
                                val f = state.project?.rootPath?.let { File(it, dbPath) }
                                val bytes = f?.length() ?: 0L
                                if (bytes < 1024) "${bytes}B" else "${bytes / 1024}KB"
                            }
                            FilterChip(
                                selected = state.selectedSqliteFile == dbPath,
                                onClick = { viewModel.selectSqliteFile(dbPath) },
                                leadingIcon = {
                                    Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text("$dbPath ($sizeKb)", fontFamily = JetBrainsMonoFamily)
                                    }
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.generatePdoConnectionFile() },
                            modifier = Modifier.weight(1f).testTag("generate_pdo_file_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("توليد ملف اتصال PDO", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { confirmDeleteDb = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LogError),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف القاعدة", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Tables & Schema Section
            Card(
                colors = CardDefaults.cardColors(containerColor = IdeSurface),
                border = BorderStroke(1.dp, IdeOutline),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "جداول القاعدة (${state.sqliteTables.size})",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(
                            onClick = { showCreateTableDialog = true },
                            modifier = Modifier.testTag("create_table_btn"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("جدول جديد")
                        }
                    }

                    if (state.sqliteTables.isEmpty()) {
                        Text(
                            "لا توجد جداول داخل هذه القاعدة بعد. أنشئ جدولاً جديداً أو نفّذ CREATE TABLE عبر PDO.",
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.sqliteTables, key = { it.name }) { table ->
                                val isSel = table.name == state.selectedSqliteTable
                                Surface(
                                    onClick = { viewModel.selectSqliteTable(table.name) },
                                    color = if (isSel) IdeSurfaceBright else IdeSurfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isSel) ServerCyan else IdeOutline),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.TableChart,
                                            contentDescription = null,
                                            tint = if (isSel) ServerCyan else ServerEmerald,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                "${table.name} (${table.rowCount})",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Selected Table Schema & Quick Actions
                        selectedTable?.let { tbl ->
                            HorizontalDivider(color = IdeOutline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = "Schema: ${tbl.name} (${tbl.columns.size} cols)",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ServerCyan,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { showInsertRowTable = tbl },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("insert_row_btn"),
                                    ) {
                                        Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("إضافة صف", style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = { tableToDrop = tbl.name },
                                        colors = ButtonDefaults.textButtonColors(contentColor = LogError),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text("حذف الجدول", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(tbl.columns, key = { it.name }) { col ->
                                    Surface(
                                        color = IdeBackground,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, IdeOutline),
                                    ) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                if (col.isPrimaryKey) {
                                                    Icon(
                                                        Icons.Default.Key,
                                                        contentDescription = "Primary Key",
                                                        tint = LogWarning,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                                Text(
                                                    text = col.name,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = IdeTextPrimary,
                                                )
                                                Text(
                                                    text = col.type,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PhpIndigo,
                                                )
                                                if (col.notNull && !col.isPrimaryKey) {
                                                    Text(
                                                        text = "NN",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = IdeTextMuted,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive PDO & SQL Query Studio Card
            Card(
                colors = CardDefaults.cardColors(containerColor = IdeSurface),
                border = BorderStroke(1.dp, IdeOutline),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = runnerMode == QueryRunnerMode.PHP_PDO,
                            onClick = { runnerMode = QueryRunnerMode.PHP_PDO },
                            label = { Text("استعلامات PDO (PHP)") },
                            modifier = Modifier.testTag("mode_php_pdo_chip"),
                        )
                        FilterChip(
                            selected = runnerMode == QueryRunnerMode.DIRECT_SQL,
                            onClick = { runnerMode = QueryRunnerMode.DIRECT_SQL },
                            label = { Text("SQL مباشر") },
                            modifier = Modifier.testTag("mode_direct_sql_chip"),
                        )
                    }

                    // Basic Query Templates Strip
                    Text(
                        text = "قوالب استعلامات أساسية (تتكيف مع الجدول المحدد):",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PdoQueryTemplate.entries) { tmpl ->
                            Surface(
                                onClick = { viewModel.applyPdoTemplate(tmpl) },
                                color = IdeSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, IdeOutline),
                            ) {
                                Text(
                                    text = tmpl.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ServerCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    if (runnerMode == QueryRunnerMode.PHP_PDO) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, IdeOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp),
                        ) {
                            CodeEditorView(
                                value = pdoTfv,
                                onValueChange = { next ->
                                    pdoTfv = next
                                    viewModel.onPdoCodeInputChange(next.text)
                                },
                                language = CodeLanguage.PHP,
                                config = CodeEditorConfig(
                                    fontSizeSp = 12.5f,
                                    wordWrap = true,
                                    showStatusBar = false,
                                ),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { viewModel.runPhpPdoQuery() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PhpIndigo,
                                    contentColor = Color(0xFF0A0D1C),
                                ),
                                modifier = Modifier.weight(1f).testTag("run_pdo_btn"),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تشغيل عبر PHP PDO", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(pdoTfv.text))
                                },
                                modifier = Modifier.testTag("copy_pdo_btn"),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "نسخ كود PDO", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, IdeOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                        ) {
                            CodeEditorView(
                                value = sqlTfv,
                                onValueChange = { next ->
                                    sqlTfv = next
                                    viewModel.onSqlInputChange(next.text)
                                },
                                language = CodeLanguage.SQL,
                                config = CodeEditorConfig(
                                    fontSizeSp = 12.5f,
                                    wordWrap = true,
                                    showStatusBar = false,
                                ),
                            )
                        }

                        Button(
                            onClick = { viewModel.runSqliteQuery() },
                            modifier = Modifier.fillMaxWidth().testTag("run_sql_btn"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تنفيذ استعلام SQL")
                        }
                    }
                }
            }

            // Query Results Display
            state.sqlResult?.let { res ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = IdeSurface),
                    border = BorderStroke(1.dp, if (res.isError) LogError.copy(alpha = 0.6f) else ServerEmerald.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = res.message,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (res.isError) LogError else ServerEmerald,
                        )

                        res.rawPdoOutput?.let { output ->
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Surface(
                                    color = IdeBackground,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, IdeOutline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    Text(
                                        text = output,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = IdeTextPrimary,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }

                        if (res.columns.isNotEmpty()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Surface(
                                    color = IdeBackground,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, IdeOutline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .background(IdeSurfaceElevated)
                                                .padding(vertical = 6.dp),
                                        ) {
                                            res.columns.forEach { col ->
                                                Text(
                                                    text = col,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ServerCyan,
                                                    modifier = Modifier.width(136.dp).padding(horizontal = 8.dp),
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = IdeOutline)
                                        if (res.rows.isEmpty()) {
                                            Text(
                                                text = "(لا توجد صفوف)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = IdeTextMuted,
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        } else {
                                            res.rows.forEach { row ->
                                                Row(modifier = Modifier.padding(vertical = 6.dp)) {
                                                    row.forEach { cell ->
                                                        Text(
                                                            text = cell,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = IdeTextPrimary,
                                                            modifier = Modifier.width(136.dp).padding(horizontal = 8.dp),
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = IdeOutline.copy(alpha = 0.4f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    // Create Database Dialog
    if (showCreateDbDialog) {
        var dbName by remember { mutableStateOf("database.db") }
        var createSampleTable by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCreateDbDialog = false },
            containerColor = IdeSurface,
            title = { Text("إنشاء قاعدة بيانات SQLite") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = dbName,
                            onValueChange = { dbName = it },
                            label = { Text("Database file (e.g. app.db)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createSampleTable, onCheckedChange = { createSampleTable = it })
                        Text("إنشاء جدول مبدئي (items)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createNewSqliteDatabase(dbName, createSampleTable)
                        showCreateDbDialog = false
                    },
                ) {
                    Text("إنشاء")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDbDialog = false }) { Text("إلغاء") }
            },
        )
    }

    // Create Table Dialog
    if (showCreateTableDialog) {
        var tableName by remember { mutableStateOf("users") }
        val columns = remember {
            mutableStateListOf(
                SqliteColumnInfo("id", "INTEGER", notNull = true, isPrimaryKey = true),
                SqliteColumnInfo("name", "TEXT", notNull = true, isPrimaryKey = false),
                SqliteColumnInfo("email", "TEXT", notNull = false, isPrimaryKey = false),
            )
        }
        AlertDialog(
            onDismissRequest = { showCreateTableDialog = false },
            containerColor = IdeSurface,
            title = { Text("إنشاء جدول جديد") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = tableName,
                            onValueChange = { tableName = it },
                            label = { Text("Table name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text("الأعمدة:", style = MaterialTheme.typography.titleSmall)
                    columns.forEachIndexed { idx, col ->
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = col.name,
                                    onValueChange = { columns[idx] = col.copy(name = it) },
                                    label = { Text("Col") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        val nextType = when (col.type) {
                                            "INTEGER" -> "TEXT"
                                            "TEXT" -> "REAL"
                                            else -> "INTEGER"
                                        }
                                        columns[idx] = col.copy(type = nextType)
                                    },
                                    label = { Text(col.type, fontFamily = JetBrainsMonoFamily) },
                                )
                                if (columns.size > 1) {
                                    IconButton(
                                        onClick = { columns.removeAt(idx) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف العمود", tint = LogError)
                                    }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            columns.add(SqliteColumnInfo("col_${columns.size + 1}", "TEXT", notNull = false, isPrimaryKey = false))
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة عمود")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createSqliteTable(tableName, columns.toList())
                        showCreateTableDialog = false
                    },
                ) {
                    Text("إنشاء الجدول")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateTableDialog = false }) { Text("إلغاء") }
            },
        )
    }

    // Insert Row Dialog
    showInsertRowTable?.let { tbl ->
        val editableCols = remember(tbl) { tbl.columns.filterNot { it.isPrimaryKey } }
        val fieldValues = remember(tbl) {
            mutableStateOf(editableCols.associate { it.name to "" })
        }
        AlertDialog(
            onDismissRequest = { showInsertRowTable = null },
            containerColor = IdeSurface,
            title = { Text("إضافة صف إلى ${tbl.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    editableCols.forEach { col ->
                        OutlinedTextField(
                            value = fieldValues.value[col.name].orEmpty(),
                            onValueChange = { v ->
                                fieldValues.value = fieldValues.value + (col.name to v)
                            },
                            label = { Text("${col.name} (${col.type})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.insertSqliteRow(tbl.name, fieldValues.value)
                        showInsertRowTable = null
                    },
                ) {
                    Text("إدراج")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInsertRowTable = null }) { Text("إلغاء") }
            },
        )
    }

    // Drop Table Confirmation
    tableToDrop?.let { tblName ->
        AlertDialog(
            onDismissRequest = { tableToDrop = null },
            containerColor = IdeSurface,
            title = { Text("حذف الجدول") },
            text = { Text("هل تريد حذف الجدول '$tblName' وجميع بياناته نهائياً؟") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = LogError),
                    onClick = {
                        viewModel.dropSqliteTable(tblName)
                        tableToDrop = null
                    },
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { tableToDrop = null }) { Text("إلغاء") }
            },
        )
    }

    // Delete Database Confirmation
    if (confirmDeleteDb && state.selectedSqliteFile != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDb = false },
            containerColor = IdeSurface,
            title = { Text("حذف قاعدة البيانات") },
            text = { Text("هل تريد حذف الملف '${state.selectedSqliteFile}' من المشروع نهائياً؟") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = LogError),
                    onClick = {
                        viewModel.deleteSelectedSqliteDatabase()
                        confirmDeleteDb = false
                    },
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDb = false }) { Text("إلغاء") }
            },
        )
    }
}
