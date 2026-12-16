package com.biasnil.audioforge.ui

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Web pages shown inside the app. [url] is the page asked for; null = closed. */
object InAppBrowser {
    var url by mutableStateOf<String?>(null)
        private set

    fun handles(address: String): Boolean =
        address.startsWith("https://", ignoreCase = true) || address.startsWith("http://", ignoreCase = true)

    fun open(address: String) { url = address }

    fun close() { url = null }
}

/** A full-screen window (above any other dialog) with a WebView. Back walks the history, then closes. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserOverlay() {
    val start = InAppBrowser.url ?: return
    val web = remember { arrayOfNulls<WebView>(1) }
    var title by remember { mutableStateOf("") }
    var progress by remember { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = { web[0]?.let { if (it.canGoBack()) it.goBack() else InAppBrowser.close() } ?: InAppBrowser.close() },
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.systemBarsPadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { InAppBrowser.close() }) { Icon(AppIcons.Close, contentDescription = "Close") }
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { web[0]?.reload() }) { Icon(AppIcons.Repeat, contentDescription = "Reload") }
                }
                if (progress < 100) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                AndroidView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                // Links that would jump to another app (intent:, market:) are ignored.
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                    !InAppBrowser.handles(request.url.toString())
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                    title = view.title.orEmpty()
                                }
                            }
                            web[0] = this
                            loadUrl(start)
                        }
                    },
                    onRelease = { web[0] = null; it.destroy() },
                )
            }
        }
    }
}
