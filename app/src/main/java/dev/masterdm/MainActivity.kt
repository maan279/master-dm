package dev.masterdm

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DownloadManager.init(applicationContext)
        AppSettings.forgetOldGithubSettings(applicationContext)
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE), 1
            )
        }
        handleIntent(intent)
        setContent {
            MasterTheme {
                Surface(Modifier.fillMaxSize()) { App(sharedUrl) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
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
fun App(shared: MutableState<String?>) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val jobs by DownloadManager.jobs.collectAsState()
    val running = jobs.count { it.status == JobStatus.RUNNING }
    val upd by Updater.state.collectAsState()

    LaunchedEffect(shared.value) { if (shared.value != null) tab = 0 }
    // Look for newer engines when the app opens (about twice a day), install them if auto-update is on.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { Updater.autoCheck(ctx) } } }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("\u2B07", fontSize = 20.sp) }, label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = {
                        BadgedBox(badge = { if (running > 0) Badge { Text("$running") } }) { Text("\u2630", fontSize = 20.sp) }
                    },
                    label = { Text("Downloads") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = {
                        BadgedBox(badge = { if (upd.availableVersions != null) Badge() }) { Text("\u2699", fontSize = 20.sp) }
                    },
                    label = { Text("Settings") }
                )
                NavigationBarItem(
                    selected = tab == 3, onClick = { tab = 3 },
                    icon = { Text("\u2665", fontSize = 20.sp) }, label = { Text("About") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(shared, jobs) { tab = 1 }
                1 -> DownloadsScreen(jobs)
                2 -> SettingsScreen()
                else -> AboutScreen()
            }
        }
    }
}
