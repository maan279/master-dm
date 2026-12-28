package dev.masterdm

import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val sharedUrl = mutableStateOf<String?>(null)
    /** From the widget: "paste" (read the clipboard) or "downloads" (open that tab). */
    private val widgetNav = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DownloadManager.init(applicationContext)
        AppSettings.forgetOldGithubSettings(applicationContext)
        ThemeState.load(applicationContext)
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE), 1
            )
        }
        handleIntent(intent)
        setContent {
            MasterTheme {
                App(sharedUrl, widgetNav)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        when (i?.action) {
            Widget.ACTION_PASTE -> widgetNav.value = "paste"
            Widget.ACTION_DOWNLOADS -> widgetNav.value = "downloads"
        }
        if (i?.action == Intent.ACTION_VIEW) {
            i.data?.toString()?.takeIf { it.isNotBlank() }?.let { sharedUrl.value = it }
        }
        val text = when (i?.action) {
            Intent.ACTION_SEND -> i.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> null
        }.orEmpty()
        if (text.isNotBlank()) {
            Regex("""(?i)(https?|ftp)://\S+|magnet:\?\S+""").find(text)?.value?.let { sharedUrl.value = it }
        }
    }
}

@Composable
fun App(shared: MutableState<String?>, widgetNav: MutableState<String?> = mutableStateOf(null)) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var homeMode by remember { mutableStateOf("HUB") }  // HUB, FILE, SOCIAL, BROWSER
    var socialUrl by remember { mutableStateOf<String?>(null) }
    var finderUrl by remember { mutableStateOf<String?>(null) }
    var torrentUrl by remember { mutableStateOf<String?>(null) }
    var loginSite by remember { mutableStateOf<Media.Site?>(null) }
    val jobs by DownloadManager.jobs.collectAsState()
    val running = jobs.count { it.status == JobStatus.RUNNING }
    val upd by Updater.state.collectAsState()

    // A shared or tapped link: videos and social posts go to the video screen, everything else to the engines.
    LaunchedEffect(shared.value) {
        val s = shared.value ?: return@LaunchedEffect
        tab = 0
        if (homeMode == "FILE") return@LaunchedEffect // the Big file screen picks it up itself
        when (val mode = routeLink(s)) {
            "SOCIAL" -> { socialUrl = s; shared.value = null; homeMode = mode }
            "TORRENT" -> { torrentUrl = s; shared.value = null; homeMode = mode }
            else -> homeMode = "FILE"
        }
    }
    // Widget buttons. The clipboard can only be read once the window has focus, so wait a moment.
    LaunchedEffect(widgetNav.value) {
        when (widgetNav.value) {
            "downloads" -> { tab = 1; widgetNav.value = null }
            "paste" -> {
                widgetNav.value = null
                var link: String? = null
                repeat(6) {
                    if (link == null) {
                        kotlinx.coroutines.delay(250)
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val t = runCatching { cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() }.getOrNull().orEmpty()
                        link = Regex("""(?i)(https?|ftp)://\S+|magnet:\?\S+""").find(t)?.value
                    }
                }
                if (link != null) shared.value = link
                else { tab = 0; homeMode = "HUB"; android.widget.Toast.makeText(ctx, "Copy a link first, then tap Paste & download", android.widget.Toast.LENGTH_LONG).show() }
            }
        }
    }
    // Look for newer engines when the app opens (about twice a day), install them if auto-update is on.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { Updater.autoCheck(ctx) } } }
    // Unpack the video tools in the background, so the first video download starts quickly.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { Media.ensure(ctx) } } }

    BackHandler(enabled = loginSite != null || (tab == 0 && homeMode != "HUB") || tab != 0) {
        when {
            loginSite != null -> loginSite = null
            tab != 0 -> tab = 0
            else -> homeMode = "HUB"
        }
    }

    loginSite?.let { site ->
        LoginScreen(site) { ok ->
            loginSite = null
            if (ok) DownloadManager.retryLoginFailures(site)
        }
        return
    }

    val look = LocalLook.current
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        bottomBar = {
            NavigationBar(containerColor = look.bar ?: androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBarItem(
                    selected = tab == 0, onClick = { if (tab == 0) homeMode = "HUB"; tab = 0 },
                    icon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Home, null) }, label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = {
                        BadgedBox(badge = { if (running > 0) Badge { Text("$running") } }) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.List, null) }
                    },
                    label = { Text("Downloads") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = {
                        BadgedBox(badge = { if (upd.availableVersions != null) Badge() }) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Settings, null) }
                    },
                    label = { Text("Settings") }
                )
                NavigationBarItem(
                    selected = tab == 3, onClick = { tab = 3 },
                    icon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Info, null) }, label = { Text("About") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> when (homeMode) {
                    "FILE" -> androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                        BackBar("Big file \u00B7 six engines") { homeMode = "HUB" }
                        Box(Modifier.weight(1f)) {
                            HomeScreen(shared, jobs, onStarted = { tab = 1; homeMode = "HUB" },
                                onSmart = { socialUrl = it; homeMode = "SOCIAL" },
                                onTorrent = { torrentUrl = it; homeMode = "TORRENT" })
                        }
                    }
                    "TORRENT" -> TorrentScreen(torrentUrl, onStarted = { tab = 1; homeMode = "HUB"; torrentUrl = null },
                        onBack = { homeMode = "HUB"; torrentUrl = null })
                    "SOCIAL" -> SocialScreen(socialUrl, onStarted = { tab = 1; homeMode = "HUB"; socialUrl = null },
                        onBack = { homeMode = "HUB"; socialUrl = null }, onLogin = { loginSite = it },
                        onUrl = { socialUrl = it }, onFinder = { finderUrl = it; homeMode = "BROWSER" })
                    "BROWSER" -> BrowserScreen(onStarted = { tab = 1 }, onBack = { homeMode = "HUB"; finderUrl = null },
                        onSmart = { socialUrl = it; homeMode = "SOCIAL" }, initialUrl = finderUrl)
                    else -> HomeHub(jobs) { mode, url ->
                        if (url != null) when (mode) {
                            "SOCIAL" -> socialUrl = url
                            "TORRENT" -> torrentUrl = url
                            else -> shared.value = url
                        }
                        homeMode = mode
                    }
                }
                1 -> DownloadsScreen(jobs, onLogin = { loginSite = it })
                2 -> SettingsScreen(onLogin = { loginSite = it })
                else -> AboutScreen()
            }
        }
    }
}
