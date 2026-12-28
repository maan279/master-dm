package dev.masterdm

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateListOf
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

/** What a pasted link turned out to be. */
private enum class Kind { EMPTY, READING, VIDEO, PLAYLIST, PHOTOS, PROFILE, NOTHING }

@Composable
fun SocialScreen(
    initialUrl: String?, onStarted: () -> Unit, onBack: () -> Unit, onLogin: (Media.Site) -> Unit,
    onUrl: (String) -> Unit = {}, onFinder: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val saved = remember { Prefs.loadFor(ctx, EngineId.ARIA2) }
    val ui = remember { ctx.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var previews by remember { mutableStateOf(ui.getBoolean("previews", true)) }
    var url by remember { mutableStateOf(initialUrl.orEmpty()) }
    var dir by remember { mutableStateOf(saved.dir) }
    var kind by remember { mutableStateOf(Kind.EMPTY) }
    var info by remember { mutableStateOf<Media.Info?>(null) }
    var problem by remember { mutableStateOf("") }
    var needLogin by remember { mutableStateOf<Media.Site?>(null) }
    var fmt by remember { mutableStateOf("best") }
    var subs by remember { mutableStateOf(false) }
    var boost by remember { mutableStateOf(true) }
    var zip by remember { mutableStateOf(true) }
    var limit by remember { mutableStateOf(0) }
    var pace by remember { mutableStateOf("normal") }
    var include by remember { mutableStateOf("posts,reels") }
    var pickMode by remember { mutableStateOf(false) }
    val entryPicked = remember { mutableStateListOf<Int>() }
    val posts = remember { mutableStateListOf<Media.GalleryPost>() }
    val picked = remember { mutableStateListOf<String>() }
    var listing by remember { mutableStateOf(false) }
    var resolved by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableStateOf(false) }
    var nextFrom by remember { mutableStateOf(1) }
    var loadMore by remember { mutableStateOf(0) }
    var showDirs by remember { mutableStateOf(false) }
    var startAt by remember { mutableStateOf(0L) }
    var recheck by remember { mutableStateOf(0) }
    val page = 30

    fun addPage(r: Media.ListResult.Ok) {
        r.posts.forEach { p ->
            val i = posts.indexOfFirst { it.key == p.key }
            if (i >= 0) posts[i] = posts[i].copy(files = posts[i].files + p.files, videos = posts[i].videos + p.videos, indices = posts[i].indices + p.indices)
            else posts += p
        }
        resolved = r.resolvedUrl; more = r.more; nextFrom += page
    }

    LaunchedEffect(url) { onUrl(url) }

    // Read the link and work out what it is: a video, a playlist, photos or a whole profile.
    LaunchedEffect(url, recheck) {
        info = null; problem = ""; needLogin = null; posts.clear(); picked.clear(); entryPicked.clear()
        resolved = null; more = false; nextFrom = 1; loadMore = 0; pickMode = false; fmt = "best"; subs = false
        val u = url.trim()
        if (!u.startsWith("http", ignoreCase = true)) { kind = Kind.EMPTY; return@LaunchedEffect }
        delay(500)
        kind = Kind.READING
        if (Media.siteOf(u) == Media.Site.INSTAGRAM && Media.isProfile(u)) { kind = Kind.PROFILE; return@LaunchedEffect }
        suspend fun tryPhotos(): Boolean {
            val r = withContext(Dispatchers.IO) { Media.listGallery(ctx, u, 1, page, perFile = true) }
            when (r) {
                is Media.ListResult.Ok -> if (r.posts.isNotEmpty()) { addPage(r); kind = Kind.PHOTOS; return true }
                is Media.ListResult.Err -> if (r.needsLogin != null) { needLogin = r.needsLogin; problem = r.message; kind = Kind.NOTHING; return true }
            }
            return false
        }
        if (Media.prefersGallery(u) && tryPhotos()) return@LaunchedEffect
        when (val r = withContext(Dispatchers.IO) { Media.fetchInfo(ctx, u) }) {
            is Media.InfoResult.Ok -> {
                info = r.info
                if (r.info.isPlaylist) {
                    entryPicked.addAll(r.info.list.indices); kind = Kind.PLAYLIST
                } else {
                    fmt = if (r.info.hasVideo) "best" else "audio_mp3"; kind = Kind.VIDEO
                }
            }
            is Media.InfoResult.Err -> {
                if (r.needsLogin != null) { needLogin = r.needsLogin; problem = r.message; kind = Kind.NOTHING }
                else if (!tryPhotos()) { problem = if (r.noVideo) "No video or photos were found at this link." else r.message; kind = Kind.NOTHING }
            }
        }
    }

    // Profiles: list the posts (also shows whether Instagram wants a login); "Load more" asks for the next page.
    LaunchedEffect(kind, loadMore) {
        val u = url.trim()
        val first = kind == Kind.PROFILE && posts.isEmpty() && loadMore == 0
        if (!first && loadMore == 0) return@LaunchedEffect
        if (kind != Kind.PROFILE && kind != Kind.PHOTOS) return@LaunchedEffect
        listing = true
        val r = withContext(Dispatchers.IO) { Media.listGallery(ctx, u, nextFrom, page, resolved, perFile = kind == Kind.PHOTOS) }
        listing = false
        when (r) {
            is Media.ListResult.Ok -> addPage(r)
            is Media.ListResult.Err -> if (posts.isEmpty()) { needLogin = r.needsLogin; problem = r.message }
        }
    }

    val ready = kind in setOf(Kind.VIDEO, Kind.PLAYLIST, Kind.PHOTOS, Kind.PROFILE)
    val profileUser = remember(url) { url.trim().trimEnd('/').substringBefore('?').trimEnd('/').substringAfterLast('/') }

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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val t = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                        Regex("""https?://\S+""").find(t)?.value?.let { url = it }
                            ?: Toast.makeText(ctx, "No link copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Paste") }
                    if (url.isNotEmpty()) OutlinedButton(onClick = { url = "" }) { Text("Clear") }
                }
                Toggle("Show previews (thumbnails)", previews) { previews = it; ui.edit().putBoolean("previews", it).apply() }
                if (kind == Kind.EMPTY) Text(
                    "YouTube, Instagram, Facebook, TikTok, X, Reddit, Vimeo, Pinterest and 1,000+ more sites. " +
                        "Paste a video, a post or a whole profile: Master DM shows what it can download.",
                    fontSize = 12.sp, color = cs.onSurfaceVariant
                )
            }

            if (kind == Kind.READING) SectionCard {
                Text("Reading the link...", style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            needLogin?.let { site -> LoginCard(site, onLogin) }

            if (kind == Kind.NOTHING && needLogin == null) SectionCard {
                Text(problem.ifBlank { "Nothing to download was found at this link." }, fontSize = 14.sp)
                Text("If the page plays a video, the website finder can usually catch it.", fontSize = 12.sp, color = cs.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onFinder(url.trim()) }) { Text("Find videos on this page") }
                    TextButton(onClick = { recheck++ }) { Text("Try again") }
                }
            }

            // ---- a single video (or audio) ----
            if (kind == Kind.VIDEO) info?.let { inf ->
                PreviewCard(inf, previews)
                SectionCard(title = if (inf.hasVideo) "Video quality" else "Audio") {
                    if (inf.hasVideo) {
                        val common = listOf(2160, 1440, 1080, 720, 480, 360)
                        val hs = inf.heights.distinct().filter { it in common }.ifEmpty { inf.heights.distinct().take(4) }
                        fun label(h: Int) = if (h >= 2160) "4K" else if (h >= 1440) "2K" else "${h}p"
                        fun size(h: Int) = inf.sizeAt[h]?.takeIf { it > 0 }?.let { " \u00B7 " + formatBytes(it) } ?: ""
                        val opts = buildList {
                            val top = inf.heights.maxOrNull()
                            add(("Best" + (top?.let { " (${label(it)})" + size(it) } ?: "")) to "best")
                            hs.filter { it != top }.forEach { h -> add(label(h) + size(h) to "h$h") }
                            add("Most compatible" to "compat")
                        }
                        ChipRow(opts, fmt) { fmt = it }
                        Text(
                            if (fmt == "compat") "H.264 + AAC in MP4: plays on every phone and TV."
                            else if (fmt.startsWith("audio")) "Only the sound, without the picture."
                            else "Saved as MP4; ffmpeg joins the picture and the sound.",
                            fontSize = 12.sp, color = cs.onSurfaceVariant
                        )
                        Text("Or audio only", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    val a = if (inf.audioSize > 0) " \u00B7 " + formatBytes(inf.audioSize) else ""
                    ChipRow(listOf("MP3" to "audio_mp3", "M4A$a" to "audio_m4a"), fmt) { fmt = it }
                    if (inf.hasSubs && !fmt.startsWith("audio")) Toggle("Subtitles (all languages the video has)", subs) { subs = it }
                    Toggle("Boost with aria2c (16 connections)", boost) { boost = it }
                }
            }

            // ---- a playlist or channel ----
            if (kind == Kind.PLAYLIST) info?.let { inf ->
                PreviewCard(inf, previews)
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (inf.list.isEmpty()) "Playlist" else "${entryPicked.size} of ${inf.list.size} videos",
                            style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f)
                        )
                        if (inf.list.isNotEmpty()) {
                            if (entryPicked.size < inf.list.size) TextButton(onClick = { entryPicked.clear(); entryPicked.addAll(inf.list.indices) }) { Text("Select all") }
                            if (entryPicked.isNotEmpty()) TextButton(onClick = { entryPicked.clear() }) { Text("Clear") }
                        }
                    }
                    inf.list.forEachIndexed { i, e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { if (i in entryPicked) entryPicked.remove(i) else entryPicked.add(i) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(checked = i in entryPicked, onCheckedChange = { if (it) entryPicked.add(i) else entryPicked.remove(i) })
                            Text(e.title, Modifier.weight(1f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (e.durationSec > 0) Text(formatDuration(e.durationSec), fontSize = 12.sp, color = cs.onSurfaceVariant)
                        }
                    }
                }
                SectionCard(title = "Quality for all") {
                    ChipRow(listOf("Best" to "best", "1080p" to "h1080", "720p" to "h720", "480p" to "h480", "MP3" to "audio_mp3"), fmt) { fmt = it }
                    Toggle("Boost with aria2c (16 connections)", boost) { boost = it }
                }
            }

            // ---- photos of a post or gallery ----
            if (kind == Kind.PHOTOS) {
                GalleryGrid(posts, picked, listing, more, null, { recheck++ }, { loadMore++ }, null, previews, "items")
                if (posts.sumOf { it.files } > 1) SectionCard { Toggle("Pack into one ZIP file", zip) { zip = it } }
            }

            // ---- a whole profile ----
            if (kind == Kind.PROFILE) {
                SectionCard {
                    Text("\uD83D\uDC64  @$profileUser", style = MaterialTheme.typography.titleMedium)
                    Media.siteOf(url)?.takeIf { Media.loggedIn(ctx, it) }?.let { s ->
                        val who = Media.accountName(ctx, s)
                        Text(if (who.isNotBlank()) "Connected as @$who" else "Connected to ${s.label}", fontSize = 12.sp, color = cs.primary)
                    }
                    if (posts.isNotEmpty()) Text("${posts.size}${if (more) "+" else ""} posts found", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    else if (listing) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("What to download", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    ChipRow(
                        listOf("Everything (posts + reels)" to "posts,reels", "Posts only" to "posts", "Reels only" to "reels", "Pick from grid" to "pick"),
                        if (pickMode) "pick" else include
                    ) { if (it == "pick") pickMode = true else { pickMode = false; include = it } }
                }
                if (pickMode) GalleryGrid(posts, picked, listing, more, null, { recheck++ }, { loadMore++ }, null, previews, "posts")
                SectionCard {
                    Toggle("Pack everything into one ZIP file", zip) { zip = it }
                    if (!pickMode) NumField("Only the newest (number of posts, 0 = all)", limit, Modifier.fillMaxWidth()) { limit = it }
                    Text("Pace (wait between Instagram's pages)", fontSize = 14.sp)
                    ChipRow(listOf("Careful" to "careful", "Normal" to "normal", "Fast" to "fast"), pace) { pace = it }
                    Text(
                        when (pace) {
                            "careful" -> "6\u201312 s between pages. Slowest, safest for your account."
                            "fast" -> "1\u20132 s between pages. Quickest, but Instagram may block your account for a while if you download a lot."
                            else -> "3\u20136 s between pages. Good balance."
                        } + " Photos and videos themselves download at full speed.",
                        fontSize = 12.sp, color = cs.onSurfaceVariant
                    )
                    Toggle("Boost videos with aria2c (16 connections)", boost) { boost = it }
                }
            }

            if (ready) {
                SectionCard(title = "Save to") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dir, onValueChange = { dir = it }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(20.dp))
                        FilledTonalButton(onClick = { showDirs = true }) { Text("Browse") }
                    }
                    WhenRow(startAt) { startAt = it }
                }
                Text(
                    "Only download what you have the right to save. Copy-protected (DRM) streams can't be downloaded.",
                    fontSize = 11.sp, color = cs.onSurfaceVariant
                )
            }
        }

        if (ready) Surface(tonalElevation = 3.dp, shadowElevation = 6.dp, color = LocalLook.current.bar ?: cs.surface) {
            val inf = info
            val ext = when (fmt) { "audio_mp3" -> ".mp3"; "audio_m4a" -> ".m4a"; else -> ".mp4" }
            val label = when (kind) {
                Kind.VIDEO -> if (fmt.startsWith("audio")) "Download audio" else "Download video"
                Kind.PLAYLIST -> if (inf?.list.isNullOrEmpty()) "Download playlist" else "Download ${entryPicked.size} videos"
                Kind.PHOTOS -> if (picked.isNotEmpty()) "Download ${picked.size} selected" else "Download all"
                else -> when {
                    pickMode -> if (picked.isEmpty()) "Pick posts above" else "Download ${picked.size} posts"
                    include == "posts" -> "Download posts"
                    include == "reels" -> "Download reels"
                    else -> "Download everything"
                }
            }
            Button(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                enabled = !(kind == Kind.PROFILE && pickMode && picked.isEmpty()) && !(kind == Kind.PLAYLIST && inf?.list?.isNotEmpty() == true && entryPicked.isEmpty()),
                onClick = {
                    val u = url.trim()
                    val base = sanitizeName(inf?.title ?: if (kind == Kind.PROFILE) profileUser else "").take(110)
                        .ifBlank { (if (kind == Kind.PHOTOS || kind == Kind.PROFILE) "gallery-" else "video-") + System.currentTimeMillis() / 1000 }
                    val common = saved.copy(dir = dir, boost = boost, engine = EngineId.ARIA2, checksum = "", extraArgs = "")
                    Prefs.save(ctx, saved.copy(dir = dir))
                    when (kind) {
                        Kind.VIDEO -> {
                            val o = common.copy(kind = KIND_MEDIA, url = u, fileName = base + ext, mediaFormat = fmt, subs = subs && inf?.hasSubs == true, playlist = false, title = base)
                            DownloadManager.enqueue(o, base + ext, inf?.sizeBest ?: 0, startAt)
                        }
                        Kind.PLAYLIST -> {
                            val list = inf?.list.orEmpty()
                            if (list.isEmpty() || entryPicked.size == list.size) {
                                val o = common.copy(kind = KIND_MEDIA, url = u, fileName = base, mediaFormat = fmt, playlist = true, title = base)
                                DownloadManager.enqueue(o, base, 0, startAt)
                            } else entryPicked.sorted().forEach { i ->
                                val e = list[i]
                                val n = sanitizeName(e.title).take(110).ifBlank { "video-$i" } + ext
                                DownloadManager.enqueue(common.copy(kind = KIND_MEDIA, url = e.url, fileName = n, mediaFormat = fmt, playlist = false, title = e.title), n, 0, startAt)
                            }
                        }
                        Kind.PHOTOS -> {
                            val some = picked.isNotEmpty() && picked.size < posts.size
                            val range = if (some) posts.filter { it.key in picked }.flatMap { it.indices }.sorted().joinToString(",") else ""
                            val o = common.copy(kind = KIND_GALLERY, url = u, fileName = base, zip = zip && posts.sumOf { it.files } > 1, galleryRange = range, title = base)
                            DownloadManager.enqueue(o, base, 0, startAt)
                        }
                        else -> {
                            val chosen = posts.filter { it.key in picked }
                            val byLink = pickMode && chosen.isNotEmpty() && chosen.all { it.postUrl.isNotBlank() }
                            val o = common.copy(
                                kind = KIND_GALLERY, url = u, fileName = base, zip = zip, title = base, galleryPace = pace,
                                galleryLimit = if (pickMode) 0 else limit, galleryInclude = if (pickMode) "" else include,
                                galleryPick = if (byLink) chosen.joinToString("\n") { it.postUrl } else "",
                                galleryRange = if (pickMode && !byLink && chosen.isNotEmpty()) chosen.flatMap { it.indices }.sorted().joinToString(",") else ""
                            )
                            DownloadManager.enqueue(o, base, 0, startAt)
                        }
                    }
                    onStarted()
                }
            ) {
                Text(if (startAt > 0) "Schedule for " + Schedule.label(startAt) else label, Modifier.padding(vertical = 6.dp), fontSize = 16.sp)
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

/** Shown only when a site refused without a login. After logging in, the screen reads the link again by itself. */
@Composable
private fun LoginCard(site: Media.Site, onLogin: (Media.Site) -> Unit) {
    SectionCard {
        Text(
            if (site == Media.Site.INSTAGRAM) "Instagram shows whole profiles only to logged-in users, even public ones."
            else "${site.label} didn't show this without a login.",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            "Log in once: you type your password on ${site.label}'s own page, Master DM never sees it, " +
                "and it carries on by itself afterwards.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledTonalButton(onClick = { onLogin(site) }) { Text("Log in to ${site.label}") }
    }
}

@Composable
private fun PreviewCard(info: Media.Info, previews: Boolean = true) {
    val thumb by produceState<ImageBitmap?>(null, info.thumbnail, previews) {
        value = if (previews) withContext(Dispatchers.IO) { loadImage(info.thumbnail) } else null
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


/** Thumbnails of the posts; tap to pick some, or download everything when none is picked. */
@Composable
private fun GalleryGrid(
    posts: List<Media.GalleryPost>, picked: MutableList<String>, loading: Boolean, more: Boolean,
    error: String?, onRetry: () -> Unit, onMore: () -> Unit, login: (@Composable () -> Unit)?,
    previews: Boolean = true, noun: String = "posts"
) {
    val cs = MaterialTheme.colorScheme
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    posts.isEmpty() && loading -> "Loading $noun..."
                    posts.isEmpty() -> noun.replaceFirstChar { it.uppercase() }
                    picked.isEmpty() -> "${posts.size} $noun${if (more) "+" else ""} \u00B7 tap to pick, or download all"
                    else -> "${picked.size} of ${posts.size} picked"
                },
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f)
            )
            if (posts.isNotEmpty()) {
                if (picked.size < posts.size) TextButton(onClick = { picked.clear(); picked.addAll(posts.map { it.key }) }) { Text("Select all") }
                if (picked.isNotEmpty()) TextButton(onClick = { picked.clear() }) { Text("Clear") }
            }
        }
        if (loading && posts.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error != null && posts.isEmpty()) {
            Text(error, fontSize = 13.sp, color = cs.error)
            Text("You can still press Download: it tries again while downloading.", fontSize = 12.sp, color = cs.onSurfaceVariant)
            login?.invoke()
            TextButton(onClick = onRetry) { Text("Try again") }
        }
        posts.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { p ->
                    val on = p.key in picked
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                            .background(cs.surfaceContainerHighest)
                            .clickable { if (on) picked.remove(p.key) else picked.add(p.key) }
                    ) {
                        val img by produceState<ImageBitmap?>(null, p.thumb, previews) {
                            value = if (previews) withContext(Dispatchers.IO) { loadThumb(p.thumb) } else null
                        }
                        img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            ?: Text(if (p.videos > 0) "\u25B6" else "\uD83D\uDCF7", fontSize = 22.sp, color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                        if (p.videos > 0 || p.files > 1) {
                            Text(
                                buildString { if (p.videos > 0) append("\u25B6"); if (p.files > 1) append(" ${p.files}") }.trim(),
                                fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (on) {
                            Box(Modifier.fillMaxSize().background(cs.primary.copy(alpha = 0.35f)))
                            Box(
                                Modifier.align(Alignment.TopStart).padding(5.dp).size(22.dp).background(cs.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Text("\u2713", color = cs.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (posts.isNotEmpty() && (more || loading)) {
            OutlinedButton(onClick = onMore, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "Loading..." else "Load more")
            }
        }
    }
}

/** Small thumbnail (about 300 px), so a big grid stays light on memory. */
private fun loadThumb(url: String): ImageBitmap? = runCatching {
    if (url.isBlank()) return null
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000; c.readTimeout = 15000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36")
    val bytes = c.inputStream.use { it.readBytes() }
    val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, b)
    var s = 1
    while (b.outWidth / (s * 2) >= 300 && b.outHeight / (s * 2) >= 300) s *= 2
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
}.getOrNull()
