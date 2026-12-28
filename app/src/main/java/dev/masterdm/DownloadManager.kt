package dev.masterdm

import android.content.Context
import android.content.Intent
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns every download. Each download is one engine process; this class starts it,
 * reads its output for progress, and turns the exit code into a final state.
 * The UI and the foreground service both just watch [jobs].
 */
object DownloadManager {
    private const val TAG = "MasterDM"
    private const val TAIL_LINES = 25
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _jobs = MutableStateFlow<List<DlJob>>(emptyList())
    val jobs: StateFlow<List<DlJob>> = _jobs.asStateFlow()

    private val procs = ConcurrentHashMap<Long, Process>()
    private val stopReason = ConcurrentHashMap<Long, JobStatus>()
    private val lastUi = ConcurrentHashMap<Long, Long>()
    private val lastParsed = ConcurrentHashMap<Long, Long>()
    private val galleryCount = ConcurrentHashMap<Long, Int>()
    @Volatile private var inited = false

    /** Finished downloads moved out of the list by "Clear": kept (encrypted) so they stay searchable. */
    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    /** Total speed of all running downloads, one sample per second (newest last), for the speed graph. */
    private val _speedHistory = MutableStateFlow<List<Long>>(List(60) { 0L })
    val speedHistory: StateFlow<List<Long>> = _speedHistory.asStateFlow()

    fun init(ctx: Context) {
        if (inited) return
        inited = true
        app = ctx.applicationContext
        scope.launch {
            while (true) {
                delay(1500)
                runCatching { schedule() }
            }
        }
        scope.launch {
            while (true) {
                delay(2000)
                runCatching { Widget.refresh(app, _jobs.value) }
            }
        }
        scope.launch {
            while (true) {
                delay(1000)
                val sum = _jobs.value.filter { it.status == JobStatus.RUNNING }.sumOf { it.speed }
                _speedHistory.update { (it + sum).takeLast(60) }
            }
        }
        val f = File(app.filesDir, "jobs.json")
        if (f.exists()) {
            val raw = f.readText()
            val text = if (raw.trimStart().startsWith("[")) raw else SecureStore.decrypt(raw.trim())
            _jobs.value = jobsFromJson(text).map {
                if (it.status == JobStatus.QUEUED && it.startAt > 0) it // scheduled: keep waiting for its time
                else if (it.status == JobStatus.RUNNING || it.status == JobStatus.QUEUED)
                    it.copy(status = JobStatus.PAUSED, speed = 0, message = "Interrupted - press Resume")
                else it
            }
        }
        pruneRawLogs()
        runCatching {
            val h = File(app.filesDir, "history.json")
            if (h.exists()) {
                val raw = h.readText()
                val text = if (raw.trimStart().startsWith("[")) raw else SecureStore.decrypt(raw.trim())
                _history.value = HistoryItem.listFromJson(text)
            }
        }
        Schedule.arm(app, _jobs.value)
    }

    private fun saveHistory() {
        runCatching {
            val json = HistoryItem.listToJson(_history.value)
            val enc = runCatching { SecureStore.encrypt(json) }.getOrDefault("")
            File(app.filesDir, "history.json").writeText(enc.ifEmpty { json })
        }
    }

    fun clearHistory() { _history.value = emptyList(); saveHistory() }

    fun forgetHistory(item: HistoryItem) { _history.update { l -> l.filter { it != item } }; saveHistory() }

    /** Full engine logs are only kept for downloads still in the list. */
    private fun pruneRawLogs() {
        val keep = _jobs.value.map { "job-${it.id}.log" }.toSet()
        File(app.cacheDir, "engine-logs").listFiles()?.forEach { f ->
            if (f.name !in keep) runCatching { f.delete() }
        }
    }

    /** Starts waiting downloads, oldest first, while there are free slots and the Wi-Fi / charger rules allow. */
    private fun schedule() {
        val max = AppSettings.maxParallel(app)
        var free = max - _jobs.value.count { it.status == JobStatus.RUNNING }
        val now = System.currentTimeMillis()
        for (j in _jobs.value.filter { it.status == JobStatus.QUEUED }.sortedBy { it.id }) {
            if (j.startAt > now) {
                val msg = "Starts " + Schedule.label(j.startAt)
                if (j.message != msg) update(j.id, persist = false) { it.copy(message = msg) }
                continue
            }
            if (free <= 0) {
                if (j.message != "Waiting for a free slot") update(j.id, persist = false) { it.copy(message = "Waiting for a free slot") }
                continue
            }
            val why = Rules.blockReason(app, j.opts)
            if (why != null) {
                if (j.message != why) update(j.id, persist = false) { it.copy(message = why) }
                continue
            }
            start(j.id)
            free--
        }
    }

    private fun save() {
        runCatching {
            // The list can hold logins and cookies, so it is stored encrypted (plain text only if the keystore fails).
            val json = jobsToJson(_jobs.value)
            val enc = runCatching { SecureStore.encrypt(json) }.getOrDefault("")
            File(app.filesDir, "jobs.json").writeText(enc.ifEmpty { json })
        }
    }

    private fun get(id: Long) = _jobs.value.firstOrNull { it.id == id }

    private fun update(id: Long, persist: Boolean = true, f: (DlJob) -> DlJob) {
        _jobs.update { l ->
            l.map {
                if (it.id != id) it
                else f(it).let { n -> if (n.status == JobStatus.DONE && n.finishedAt == 0L) n.copy(finishedAt = System.currentTimeMillis()) else n }
            }
        }
        if (persist) save()
    }

    fun enqueue(o: DlOptions, fileName: String, knownSize: Long, startAt: Long = 0): Long {
        val id = System.currentTimeMillis()
        val later = startAt > System.currentTimeMillis()
        val job = DlJob(id = id, opts = o, fileName = fileName, total = knownSize, startAt = if (later) startAt else 0)
        _jobs.update { listOf(job.copy(status = JobStatus.QUEUED, message = if (later) "Starts " + Schedule.label(startAt) else "Waiting to start")) + it }
        save()
        if (later) Schedule.arm(app, _jobs.value)
        return id
    }

    /** Moves a waiting, paused or failed download to a later start time (0 = now). */
    fun reschedule(id: Long, startAt: Long) {
        val later = startAt > System.currentTimeMillis()
        if (get(id)?.status == JobStatus.RUNNING) return
        update(id) { it.copy(status = JobStatus.QUEUED, startAt = if (later) startAt else 0, speed = 0,
            message = if (later) "Starts " + Schedule.label(startAt) else "Waiting to start") }
        Schedule.arm(app, _jobs.value)
    }

    /** After logging in to a site: start again the downloads that failed because the site wanted a login. */
    fun retryLoginFailures(site: Media.Site) {
        _jobs.value.filter {
            it.status == JobStatus.FAILED && Media.siteOf(it.opts.url) == site && it.message.contains("log in", ignoreCase = true)
        }.forEach { start(it.id) }
    }

    /** Called by the alarm: makes sure the list is loaded so due downloads start. */
    fun wake(ctx: Context) {
        init(ctx)
        runCatching { schedule() }
        Schedule.arm(app, _jobs.value)
    }

    fun start(id: Long) {
        val job = get(id) ?: return
        if (job.status == JobStatus.RUNNING) return
        stopReason.remove(id)
        update(id) {
            it.copy(
                status = JobStatus.RUNNING, speed = 0, message = "Starting...", startedAt = System.currentTimeMillis(), startAt = 0,
                log = (it.log + "--- started ---").takeLast(300)
            )
        }
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        }
        scope.launch { execute(id) }
    }

    fun pause(id: Long) {
        val p = procs[id]
        if (p == null) {
            update(id) { it.copy(status = JobStatus.PAUSED, speed = 0, message = "Paused") }
            return
        }
        stopReason[id] = JobStatus.PAUSED
        p.destroy()
        scope.launch {
            delay(3000)
            procs[id]?.destroyForcibly()
        }
    }

    fun remove(id: Long, deleteFile: Boolean) {
        val job = get(id)
        stopReason[id] = JobStatus.PAUSED
        procs[id]?.destroyForcibly()
        _jobs.update { l -> l.filter { it.id != id } }
        save()
        runCatching { rawLogFile(id).delete() }
        if (deleteFile && job != null) {
            val f = File(job.outPath)
            listOf(f, File(f.path + ".aria2"), File(f.path + ".st")).forEach { runCatching { it.delete() } }
        }
    }

    fun clearFinished() {
        val done = _jobs.value.filter { it.status == JobStatus.DONE }
        _history.update { h -> (done.map { HistoryItem.of(it) } + h).take(1000) }
        saveHistory()
        done.forEach { runCatching { rawLogFile(it.id).delete() } }
        _jobs.update { l -> l.filter { it.status != JobStatus.DONE } }
        save()
    }

    private fun appendLog(id: Long, line: String) {
        update(id, persist = false) { it.copy(log = (it.log + redact(line)).takeLast(300), message = redact(line).take(200)) }
    }

    private fun execute(id: Long) {
        val job = get(id) ?: return
        val o = job.opts
        val out = File(o.dir, job.fileName)
        var balancer: Balancer? = null
        val handles = mutableListOf<NetHandle>()
        var workDir: File = app.filesDir
        var rawLog: java.io.BufferedWriter? = null
        val tail = ArrayDeque<String>()
        try {
            Engines.install(app)
            if (o.kind == KIND_FILE && !Engines.available(app, o.engine)) {
                fail(id, "${o.engine.label} is not inside this build of the app.")
                return
            }
            if (o.kind != KIND_FILE) {
                update(id, persist = false) { it.copy(message = "Preparing video tools...") }
                Media.ensure(app)?.let { fail(id, it); return }
                Media.pathsFile(app, id).let { it.parentFile?.mkdirs(); it.delete() }
            }
            // Android 11+ refuses a plain mkdir of Android/data/<this app>/files; asking the system
            // for the app's external folders makes it create them.
            runCatching { app.getExternalFilesDirs(null) }
            File(o.dir).mkdirs()
            if (!File(o.dir).isDirectory) {
                fail(id, "The download folder ${o.dir} does not exist and could not be created. Pick another folder.")
                return
            }
            // Wi-Fi + mobile data: start the local balancing proxy and point the engine at it.
            var eff = o
            val mode = NetMode.of(o.netMode)
            if (mode != NetMode.SYSTEM) {
                if (o.proxy.isNotBlank()) {
                    appendLog(id, "A proxy is set, so the Wi-Fi/mobile choice is ignored.")
                } else {
                    val lanes = mutableListOf<Lane>()
                    if (mode == NetMode.BOTH || mode == NetMode.WIFI) {
                        Networks.wifi(app)?.let { handles += it; lanes += Lane("Wi\u2011Fi", it, false) }
                    }
                    if (mode == NetMode.BOTH || mode == NetMode.CELL) {
                        Networks.cellular(app)?.let { handles += it; lanes += Lane("Mobile data", it, true) }
                    }
                    if (lanes.isEmpty()) {
                        fail(id, "${mode.label}: that network is not available. Turn it on and try again.")
                        return
                    }
                    if (mode == NetMode.BOTH && lanes.size < 2) {
                        appendLog(id, "Only ${lanes[0].label} is available, using just that.")
                    }
                    val secret = ByteArray(18).also { java.security.SecureRandom().nextBytes(it) }
                        .joinToString("") { "%02x".format(it) }
                    val b = Balancer(lanes, o.cellCapMb.toLong() * 1024 * 1024, secret)
                    val port = b.start()
                    balancer = b
                    eff = Engines.forBalancer(o, port, lanes.size, secret)
                    appendLog(id, "Using ${lanes.joinToString(" + ") { it.label }} through a local proxy on port $port")
                }
            }
            val cmd = if (o.kind == KIND_FILE) Engines.buildCommand(app, eff, job.fileName)
                else Media.buildCommand(app, eff, id, job.fileName)
            val shown = redact(cmd.joinToString(" ") { quoteForDisplay(it) })
            update(id, persist = false) { it.copy(command = shown, log = (it.log + "$ $shown").takeLast(300)) }

            workDir = File(o.dir).takeIf { it.isDirectory } ?: app.filesDir
            val pb = ProcessBuilder(cmd)
                .directory(workDir)
                .redirectErrorStream(true)
                // Nothing to type into: an open pipe on stdin could make an engine wait forever.
                .redirectInput(File("/dev/null"))
            pb.environment().putAll(if (o.kind == KIND_FILE) Engines.env(app, eff) else Media.env(app, eff))
            rawLog = rawLogFile(id).also { f ->
                f.parentFile?.mkdirs()
                f.writeText("$ $shown\n")
            }.bufferedWriter()
            tail.clear()
            val p = pb.start()
            procs[id] = p

            // Fallback progress for engines whose output we cannot read: watch the file grow.
            val ticker = scope.launch {
                var lastLen = out.length()
                var lastT = System.currentTimeMillis()
                while (isActive) {
                    delay(1000)
                    val j = get(id) ?: break
                    val now = System.currentTimeMillis()
                    balancer?.let { b -> val st = b.stats(); update(id, persist = false) { it.copy(lanes = st) } }
                    if (o.kind == KIND_GALLERY) {
                        // gallery-dl prints only file names: measure the folder instead.
                        val dir = Media.galleryFolder(o, j.fileName)
                        val len = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                        val sp = ((len - lastLen) * 1000 / (now - lastT).coerceAtLeast(1)).coerceAtLeast(0)
                        update(id, persist = false) { it.copy(downloaded = len, speed = sp) }
                        lastLen = len
                        lastT = now
                    } else if (o.kind == KIND_FILE && (o.engine == EngineId.WGET2 || o.engine == EngineId.LFTP || o.engine == EngineId.CURL) && now - (lastParsed[id] ?: 0L) > 3000) {
                        val len = out.length()
                        val sp = ((len - lastLen) * 1000 / (now - lastT).coerceAtLeast(1)).coerceAtLeast(0)
                        val pct = if (j.total > 0) (len * 100f / j.total).coerceIn(0f, 100f) else -1f
                        update(id, persist = false) {
                            it.copy(downloaded = len, speed = sp, percent = pct, eta = etaText(it.total, len, sp))
                        }
                        lastLen = len
                        lastT = now
                    }
                }
            }

            val reader = p.inputStream.bufferedReader()
            val sb = StringBuilder()
            fun emit() {
                if (sb.isEmpty()) return
                val raw = sb.toString()
                sb.setLength(0)
                // Every line, unfiltered, goes to the raw log file and the failure tail.
                runCatching { rawLog?.apply { write(raw); write("\n"); flush() } }
                Engines.clean(raw).takeIf { it.isNotEmpty() }?.let { tail.addLast(it); while (tail.size > TAIL_LINES) tail.removeFirst() }
                handleLine(id, raw)
            }
            while (true) {
                val ch = reader.read()
                if (ch < 0) break
                if (ch == '\r'.code || ch == '\n'.code) emit()
                else if (sb.length < 4000) sb.append(ch.toChar())
            }
            emit()
            val code = p.waitFor()
            ticker.cancel()
            procs.remove(id)

            val reason = stopReason.remove(id)
            when {
                reason != null -> update(id) { it.copy(status = reason, speed = 0, eta = "", message = "Paused") }
                code == 0 && o.kind == KIND_MEDIA -> finishMedia(id)
                code == 0 && o.kind == KIND_GALLERY -> finishGallery(id, o)
                code == 0 && (out.isFile || isTorrent(o.url)) -> finish(id, o, out)
                else -> failWithReport(id, o, code, workDir, tail.toList())
            }
        } catch (e: Exception) {
            procs.remove(id)
            android.util.Log.w(TAG, "job $id could not start", e)
            fail(id, "Could not start ${o.engineLabel}: ${e.javaClass.simpleName}: ${e.message}")
        } finally {
            runCatching { rawLog?.close() }
            balancer?.stop()
            handles.forEach { it.release() }
            update(id, persist = false) { it.copy(lanes = emptyList()) }
        }
    }

    /** The engine's complete, unfiltered output for one job (progress lines included). */
    private fun rawLogFile(id: Long) = File(app.cacheDir, "engine-logs/job-$id.log")

    /**
     * A non-zero exit: say what the engine said, plus the facts needed to tell a
     * permission/folder problem from a network one.
     */
    private fun failWithReport(id: Long, o: DlOptions, code: Int, workDir: File, tail: List<String>) {
        val dir = File(o.dir)
        val writable = dir.isDirectory && runCatching {
            val probe = File(dir, ".mdm-write-test-$id")
            probe.writeText("x"); probe.delete()
        }.isSuccess
        val reason = tail.lastOrNull { Engines.looksLikeError(it) && !it.startsWith("Exception caught") }
            ?: tail.lastOrNull()
        val headline = (if (o.kind != KIND_FILE) Media.plainError(o, tail.joinToString("\n")) else null)
            ?: plainError(o.engineLabel, code, reason, tail, writable)
        val facts = "exit code $code, uid ${android.os.Process.myUid()}, working dir ${workDir.path}, " +
            "download folder ${dir.path} ${if (writable) "is writable" else "is NOT writable"}"
        appendLog(id, "--- engine failed: $facts")
        appendLog(id, "--- last ${tail.size} lines of output (full output: ${rawLogFile(id).path}):")
        tail.forEach { appendLog(id, "  $it") }
        android.util.Log.w(TAG, "job $id: $headline | $facts | ${tail.joinToString(" / ")}")
        fail(id, headline)
    }

    /** One plain sentence for the card; the technical detail stays in the log and the report. */
    private fun plainError(engine: String, code: Int, reason: String?, tail: List<String>, writable: Boolean): String {
        val all = tail.joinToString("\n")
        fun has(vararg k: String) = k.any { all.contains(it, ignoreCase = true) }
        return when {
            !writable -> "Can't save into the chosen folder. Pick another download folder."
            has("No space left") -> "Not enough free storage on the phone for this file."
            has("OSSL_PROVIDER_load") -> "$engine could not load a part it needs. Please update the app."
            has("status=401", " 401 ", "Unauthorized") -> "The server asked for a login (401). Add the login under More options."
            has("status=403", " 403 ", "Forbidden") -> "The server refused this download (403). The link may have expired or blocks download apps. Try another engine or get a fresh link."
            has("status=404", " 404 ", "Not Found") -> "The file was not found on the server (404). The link may be wrong or expired."
            has("status=416", " 416 ") -> "The server could not resume this file. Remove it and start again."
            has("status=5", " 500 ", " 502 ", " 503 ", " 504 ") -> "The server had a problem. Try again later."
            has("resolve", "lookup address", "Name or service not known", "No address associated") ->
                "Couldn't reach the server. Check the link and your internet connection."
            has("certificate", "SSL", "TLS") -> "The site's security certificate could not be checked. You can allow it under More options if you trust the site."
            has("Timeout", "timed out", "no progress", "stalled", "Connection reset", "Connection refused") ->
                "The server stopped answering. Check your connection or try again later. Some servers limit fast downloads; try fewer connections."
            reason == null -> "$engine stopped without saying why (code $code)."
            else -> "$engine failed: " + reason.removePrefix("Exception:").trim().take(160)
        }
    }

    private fun handleLine(id: Long, raw: String) {
        val line = Engines.clean(raw)
        if (line.isEmpty()) return
        val kind = get(id)?.opts?.kind ?: KIND_FILE
        if (kind == KIND_GALLERY) {
            if (line.startsWith("/") || line.startsWith("# /")) {
                val n = (galleryCount[id] ?: 0) + 1
                galleryCount[id] = n
                update(id, persist = false) { it.copy(message = "$n files so far") }
            } else appendLog(id, line)
            return
        }
        if (kind == KIND_MEDIA) {
            Media.stageOf(line)?.let { msg -> appendLog(id, line); update(id, persist = false) { it.copy(message = msg) }; return }
        }
        val p = (if (kind == KIND_MEDIA) Media.parseProgress(line) else null) ?: if (line.startsWith("MDLP|")) return else Engines.parseLine(line)
        if (p == null || Engines.looksLikeError(line)) appendLog(id, line)
        if (p == null) return
        val now = System.currentTimeMillis()
        lastParsed[id] = now
        if (now - (lastUi[id] ?: 0L) < 250) return
        lastUi[id] = now
        update(id, persist = false) { j ->
            val total = p.total?.takeIf { it > 0 } ?: j.total
            val done = p.downloaded ?: if (p.percent != null && total > 0) (total * p.percent / 100f).toLong() else j.downloaded
            j.copy(
                percent = p.percent ?: j.percent,
                downloaded = done,
                total = total,
                speed = p.speed ?: j.speed,
                eta = p.eta ?: etaText(total, done, p.speed ?: j.speed),
                message = ""
            )
        }
    }

    private fun finish(id: Long, o: DlOptions, out: File) {
        var msg = if (isTorrent(o.url)) "Saved in ${o.dir}" else "Saved to ${out.path}"
        var ok = true
        if (o.checksum.isNotBlank()) {
            update(id, persist = false) { it.copy(message = "Verifying checksum...", speed = 0) }
            val r = runCatching { verifyChecksum(out.path, o.checksum) }.getOrNull()
            if (r != null) {
                ok = r.first
                msg = if (ok) "${r.second}. $msg" else r.second
            }
        }
        if (ok && out.name.endsWith(".apk", ignoreCase = true)) {
            Integrity.describeApk(app, out.path)?.let { msg = "$msg\n$it" }
        }
        update(id) {
            it.copy(
                status = if (ok) JobStatus.DONE else JobStatus.FAILED,
                percent = if (ok) 100f else it.percent,
                downloaded = out.length(), total = if (ok) out.length() else it.total,
                speed = 0, eta = "", message = msg
            )
        }
    }

    /** yt-dlp finished: it wrote the final file paths into the job's paths file. */
    private fun finishMedia(id: Long) {
        val paths = runCatching { Media.pathsFile(app, id).readLines().map { it.trim() }.filter { it.isNotEmpty() } }.getOrDefault(emptyList())
        val files = paths.map { File(it) }.filter { it.isFile }
        runCatching { Media.pathsFile(app, id).delete() }
        val first = files.firstOrNull()
        val size = files.sumOf { it.length() }
        val msg = when {
            files.size > 1 -> "Saved ${files.size} files in ${first!!.parent}"
            first != null -> "Saved to ${first.path}"
            else -> "Finished. Saved in ${get(id)?.opts?.dir}"
        }
        update(id) {
            it.copy(
                status = JobStatus.DONE, percent = 100f, speed = 0, eta = "", message = msg,
                fileName = if (files.size == 1) first!!.name else it.fileName,
                opts = if (files.size == 1) it.opts.copy(dir = first!!.parent ?: it.opts.dir) else it.opts,
                downloaded = size, total = size
            )
        }
    }

    /** gallery-dl finished: optionally pack the folder into one zip. */
    private fun finishGallery(id: Long, o: DlOptions) {
        val job = get(id) ?: return
        val dir = Media.galleryFolder(o, job.fileName)
        val files = dir.walkTopDown().filter { it.isFile }.toList()
        galleryCount.remove(id)
        if (files.isEmpty()) {
            fail(id, "Nothing was downloaded. The profile may be private or need a login (Settings \u2192 Accounts).")
            return
        }
        var name = dir.name
        var msg = "Saved ${files.size} files in ${dir.path}"
        var size = files.sumOf { it.length() }
        if (o.zip) {
            update(id, persist = false) { it.copy(message = "Packing ${files.size} files into a ZIP...", speed = 0) }
            val z = runCatching { Media.zipFolder(dir) }.getOrNull()
            if (z != null) { name = z.name; size = z.length(); msg = "Saved ${files.size} files in ${z.path}" }
        }
        update(id) { it.copy(status = JobStatus.DONE, percent = 100f, speed = 0, eta = "", message = msg, fileName = name, downloaded = size, total = size) }
    }

    private fun fail(id: Long, msg: String) {
        update(id) { it.copy(status = JobStatus.FAILED, speed = 0, eta = "", message = msg, log = (it.log + msg).takeLast(300)) }
    }
}
