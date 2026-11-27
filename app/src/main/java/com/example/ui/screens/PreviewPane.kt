package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.IdeBackground
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurface
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PhpIndigo
import com.example.ui.theme.ServerCyan
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.WorkspaceUiState

private enum class PreviewViewportMode(val label: String) {
    MOBILE("Mobile"),
    TABLET("Tablet"),
    DESKTOP("Desktop"),
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewPane(
    state: WorkspaceUiState,
    onNavigateUrl: (String) -> Unit,
    onReload: () -> Unit,
    onStartServer: () -> Unit,
) {
    val context = LocalContext.current
    var urlBarText by remember(state.previewUrl) { mutableStateOf(state.previewUrl) }
    var progress by remember { mutableIntStateOf(100) }
    var viewportMode by remember { mutableStateOf(PreviewViewportMode.MOBILE) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(state.previewUrl, state.previewReloadNonce) {
        val target = state.previewUrl
        if (target.isNotBlank()) {
            urlBarText = target
            webViewRef?.loadUrl(target)
        }
    }

    fun applyViewport(mode: PreviewViewportMode) {
        viewportMode = mode
        val wide = mode != PreviewViewportMode.MOBILE
        webViewRef?.apply {
            settings.useWideViewPort = wide
            settings.loadWithOverviewMode = wide
            settings.userAgentString = when (mode) {
                PreviewViewportMode.DESKTOP ->
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                PreviewViewportMode.TABLET ->
                    "Mozilla/5.0 (Linux; Android 14; Pixel Tablet) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                PreviewViewportMode.MOBILE -> null
            }
            reload()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IdeBackground),
    ) {
        // Carbon Precision DevTools Browser Toolbar
        Surface(color = IdeSurface) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع بالمتصفح",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "تقدم بالمتصفح",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() ?: onReload() },
                        modifier = Modifier.size(36.dp).testTag("preview_refresh_btn"),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "تحديث المعاينة",
                            tint = ServerCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    // Localhost URL Bar (LTR)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Surface(
                            color = IdeBackground,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, IdeOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (state.previewUrl.isNotBlank()) ServerEmerald else IdeTextMuted),
                                )
                                BasicTextField(
                                    value = urlBarText,
                                    onValueChange = { urlBarText = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.5.sp,
                                        color = IdeTextPrimary,
                                    ),
                                    cursorBrush = SolidColor(ServerCyan),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = { onNavigateUrl(urlBarText.trim()) },
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val next = when (viewportMode) {
                                PreviewViewportMode.MOBILE -> PreviewViewportMode.TABLET
                                PreviewViewportMode.TABLET -> PreviewViewportMode.DESKTOP
                                PreviewViewportMode.DESKTOP -> PreviewViewportMode.MOBILE
                            }
                            applyViewport(next)
                        },
                        modifier = Modifier.size(36.dp).testTag("preview_viewport_btn"),
                    ) {
                        Icon(
                            imageVector = when (viewportMode) {
                                PreviewViewportMode.MOBILE -> Icons.Default.PhoneAndroid
                                PreviewViewportMode.TABLET -> Icons.Default.TabletMac
                                PreviewViewportMode.DESKTOP -> Icons.Default.DesktopWindows
                            },
                            contentDescription = "تبديل وضع العرض (${viewportMode.label})",
                            tint = if (viewportMode == PreviewViewportMode.MOBILE) IdeTextSecondary else PhpIndigo,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (urlBarText.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urlBarText)))
                                }
                            }
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "فتح بالمتصفح الخارجي",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // DevTools Viewport Strip
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(IdeBackground.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "DevTools Preview • ${viewportMode.label}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = IdeTextMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewViewportMode.entries.forEach { mode ->
                                val active = viewportMode == mode
                                Surface(
                                    onClick = { applyViewport(mode) },
                                    color = if (active) PhpIndigo.copy(alpha = 0.2f) else IdeSurfaceElevated,
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, if (active) PhpIndigo else IdeOutline),
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        color = if (active) PhpIndigo else IdeTextSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = ServerCyan,
                trackColor = IdeSurface,
            )
        }
        HorizontalDivider(color = IdeOutline)

        if (state.previewUrl.isBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IdeBackground),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = IdeSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, IdeOutline),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("الخادم غير مشغل بعد", style = MaterialTheme.typography.titleMedium, color = IdeTextPrimary)
                        Text(
                            "شغّل خادم PHP 8.3 المحلي لمعاينة صفحات المشروع مباشرة داخل DevTools.",
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                        )
                        Button(
                            onClick = onStartServer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تشغيل الخادم الآن")
                        }
                    }
                }
            }
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("preview_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) urlBarText = url
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewRef = this
                        loadUrl(state.previewUrl)
                    }
                },
                update = { view ->
                    webViewRef = view
                },
            )
        }
    }
}
