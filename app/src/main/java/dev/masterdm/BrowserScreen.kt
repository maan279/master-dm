package dev.masterdm

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.LaunchedEffect
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/** The phone's Chrome identity without the in-app ("wv") marker: some sites show nothing or block logins otherwise. */
internal fun browserUserAgent(ctx: android.content.Context): String =
    android.webkit.WebSettings.getDefaultUserAgent(ctx).replace("; wv", "").replace(Regex(""" Version/\d+(\.\d+)*"""), "")

/**
 * Makes the built-in browser look like a normal browser tab to sites: no "X-Requested-With: <app id>"
 * stamp on requests (Meta's sites leave in-app browsers blank). A root-only switch file
 * (files/webdebug) turns on page inspection so a failing page can be diagnosed.
 */
/**
 * Puts the WebView in a frame that Compose sizes, and lets it fill exactly that frame. A bare WebView
 * has wrap-content height (the page then sees a 0px-tall screen and sites like Instagram stay blank),
 * and making the WebView itself match-parent lets it spill over the bars above it.
 */
internal fun framed(w: WebView): android.widget.FrameLayout =
    android.widget.FrameLayout(w.context).apply {
        clipChildren = true
        addView(w, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
    }

internal fun prepareWebView(w: WebView) {
    val ctx = w.context
    w.settings.userAgentString = browserUserAgent(ctx)
    runCatching {
        if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
            androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(w.settings, emptySet())
    }
    runCatching { WebView.setWebContentsDebuggingEnabled(java.io.File(ctx.filesDir, "webdebug").exists()) }
}

/** Page problems go to the log (tag MasterDM) so a failure can be diagnosed; never cookies or form data. */
private class LoggingChrome : WebChromeClient() {
    override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean {
        if (m.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR)
            android.util.Log.w("MasterDM", "page console: ${m.message().take(300)} (${m.sourceId().substringBefore('?').takeLast(80)}:${m.lineNumber()})")
        return true
    }
}

/** One video or audio file that a page loaded or embedded. */
data class FoundMedia(val url: String, val type: String, val pageUrl: String, val pageTitle: String)

private val MEDIA_URL = Regex("""\.(m3u8|mpd|mp4|webm|m4v|mov|mkv|flv|3gp|mp3|m4a|aac|ogg|opus|wav)(\?|#|$)""", RegexOption.IGNORE_CASE)
private val SEGMENT = Regex("""\.(ts|m4s|aac\.ts)(\?|$)|/seg-\d|segment\d|chunk-\d|init\.mp4|frag\(|/range/|bytes=""", RegexOption.IGNORE_CASE)

private fun mediaType(url: String): String? {
    val u = url.lowercase()
    if (u.startsWith("blob:") || u.startsWith("data:")) return null
    if (SEGMENT.containsMatchIn(u)) return null
    if (u.contains("googlevideo.com/videoplayback")) return null // YouTube: use the social screen
    val m = MEDIA_URL.find(u) ?: return null
    return when (m.groupValues[1]) {
        "m3u8" -> "HLS stream"
        "mpd" -> "DASH stream"
        "mp3", "m4a", "aac", "ogg", "opus", "wav" -> "Audio"
        else -> "Video file"
    }
}

/** Asks the page which <video>/<audio> it plays and whether it uses copy protection (DRM). */
private const val SCAN_JS = """
(function(){
  try {
    if (!window.__mdmHooked && navigator.requestMediaKeySystemAccess) {
      window.__mdmHooked = true;
      var o = navigator.requestMediaKeySystemAccess.bind(navigator);
      navigator.requestMediaKeySystemAccess = function(a,b){ try{ MDM.drm(String(a)); }catch(e){} return o(a,b); };
    }
    var els = document.querySelectorAll('video,audio,source');
    for (var i=0;i<els.length;i++){
      var s = els[i].currentSrc || els[i].src;
      if (s) MDM.found(String(s));
    }
  } catch(e) {}
})();
"""

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun BrowserScreen(onStarted: () -> Unit, onBack: () -> Unit, onSmart: (String) -> Unit, initialUrl: String? = null) {
    val ctx = LocalContext.current
    val found = remember { mutableStateListOf<FoundMedia>() }
    var address by remember { mutableStateOf("") }
    var pageUrl by remember { mutableStateOf("") }
    var pageTitle by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var drm by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    val main = remember { Handler(Looper.getMainLooper()) }

    fun add(url: String, type: String?) {
        val t = type ?: mediaType(url) ?: if (url.startsWith("http") && Regex("video|audio|stream", RegexOption.IGNORE_CASE).containsMatchIn(url)) "Video" else null
        if (t == null || url.startsWith("blob:")) return
        main.post {
            if (found.none { it.url == url }) found.add(0, FoundMedia(url, t, pageUrl, pageTitle))
        }
    }

    fun go(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val u = when {
            t.startsWith("http://", true) || t.startsWith("https://", true) -> t
            t.contains('.') && !t.contains(' ') -> "https://$t"
            else -> "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(t, "UTF-8")
        }
        found.clear(); drm = false
        web?.loadUrl(u)
    }    // Opened from the social screen with a page that had no downloadable media: load it straight away.
    LaunchedEffect(web, initialUrl) {
        val u = initialUrl
        if (web != null && !u.isNullOrBlank() && pageUrl.isBlank()) go(u)
    }


    DisposableEffect(Unit) { onDispose { val w = web; web = null; w?.apply { stopLoading(); loadUrl("about:blank"); destroy() } } }

    Column(Modifier.fillMaxSize()) {
        BackBar("Find videos on a website", onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = address, onValueChange = { address = it }, singleLine = true, modifier = Modifier.weight(1f),
                placeholder = { Text("Website address or search") }, shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go(address) })
            )
            FilledTonalButton(onClick = { go(address) }) { Text("Go") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxSize().clipToBounds(),
                factory = { c ->
                    framed(WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = true
                        settings.setSupportMultipleWindows(false) // no pop-up ads
                        settings.loadWithOverviewMode = true
                        prepareWebView(this)
                        settings.useWideViewPort = true
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        addJavascriptInterface(object {
                            @JavascriptInterface fun found(u: String) = add(u, null)
                            @JavascriptInterface fun drm(k: String) { main.post { drm = true } }
                        }, "MDM")
                        webChromeClient = LoggingChrome()
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): WebResourceResponse? {
                                val u = req.url.toString()
                                mediaType(u)?.let { add(u, it) }
                                return null // never change what the page loads
                            }
                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                loading = true; pageUrl = url; address = url
                            }
                            override fun onPageFinished(view: WebView, url: String) {
                                loading = false; pageUrl = url; pageTitle = view.title.orEmpty()
                                view.evaluateJavascript(SCAN_JS, null)
                            }
                            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                                val s = req.url.scheme.orEmpty()
                                return s != "http" && s != "https" // block intent:// and app links from ads
                            }
                        }
                        web = this
                        // Videos often start only after the user presses play: look again every few seconds.
                        val tick = object : Runnable {
                            override fun run() {
                                if (web == null) return
                                evaluateJavascript(SCAN_JS, null)
                                postDelayed(this, 3000)
                            }
                        }
                        postDelayed(tick, 3000)
                    })
                }
            )
            if (pageUrl.isEmpty()) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("How it works", style = MaterialTheme.typography.titleMedium)
                    Text("1. Open the page with the video.\n2. Press play, so the page loads the video.\n3. Tap the \"videos found\" bar and pick one.", fontSize = 14.sp)
                    Text("Works with normal web video (MP4, HLS, DASH). Copy-protected streams (DRM), like paid streaming apps use, can't be saved.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, color = LocalLook.current.bar ?: MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (drm) Text("This page uses copy protection (DRM). Protected videos can't be downloaded.", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(modifier = Modifier.weight(1f), shape = RoundedCornerShape(24.dp), enabled = found.isNotEmpty(), onClick = { sheet = true }) {
                        Text(if (found.isEmpty()) "No videos found yet" else "${found.size} found: choose", Modifier.padding(vertical = 4.dp))
                    }
                    if (pageUrl.startsWith("http")) TextButton(onClick = { onSmart(pageUrl) }) { Text("Smart find") }
                }
            }
        }
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            Text("Found on this page", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
            Text("Streams (HLS/DASH) are saved with yt-dlp and joined into one MP4. Files go to your chosen engine settings.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            LazyColumn(Modifier.heightIn(max = 520.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(found, key = { it.url }) { f ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(f.type)
                            Text(runCatching { java.net.URI(f.url).host }.getOrNull().orEmpty(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(f.url.substringAfterLast('/').substringBefore('?').ifBlank { f.url }.take(80), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Button(onClick = { startFound(ctx, f); sheet = false; onStarted() }) { Text("Download") }
                    }
                }
            }
        }
    }
}

/** Starts a download for something the page loaded, with the page's referer, cookies and browser identity. */
private fun startFound(ctx: android.content.Context, f: FoundMedia) {
    val cookie = CookieManager.getInstance().getCookie(f.url).orEmpty()
    val ua = browserUserAgent(ctx)
    val title = sanitizeName(f.pageTitle).take(100).ifBlank { "video-${System.currentTimeMillis() / 1000}" }
    val stream = f.type.endsWith("stream")
    val base = Prefs.loadFor(ctx, EngineId.ARIA2)
    if (stream) {
        val o = base.copy(kind = KIND_MEDIA, url = f.url, referer = f.pageUrl, cookie = cookie, userAgent = ua,
            mediaFormat = "best", boost = false, playlist = false, subs = false, title = title, checksum = "", extraArgs = "")
        DownloadManager.enqueue(o, "$title.mp4", 0)
    } else {
        val ext = f.url.substringBefore('?').substringAfterLast('.', "mp4").take(5)
        val o = base.copy(kind = KIND_FILE, url = f.url, referer = f.pageUrl, cookie = cookie, userAgent = ua, fileName = "$title.$ext", checksum = "")
        DownloadManager.enqueue(o, "$title.$ext", 0)
    }
    Toast.makeText(ctx, "Added to Downloads", Toast.LENGTH_SHORT).show()
}

/** Log in on the site's own page; once its session cookie appears, it is saved for yt-dlp and gallery-dl. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(site: Media.Site, onDone: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var status by remember { mutableStateOf("Log in on ${site.label}'s page below. Master DM never sees your password.") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            BackBar("Log in to ${site.label}") { onDone(false) }
        }
        Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        AndroidView(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(), factory = { c ->
            framed(WebView(c).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                @Suppress("DEPRECATION")
                settings.databaseEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                prepareWebView(this)
                setBackgroundColor(android.graphics.Color.WHITE)
                webChromeClient = LoggingChrome()
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        android.util.Log.i("MasterDM", "login page: ${url.substringBefore('?')}")
                    }
                    override fun onReceivedError(view: WebView, req: WebResourceRequest, err: android.webkit.WebResourceError) {
                        if (req.isForMainFrame) {
                            android.util.Log.w("MasterDM", "login page error ${err.errorCode}: ${err.description}")
                            status = "Could not open ${site.label}: ${err.description}. Check your connection and try again."
                        }
                    }
                    override fun onReceivedHttpError(view: WebView, req: WebResourceRequest, resp: WebResourceResponse) {
                        if (req.isForMainFrame) android.util.Log.w("MasterDM", "login page HTTP ${resp.statusCode} for ${req.url.path}")
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                        val sch = req.url.scheme.orEmpty()
                        return sch != "http" && sch != "https" // ignore "open in the app" links
                    }
                    override fun onPageFinished(view: WebView, url: String) {
                        android.util.Log.i("MasterDM", "login page finished: ${url.substringBefore('?')}")
                        val all = CookieManager.getInstance().getCookie(site.cookieHost).orEmpty()
                        if (all.split(';').any { it.trim().startsWith(site.sessionCookie + "=") && it.substringAfter('=').isNotBlank() }) {
                            CookieManager.getInstance().flush()
                            Media.saveCookies(ctx, site, all)
                            status = "Logged in."
                            Toast.makeText(ctx, "Logged in to ${site.label}", Toast.LENGTH_SHORT).show()
                            Thread { Media.rememberAccountName(ctx.applicationContext, site, all) }.start()
                            onDone(true)
                        }
                    }
                }
                loadUrl(site.loginUrl)
            })
        })
    }
}
