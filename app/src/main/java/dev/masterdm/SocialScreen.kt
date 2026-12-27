package dev.masterdm

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Bar with a back button and a title, at the top of the Home sub-screens. */
@Composable
internal fun BackBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Links that are better handled by the video screen than by the six engines. */
fun isSocialLink(url: String): Boolean {
    val u = url.lowercase()
    if (Media.siteOf(url) != null) return true
    return listOf(
        "youtube.com", "youtu.be", "vimeo.com", "dailymotion.com", "dai.ly", "reddit.com", "redd.it", "twitch.tv",
        "soundcloud.com", "bilibili.", "pinterest.", "pin.it", "threads.net", "snapchat.com", "linkedin.com/posts",
        "tumblr.com", "imgur.com", "bandcamp.com", "streamable.com", "rumble.com", "kick.com", "bsky.app", "vk.com", "ok.ru"
    ).any { u.contains(it) }
}

@Composable
fun SocialScreen(initialUrl: String?, onStarted: () -> Unit, onBack: () -> Unit, onLogin: (Media.Site) -> Unit) {
    val ctx = LocalContext.current
    val saved = remember { Prefs.loadFor(ctx, EngineId.ARIA2) }
    var url by remember { mutableStateOf(initialUrl.orEmpty()) }
    var dir by remember { mutableStateOf(saved.dir) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Media.InfoResult?>(null) }
    var mode by remember { mutableStateOf("video") }          // video | audio | gallery
    var quality by remember { mutableStateOf("best") }
    var audioFmt by remember { mutableStateOf("audio_mp3") }
    var subs by remember { mutableStateOf(false) }
    var playlist by remember { mutableStateOf(false) }
    var boost by remember { mutableStateOf(true) }
    var zip by remember { mutableStateOf(true) }
    var limit by remember { mutableStateOf(0) }
    var showDirs by remember { mutableStateOf(false) }
    var recheck by remember { mutableStateOf(0) }

    LaunchedEffect(url, recheck) {
        result = null
        val u = url.trim()
        if (!u.startsWith("http", ignoreCase = true)) return@LaunchedEffect
        if (Media.prefersGallery(u)) { mode = "gallery"; return@LaunchedEffect }
        delay(600)
        checking = true
        val r = withContext(Dispatchers.IO) { Media.fetchInfo(ctx, u) }
        checking = false
        result = r
        if (r is Media.InfoResult.Err && r.noVideo) mode = "gallery"
        if (r is Media.InfoResult.Ok) {
            if (!r.info.hasVideo && !r.info.isPlaylist) mode = "audio"
            playlist = r.info.isPlaylist
        }
    }
    val info = (result as? Media.InfoResult.Ok)?.info

    Column(Modifier.fillMaxSize()) {
        BackBar("Social video & photo", onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                OutlinedTextField(
                    value = url, onValueChange = { url = it.trim() },
                    label = { Text("Paste a video, post or profile link") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    shape = RoundedCornerShape(20.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val t = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                        Regex("""https?://\S+""").find(t)?.value?.let { url = it }
                    }) { Text("Paste") }
                    OutlinedButton(onClick = { url = "" }) { Text("Clear") }
                }
                Text(
                    "YouTube, Instagram, Facebook, TikTok, X, Reddit, Vimeo, Pinterest and 1,000+ more sites.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (checking) SectionCard {
                Text("Reading the link...", style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            info?.let { PreviewCard(it) }

            (result as? Media.InfoResult.Err)?.let { e ->
                SectionCard {
                    Text(if (e.noVideo) "No video here: switched to photos & all media." else e.message, fontSize = 14.sp,
                        color = if (e.noVideo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                    e.needsLogin?.let { site -> LoginHint(site, onLogin) }
                    if (!e.noVideo) TextButton(onClick = { recheck++ }) { Text("Try again") }
                }
            }
            if (mode == "gallery" && Media.siteOf(url) == Media.Site.INSTAGRAM && !Media.loggedIn(ctx, Media.Site.INSTAGRAM)) {
                Text(
                    "No login needed to start. If Instagram refuses, you can log in under Settings \u2192 Accounts (optional) and try again.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            SectionCard(title = "What to save") {
                ChipRow(listOf("Video" to "video", "Audio only" to "audio", "Photos & all media" to "gallery"), mode) { mode = it }
                when (mode) {
                    "video" -> {
                        val opts = buildList {
                            add("Best" to "best")
                            val hs = info?.heights?.distinct().orEmpty().ifEmpty { listOf(1080, 720, 480) }
                            hs.filter { it in listOf(2160, 1440, 1080, 720, 480, 360) }.forEach { h ->
                                add((if (h == 2160) "4K" else if (h == 1440) "2K" else "${h}p") to "h$h")
                            }
                            add("Most compatible" to "compat")
                        }
                        ChipRow(opts, quality) { quality = it }
                        Text(
                            if (quality == "compat") "H.264 + AAC in MP4: plays on every phone and TV."
                            else "Highest quality the site offers, saved as MP4 (video and audio joined by ffmpeg).",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Toggle("Subtitles (all languages the video has)", subs) { subs = it }
                    }
                    "audio" -> {
                        ChipRow(listOf("MP3 (best quality)" to "audio_mp3", "M4A (original, no re-encode)" to "audio_m4a"), audioFmt) { audioFmt = it }
                    }
                    else -> {
                        Text(
                            if (Media.isProfile(url)) "Downloads every photo and video of this profile in the highest quality."
                            else "Downloads every photo and video in this post, gallery or page in the highest quality.",
                            fontSize = 13.sp
                        )
                        Toggle("Pack everything into one ZIP file", zip) { zip = it }
                        NumField("Only the newest (number of posts, 0 = all)", limit, Modifier.fillMaxWidth()) { limit = it }
                        Text(
                            "Instagram slows down very fast downloads, so big profiles take a while on purpose.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (info?.isPlaylist == true && mode != "gallery") Toggle("Whole playlist (${info.entries} items)", playlist) { playlist = it }
                if (mode != "gallery") Toggle("Boost with aria2c (16 connections per file)", boost) { boost = it }
            }

            SectionCard(title = "Save to") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dir, onValueChange = { dir = it }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(20.dp))
                    FilledTonalButton(onClick = { showDirs = true }) { Text("Browse") }
                }
            }
            Text(
                "Only download what you have the right to save. Copy-protected (DRM) streams can't be downloaded.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, color = LocalLook.current.bar ?: MaterialTheme.colorScheme.surface) {
            Button(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                enabled = !checking,
                onClick = {
                    val u = url.trim()
                    if (!u.startsWith("http", ignoreCase = true)) {
                        Toast.makeText(ctx, "Paste a link first", Toast.LENGTH_SHORT).show(); return@Button
                    }
                    val gallery = mode == "gallery"
                    val fmt = if (mode == "audio") audioFmt else quality
                    val ext = when (fmt) { "audio_mp3" -> ".mp3"; "audio_m4a" -> ".m4a"; else -> ".mp4" }
                    val base = sanitizeName(
                        info?.title ?: if (Media.isProfile(u)) u.trimEnd('/').substringAfterLast('/').substringBefore('?') else ""
                    ).take(110).ifBlank { (if (gallery) "gallery-" else "video-") + System.currentTimeMillis() / 1000 }
                    val name = when {
                        gallery -> base
                        playlist && info?.isPlaylist == true -> base
                        else -> base + ext
                    }
                    val o = saved.copy(
                        kind = if (gallery) KIND_GALLERY else KIND_MEDIA, url = u, dir = dir, fileName = name,
                        mediaFormat = fmt, subs = subs, playlist = playlist && info?.isPlaylist == true,
                        boost = boost, zip = zip, galleryLimit = limit, title = info?.title ?: base,
                        engine = EngineId.ARIA2, checksum = "", extraArgs = ""
                    )
                    Prefs.save(ctx, saved.copy(dir = dir))
                    DownloadManager.enqueue(o, name, if (gallery) 0 else info?.sizeBest ?: 0)
                    onStarted()
                }
            ) {
                Text(
                    when (mode) { "audio" -> "Download audio"; "gallery" -> "Download photos & media"; else -> "Download video" },
                    Modifier.padding(vertical = 6.dp), fontSize = 16.sp
                )
            }
        }
    }
    if (showDirs) DirPicker(start = dir, onPick = { dir = it; showDirs = false }, onDismiss = { showDirs = false })
}

@Composable
internal fun Toggle(text: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Switch(checked = value, onCheckedChange = onChange)
        Text(text, Modifier.weight(1f), fontSize = 14.sp)
    }
}

@Composable
private fun LoginHint(site: Media.Site, onLogin: (Media.Site) -> Unit) {
    Text(
        (if (site == Media.Site.INSTAGRAM)
            "Instagram only shows whole profiles to logged-in users, even public ones. (Online tools work without " +
                "your login because they use their own accounts on their servers.) Log in once to download profiles; "
        else "${site.label} often hides content from apps that are not logged in. You can log in once (optional); ") +
            "you type your password on ${site.label}'s own page and Master DM never sees it.",
        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    FilledTonalButton(onClick = { onLogin(site) }) { Text("Log in to ${site.label}") }
}

@Composable
private fun PreviewCard(info: Media.Info) {
    val thumb by produceState<ImageBitmap?>(null, info.thumbnail) {
        value = withContext(Dispatchers.IO) { loadImage(info.thumbnail) }
    }
    SectionCard {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                ?: Text(if (info.isPlaylist) "▶▶" else "▶", fontSize = 32.sp)
        }
        Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        val meta = buildList {
            if (info.uploader.isNotBlank()) add(info.uploader)
            if (info.isPlaylist) add("Playlist, ${info.entries} items")
            if (info.durationSec > 0) add(formatDuration(info.durationSec))
            info.heights.firstOrNull()?.let { add("up to ${if (it >= 2160) "4K" else "${it}p"}") }
        }.joinToString("  •  ")
        if (meta.isNotBlank()) Text(meta, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
    }
}

private fun loadImage(url: String): ImageBitmap? = runCatching {
    if (url.isBlank()) return null
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000; c.readTimeout = 15000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36")
    val bytes = c.inputStream.use { it.readBytes() }
    val opts = BitmapFactory.Options().apply { inSampleSize = if (bytes.size > 600_000) 2 else 1 }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
}.getOrNull()
