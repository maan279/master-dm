package dev.masterdm

import android.content.Context
import android.net.Uri
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Video, audio and photo downloads: yt-dlp (1000+ sites) and gallery-dl (photos, whole profiles),
 * run by the Python 3.12, ffmpeg and QuickJS that ship inside the APK (youtubedl-android).
 *
 * yt-dlp and gallery-dl themselves live in the engine folder (usr/share/masterdm), so they arrive
 * with the signed weekly engine bundle just like aria2c and friends.
 */
object Media {
    private const val PKG_BASE = "youtubedl-android/packages"

    fun ytdlp(ctx: Context) = File(Engines.usr(ctx), "share/masterdm/yt-dlp")
    fun galleryDl(ctx: Context) = File(Engines.usr(ctx), "share/masterdm/gallery-dl.pyz")
    private fun native(ctx: Context) = File(ctx.applicationInfo.nativeLibraryDir)
    fun python(ctx: Context) = File(native(ctx), "libpython.so")
    fun ffmpeg(ctx: Context) = File(native(ctx), "libffmpeg.so")
    fun quickJs(ctx: Context) = File(native(ctx), "libqjs.so")
    private fun pyHome(ctx: Context) = File(ctx.noBackupFilesDir, "$PKG_BASE/python/usr")
    private fun ffLib(ctx: Context) = File(ctx.noBackupFilesDir, "$PKG_BASE/ffmpeg/usr/lib")
    private fun wrapDir(ctx: Context) = File(ctx.filesDir, "media-bin")

    @Volatile private var ready = false

    /** Unpacks Python and ffmpeg (first start after install/update, a few seconds). Returns an error or null. */
    @Synchronized
    fun ensure(ctx: Context): String? {
        val app = ctx.applicationContext
        return try {
            Engines.install(app)
            if (!ready) {
                YoutubeDL.getInstance().init(app)
                FFmpeg.getInstance().init(app)
            }
            writeAria2Launcher(app)
            when {
                !python(app).isFile -> "The video tools are missing from this build (Python)."
                !ytdlp(app).isFile -> "yt-dlp is missing from this build. Update the engines in Settings."
                else -> { ready = true; null }
            }
        } catch (e: Throwable) {
            "Could not prepare the video tools: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    /**
     * yt-dlp starts "aria2c" by name. Python's own OpenSSL is first on LD_LIBRARY_PATH, which breaks
     * the Termux-built aria2c, so this tiny launcher gives aria2c its own libraries and CA bundle.
     */
    private fun writeAria2Launcher(ctx: Context) {
        val dir = wrapDir(ctx).also { it.mkdirs() }
        val usr = Engines.usr(ctx).path
        val ca = Engines.caFile(ctx).path
        val f = File(dir, "aria2c")
        val text = "#!/system/bin/sh\n" +
            "export LD_LIBRARY_PATH='$usr/lib'\n" +
            "export OPENSSL_MODULES='$usr/lib/ossl-modules'\n" +
            "export SSL_CERT_FILE='$ca'\n" +
            "exec '$usr/bin/aria2c' --ca-certificate='$ca' \"\$@\"\n"
        if (!f.isFile || f.readText() != text) f.writeText(text)
        f.setReadable(true, false)
        f.setExecutable(true, false)
    }

    fun env(ctx: Context, o: DlOptions? = null): Map<String, String> {
        val home = File(ctx.filesDir, "home").also { it.mkdirs() }.path
        val py = pyHome(ctx).path
        return buildMap {
            put("LD_LIBRARY_PATH", "$py/lib:${ffLib(ctx).path}")
            put("PYTHONHOME", py)
            put("PYTHONPATH", ytdlp(ctx).path)
            put("PYTHONUTF8", "1")
            put("PYTHONIOENCODING", "utf-8")
            put("PYTHONDONTWRITEBYTECODE", "1")
            put("SSL_CERT_FILE", "$py/etc/tls/cert.pem")
            put("HOME", home)
            put("XDG_CACHE_HOME", ctx.cacheDir.path)
            put("XDG_CONFIG_HOME", "$home/.config")
            put("TMPDIR", ctx.cacheDir.path)
            put("PATH", "${wrapDir(ctx).path}:/system/bin")
            put("TERM", "dumb")
            if (o != null && o.proxy.isNotBlank()) {
                put("http_proxy", o.proxy.trim()); put("https_proxy", o.proxy.trim())
            }
        }
    }

    // ---- sites and logins -------------------------------------------------------

    enum class Site(val label: String, val domains: List<String>, val loginUrl: String, val sessionCookie: String) {
        INSTAGRAM("Instagram", listOf("instagram.com"), "https://www.instagram.com/accounts/login/", "sessionid"),
        FACEBOOK("Facebook", listOf("facebook.com", "fb.watch"), "https://m.facebook.com/login/", "c_user"),
        X("X (Twitter)", listOf("x.com", "twitter.com"), "https://x.com/i/flow/login", "auth_token"),
        TIKTOK("TikTok", listOf("tiktok.com"), "https://www.tiktok.com/login", "sessionid");

        val cookieHost get() = "https://www." + domains.first()
    }

    fun siteOf(url: String): Site? {
        val host = runCatching { Uri.parse(url.trim()).host.orEmpty().lowercase() }.getOrDefault("")
        return Site.values().firstOrNull { s -> s.domains.any { host == it || host.endsWith(".$it") } }
    }

    fun cookieFile(ctx: Context, s: Site) = File(ctx.noBackupFilesDir, "cookies/${s.name.lowercase()}.txt")
    fun loggedIn(ctx: Context, s: Site) = cookieFile(ctx, s).isFile

    /** Saves the browser cookies of a site (after the user logged in on the site's own page) in the Netscape format the tools read. */
    fun saveCookies(ctx: Context, s: Site, cookieHeader: String) {
        val exp = System.currentTimeMillis() / 1000 + 365L * 24 * 3600
        val domain = "." + s.domains.first()
        val lines = cookieHeader.split(';').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else {
                val name = part.substring(0, i).trim()
                val value = part.substring(i + 1).trim()
                "$domain\tTRUE\t/\tTRUE\t$exp\t$name\t$value"
            }
        }
        val f = cookieFile(ctx, s)
        f.parentFile?.mkdirs()
        f.writeText("# Netscape HTTP Cookie File\n" + lines.joinToString("\n") + "\n")
        f.setReadable(false, false); f.setReadable(true, true)
    }

    private fun acctPrefs(ctx: Context) = ctx.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    fun accountName(ctx: Context, s: Site): String = acctPrefs(ctx).getString("name_${s.name}", "").orEmpty()

    /** Looks up the logged-in Instagram username (shown as "Connected as @name"); other sites just say Connected. */
    fun rememberAccountName(ctx: Context, s: Site, cookieHeader: String) {
        if (s != Site.INSTAGRAM) return
        runCatching {
            val id = Regex("ds_user_id=(\\d+)").find(cookieHeader)?.groupValues?.get(1) ?: return
            val c = java.net.URL("https://i.instagram.com/api/v1/users/$id/info/").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 15000
            c.setRequestProperty("Cookie", cookieHeader)
            c.setRequestProperty("X-IG-App-ID", "936619743392459")
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36")
            val name = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONObject("user").optString("username")
            if (name.isNotBlank()) acctPrefs(ctx).edit().putString("name_${s.name}", name).apply()
        }
    }

    fun logOut(ctx: Context, s: Site) {
        cookieFile(ctx, s).delete()
        acctPrefs(ctx).edit().remove("name_${s.name}").apply()
        runCatching {
            val cm = android.webkit.CookieManager.getInstance()
            s.domains.forEach { d ->
                cm.getCookie("https://www.$d")?.split(';')?.forEach { c ->
                    val name = c.substringBefore('=').trim()
                    cm.setCookie("https://www.$d", "$name=; Max-Age=0; Domain=.$d; Path=/")
                }
            }
            cm.flush()
        }
    }

    /** Links whose photos only gallery-dl can fetch (profiles, image posts, galleries). */
    fun prefersGallery(url: String): Boolean {
        val u = url.lowercase()
        val ig = Regex("""instagram\.com/(?!p/|reel/|reels/|tv/|stories/)[\w.]+/?(\?.*)?$""")
        return ig.containsMatchIn(u) || listOf("pinterest.", "pin.it/", "imgur.com", "flickr.com", "deviantart.com", "tumblr.com", "/gallery/").any { u.contains(it) }
    }

    fun isProfile(url: String) =
        Regex("""instagram\.com/(?!p/|reel/|reels/|tv/|stories/)[\w.]+/?(\?.*)?$""").containsMatchIn(url.lowercase())

    // ---- yt-dlp info (preview before downloading) ------------------------------

    data class Info(
        val title: String,
        val uploader: String,
        val durationSec: Long,
        val thumbnail: String,
        val heights: List<Int>,
        val hasVideo: Boolean,
        val isPlaylist: Boolean,
        val entries: Int,
        val sizeBest: Long,
        val webpage: String,
        /** Size of the best video+audio at each height (bytes, 0 = unknown). */
        val sizeAt: Map<Int, Long> = emptyMap(),
        val audioSize: Long = 0,
        val hasSubs: Boolean = false,
        val list: List<Entry> = emptyList()
    )

    /** One video of a playlist or channel. */
    data class Entry(val title: String, val url: String, val durationSec: Long)

    sealed class InfoResult {
        data class Ok(val info: Info) : InfoResult()
        data class Err(val message: String, val needsLogin: Site?, val noVideo: Boolean) : InfoResult()
    }

    fun fetchInfo(ctx: Context, url: String): InfoResult {
        ensure(ctx)?.let { return InfoResult.Err(it, null, false) }
        val cmd = mutableListOf(
            python(ctx).path, ytdlp(ctx).path,
            "-J", "--flat-playlist", "--no-warnings", "--no-colors",
            "--js-runtimes", "quickjs:${quickJs(ctx).path}"
        )
        siteOf(url)?.let { s -> if (loggedIn(ctx, s)) cmd += listOf("--cookies", cookieFile(ctx, s).path) }
        cmd += url.trim()
        val out = StringBuilder()
        val err = StringBuilder()
        return try {
            val pb = ProcessBuilder(cmd).redirectInput(File("/dev/null"))
            pb.environment().putAll(env(ctx))
            val p = pb.start()
            val t = Thread { runCatching { p.errorStream.bufferedReader().forEachLine { if (err.length < 8000) err.appendLine(it) } } }.also { it.start() }
            p.inputStream.bufferedReader().use { r -> out.append(r.readText()) }
            if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly(); return InfoResult.Err("The site took too long to answer.", null, false) }
            t.join(2000)
            if (p.exitValue() != 0 || out.isBlank()) {
                val e = err.toString()
                val site = siteOf(url)
                val login = Regex("login|log in|sign in|cookies|empty media response|not granting access|private|rate-limit|Requested content is not available", RegexOption.IGNORE_CASE).containsMatchIn(e)
                val noVideo = Regex("no video|There is no video|No video formats|Unsupported URL", RegexOption.IGNORE_CASE).containsMatchIn(e)
                InfoResult.Err(plainInfoError(e), if (login) site else null, noVideo)
            } else InfoResult.Ok(parseInfo(JSONObject(out.toString())))
        } catch (e: Exception) {
            InfoResult.Err("Could not run yt-dlp: ${e.message}", null, false)
        }
    }

    private fun parseInfo(j: JSONObject): Info {
        val playlist = j.optString("_type") == "playlist"
        val heights = mutableSetOf<Int>()
        var hasVideo = false
        var best = 0L
        var audioBest = 0L
        val videoAt = HashMap<Int, Long>()      // biggest video-only stream per height
        val muxedAt = HashMap<Int, Long>()      // biggest stream that already has sound
        j.optJSONArray("formats")?.let { a ->
            for (i in 0 until a.length()) {
                val f = a.getJSONObject(i)
                val vc = f.optString("vcodec", "none")
                val ac = f.optString("acodec", "none")
                val h = f.optInt("height", 0)
                val sz = f.optLong("filesize", 0).takeIf { it > 0 } ?: f.optLong("filesize_approx", 0)
                if (vc != "none" && h > 0) {
                    hasVideo = true; heights += h
                    val m = if (ac == "none") videoAt else muxedAt
                    if (sz > (m[h] ?: 0)) m[h] = sz
                } else if (vc == "none" && ac != "none" && sz > audioBest) audioBest = sz
                if (sz > best) best = sz
            }
        }
        val sizeAt = heights.associateWith { h ->
            val v = videoAt[h] ?: 0
            if (v > 0) v + audioBest else muxedAt[h] ?: 0
        }
        val subs = j.optJSONObject("subtitles")?.let { o -> o.keys().asSequence().any { it != "live_chat" } } ?: false
        val list = j.optJSONArray("entries")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { e ->
                val u = e.optString("webpage_url").ifBlank { e.optString("url") }.let { x ->
                    if (x.startsWith("http")) x else if (e.optString("ie_key") == "Youtube" || x.length == 11) "https://www.youtube.com/watch?v=${e.optString("id", x)}" else x
                }
                Entry(e.optString("title").ifBlank { e.optString("id") }, u, e.optDouble("duration", 0.0).toLong())
            }.filter { it.url.startsWith("http") }
        }.orEmpty()
        if (!playlist && j.optJSONArray("formats") == null && j.optString("url").isNotBlank()) hasVideo = j.optString("vcodec", "") != "none"
        val thumb = j.optString("thumbnail").ifBlank {
            j.optJSONArray("thumbnails")?.let { a -> if (a.length() > 0) a.getJSONObject(a.length() - 1).optString("url") else "" } ?: ""
        }
        return Info(
            title = j.optString("title").ifBlank { j.optString("id", "video") },
            uploader = j.optString("uploader").ifBlank { j.optString("channel") },
            durationSec = j.optDouble("duration", 0.0).toLong(),
            thumbnail = thumb,
            heights = heights.sortedDescending(),
            hasVideo = hasVideo || playlist,
            isPlaylist = playlist,
            entries = j.optJSONArray("entries")?.length() ?: j.optInt("playlist_count", 0),
            sizeBest = best,
            webpage = j.optString("webpage_url"),
            sizeAt = sizeAt,
            audioSize = audioBest,
            hasSubs = subs,
            list = list
        )
    }

    fun plainInfoError(e: String): String {
        val last = e.lines().lastOrNull { it.contains("ERROR") }?.substringAfter("ERROR:")?.trim() ?: e.lines().lastOrNull { it.isNotBlank() }.orEmpty()
        return when {
            last.contains("Unsupported URL", true) -> "This link is not a supported video page. Try \"Find videos on a website\" instead."
            last.contains("DRM", true) -> "This video is protected (DRM) and can't be downloaded."
            last.contains("Private video", true) -> "This video is private."
            last.contains("not available in your country", true) || last.contains("geo", true) -> "This video is not available in your country."
            last.contains("Sign in to confirm your age", true) -> "This video is age-restricted. Log in to download it."
            last.contains("resolve", true) || last.contains("Network is unreachable", true) -> "Couldn't reach the site. Check your internet connection."
            else -> last.take(220).ifBlank { "yt-dlp could not read this link." }
        }
    }

    // ---- commands ---------------------------------------------------------------

    /** File that yt-dlp writes the final paths into (one per line). */
    fun pathsFile(ctx: Context, id: Long) = File(ctx.cacheDir, "media-out/job-$id.txt")

    fun galleryFolder(o: DlOptions, fileName: String) = File(o.dir, fileName.removeSuffix(".zip"))

    fun buildCommand(ctx: Context, o: DlOptions, id: Long, fileName: String): List<String> =
        if (o.kind == KIND_GALLERY) galleryCommand(ctx, o, fileName) else ytdlpCommand(ctx, o, id, fileName)

    private fun ytdlpCommand(ctx: Context, o: DlOptions, id: Long, fileName: String): List<String> {
        val c = mutableListOf(python(ctx).path, ytdlp(ctx).path)
        c += listOf(
            "--newline", "--no-colors", "--progress",
            "--progress-template", "download:MDLP|%(progress.status)s|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s",
            "--js-runtimes", "quickjs:${quickJs(ctx).path}",
            "--ffmpeg-location", ffmpeg(ctx).path,
            "--windows-filenames", "--no-mtime", "--embed-metadata",
            "-P", o.dir,
            "--print-to-file", "after_move:filepath", pathsFile(ctx, id).path
        )
        val base = fileName.substringBeforeLast('.').ifBlank { "%(title).150B" }
        c += listOf("-o", if (o.playlist) "%(playlist_title,playlist_id).80B/%(playlist_index)03d - %(title).120B.%(ext)s" else "$base.%(ext)s")
        c += if (o.playlist) "--yes-playlist" else "--no-playlist"
        when (o.mediaFormat) {
            "audio_mp3" -> c += listOf("-f", "ba/b", "-x", "--audio-format", "mp3", "--audio-quality", "0", "--embed-thumbnail")
            "audio_m4a" -> c += listOf("-f", "ba[ext=m4a]/ba/b", "-x", "--audio-format", "m4a", "--embed-thumbnail")
            "compat" -> c += listOf("-f", "bv*+ba/b", "-S", "vcodec:h264,res,acodec:m4a", "--merge-output-format", "mp4")
            "best" -> c += listOf("-f", "bv*+ba/b", "--merge-output-format", "mp4")
            else -> {
                val h = o.mediaFormat.removePrefix("h").toIntOrNull() ?: 1080
                c += listOf("-f", "bv*[height<=$h]+ba/b[height<=$h]/b", "--merge-output-format", "mp4")
            }
        }
        if (o.subs && !o.mediaFormat.startsWith("audio")) c += listOf("--write-subs", "--sub-langs", "all,-live_chat", "--embed-subs")
        if (o.boost) {
            c += listOf("--downloader", "aria2c", "--downloader-args", "aria2c:-x16 -s16 -k1M --summary-interval=1")
        }
        c += listOf("-N", "8") // parallel pieces for streamed (HLS/DASH) videos
        if (o.retries > 0) c += listOf("--retries", o.retries.toString(), "--fragment-retries", o.retries.toString())
        parseRate(o.speedLimit)?.let { c += listOf("-r", it.toString()) }
        if (o.proxy.isNotBlank()) c += listOf("--proxy", o.proxy.trim())
        if (o.userAgent.isNotBlank()) c += listOf("--user-agent", o.userAgent.trim())
        if (o.referer.isNotBlank()) c += listOf("--referer", o.referer.trim())
        o.headers.lines().map { it.trim() }.filter { it.contains(':') }.forEach { c += listOf("--add-header", it) }
        if (o.cookie.isNotBlank()) c += listOf("--add-header", "Cookie: ${o.cookie.trim()}")
        siteOf(o.url)?.let { s -> if (loggedIn(ctx, s)) c += listOf("--cookies", cookieFile(ctx, s).path) }
        c += splitArgs(o.extraArgs)
        c += o.url.trim()
        return c
    }

    private fun galleryCommand(ctx: Context, o: DlOptions, fileName: String): List<String> {
        val c = mutableListOf(python(ctx).path, galleryDl(ctx).path)
        c += listOf("-D", galleryFolder(o, fileName).path, "--no-colors")
        // Wait between page requests (gallery-dl's own Instagram default is 6-12 s, which makes profiles crawl).
        c += listOf("-o", "sleep-request=" + paceOf(o.galleryPace))
        // A whole Instagram profile: the Reels tab too, not only the Posts grid.
        if (o.galleryPick.isBlank() && siteOf(o.url) == Site.INSTAGRAM && isProfile(o.url)) c += listOf("-o", "include=" + o.galleryInclude.ifBlank { "posts,reels" })
        // Videos in the best quality go through yt-dlp (loaded as a module), with ffmpeg to join
        // video and audio and, with boost, aria2c on 16 connections.
        val yArgs = org.json.JSONArray().apply {
            listOf("--ffmpeg-location", ffmpeg(ctx).path, "--js-runtimes", "quickjs:${quickJs(ctx).path}",
                "--merge-output-format", "mp4", "-N", "8").forEach { put(it) }
            if (o.boost) listOf("--downloader", "aria2c", "--downloader-args", "aria2c:-x16 -s16 -k1M").forEach { put(it) }
        }
        c += listOf("-o", "cmdline-args=$yArgs")
        if (o.galleryRange.isNotBlank()) c += listOf("--range", o.galleryRange.trim())
        else if (o.galleryLimit > 0 && o.galleryPick.isBlank()) c += listOf("--range", "1-${o.galleryLimit}")
        if (o.retries > 0) c += listOf("-R", o.retries.toString())
        parseRate(o.speedLimit)?.let { c += listOf("-r", it.toString()) }
        if (o.proxy.isNotBlank()) c += listOf("--proxy", o.proxy.trim())
        if (o.userAgent.isNotBlank()) c += listOf("-o", "extractor.user-agent=${o.userAgent.trim()}")
        siteOf(o.url)?.let { s -> if (loggedIn(ctx, s)) c += listOf("--cookies", cookieFile(ctx, s).path) }
        c += splitArgs(o.extraArgs)
        val picked = o.galleryPick.lines().map { it.trim() }.filter { it.startsWith("http") }
        if (picked.isNotEmpty()) c += picked else c += o.url.trim()
        return c
    }

    // ---- gallery preview (list posts without downloading) ----------------------

    /** One post of a profile or gallery: its files share the post's link. */
    data class GalleryPost(
        val key: String,
        val postUrl: String,
        val thumb: String,
        val files: Int,
        val videos: Int,
        /** Positions of its files in the whole listing (1 = newest), for sites without post links. */
        val indices: List<Int>
    )

    sealed class ListResult {
        data class Ok(val posts: List<GalleryPost>, val resolvedUrl: String, val more: Boolean) : ListResult()
        data class Err(val message: String, val needsLogin: Site?) : ListResult()
    }

    fun paceOf(p: String) = when (p) { "careful" -> "6.0-12.0"; "fast" -> "1.0-2.5"; else -> "3.0-6.0" }

    private fun runGalleryJson(ctx: Context, url: String, range: String?): Pair<String, String> {
        // A preview needs only a few requests, so a short wait is safe.
        val cmd = mutableListOf(python(ctx).path, galleryDl(ctx).path, "-j", "--no-colors", "-o", "sleep-request=1.0-2.0")
        if (range != null) cmd += listOf("--range", range)
        siteOf(url)?.let { s -> if (loggedIn(ctx, s)) cmd += listOf("--cookies", cookieFile(ctx, s).path) }
        cmd += url
        val pb = ProcessBuilder(cmd).redirectInput(File("/dev/null"))
        pb.environment().putAll(env(ctx))
        val p = pb.start()
        val err = StringBuilder()
        val t = Thread { runCatching { p.errorStream.bufferedReader().forEachLine { if (err.length < 8000) err.appendLine(it) } } }.also { it.start() }
        val out = p.inputStream.bufferedReader().use { it.readText() }
        if (!p.waitFor(150, TimeUnit.SECONDS)) p.destroyForcibly()
        t.join(2000)
        // In -j mode errors come inside the output as [-1, {"error": ..., "message": ...}].
        runCatching {
            val a = org.json.JSONArray(out)
            for (i in 0 until a.length()) {
                val m = a.optJSONArray(i) ?: continue
                if (m.optInt(0) == -1) m.optJSONObject(1)?.let { e -> err.appendLine("[error] ${e.optString("error")}: ${e.optString("message")}") }
            }
        }
        return out to err.toString()
    }

    /**
     * Lists [count] files starting at file number [from] (1-based) and groups them into posts.
     * A profile link first points on to its "posts" page; that step is followed once and
     * returned as resolvedUrl, so "Load more" can ask for the next files directly.
     */
    fun listGallery(ctx: Context, url: String, from: Int, count: Int, resolved: String? = null, perFile: Boolean = false): ListResult {
        ensure(ctx)?.let { return ListResult.Err(it, null) }
        return try {
            var target = resolved ?: url.trim()
            val igUser = Regex("""instagram\.com/([\w.]+)/?(\?.*)?$""", RegexOption.IGNORE_CASE).find(url.trim())?.groupValues?.get(1)
            if (resolved == null && siteOf(url) == Site.INSTAGRAM && isProfile(url) && igUser != null) {
                target = "https://www.instagram.com/$igUser/posts/"
            } else if (resolved == null) {
                // One step without a range, to see whether this link only points on to other pages.
                val (out, err) = runGalleryJson(ctx, target, "1-1")
                val a = runCatching { org.json.JSONArray(out) }.getOrNull()
                    ?: return listErr(url, err)
                val urls = (0 until a.length()).mapNotNull { a.optJSONArray(it) }
                if (urls.none { it.optInt(0) == 3 }) {
                    val q = urls.firstOrNull { it.optInt(0) == 6 }?.optString(1)
                    if (q.isNullOrBlank()) return listErr(url, err.ifBlank { "Nothing to download was found at this link." })
                    target = q
                }
            }
            val (out, err) = runGalleryJson(ctx, target, "$from-${from + count - 1}")
            val a = runCatching { org.json.JSONArray(out) }.getOrNull() ?: return listErr(url, err)
            val isIg = siteOf(url) == Site.INSTAGRAM
            val order = LinkedHashMap<String, MutableList<Triple<Int, String, JSONObject>>>()
            var n = 0
            for (i in 0 until a.length()) {
                val m = a.optJSONArray(i) ?: continue
                if (m.optInt(0) != 3) continue
                val fileUrl = m.optString(1)
                val kw = m.optJSONObject(2) ?: JSONObject()
                val key = if (perFile) "f${from + n}" else kw.optString("post_shortcode").ifBlank { kw.optString("shortcode") }
                    .ifBlank { kw.optString("post_id") }.ifBlank { kw.optString("id") }.ifBlank { fileUrl }
                order.getOrPut(key) { mutableListOf() } += Triple(from + n, fileUrl, kw)
                n++
            }
            if (n == 0 && from == 1) return listErr(url, err.ifBlank { "No photos or videos were found at this link." })
            val posts = order.map { (key, files) ->
                fun isVid(f: Triple<Int, String, JSONObject>) =
                    f.third.optString("extension").lowercase() in setOf("mp4", "webm", "mov", "m4v") ||
                        f.third.optString("video_url").isNotBlank()
                val first = files.first()
                val thumb = files.firstNotNullOfOrNull { f -> f.third.optString("display_url").ifBlank { null } }
                    ?: files.firstOrNull { !isVid(it) }?.second ?: first.third.optString("thumbnail")
                val sc = first.third.optString("post_shortcode").ifBlank { first.third.optString("shortcode") }
                val postUrl = when {
                    isIg && sc.isNotBlank() -> "https://www.instagram.com/p/$sc/"
                    else -> first.third.optString("post_url")
                }
                GalleryPost(key, postUrl, thumb, files.size, files.count { isVid(it) }, files.map { it.first })
            }
            ListResult.Ok(posts, target, n >= count)
        } catch (e: Exception) {
            ListResult.Err("Could not read the link: ${e.message}", null)
        }
    }

    private fun listErr(url: String, err: String): ListResult.Err {
        val site = siteOf(url)
        val login = Regex("login|log in|sign in|cookies|AuthRequired|NotFoundError|401|rate-limit|challenge|private", RegexOption.IGNORE_CASE).containsMatchIn(err)
        val msg = when {
            login && site != null -> "${site.label} didn't show the posts without a login."
            err.isBlank() -> "The site didn't answer. Check your internet and try again."
            else -> err.lines().lastOrNull { it.contains("error", true) }?.substringAfter("]")?.trim()?.take(200)
                ?: "Could not list the posts."
        }
        return ListResult.Err(msg, if (login) site else null)
    }

    /** Zips a folder into <folder>.zip (stored, photos and videos are already compressed) and deletes the folder. */
    fun zipFolder(dir: File): File {
        val zip = File(dir.parentFile, dir.name + ".zip")
        java.util.zip.ZipOutputStream(zip.outputStream().buffered()).use { z ->
            z.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                z.putNextEntry(java.util.zip.ZipEntry(f.relativeTo(dir).path))
                f.inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
        dir.deleteRecursively()
        return zip
    }

    // ---- progress -----------------------------------------------------------------

    /** Parses yt-dlp's progress template line (MDLP|status|done|total|estimate|speed|eta). */
    fun parseProgress(line: String): Prog? {
        if (!line.startsWith("MDLP|")) return null
        val p = line.split('|')
        if (p.size < 7) return null
        fun num(s: String) = s.trim().toDoubleOrNull()
        val done = num(p[2])?.toLong()
        val total = (num(p[3]) ?: num(p[4]))?.toLong()?.takeIf { it > 0 }
        val speed = num(p[5])?.toLong()
        val eta = num(p[6])?.toLong()?.let { formatDuration(it) }
        val pct = if (done != null && total != null) (done * 100f / total).coerceIn(0f, 100f) else null
        return Prog(percent = pct, downloaded = done, total = total, speed = speed, eta = eta)
    }

    /** A short human message for yt-dlp's stage lines, or null. */
    fun stageOf(line: String): String? = when {
        line.startsWith("[Merger]") -> "Joining video and audio..."
        line.startsWith("[ExtractAudio]") -> "Converting the audio..."
        line.startsWith("[EmbedSubtitle]") -> "Adding subtitles..."
        line.startsWith("[EmbedThumbnail]") || line.startsWith("[Metadata]") -> "Finishing up..."
        line.startsWith("[download] Destination:") -> "Downloading " + File(line.substringAfter("Destination:").trim()).name
        line.startsWith("[download] Downloading item") -> line.removePrefix("[download] ").trim()
        line.contains("Solving JS challenges") -> "Reading the video page..."
        else -> null
    }

    /** One plain sentence for a failed video/photo download. */
    fun plainError(o: DlOptions, all: String): String? {
        fun has(vararg k: String) = k.any { all.contains(it, ignoreCase = true) }
        val site = siteOf(o.url)
        return when {
            has("DRM") -> "This video is protected (DRM) and can't be downloaded."
            site != null && has("login", "log in", "cookies", "empty media response", "not granting access", "NotFoundError", "AuthRequired", "401", "rate-limit", "challenge") ->
                "${site.label} wants a login for this. Tap Log in: the download continues by itself."
            has("Private video") -> "This video is private."
            has("Unsupported URL") -> "This link is not a supported video page. Try \"Find videos on a website\" instead."
            has("Sign in to confirm") -> "The site wants you to log in for this video."
            has("No video formats", "There is no video") -> "There is no video here."
            has("Requested format is not available") -> "That quality is not available for this video. Choose Best and try again."
            else -> null
        }
    }
}
