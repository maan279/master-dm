package dev.masterdm

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Locale

fun formatBytes(b: Long): String {
    if (b < 1024) return "$b B"
    val units = arrayOf("KiB", "MiB", "GiB", "TiB")
    var v = b.toDouble()
    var i = -1
    do {
        v /= 1024
        i++
    } while (v >= 1024 && i < units.size - 1)
    return String.format(Locale.US, "%.1f %s", v, units[i])
}

/** "12.5", "MiB" -> bytes. Accepts K/M/G/T with optional i and B. */
fun bytesOf(num: String, unit: String): Long {
    val n = num.toDoubleOrNull() ?: return 0
    val mult = when (unit.uppercase(Locale.US).replace("I", "").replace("B", "")) {
        "K" -> 1024.0
        "M" -> 1024.0 * 1024
        "G" -> 1024.0 * 1024 * 1024
        "T" -> 1024.0 * 1024 * 1024 * 1024
        else -> 1.0
    }
    return (n * mult).toLong()
}

/** "2M", "500k", "1.5G", "1000" -> bytes per second, or null if blank/invalid. */
fun parseRate(s: String): Long? {
    val m = Regex("""^\s*([\d.]+)\s*([kKmMgG]?)[bB]?\s*$""").find(s) ?: return null
    return bytesOf(m.groupValues[1], m.groupValues[2]).takeIf { it > 0 }
}

/** magnet links and .torrent files are handled by aria2 (BitTorrent). */
fun isTorrent(url: String): Boolean {
    val u = url.trim()
    return u.startsWith("magnet:", ignoreCase = true) || u.substringBefore('?').endsWith(".torrent", ignoreCase = true)
}

fun deriveName(url: String): String {
    if (url.trim().startsWith("magnet:", ignoreCase = true)) {
        val dn = Regex("""[?&]dn=([^&]+)""").find(url)?.groupValues?.get(1).orEmpty()
        val name = runCatching { URLDecoder.decode(dn, "UTF-8") }.getOrDefault(dn)
        return sanitizeName(name).ifBlank { "torrent" }
    }
    val seg = runCatching { Uri.parse(url).lastPathSegment }.getOrNull().orEmpty()
    val decoded = runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
    return sanitizeName(decoded).ifBlank { "download.bin" }
}

fun sanitizeName(n: String): String =
    n.trim().replace(Regex("""[\\/:*?"<>|\u0000-\u001f]"""), "_").trim('.', ' ')

data class ProbeResult(val size: Long, val name: String?, val ranges: Boolean, val error: String? = null, val type: String = "") {
    /** The link opens a web page rather than a file. */
    val isPage: Boolean get() = type.startsWith("text/html", true) || type.startsWith("application/xhtml", true)
}

/** Quick HEAD (falling back to a 1-byte ranged GET) to learn size, file name and resume support. */
suspend fun probeUrl(url: String, headers: List<String>, userAgent: String): ProbeResult =
    withContext(Dispatchers.IO) {
        fun open(method: String, range: Boolean): HttpURLConnection {
            val c = URL(url).openConnection() as HttpURLConnection
            c.requestMethod = method
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", userAgent.ifBlank { "Mozilla/5.0 (Linux; Android) MasterDM" })
            headers.forEach { h ->
                val i = h.indexOf(':')
                if (i > 0) c.setRequestProperty(h.substring(0, i).trim(), h.substring(i + 1).trim())
            }
            if (range) c.setRequestProperty("Range", "bytes=0-0")
            return c
        }

        fun read(c: HttpURLConnection): ProbeResult {
            val cr = c.getHeaderField("Content-Range")
            val size = cr?.substringAfter('/', "")?.toLongOrNull() ?: c.contentLengthLong
            val cd = c.getHeaderField("Content-Disposition")
            val name = cd?.let {
                Regex("""filename\*?=(?:UTF-8'')?"?([^";]+)""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)
            }?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                ?: deriveName(c.url.toString())
            val ranges = c.responseCode == 206 ||
                c.getHeaderField("Accept-Ranges")?.contains("bytes", true) == true
            return ProbeResult(size.coerceAtLeast(0), sanitizeName(name), ranges, type = c.contentType.orEmpty())
        }

        try {
            val head = open("HEAD", false)
            try {
                if (head.responseCode in 200..299) return@withContext read(head)
            } finally {
                head.disconnect()
            }
            val get = open("GET", true)
            try {
                if (get.responseCode in 200..299) read(get)
                else ProbeResult(0, null, false, "Server answered HTTP ${get.responseCode}")
            } finally {
                get.disconnect()
            }
        } catch (e: Exception) {
            ProbeResult(0, null, false, e.message ?: e.javaClass.simpleName)
        }
    }

/** Returns (ok, description) or null when no checksum was requested. */
fun verifyChecksum(path: String, spec: String): Pair<Boolean, String>? {
    val s = spec.trim()
    if (s.isEmpty()) return null
    val (algoName, hex) = if (s.contains(':')) {
        s.substringBefore(':').lowercase(Locale.US).replace("-", "") to s.substringAfter(':').trim().lowercase(Locale.US)
    } else {
        val h = s.lowercase(Locale.US)
        (when (h.length) {
            32 -> "md5"
            40 -> "sha1"
            else -> "sha256"
        }) to h
    }
    val algo = when (algoName) {
        "md5" -> "MD5"
        "sha1" -> "SHA-1"
        "sha256" -> "SHA-256"
        "sha512" -> "SHA-512"
        else -> return false to "Unsupported checksum type '$algoName'"
    }
    val md = MessageDigest.getInstance(algo)
    File(path).inputStream().use { i ->
        val buf = ByteArray(1 shl 20)
        while (true) {
            val n = i.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    val got = md.digest().joinToString("") { "%02x".format(it) }
    return if (got == hex) true to "Checksum OK ($algoName)" else false to "Checksum mismatch: got $got"
}

/** Minimal shell-style split that honours single and double quotes. */
fun splitArgs(s: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var quote: Char? = null
    var has = false
    for (ch in s) {
        when {
            quote != null -> if (ch == quote) quote = null else cur.append(ch)
            ch == '"' || ch == '\'' -> {
                quote = ch
                has = true
            }
            ch.isWhitespace() -> if (has || cur.isNotEmpty()) {
                out += cur.toString()
                cur.setLength(0)
                has = false
            }
            else -> cur.append(ch)
        }
    }
    if (has || cur.isNotEmpty()) out += cur.toString()
    return out
}

fun quoteForDisplay(a: String): String =
    if (a.isEmpty() || a.any { it.isWhitespace() || it in "\"'&;|<>()$" }) "'" + a.replace("'", "'\\''") + "'" else a

/** 3725 -> "1h 02m", 95 -> "1m 35s", 8 -> "8s". */
fun formatDuration(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return when {
        h > 0 -> "%dh %02dm".format(h, m)
        m > 0 -> "%dm %02ds".format(m, sec)
        else -> "${sec}s"
    }
}

/** Time left from size and speed, or "" when it cannot be known. */
fun etaText(total: Long, done: Long, speed: Long): String =
    if (total > 0 && speed > 0 && total > done) formatDuration((total - done) / speed) else ""
