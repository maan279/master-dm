package dev.masterdm

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/** What the Settings screen shows about engine versions. */
data class UpdateState(
    /** Engine name -> version text, from the engines installed right now. */
    val installed: Map<String, String> = emptyMap(),
    val installedBundle: String = "",
    /** Versions in the newest engine bundle online, or null if none is newer. */
    val availableVersions: Map<String, String>? = null,
    val availableBundle: String = "",
    val busy: Boolean = false,
    val status: String = "",
    val canRollBack: Boolean = false
)

/**
 * Keeps the engines current. GitHub Actions (this app's own repo) rebuilds the engines every week and
 * publishes them as a release called "engines" (engines.zip + versions.json). The app compares the
 * bundle id, downloads the zip, checks its SHA-256, swaps it in, tests that the engines still start,
 * and keeps the old set so it can roll back.
 */
object Updater {
    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private fun root(ctx: Context) = Engines.root(ctx)
    private fun usr(ctx: Context) = Engines.usr(ctx)
    private fun backup(ctx: Context) = File(root(ctx), "usr.bak")

    /** Reads the versions file that belongs to the engines currently installed. */
    fun refreshLocal(ctx: Context) {
        Engines.install(ctx)
        val f = File(usr(ctx), "versions.json")
        val m = linkedMapOf<String, String>()
        var bundle = ""
        runCatching {
            val j = JSONObject(f.readText())
            bundle = j.optString("bundle", "")
            for (k in j.keys()) if (k != "bundle" && k != "sha256" && k != "size" && k != "built") m[k] = j.optString(k)
        }
        _state.value = _state.value.copy(installed = m, installedBundle = bundle, canRollBack = backup(ctx).isDirectory)
    }

    private fun say(s: String, busy: Boolean = _state.value.busy) {
        _state.value = _state.value.copy(status = s, busy = busy)
    }

    /** Opens a GitHub URL, following redirects to GitHub's file storage. */
    private fun open(url: String, accept: String): HttpURLConnection {
        var u = url
        repeat(6) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 20000
            c.readTimeout = 60000
            c.setRequestProperty("Accept", accept)
            c.setRequestProperty("User-Agent", "MasterDM")
            val code = c.responseCode
            if (code in 300..399) {
                u = c.getHeaderField("Location") ?: throw IllegalStateException("Redirect without a target")
                c.disconnect()
            } else if (code in 200..299) {
                return c
            } else {
                val hint = when (code) {
                    404 -> " (the 'engines' release was not found; try again later)"
                    401, 403 -> " (GitHub refused the request, maybe its hourly limit; try again later)"
                    else -> ""
                }
                throw IllegalStateException("GitHub answered $code$hint")
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private data class Remote(val bundle: String, val versions: Map<String, String>, val sha: String, val zipUrl: String, val sigUrl: String)

    private fun fetchRemote(ctx: Context): Remote {
        val repo = AppSettings.repo(ctx)
        if (repo.isBlank()) throw IllegalStateException("This build does not know its GitHub repository, so it cannot update engines.")
        val rel = open("https://api.github.com/repos/$repo/releases/tags/engines", "application/vnd.github+json")
            .let { c -> c.inputStream.use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) } }
        val assets = rel.getJSONArray("assets")
        var verUrl = ""
        var zipUrl = ""
        var sigUrl = ""
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            when (a.getString("name")) {
                "versions.json" -> verUrl = a.getString("url")
                "engines.zip" -> zipUrl = a.getString("url")
                "engines.sig" -> sigUrl = a.getString("url")
            }
        }
        if (sigUrl.isEmpty()) throw IllegalStateException("The engine bundle has no signature, so it will not be installed.")
        if (verUrl.isEmpty() || zipUrl.isEmpty()) throw IllegalStateException("The 'engines' release has no engines.zip / versions.json yet.")
        val j = open(verUrl, "application/octet-stream").let { c ->
            c.inputStream.use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) }
        }
        val m = linkedMapOf<String, String>()
        for (k in j.keys()) if (k != "bundle" && k != "sha256" && k != "size" && k != "built") m[k] = j.optString(k)
        return Remote(j.optString("bundle", ""), m, j.optString("sha256", ""), zipUrl, sigUrl)
    }

    /** Looks online for a newer engine bundle. Returns true when there is one. */
    suspend fun check(ctx: Context): Boolean = withContext(Dispatchers.IO) {
        if (_state.value.busy) return@withContext false
        say("Checking for engine updates...", busy = true)
        try {
            refreshLocal(ctx)
            val r = fetchRemote(ctx)
            AppSettings.setLastCheck(ctx, System.currentTimeMillis())
            val newer = r.bundle.isNotBlank() && r.bundle > _state.value.installedBundle
            _state.value = _state.value.copy(
                availableVersions = if (newer) r.versions else null,
                availableBundle = if (newer) r.bundle else "",
                busy = false,
                status = if (newer) "Update available (${r.bundle})" else "Engines are up to date"
            )
            newer
        } catch (e: Exception) {
            say("Update check failed: ${e.message}", busy = false)
            false
        }
    }

    /** Downloads and installs the newest bundle. Refuses while downloads are running. */
    suspend fun apply(ctx: Context): Boolean = withContext(Dispatchers.IO) {
        if (_state.value.busy) return@withContext false
        if (DownloadManager.jobs.value.any { it.status == JobStatus.RUNNING }) {
            say("Pause running downloads first, then update.", busy = false)
            return@withContext false
        }
        say("Preparing update...", busy = true)
        val zip = File(ctx.cacheDir, "engines-update.zip")
        try {
            refreshLocal(ctx)
            val r = fetchRemote(ctx)
            if (r.bundle.isNotBlank() && r.bundle <= _state.value.installedBundle) {
                say("Engines are up to date", busy = false)
                return@withContext false
            }
            // download
            val c = open(r.zipUrl, "application/octet-stream")
            val total = c.contentLengthLong
            val md = MessageDigest.getInstance("SHA-256")
            var got = 0L
            var lastSay = 0L
            c.inputStream.use { i ->
                zip.outputStream().use { o ->
                    val buf = ByteArray(65536)
                    while (true) {
                        val n = i.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        md.update(buf, 0, n)
                        got += n
                        val now = System.currentTimeMillis()
                        if (now - lastSay > 400) {
                            lastSay = now
                            say("Downloading engines ${formatBytes(got)}" + if (total > 0) " / ${formatBytes(total)}" else "")
                        }
                    }
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (r.sha.isNotBlank() && !hex.equals(r.sha, ignoreCase = true)) {
                throw IllegalStateException("Downloaded file does not match its checksum; update cancelled.")
            }

            // The signature is what proves the bundle is yours; the checksum alone only proves it arrived intact.
            if (!Integrity.hasBundleKey(ctx)) {
                throw IllegalStateException("This build has no official update key inside it, so updates are switched off.")
            }
            say("Checking signature...")
            val sig = open(r.sigUrl, "application/octet-stream").inputStream.use { it.readBytes() }
            if (!Integrity.verifyBundle(ctx, zip, sig)) {
                throw IllegalStateException("The engine bundle's signature is not valid. Update refused.")
            }

            say("Installing...")
            val root = root(ctx)
            val staging = File(root, "usr.new")
            staging.deleteRecursively()
            ZipInputStream(zip.inputStream().buffered()).use { zin ->
                while (true) {
                    val e = zin.nextEntry ?: break
                    val dest = File(staging, e.name.removePrefix("usr/")).canonicalFile
                    if (!dest.path.startsWith(staging.canonicalPath)) continue // never write outside the folder
                    if (e.isDirectory) dest.mkdirs() else {
                        dest.parentFile?.mkdirs()
                        dest.outputStream().use { zin.copyTo(it) }
                    }
                }
            }
            File(staging, "bin").listFiles()?.forEach { it.setReadable(true, false); it.setExecutable(true, false) }

            // keep the old set, put the new one in place
            backup(ctx).deleteRecursively()
            if (!usr(ctx).renameTo(backup(ctx))) throw IllegalStateException("Could not set the old engines aside.")
            if (!staging.renameTo(usr(ctx))) {
                backup(ctx).renameTo(usr(ctx))
                throw IllegalStateException("Could not put the new engines in place.")
            }

            // make sure the new engines still start; otherwise go back
            val bad = selfTest(ctx)
            if (bad != null) {
                usr(ctx).deleteRecursively()
                backup(ctx).renameTo(usr(ctx))
                say("New engines failed a start-up test ($bad); kept the old ones.", busy = false)
                refreshLocal(ctx)
                return@withContext false
            }
            refreshLocal(ctx)
            _state.value = _state.value.copy(availableVersions = null, availableBundle = "", busy = false, status = "Engines updated (${r.bundle})")
            true
        } catch (e: Exception) {
            say("Update failed: ${e.message}", busy = false)
            false
        } finally {
            zip.delete()
            File(root(ctx), "usr.new").deleteRecursively()
        }
    }

    /** Runs each engine with --version. Returns the name of the first one that fails, or null. */
    private fun selfTest(ctx: Context): String? {
        val env = Engines.env(ctx, Engines.defaultsFor(EngineId.ARIA2))
        for (id in EngineId.values()) {
            val f = Engines.bin(ctx, id)
            if (!f.isFile) continue
            val ok = runCatching {
                val pb = ProcessBuilder(f.path, "--version").redirectErrorStream(true)
                pb.environment().putAll(env)
                val p = pb.start()
                p.inputStream.readBytes()
                if (!p.waitFor(15, TimeUnit.SECONDS)) { p.destroyForcibly(); false } else p.exitValue() == 0
            }.getOrDefault(false)
            if (!ok) return id.label
        }
        // yt-dlp from the new set must still run with the Python inside the app.
        if (Media.ytdlp(ctx).isFile && Media.ensure(ctx) == null) {
            val ok = runCatching {
                val pb = ProcessBuilder(Media.python(ctx).path, Media.ytdlp(ctx).path, "--version").redirectErrorStream(true)
                pb.environment().putAll(Media.env(ctx))
                val p = pb.start()
                p.inputStream.readBytes()
                if (!p.waitFor(60, TimeUnit.SECONDS)) { p.destroyForcibly(); false } else p.exitValue() == 0
            }.getOrDefault(false)
            if (!ok) return "yt-dlp"
        }
        return null
    }

    suspend fun rollBack(ctx: Context): Boolean = withContext(Dispatchers.IO) {
        if (DownloadManager.jobs.value.any { it.status == JobStatus.RUNNING }) {
            say("Pause running downloads first.", busy = false)
            return@withContext false
        }
        val bak = backup(ctx)
        if (!bak.isDirectory) {
            say("There is no earlier version to go back to.", busy = false)
            return@withContext false
        }
        val tmp = File(root(ctx), "usr.swap")
        tmp.deleteRecursively()
        usr(ctx).renameTo(tmp)
        bak.renameTo(usr(ctx))
        tmp.renameTo(bak) // the replaced set becomes the new backup, so rolling back twice returns
        refreshLocal(ctx)
        say("Went back to the earlier engines.", busy = false)
        true
    }

    /** Called when the app opens: checks about twice a day and installs by itself if switched on. */
    suspend fun autoCheck(ctx: Context) {
        refreshLocal(ctx)
        if (!AppSettings.autoUpdate(ctx)) return
        if (AppSettings.repo(ctx).isBlank()) return
        if (System.currentTimeMillis() - AppSettings.lastCheck(ctx) < 12L * 3600 * 1000) return
        if (check(ctx)) apply(ctx)
    }
}
