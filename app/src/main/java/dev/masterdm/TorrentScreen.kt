package dev.masterdm

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.net.URLDecoder

/** What a magnet link or .torrent says about itself, read without going online. */
data class TorrentInfo(val name: String, val size: Long, val trackers: Int, val hash: String)

fun readTorrent(link: String): TorrentInfo {
    val u = link.trim()
    if (u.startsWith("magnet:", true)) {
        val params = u.substringAfter('?').split('&').mapNotNull {
            val k = it.substringBefore('='); val v = it.substringAfter('=', "")
            if (v.isEmpty()) null else k.lowercase() to runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)
        }
        val hash = params.firstOrNull { it.first == "xt" }?.second?.substringAfterLast(':').orEmpty()
        return TorrentInfo(
            name = params.firstOrNull { it.first == "dn" }?.second.orEmpty(),
            size = params.firstOrNull { it.first == "xl" }?.second?.toLongOrNull() ?: 0,
            trackers = params.count { it.first == "tr" },
            hash = hash
        )
    }
    return TorrentInfo(deriveName(u).removeSuffix(".torrent"), 0, 0, "")
}

@Composable
fun TorrentScreen(initialUrl: String?, onStarted: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val saved = remember { Prefs.loadFor(ctx, EngineId.ARIA2) }
    var link by remember { mutableStateOf(initialUrl.orEmpty()) }
    var dir by remember { mutableStateOf(saved.dir) }
    var startAt by remember { mutableStateOf(0L) }
    var showDirs by remember { mutableStateOf(false) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = sanitizeName(uri.lastPathSegment?.substringAfterLast('/') ?: "file").removeSuffix(".torrent")
            val f = File(ctx.cacheDir, "torrents/$name.torrent").also { it.parentFile?.mkdirs() }
            ctx.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
            link = f.path
        }.onFailure { Toast.makeText(ctx, "Could not read that file", Toast.LENGTH_SHORT).show() }
    }
    val has = isTorrent(link) || (link.endsWith(".torrent") && File(link).isFile)
    val info = remember(link) { if (has) readTorrent(link) else null }

    Column(Modifier.fillMaxSize()) {
        BackBar("Torrent or magnet", onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                OutlinedTextField(
                    value = link, onValueChange = { link = it.trim() },
                    label = { Text("Paste a magnet link or .torrent link") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    shape = RoundedCornerShape(20.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val t = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                        Regex("""(?i)magnet:\?\S+|https?://\S+\.torrent\S*""").find(t)?.value?.let { link = it }
                            ?: Toast.makeText(ctx, "No magnet or .torrent link copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Paste") }
                    OutlinedButton(onClick = { pickFile.launch(arrayOf("application/x-bittorrent", "application/octet-stream", "*/*")) }) { Text("Open .torrent file") }
                }
                if (link.isNotEmpty() && !has) Text("That doesn't look like a magnet or .torrent link.", fontSize = 12.sp, color = cs.error)
                if (link.isEmpty()) Text(
                    "aria2 downloads it with many peers at once and stops sharing as soon as your download is complete.",
                    fontSize = 12.sp, color = cs.onSurfaceVariant
                )
            }
            info?.let { t ->
                SectionCard(title = "Torrent") {
                    Text(t.name.ifBlank { "Name appears once aria2 finds peers" }, style = MaterialTheme.typography.titleMedium)
                    val meta = buildList {
                        if (t.size > 0) add(formatBytes(t.size))
                        if (t.trackers > 0) add("${t.trackers} trackers")
                        if (t.hash.isNotBlank()) add("hash ${t.hash.take(8)}\u2026")
                    }.joinToString("  \u00B7  ")
                    if (meta.isNotBlank()) Text(meta, fontSize = 12.sp, color = cs.onSurfaceVariant)
                    Text("Stops sharing when your download is complete.", fontSize = 12.sp, color = cs.onSurfaceVariant)
                }
                SectionCard(title = "Save to") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dir, onValueChange = { dir = it }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(20.dp))
                        FilledTonalButton(onClick = { showDirs = true }) { Text("Browse") }
                    }
                    WhenRow(startAt) { startAt = it }
                }
            }
        }
        if (info != null) Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, color = LocalLook.current.bar ?: cs.surface) {
            Button(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                onClick = {
                    val name = sanitizeName(info.name).ifBlank { "torrent-" + info.hash.take(8).ifBlank { (System.currentTimeMillis() / 1000).toString() } }
                    val o = saved.copy(url = link.trim(), dir = dir, fileName = name, engine = EngineId.ARIA2, kind = KIND_FILE)
                    Prefs.save(ctx, saved.copy(dir = dir))
                    DownloadManager.enqueue(o, name, info.size, startAt)
                    onStarted()
                }
            ) { Text(if (startAt > 0) "Schedule for " + Schedule.label(startAt) else "Start torrent", Modifier.padding(vertical = 6.dp), fontSize = 16.sp) }
        }
    }
    if (showDirs) DirPicker(start = dir, onPick = { dir = it; showDirs = false }, onDismiss = { showDirs = false })
}
