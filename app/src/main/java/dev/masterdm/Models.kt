package dev.masterdm

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class EngineId(val label: String, val bin: String) {
    HYDRA("Hydra", "hydra"),
    ARIA2("aria2c", "aria2c"),
    WGET2("Wget2", "wget2"),
    AXEL("Axel", "axel"),
    LFTP("lftp", "lftp"),
    CURL("curl", "curl")
}

/** How a download reaches the internet. */
enum class NetMode(val label: String) {
    SYSTEM("Automatic"),
    BOTH("Wi\u2011Fi + Mobile data"),
    WIFI("Wi\u2011Fi only"),
    CELL("Mobile data only");

    companion object {
        fun of(s: String): NetMode = values().firstOrNull { it.name == s } ?: SYSTEM
    }
}

/** Live numbers for one network (Wi-Fi or mobile data) while a download uses both. */
data class LaneStat(val label: String, val speed: Long, val active: Int, val bytes: Long, val enabled: Boolean)

const val KIND_FILE = "FILE"
const val KIND_MEDIA = "MEDIA"
const val KIND_GALLERY = "GALLERY"

/** What the list shows as the "engine" of a download. */
val DlOptions.engineLabel: String
    get() = when (kind) {
        KIND_MEDIA -> if (boost) "yt-dlp + aria2c" else "yt-dlp"
        KIND_GALLERY -> "gallery-dl"
        else -> engine.label
    }

val DEFAULT_DIR: String =
    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path + "/MasterDM"

/** Everything the user can tweak for one download. */
data class DlOptions(
    val engine: EngineId = EngineId.HYDRA,
    val url: String = "",
    val dir: String = DEFAULT_DIR,
    val fileName: String = "",
    /** 0 = automatic. */
    val connections: Int = 16,
    /** e.g. "2M", "500k". Empty = unlimited. */
    val speedLimit: String = "",
    val userAgent: String = "",
    val referer: String = "",
    /** One "Name: value" per line. */
    val headers: String = "",
    val cookie: String = "",
    /** user:password */
    val login: String = "",
    val proxy: String = "",
    val insecure: Boolean = false,
    val retries: Int = 5,
    val timeoutSec: Int = 30,
    /** sha256:HEX, sha1:HEX, md5:HEX or bare hex. Verified by the app after download. */
    val checksum: String = "",
    /** Raw extra arguments appended to the engine command. */
    val extraArgs: String = "",

    // ---- settings that only some engines have ----
    /** aria2c -s: number of pieces/connections (1-16). */
    val split: Int = 16,
    /** aria2c -k: smallest range worth splitting, in MiB (aria2c's own default is 20). */
    val minSplitMb: Int = 1,
    /** aria2c --file-allocation: none | prealloc | trunc | falloc. */
    val fileAlloc: String = "none",
    /** aria2c --lowest-speed-limit, e.g. "10K"; blank = off. */
    val lowestSpeed: String = "",
    /** Wget2 --chunk-size in MiB; 0 = off (single stream). */
    val chunkMb: Int = 1,
    /** Wget2 --http2. */
    val http2: Boolean = true,
    /** Wget2 --tcp-fastopen. */
    val tcpFastOpen: Boolean = false,
    /** Hydra --adaptive: treat the connection count as a ceiling and measure. */
    val adaptive: Boolean = false,
    /** Hydra --polite: one connection per host. */
    val polite: Boolean = false,
    /** Resume a partial file (Hydra, aria2c, Wget2; Axel always resumes by itself). */
    val resume: Boolean = true,
    /** IPv4 only (all four engines can do this). */
    val ipv4Only: Boolean = false,
    /** Hydra --max-redirs / Axel --max-redirect; 0 = engine default. */
    val maxRedirects: Int = 0,
    /** Hydra, aria2c, Wget2 --connect-timeout; 0 = engine default. */
    val connectTimeoutSec: Int = 0,
    /** NetMode name: SYSTEM, BOTH, WIFI or CELL. */
    val netMode: String = "SYSTEM",
    /** Stop using mobile data for this download after this many MB; 0 = no limit. */
    val cellCapMb: Int = 0,
    // ---- video / photo downloads (3.0) ----
    /** FILE = one of the six engines, MEDIA = yt-dlp (video/audio), GALLERY = gallery-dl (photos, profiles). */
    val kind: String = KIND_FILE,
    /** best, compat, h2160, h1440, h1080, h720, h480, h360, audio_mp3, audio_m4a */
    val mediaFormat: String = "best",
    val subs: Boolean = false,
    val playlist: Boolean = false,
    /** Let aria2c (16 connections) do the transfer for yt-dlp. */
    val boost: Boolean = true,
    /** gallery-dl: pack the result into one .zip. */
    val zip: Boolean = true,
    /** gallery-dl: only the newest N items (0 = all). */
    val galleryLimit: Int = 0,
    /** gallery-dl: only these posts (one link per line), chosen in the preview grid. */
    val galleryPick: String = "",
    /** gallery-dl: only these items by position, like "1,4,7-9" (sites without post links). */
    val galleryRange: String = "",
    /** gallery-dl: wait between a site's page requests: careful (6-12 s), normal (3-6 s) or fast (1-2.5 s). */
    val galleryPace: String = "normal",
    /** Instagram profile: posts,reels (everything), posts or reels. */
    val galleryInclude: String = "",
    /** Title shown in the list before the real file name is known. */
    val title: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("engine", engine.name)
        put("url", url)
        put("dir", dir)
        put("fileName", fileName)
        put("connections", connections)
        put("speedLimit", speedLimit)
        put("userAgent", userAgent)
        put("referer", referer)
        put("headers", headers)
        put("cookie", cookie)
        put("login", login)
        put("proxy", proxy)
        put("insecure", insecure)
        put("retries", retries)
        put("timeoutSec", timeoutSec)
        put("checksum", checksum)
        put("extraArgs", extraArgs)
        put("split", split)
        put("minSplitMb", minSplitMb)
        put("fileAlloc", fileAlloc)
        put("lowestSpeed", lowestSpeed)
        put("chunkMb", chunkMb)
        put("http2", http2)
        put("tcpFastOpen", tcpFastOpen)
        put("adaptive", adaptive)
        put("polite", polite)
        put("resume", resume)
        put("ipv4Only", ipv4Only)
        put("maxRedirects", maxRedirects)
        put("connectTimeoutSec", connectTimeoutSec)
        put("netMode", netMode)
        put("cellCapMb", cellCapMb)
        put("kind", kind)
        put("mediaFormat", mediaFormat)
        put("subs", subs)
        put("playlist", playlist)
        put("boost", boost)
        put("zip", zip)
        put("galleryLimit", galleryLimit)
        put("galleryPick", galleryPick)
        put("galleryRange", galleryRange)
        put("galleryPace", galleryPace)
        put("galleryInclude", galleryInclude)
        put("title", title)
    }

    companion object {
        fun fromJson(j: JSONObject): DlOptions = DlOptions(
            engine = runCatching { EngineId.valueOf(j.optString("engine")) }.getOrDefault(EngineId.HYDRA),
            url = j.optString("url", ""),
            dir = j.optString("dir", DEFAULT_DIR).ifBlank { DEFAULT_DIR },
            fileName = j.optString("fileName", ""),
            connections = j.optInt("connections", 16),
            speedLimit = j.optString("speedLimit", ""),
            userAgent = j.optString("userAgent", ""),
            referer = j.optString("referer", ""),
            headers = j.optString("headers", ""),
            cookie = j.optString("cookie", ""),
            login = j.optString("login", ""),
            proxy = j.optString("proxy", ""),
            insecure = j.optBoolean("insecure", false),
            retries = j.optInt("retries", 5),
            timeoutSec = j.optInt("timeoutSec", 30),
            checksum = j.optString("checksum", ""),
            extraArgs = j.optString("extraArgs", ""),
            split = j.optInt("split", 16),
            minSplitMb = j.optInt("minSplitMb", 1),
            fileAlloc = j.optString("fileAlloc", "none"),
            lowestSpeed = j.optString("lowestSpeed", ""),
            chunkMb = j.optInt("chunkMb", 1),
            http2 = j.optBoolean("http2", true),
            tcpFastOpen = j.optBoolean("tcpFastOpen", false),
            adaptive = j.optBoolean("adaptive", false),
            polite = j.optBoolean("polite", false),
            resume = j.optBoolean("resume", true),
            ipv4Only = j.optBoolean("ipv4Only", false),
            maxRedirects = j.optInt("maxRedirects", 0),
            connectTimeoutSec = j.optInt("connectTimeoutSec", 0),
            netMode = j.optString("netMode", "SYSTEM"),
            cellCapMb = j.optInt("cellCapMb", 0),
            kind = j.optString("kind", KIND_FILE),
            mediaFormat = j.optString("mediaFormat", "best"),
            subs = j.optBoolean("subs", false),
            playlist = j.optBoolean("playlist", false),
            boost = j.optBoolean("boost", true),
            zip = j.optBoolean("zip", true),
            galleryLimit = j.optInt("galleryLimit", 0),
            galleryPick = j.optString("galleryPick", ""),
            galleryRange = j.optString("galleryRange", ""),
            galleryPace = j.optString("galleryPace", "normal"),
            galleryInclude = j.optString("galleryInclude", ""),
            title = j.optString("title", "")
        )
    }
}

enum class JobStatus { QUEUED, RUNNING, DONE, FAILED, PAUSED }

/** One download in the list. (Named DlJob to avoid clashing with kotlinx.coroutines.Job.) */
data class DlJob(
    val id: Long,
    val opts: DlOptions,
    val fileName: String,
    val status: JobStatus = JobStatus.QUEUED,
    /** -1 = unknown. */
    val percent: Float = -1f,
    val downloaded: Long = 0,
    val total: Long = 0,
    val speed: Long = 0,
    val eta: String = "",
    val message: String = "",
    val log: List<String> = emptyList(),
    val command: String = "",
    val lanes: List<LaneStat> = emptyList(),
    val startedAt: Long = 0,
    /** Scheduled start time (epoch ms); 0 = start as soon as possible. */
    val startAt: Long = 0,
    /** When it finished (epoch ms), for the history. */
    val finishedAt: Long = 0
) {
    val outPath: String get() = File(opts.dir, fileName).path

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("opts", opts.toJson())
        put("fileName", fileName)
        put("status", status.name)
        put("percent", percent.toDouble())
        put("downloaded", downloaded)
        put("total", total)
        put("message", message)
        put("startAt", startAt)
        put("finishedAt", finishedAt)
    }

    companion object {
        fun fromJson(j: JSONObject): DlJob = DlJob(
            id = j.getLong("id"),
            opts = DlOptions.fromJson(j.getJSONObject("opts")),
            fileName = j.optString("fileName", "download.bin"),
            status = runCatching { JobStatus.valueOf(j.optString("status")) }.getOrDefault(JobStatus.PAUSED),
            percent = j.optDouble("percent", -1.0).toFloat(),
            downloaded = j.optLong("downloaded", 0),
            total = j.optLong("total", 0),
            message = j.optString("message", ""),
            startAt = j.optLong("startAt", 0),
            finishedAt = j.optLong("finishedAt", 0)
        )
    }
}

/**
 * Remembers settings separately for each engine (so aria2c keeps its own split size,
 * Wget2 its own chunk size, and so on) plus which engine was used last.
 * The URL and file name are never remembered.
 */
object Prefs {
    private const val FILE = "masterdm_prefs"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun lastEngine(ctx: Context): EngineId =
        runCatching { EngineId.valueOf(sp(ctx).getString("last_engine", "")!!) }.getOrDefault(EngineId.HYDRA)

    fun loadFor(ctx: Context, id: EngineId): DlOptions {
        val saved = sp(ctx).getString("opts_${id.name}", null)
        val base = runCatching { DlOptions.fromJson(JSONObject(saved!!)) }.getOrNull()
            ?: Engines.defaultsFor(id)
        return base.copy(engine = id, url = "", fileName = "")
    }

    fun load(ctx: Context): DlOptions = loadFor(ctx, lastEngine(ctx))

    fun save(ctx: Context, o: DlOptions) {
        sp(ctx).edit()
            .putString("opts_${o.engine.name}", o.copy(url = "", fileName = "", login = "", cookie = "").toJson().toString())
            .putString("last_engine", o.engine.name)
            .apply()
    }
}

/** App-wide settings (not per download). */
object AppSettings {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("masterdm_app", Context.MODE_PRIVATE)
    fun autoUpdate(ctx: Context) = sp(ctx).getBoolean("auto_update", true)
    fun setAutoUpdate(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("auto_update", v).apply()
    /**
     * The repository is fixed at build time (the one that built this APK): engine updates, About links
     * and problem reports always go there. It is public, so no token is needed.
     */
    @Suppress("UNUSED_PARAMETER")
    fun repo(ctx: Context): String = BuildConfig.REPO_SLUG

    /** Earlier versions let the user type a repo and a token; erase anything they saved. */
    fun forgetOldGithubSettings(ctx: Context) {
        val p = sp(ctx)
        if (p.contains("repo") || p.contains("gh_token") || p.contains("gh_token_enc")) {
            p.edit().remove("repo").remove("gh_token").remove("gh_token_enc").apply()
        }
    }
    /** How many downloads run at once; the rest wait in the queue. */
    fun maxParallel(ctx: Context) = sp(ctx).getInt("max_parallel", 3)
    fun setMaxParallel(ctx: Context, v: Int) = sp(ctx).edit().putInt("max_parallel", v.coerceIn(1, 8)).apply()
    fun wifiOnly(ctx: Context) = sp(ctx).getBoolean("wifi_only", false)
    fun setWifiOnly(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("wifi_only", v).apply()
    fun chargingOnly(ctx: Context) = sp(ctx).getBoolean("charging_only", false)
    fun setChargingOnly(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("charging_only", v).apply()
    fun theme(ctx: Context): String = sp(ctx).getString("theme", "SYSTEM") ?: "SYSTEM"
    fun setTheme(ctx: Context, v: String) = sp(ctx).edit().putString("theme", v).apply()
    fun lastCheck(ctx: Context) = sp(ctx).getLong("last_check", 0L)
    fun setLastCheck(ctx: Context, t: Long) = sp(ctx).edit().putLong("last_check", t).apply()
}

internal fun jobsToJson(list: List<DlJob>): String =
    JSONArray().also { a -> list.forEach { a.put(it.toJson()) } }.toString()

internal fun jobsFromJson(s: String): List<DlJob> = runCatching {
    val a = JSONArray(s)
    (0 until a.length()).map { DlJob.fromJson(a.getJSONObject(it)) }
}.getOrDefault(emptyList())


/** One finished download in the history (after "Clear" took it off the list). */
data class HistoryItem(
    val name: String,
    val path: String,
    val url: String,
    val size: Long,
    val engine: String,
    val finishedAt: Long
) {
    val site: String get() = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name); put("path", path); put("url", url); put("size", size); put("engine", engine); put("finishedAt", finishedAt)
    }

    companion object {
        fun of(j: DlJob) = HistoryItem(j.fileName, j.outPath, j.opts.url, maxOf(j.downloaded, j.total), j.opts.engineLabel,
            if (j.finishedAt > 0) j.finishedAt else j.id)

        fun listToJson(l: List<HistoryItem>): String = JSONArray().also { a -> l.forEach { a.put(it.toJson()) } }.toString()

        fun listFromJson(s: String): List<HistoryItem> = runCatching {
            val a = JSONArray(s)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                HistoryItem(o.optString("name"), o.optString("path"), o.optString("url"), o.optLong("size"),
                    o.optString("engine"), o.optLong("finishedAt"))
            }
        }.getOrDefault(emptyList())
    }
}
