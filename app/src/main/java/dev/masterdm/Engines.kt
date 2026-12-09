package dev.masterdm

import android.content.Context
import android.content.res.AssetManager
import android.net.Uri
import java.io.File

/** Progress information scraped from an engine's output. Null fields = not in this line. */
data class Prog(
    val percent: Float? = null,
    val downloaded: Long? = null,
    val total: Long? = null,
    val speed: Long? = null,
    val eta: String? = null
)

/**
 * Knows where the bundled engine binaries live, how to start each one with the
 * user's options, and how to read progress back out of their output.
 *
 * Layout inside the app's private storage (copied from assets on first run):
 *   engines/usr/bin/{hydra,aria2c,wget2,axel}
 *   engines/usr/lib/               shared libraries (.so files) the Termux builds need
 *   engines/usr/etc/tls/cert.pem   CA bundle
 */
object Engines {
    fun root(ctx: Context) = File(ctx.filesDir, "engines")
    fun usr(ctx: Context) = File(root(ctx), "usr")
    fun bin(ctx: Context, id: EngineId) = File(usr(ctx), "bin/${id.bin}")
    fun caFile(ctx: Context) = File(usr(ctx), "etc/tls/cert.pem")
    fun available(ctx: Context, id: EngineId) = bin(ctx, id).isFile

    /** Copies the engines out of the APK (once per app update) and marks them executable. */
    @Synchronized
    fun install(ctx: Context) {
        val root = root(ctx)
        val stamp = File(root, ".stamp")
        val cur = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
        if (!(stamp.exists() && stamp.readText() == cur)) {
            root.deleteRecursively()
            root.mkdirs()
            val kids = ctx.assets.list("engines") ?: emptyArray()
            for (k in kids) copyAsset(ctx.assets, "engines/$k", File(root, k))
            stamp.writeText(cur)
        }
        File(usr(ctx), "bin").listFiles()?.forEach {
            it.setReadable(true, false)
            it.setExecutable(true, false)
        }
    }

    private fun copyAsset(am: AssetManager, path: String, dest: File) {
        val kids = am.list(path) ?: emptyArray()
        if (kids.isEmpty()) {
            dest.parentFile?.mkdirs()
            am.open(path).use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
        } else {
            dest.mkdirs()
            for (k in kids) copyAsset(am, "$path/$k", File(dest, k))
        }
    }

    /** What one engine can do, so the UI only offers real settings. */
    data class EngineSpec(
        val connMin: Int,
        val connMax: Int,
        val connDefault: Int,
        val allowAuto: Boolean,
        val connLabel: String,
        /** One-line explanation of the engine's own limits and defaults. */
        val summary: String,
        val supportsRetries: Boolean,
        val supportsConnectTimeout: Boolean,
        val loginNote: String
    )

    fun spec(id: EngineId): EngineSpec = when (id) {
        EngineId.HYDRA -> EngineSpec(
            1, 64, 16, true, "Connections per server (-x)",
            "Hydra: any number of connections; with none set it opens 4 per host. Its total budget is " +
                "16 unless raised, so this app raises it automatically above 16. 'Adaptive' measures and " +
                "treats your number as a ceiling.",
            supportsRetries = true, supportsConnectTimeout = true, loginNote = ""
        )
        EngineId.ARIA2 -> EngineSpec(
            1, 16, 16, false, "Connections per server (-x)",
            "aria2c: at most 16 connections per server (its own default is 1). Split (-s) is how many " +
                "pieces the file is cut into; a piece must be at least 2x the minimum split size.",
            supportsRetries = true, supportsConnectTimeout = true, loginNote = ""
        )
        EngineId.WGET2 -> EngineSpec(
            1, 32, 16, false, "Download threads (--max-threads)",
            "Wget2: threads default to 5. A single file is only split across threads when a chunk size " +
                "is set (its default is off), so keep a chunk size selected.",
            supportsRetries = true, supportsConnectTimeout = true, loginNote = ""
        )
        EngineId.AXEL -> EngineSpec(
            1, 16, 16, false, "Connections (-n)",
            "Axel: simple and light. It resumes by itself, has no retry count and no login option " +
                "(a login is put into the link instead).",
            supportsRetries = false, supportsConnectTimeout = false,
            loginNote = "Axel has no login option: the login is added to the link."
        )
        EngineId.LFTP -> EngineSpec(
            1, 32, 16, false, "Parallel pieces (pget -n)",
            "lftp: pget splits one file into parallel pieces and resumes from its own status file. " +
                "Retries default to unlimited when set to 0. Custom request headers are not supported " +
                "(user agent, referer and cookie are).",
            supportsRetries = true, supportsConnectTimeout = false,
            loginNote = "lftp: the login is added to the link."
        )
        EngineId.CURL -> EngineSpec(
            1, 1, 1, false, "Connections",
            "curl: one connection, very compatible and steady. Use it for links that refuse " +
                "parallel downloads or when the other engines fail.",
            supportsRetries = true, supportsConnectTimeout = true, loginNote = ""
        )
    }

    /** Each engine's own starting settings (tuned for speed, with the engine's real limits). */
    fun defaultsFor(id: EngineId): DlOptions = when (id) {
        EngineId.HYDRA -> DlOptions(engine = id, connections = 16, retries = 5, timeoutSec = 30, maxRedirects = 8)
        EngineId.ARIA2 -> DlOptions(
            engine = id, connections = 16, split = 16, minSplitMb = 1, fileAlloc = "none",
            retries = 5, timeoutSec = 60, connectTimeoutSec = 30
        )
        EngineId.WGET2 -> DlOptions(
            engine = id, connections = 16, chunkMb = 1, http2 = true, tcpFastOpen = false,
            retries = 20, timeoutSec = 60, connectTimeoutSec = 30
        )
        EngineId.AXEL -> DlOptions(engine = id, connections = 16, timeoutSec = 30, maxRedirects = 20)
        EngineId.LFTP -> DlOptions(engine = id, connections = 16, retries = 0, timeoutSec = 60)
        EngineId.CURL -> DlOptions(engine = id, connections = 1, retries = 10, timeoutSec = 60, connectTimeoutSec = 30, maxRedirects = 20)
    }

    /**
     * Options for a download that goes through the local balancing proxy.
     * [lanes] is how many networks are really in use (1 or 2). The user's connection number
     * is per network, so it is multiplied, but never past what the engine itself allows.
     */
    fun forBalancer(o: DlOptions, port: Int, lanes: Int, secret: String = "x"): DlOptions {
        val hardMax = when (o.engine) {
            EngineId.ARIA2 -> 16 // aria2 refuses more than 16 connections per server
            EngineId.CURL -> 1
            else -> spec(o.engine).connMax * 2
        }
        val n = if (o.connections <= 0) 0 else (o.connections * lanes).coerceAtMost(hardMax)
        return o.copy(
            proxy = "http://mdm:$secret@127.0.0.1:$port",
            connections = n,
            // HTTP/2 would squeeze all streams into one connection, which cannot be split over two networks.
            http2 = false,
            split = if (o.engine == EngineId.ARIA2) n.coerceIn(1, 16) else o.split
        )
    }

    /** "Max speed" button: this engine's fastest settings, no speed limit. Other fields untouched. */
    fun maxSpeed(o: DlOptions): DlOptions {
        val d = defaultsFor(o.engine)
        return o.copy(
            connections = d.connections, split = d.split, minSplitMb = d.minSplitMb, chunkMb = d.chunkMb,
            http2 = d.http2, adaptive = false, polite = false, speedLimit = "", lowestSpeed = ""
        )
    }

    /** Switching engine: take that engine's own saved settings, keep what is shared (link, folder, request options). */
    fun switchEngine(from: DlOptions, saved: DlOptions): DlOptions = saved.copy(
        url = from.url, fileName = from.fileName, dir = from.dir,
        speedLimit = from.speedLimit, userAgent = from.userAgent, referer = from.referer,
        headers = from.headers, cookie = from.cookie, login = from.login, proxy = from.proxy,
        insecure = from.insecure, checksum = from.checksum, ipv4Only = from.ipv4Only
    )

    fun env(ctx: Context, o: DlOptions): Map<String, String> {
        val usr = usr(ctx).path
        val home = File(ctx.filesDir, "home").also { it.mkdirs() }.path
        val ca = caFile(ctx).path
        return buildMap {
            put("LD_LIBRARY_PATH", "$usr/lib")
            put("HOME", home)
            put("XDG_CONFIG_HOME", "$home/.config")
            put("XDG_DATA_HOME", "$home/.local/share")
            put("XDG_CACHE_HOME", ctx.cacheDir.path)
            put("TMPDIR", ctx.cacheDir.path)
            put("PREFIX", usr)
            put("TERM", "dumb")
            // OpenSSL 3 providers (legacy.so). Without this, libcrypto looks in Termux's own
            // prefix, which the app cannot read, and aria2 exits with
            // "OSSL_PROVIDER_load 'legacy' failed".
            put("OPENSSL_MODULES", "$usr/lib/ossl-modules")
            put("SSL_CERT_FILE", ca)
            put("CURL_CA_BUNDLE", ca)
            if (o.proxy.isNotBlank()) {
                val p = o.proxy.trim()
                put("http_proxy", p); put("https_proxy", p); put("all_proxy", p)
                put("HTTP_PROXY", p); put("HTTPS_PROXY", p); put("ALL_PROXY", p)
            }
        }
    }

    /** Header lines in "Name: value" form, including Referer and Cookie. */
    fun headerList(o: DlOptions): List<String> = buildList {
        o.headers.lines().map { it.trim() }.filter { it.contains(':') }.forEach { add(it) }
        if (o.referer.isNotBlank()) add("Referer: ${o.referer.trim()}")
        if (o.cookie.isNotBlank()) add("Cookie: ${o.cookie.trim()}")
    }

    /** Speed limit as plain bytes per second (accepted by every engine), or null. */
    private fun limitBytes(o: DlOptions): String? = parseRate(o.speedLimit)?.toString()

    fun buildCommand(ctx: Context, o: DlOptions, fileName: String): List<String> {
        val out = File(o.dir, fileName).path
        val ca = caFile(ctx).path
        val headers = headerList(o)
        val c = mutableListOf(bin(ctx, o.engine).path)
        val url = o.url.trim()
        val sp = spec(o.engine)
        val n = o.connections.coerceIn(if (sp.allowAuto) 0 else sp.connMin, if (o.proxy.contains("@127.0.0.1:")) sp.connMax * 2 else sp.connMax)

        when (o.engine) {
            EngineId.HYDRA -> {
                if (o.polite) c += "--polite"
                else if (n > 0) {
                    c += listOf("-x", n.toString())
                    // Hydra's total connection budget is 16 unless raised.
                    if (n > 16) c += listOf("--max-total-connections", n.toString())
                    if (o.adaptive) c += "--adaptive"
                }
                c += listOf("-O", out, "--create-dirs")
                if (o.resume) c += "-c"
                if (o.speedLimit.isNotBlank()) c += listOf("--limit-rate", o.speedLimit.trim())
                if (o.userAgent.isNotBlank()) c += listOf("-U", o.userAgent.trim())
                headers.forEach { c += listOf("-H", it) }
                if (o.login.isNotBlank()) c += listOf("-u", o.login.trim())
                if (o.proxy.isNotBlank()) c += listOf("--proxy", o.proxy.trim())
                if (o.insecure) c += "--insecure"
                if (o.ipv4Only) c += "-4"
                if (o.retries > 0) c += listOf("-t", o.retries.toString())
                if (o.timeoutSec > 0) c += listOf("-T", o.timeoutSec.toString())
                if (o.connectTimeoutSec > 0) c += listOf("--connect-timeout", o.connectTimeoutSec.toString())
                if (o.maxRedirects > 0) c += listOf("--max-redirs", o.maxRedirects.toString())
                c += splitArgs(o.extraArgs)
                c += url
            }

            EngineId.ARIA2 -> {
                val pieces = o.split.coerceIn(1, 16)
                c += listOf(
                    "-x$n", "-s$pieces", "-k${o.minSplitMb.coerceIn(1, 1024)}M",
                    "-d", File(o.dir).path,
                    "--file-allocation=${o.fileAlloc.ifBlank { "none" }}",
                    "--auto-file-renaming=false", "--allow-overwrite=true",
                    "--summary-interval=1", "--console-log-level=warn",
                    "--enable-color=false", "--async-dns=false",
                    "--max-concurrent-downloads=1",
                    "--ca-certificate=$ca"
                )
                val torrent = isTorrent(url)
                // A torrent names its own files, so no -o; stop uploading as soon as the download is complete.
                if (torrent) c += listOf("--seed-time=0", "--follow-torrent=true", "--bt-save-metadata=false")
                else c += listOf("-o", fileName)
                if (o.resume) c += "-c"
                limitBytes(o)?.let { c += "--max-overall-download-limit=$it" }
                if (o.lowestSpeed.isNotBlank()) c += "--lowest-speed-limit=${o.lowestSpeed.trim()}"
                if (o.userAgent.isNotBlank()) c += "--user-agent=${o.userAgent.trim()}"
                headers.forEach { c += "--header=$it" }
                if (o.login.isNotBlank()) {
                    c += "--http-user=${o.login.substringBefore(':')}"
                    c += "--http-passwd=${o.login.substringAfter(':', "")}"
                }
                if (o.proxy.isNotBlank()) c += "--all-proxy=${o.proxy.trim()}"
                if (o.insecure) c += "--check-certificate=false"
                if (o.ipv4Only) c += "--disable-ipv6=true"
                if (o.retries >= 0) c += listOf("--max-tries=${o.retries}", "--retry-wait=2")
                if (o.timeoutSec > 0) c += "--timeout=${o.timeoutSec}"
                if (o.connectTimeoutSec > 0) c += "--connect-timeout=${o.connectTimeoutSec}"
                c += splitArgs(o.extraArgs)
                c += url
            }

            EngineId.WGET2 -> {
                c += listOf("--max-threads=$n", "-O", out, "--ca-certificate=$ca", "--force-progress")
                if (o.chunkMb > 0) c += "--chunk-size=${o.chunkMb}M"
                if (o.resume) c += "-c"
                if (!o.http2) c += "--no-http2"
                if (o.tcpFastOpen) c += "--tcp-fastopen"
                limitBytes(o)?.let { c += "--limit-rate=$it" }
                if (o.userAgent.isNotBlank()) c += "--user-agent=${o.userAgent.trim()}"
                headers.forEach { c += "--header=$it" }
                if (o.login.isNotBlank()) {
                    c += "--http-user=${o.login.substringBefore(':')}"
                    c += "--http-password=${o.login.substringAfter(':', "")}"
                }
                if (o.insecure) c += "--no-check-certificate"
                if (o.ipv4Only) c += "-4"
                if (o.retries > 0) c += "--tries=${o.retries}"
                if (o.timeoutSec > 0) c += "--timeout=${o.timeoutSec}"
                if (o.connectTimeoutSec > 0) c += "--connect-timeout=${o.connectTimeoutSec}"
                c += splitArgs(o.extraArgs)
                c += url
            }

            EngineId.AXEL -> {
                c += listOf("-n", n.toString(), "-o", out, "-a")
                limitBytes(o)?.let { c += listOf("-s", it) }
                if (o.userAgent.isNotBlank()) c += listOf("-U", o.userAgent.trim())
                headers.forEach { c += listOf("-H", it) }
                if (o.insecure) c += "-k"
                if (o.ipv4Only) c += "-4"
                if (o.timeoutSec > 0) c += listOf("-T", o.timeoutSec.toString())
                if (o.maxRedirects > 0) c += "--max-redirect=${o.maxRedirects}"
                c += splitArgs(o.extraArgs)
                // Axel has no login option, so credentials go into the URL.
                c += if (o.login.isNotBlank() && "://" in url) {
                    val user = Uri.encode(o.login.substringBefore(':'))
                    val pass = Uri.encode(o.login.substringAfter(':', ""))
                    url.replaceFirst("://", "://$user:$pass@")
                } else url
            }

            EngineId.LFTP -> {
                // lftp takes one command string; every value is double-quoted and escaped.
                fun q(v: String) = "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
                val cmds = mutableListOf<String>()
                cmds += "set cmd:fail-exit yes"
                cmds += "set xfer:clobber yes"
                cmds += "set ssl:ca-file ${q(ca)}"
                cmds += "set net:max-retries ${o.retries.coerceAtLeast(0)}"
                if (o.timeoutSec > 0) cmds += "set net:timeout ${o.timeoutSec}"
                limitBytes(o)?.let { cmds += "set net:limit-total-rate $it" }
                if (o.userAgent.isNotBlank()) cmds += "set http:user-agent ${q(o.userAgent.trim())}"
                if (o.referer.isNotBlank()) cmds += "set http:referer ${q(o.referer.trim())}"
                if (o.cookie.isNotBlank()) cmds += "set http:cookie ${q(o.cookie.trim())}"
                if (o.proxy.isNotBlank()) cmds += "set http:proxy ${q(o.proxy.trim())}"
                if (o.insecure) cmds += "set ssl:verify-certificate no"
                if (o.ipv4Only) cmds += "set dns:order \"inet\""
                cmds += "set pget:min-chunk-size 1M"
                val target = if (o.login.isNotBlank() && "://" in url) {
                    val user = Uri.encode(o.login.substringBefore(':'))
                    val pass = Uri.encode(o.login.substringAfter(':', ""))
                    url.replaceFirst("://", "://$user:$pass@")
                } else url
                val get = StringBuilder("pget")
                if (o.resume) get.append(" -c")
                get.append(" -n $n -o ${q(out)} ${q(target)}")
                cmds += get.toString()
                if (o.extraArgs.isNotBlank()) cmds.add(cmds.size - 1, o.extraArgs.trim())
                c += listOf("-c", cmds.joinToString("; "))
            }

            EngineId.CURL -> {
                c += listOf("-L", "--fail", "-#", "-o", out, "--cacert", ca, "--create-dirs")
                if (o.resume) c += listOf("-C", "-")
                limitBytes(o)?.let { c += listOf("--limit-rate", it) }
                if (o.userAgent.isNotBlank()) c += listOf("-A", o.userAgent.trim())
                headers.forEach { c += listOf("-H", it) }
                if (o.login.isNotBlank()) c += listOf("-u", o.login.trim())
                if (o.proxy.isNotBlank()) c += listOf("-x", o.proxy.trim())
                if (o.insecure) c += "-k"
                if (o.ipv4Only) c += "-4"
                if (o.retries > 0) c += listOf("--retry", o.retries.toString(), "--retry-delay", "2", "--retry-all-errors")
                if (o.connectTimeoutSec > 0) c += listOf("--connect-timeout", o.connectTimeoutSec.toString())
                // stall timeout: give up if the speed stays under 1 B/s for this long
                if (o.timeoutSec > 0) c += listOf("--speed-limit", "1", "--speed-time", o.timeoutSec.toString())
                if (o.maxRedirects > 0) c += listOf("--max-redirs", o.maxRedirects.toString())
                c += splitArgs(o.extraArgs)
                c += url
            }
        }
        return c
    }

    // ---- progress parsing -------------------------------------------------

    // aria2:  [#2161fa 12MiB/100MiB(12%) CN:16 DL:5.1MiB ETA:17s]
    private val ARIA = Regex(
        """\[#\w+\s+([\d.]+)([KMGT]?i?B)/([\d.]+)([KMGT]?i?B)\((\d+)%\).*?DL:([\d.]+)([KMGT]?i?B)(?:.*?ETA:([^\]\s]+))?"""
    )
    private val PCT = Regex("""(\d{1,3}(?:\.\d+)?)\s*%(?!\w)""")
    // The look-behind stops paths such as ".../aria2/src/..." from being read as "2/s".
    private val SPD = Regex("""(?<![\w/.])([\d.]+)\s*([KMGT]?i?B?)(?:/s|ps)\b""", RegexOption.IGNORE_CASE)
    private val ERRORISH = Regex("""error|exception|fail|denied|cannot|can't|unable|not found|refused|abort""", RegexOption.IGNORE_CASE)

    /** A line that reads like an error is always kept in the log, even if it also matches a progress pattern. */
    fun looksLikeError(line: String) = ERRORISH.containsMatchIn(line)
    private val DONE = Regex("""%\s+([\d.]+)\s*([KMGT]?i?B)\b""", RegexOption.IGNORE_CASE)
    private val ANSI = Regex("\u001B\\[[0-9;?]*[A-Za-z]")

    fun clean(line: String): String = line.replace(ANSI, "").trim()

    fun parseLine(line: String): Prog? {
        ARIA.find(line)?.let { m ->
            val g = m.groupValues
            return Prog(
                percent = g[5].toFloatOrNull(),
                downloaded = bytesOf(g[1], g[2]),
                total = bytesOf(g[3], g[4]),
                speed = bytesOf(g[6], g[7]),
                eta = g[8].ifBlank { null }
            )
        }
        val pct = PCT.find(line)?.groupValues?.get(1)?.toFloatOrNull()
        val spd = SPD.find(line)?.let { bytesOf(it.groupValues[1], it.groupValues[2]) }
        if (pct == null && spd == null) return null
        val done = DONE.find(line)?.let { bytesOf(it.groupValues[1], it.groupValues[2]) }
        return Prog(percent = pct?.coerceIn(0f, 100f), downloaded = done, speed = spd)
    }
}
