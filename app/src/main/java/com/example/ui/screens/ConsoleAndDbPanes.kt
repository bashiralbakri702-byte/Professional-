package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.LogLevel
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectRunMode
import com.example.data.local.RemoteServerProfileEntity
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.theme.LogErrorContainer
import com.example.ui.theme.LogSuccess
import com.example.ui.theme.LogWarning
import com.example.ui.theme.PhpIndigo
import com.example.ui.theme.ServerCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConsolePane(
    logs: List<ExecutionLogEntity>,
    onClearLogs: () -> Unit,
    onJumpToFileLine: (String, Int) -> Unit,
) {
    var filter by remember { mutableStateOf<LogLevel?>(null) }
    val filtered = remember(logs, filter) {
        if (filter == null) logs
        else logs.filter {
            it.level == filter?.name ||
                (filter == LogLevel.PHP_ERROR && it.level == LogLevel.PHP_WARNING.name)
        }
    }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IdeBackground),
    ) {
        Surface(color = IdeSurface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = filter == null,
                            onClick = { filter = null },
                            label = { Text("الكل (${logs.size})", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter == LogLevel.PHP_ERROR,
                            onClick = { filter = LogLevel.PHP_ERROR },
                            label = { Text("أخطاء PHP", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter == LogLevel.HTTP,
                            onClick = { filter = LogLevel.HTTP },
                            label = { Text("HTTP", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter == LogLevel.SQL,
                            onClick = { filter = LogLevel.SQL },
                            label = { Text("SQLite", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                IconButton(onClick = onClearLogs, modifier = Modifier.testTag("clear_logs_btn")) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "مسح السجل", tint = IdeTextSecondary)
                }
            }
        }
        HorizontalDivider(color = IdeOutline)

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Icon(Icons.Default.ClearAll, contentDescription = null, tint = IdeTextMuted, modifier = Modifier.size(32.dp))
                    Text("وحدة السجل فارغة", style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                    Text(
                        "شغّل المشروع لعرض طلبات HTTP وأخطاء PHP واستعلامات SQLite فورياً",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.id }) { log ->
                    val isErr = log.level == LogLevel.PHP_ERROR.name
                    val isWarn = log.level == LogLevel.PHP_WARNING.name
                    val isSql = log.level == LogLevel.SQL.name
                    val accent = when {
                        isErr -> LogError
                        isWarn -> LogWarning
                        isSql -> ServerCyan
                        log.statusCode in 400..599 -> LogError
                        log.statusCode in 200..399 -> LogSuccess
                        else -> PhpIndigo
                    }
                    val canJump = log.filePath != null && log.lineNumber != null

                    Surface(
                        color = if (isErr) LogErrorContainer.copy(alpha = 0.4f) else IdeSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isErr) LogError.copy(alpha = 0.45f) else IdeOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = canJump) {
                                if (log.filePath != null && log.lineNumber != null) {
                                    onJumpToFileLine(log.filePath, log.lineNumber)
                                }
                            },
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(64.dp)
                                        .background(accent),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            color = accent.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(4.dp),
                                        ) {
                                            Text(
                                                text = log.level,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                        Text(
                                            text = timeFmt.format(Date(log.timestamp)),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.5.sp,
                                            color = IdeTextMuted,
                                        )
                                    }
                                    Text(
                                        text = log.message,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = IdeTextPrimary,
                                    )
                                    if (canJump) {
                                        Text(
                                            text = "→ ${log.filePath}:${log.lineNumber}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ServerCyan,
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

@Composable
fun ProjectSettingsPane(
    project: PhpProjectEntity,
    remoteProfiles: List<RemoteServerProfileEntity>,
    onSaveSettings: (String, String, Int, Boolean, ProjectRunMode, String?) -> Unit,
    onExportZip: () -> Unit,
    onOpenRemoteManager: () -> Unit,
) {
    var name by remember(project.id) { mutableStateOf(project.name) }
    var entryFile by remember(project.id) { mutableStateOf(project.entryFile) }
    var portStr by remember(project.id) { mutableStateOf(project.port.toString()) }
    var displayErrors by remember(project.id) { mutableStateOf(project.displayErrors) }
    var runMode by remember(project.id) {
        mutableStateOf(
            runCatching { ProjectRunMode.valueOf(project.runMode) }.getOrDefault(ProjectRunMode.LOCAL_ENGINE),
        )
    }
    var selectedRemoteId by remember(project.id) { mutableStateOf(project.remoteProfileId) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IdeBackground),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("إعدادات المشروع والخادم", style = MaterialTheme.typography.titleMedium, color = IdeTextPrimary)

            // Section 1: Project Identity & Entry Point
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, IdeOutline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("التكوين الأساسي", style = MaterialTheme.typography.labelMedium, color = ServerCyan)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المشروع") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = entryFile,
                            onValueChange = { entryFile = it },
                            label = { Text("Entry File (e.g. index.php or index.html)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = portStr,
                            onValueChange = { portStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Local HTTP Port") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("عرض أخطاء PHP في المعاينة", style = MaterialTheme.typography.bodyMedium, color = IdeTextPrimary)
                            Text("تفعيل display_errors أثناء التطوير", style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                        }
                        Switch(checked = displayErrors, onCheckedChange = { displayErrors = it })
                    }
                }
            }

            // Section 2: Execution Target
            Surface(
                color = IdeSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, IdeOutline),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("بيئة التشغيل", style = MaterialTheme.typography.labelMedium, color = ServerCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = runMode == ProjectRunMode.LOCAL_ENGINE,
                            onClick = { runMode = ProjectRunMode.LOCAL_ENGINE },
                            label = { Text("محرك PHP المحلي") },
                        )
                        FilterChip(
                            selected = runMode == ProjectRunMode.REMOTE_SERVER,
                            onClick = { runMode = ProjectRunMode.REMOTE_SERVER },
                            label = { Text("خادم XAMPP / VPS") },
                        )
                    }

                    if (runMode == ProjectRunMode.REMOTE_SERVER) {
                        if (remoteProfiles.isEmpty()) {
                            OutlinedButton(
                                onClick = onOpenRemoteManager,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("إضافة خادم XAMPP أو VPS أولاً")
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                remoteProfiles.forEach { profile ->
                                    FilterChip(
                                        selected = selectedRemoteId == profile.id,
                                        onClick = { selectedRemoteId = profile.id },
                                        label = { Text("${profile.name} (${profile.baseUrl})") },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSaveSettings(
                        name,
                        entryFile,
                        portStr.toIntOrNull() ?: 8080,
                        displayErrors,
                        runMode,
                        selectedRemoteId,
                    )
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_project_settings_btn"),
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("حفظ الإعدادات وتطبيقها", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = onExportZip,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, IdeOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_zip_settings_btn"),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = ServerCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تصدير المشروع كملف ZIP", color = IdeTextPrimary)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
