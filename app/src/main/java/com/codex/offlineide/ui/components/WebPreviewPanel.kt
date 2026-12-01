package com.codex.offlineide.ui.components

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.net.URLConnection

private const val LOCAL_VIRTUAL_HOST = "codex.local"
private const val LOCAL_BASE_URL = "https://$LOCAL_VIRTUAL_HOST/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPreviewPanel(
    projectDir: File,
    entryHtmlRelativePath: String,
    revision: Int,
    isFullScreen: Boolean,
    onToggleFullScreen: () -> Unit,
    onRefresh: () -> Unit,
    onConsoleLog: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentPageLabel by remember(entryHtmlRelativePath) { mutableStateOf(entryHtmlRelativePath) }
    var lastLoadedKey by remember { mutableStateOf("") }
    var manualReloadCount by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = {
                        if (webViewRef?.canGoBack() == true) webViewRef?.goBack()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("preview_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Preview back",
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "offline://$currentPageLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        manualReloadCount++
                        onRefresh()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("preview_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh preview",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onToggleFullScreen,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("preview_fullscreen_button"),
                ) {
                    Icon(
                        imageVector = if (isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullScreen) "Exit full-screen preview" else "Full-screen preview",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("offline_webview"),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                consoleMessage?.let { msg ->
                                    val isErr = msg.messageLevel() == ConsoleMessage.MessageLevel.ERROR
                                    onConsoleLog("${msg.message()} (line ${msg.lineNumber()})", isErr)
                                }
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val uri = request?.url ?: return null
                                if (uri.host != LOCAL_VIRTUAL_HOST) {
                                    // Strictly offline: block external network calls
                                    return WebResourceResponse(
                                        "text/plain",
                                        "utf-8",
                                        403,
                                        "Offline Mode",
                                        emptyMap(),
                                        ByteArrayInputStream("Blocked in CodeX Offline Mode".toByteArray()),
                                    )
                                }

                                val relPath = uri.path.orEmpty().trimStart('/').ifEmpty { entryHtmlRelativePath }
                                val rootCanonical = projectDir.canonicalFile
                                val resolved = File(rootCanonical, relPath).canonicalFile
                                val prefix = rootCanonical.path.trimEnd(File.separatorChar) + File.separatorChar
                                if (resolved != rootCanonical && !resolved.path.startsWith(prefix)) {
                                    return WebResourceResponse(
                                        "text/plain",
                                        "utf-8",
                                        403,
                                        "Forbidden",
                                        emptyMap(),
                                        ByteArrayInputStream(ByteArray(0)),
                                    )
                                }

                                if (!resolved.exists() || !resolved.isFile) {
                                    return WebResourceResponse(
                                        "text/html",
                                        "utf-8",
                                        404,
                                        "Not Found",
                                        emptyMap(),
                                        ByteArrayInputStream("<h3>File not found: $relPath</h3>".toByteArray()),
                                    )
                                }

                                val mime = guessMimeType(resolved.name)
                                val encoding = if (mime.startsWith("text/") || mime == "application/javascript" || mime == "application/json" || mime == "image/svg+xml") {
                                    "utf-8"
                                } else {
                                    null
                                }
                                return WebResourceResponse(mime, encoding, FileInputStream(resolved))
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                val rel = url?.removePrefix(LOCAL_BASE_URL)?.substringBefore('#')?.substringBefore('?')
                                if (!rel.isNullOrBlank()) {
                                    currentPageLabel = rel
                                }
                            }
                        }
                        webViewRef = this
                    }
                },
                update = { webView ->
                    webViewRef = webView
                    val cleanEntry = entryHtmlRelativePath.trimStart('/')
                    val loadKey = "${projectDir.absolutePath}::$cleanEntry::$revision::$manualReloadCount"
                    if (lastLoadedKey != loadKey) {
                        lastLoadedKey = loadKey
                        webView.loadUrl("$LOCAL_BASE_URL$cleanEntry")
                    }
                },
                onRelease = { webView ->
                    webView.stopLoading()
                    webView.destroy()
                    if (webViewRef === webView) webViewRef = null
                },
            )
        }
    }
}

private fun guessMimeType(fileName: String): String {
    return when (fileName.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        else -> URLConnection.guessContentTypeFromName(fileName) ?: "application/octet-stream"
    }
}
