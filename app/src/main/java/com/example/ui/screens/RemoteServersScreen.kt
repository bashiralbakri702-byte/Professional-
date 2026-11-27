package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RemoteServerProfileEntity
import com.example.data.local.RemoteServerType
import com.example.data.repository.RemoteProbeResult
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.theme.PhpIndigo
import com.example.ui.theme.ServerCyan
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteServersScreen(
    viewModel: PhpStudioViewModel,
    profiles: List<RemoteServerProfileEntity>,
    probeResult: Pair<String, RemoteProbeResult>?,
    onBack: () -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = IdeBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = IdeSurface,
                        titleContentColor = IdeTextPrimary,
                    ),
                    title = {
                        Column {
                            Text("الخوادم الخارجية (XAMPP / VPS)", style = MaterialTheme.typography.titleMedium)
                            Text("ربط واختبار خوادم PHP البعيدة والشبكة المحلية", style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("remote_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = IdeTextPrimary)
                        }
                    },
                )
                HorizontalDivider(color = IdeOutline)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = PhpIndigo,
                contentColor = Color.White,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_remote_server_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة خادم")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Surface(
                        color = IdeSurface,
                        border = BorderStroke(1.dp, IdeOutline),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "تكامل XAMPP وVPS",
                                style = MaterialTheme.typography.titleSmall,
                                color = ServerCyan,
                            )
                            Text(
                                text = "اربط خادم XAMPP على شبكتك المحلية (مثل http://192.168.1.15/app) أو خادم VPS بعيد لاختبار زمن الاستجابة ومعاينة المشاريع الثقيلة مباشرة من إعدادات المشروع.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                }

                if (profiles.isEmpty()) {
                    item {
                        Surface(
                            color = IdeSurface,
                            border = BorderStroke(1.dp, IdeOutline),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = PhpIndigo,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text("لا توجد خوادم خارجية مضافة بعد", style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                Button(
                                    onClick = { showAddDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text("إضافة خادم XAMPP أو VPS")
                                }
                            }
                        }
                    }
                } else {
                    items(profiles, key = { it.id }) { profile ->
                        val liveProbe = if (probeResult?.first == profile.id) probeResult.second else null
                        Surface(
                            color = IdeSurface,
                            border = BorderStroke(1.dp, IdeOutline),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(profile.name, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                            Surface(
                                                color = IdeSurfaceElevated,
                                                shape = RoundedCornerShape(4.dp),
                                                border = BorderStroke(1.dp, IdeOutline),
                                            ) {
                                                Text(
                                                    text = profile.serverType,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ServerCyan,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = profile.baseUrl,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.5.sp,
                                                color = IdeTextSecondary,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteRemoteServerProfile(profile.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الخادم", tint = LogError)
                                    }
                                }

                                val statusText = liveProbe?.statusLine ?: profile.lastStatus
                                if (statusText.isNotBlank()) {
                                    val ok = liveProbe?.success ?: !statusText.startsWith("فشل")
                                    Surface(
                                        color = (if (ok) ServerEmerald else LogError).copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, (if (ok) ServerEmerald else LogError).copy(alpha = 0.35f)),
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(statusText)
                                                liveProbe?.serverHeader?.let { append(" • $it") }
                                                liveProbe?.poweredBy?.let { append(" • $it") }
                                            },
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            color = if (ok) ServerEmerald else LogError,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { viewModel.testRemoteServer(profile) },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, IdeOutline),
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                ) {
                                    Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = ServerCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("اختبار الاتصال وزمن الاستجابة", color = IdeTextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("XAMPP المحلي") }
        var baseUrl by remember { mutableStateOf("http://192.168.1.10/myproject") }
        var type by remember { mutableStateOf(RemoteServerType.XAMPP) }
        var authHeader by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = IdeSurface,
            shape = RoundedCornerShape(12.dp),
            title = { Text("إضافة خادم خارجي", color = IdeTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RemoteServerType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.name) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الخادم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = authHeader,
                            onValueChange = { authHeader = it },
                            label = { Text("Authorization Header (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveRemoteServerProfile(null, name, baseUrl, type, authHeader)
                        showAddDialog = false
                    },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") }
            },
        )
    }
}
