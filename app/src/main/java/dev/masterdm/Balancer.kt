package dev.masterdm

import android.util.Base64
import java.security.MessageDigest
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** One way out to the internet (Wi-Fi or mobile data) with its own counters. */
class Lane(val label: String, val handle: NetHandle, val isCell: Boolean) {
    val active = AtomicInteger()
    val bytes = AtomicLong()
    @Volatile var failures = 0
    @Volatile var downUntil = 0L
    @Volatile var lastBytes = 0L
    @Volatile var lastAt = System.currentTimeMillis()
    @Volatile var speed = 0L
}

/**
 * A tiny HTTP proxy that listens only on this phone (127.0.0.1). The download engine is told to use it;
 * every connection the engine opens is sent out over Wi-Fi or mobile data, whichever currently has
 * fewer open connections. So with 16 connections wanted per network, both networks carry about
 * the same number, and the engine itself still runs as one process writing one file.
 *
 * Supports CONNECT (https) and plain http. TLS stays end to end between the engine and the server.
 */
class Balancer(private val lanes: List<Lane>, private val cellCapBytes: Long, private val secret: String) {
    private var server: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool { r -> Thread(r).also { it.isDaemon = true } }
    @Volatile private var running = false

    val port: Int get() = server?.localPort ?: 0

    fun start(): Int {
        val s = ServerSocket(0, 128, InetAddress.getByName("127.0.0.1"))
        server = s
        running = true
        pool.execute {
            while (running) {
                val c = try { s.accept() } catch (e: Exception) { break }
                pool.execute { runCatching { handle(c) }.also { runCatching { c.close() } } }
            }
        }
        return s.localPort
    }

    fun stop() {
        running = false
        runCatching { server?.close() }
        pool.shutdownNow()
    }

    /** Called about once a second by the download manager. */
    fun stats(): List<LaneStat> {
        val now = System.currentTimeMillis()
        return lanes.map { l ->
            val total = l.bytes.get()
            val dt = (now - l.lastAt).coerceAtLeast(1)
            if (dt >= 800) {
                l.speed = ((total - l.lastBytes) * 1000 / dt).coerceAtLeast(0)
                l.lastBytes = total
                l.lastAt = now
            }
            LaneStat(l.label, l.speed, l.active.get(), total, usable(l, now))
        }
    }

    private fun usable(l: Lane, now: Long): Boolean {
        if (now < l.downUntil) return false
        if (l.isCell && cellCapBytes > 0 && l.bytes.get() >= cellCapBytes) return false
        return true
    }

    /** Lanes in the order to try: fewest open connections first. */
    private fun order(): List<Lane> {
        val now = System.currentTimeMillis()
        return lanes.filter { usable(it, now) }.sortedWith(compareBy({ it.active.get() }, { it.bytes.get() }))
    }

    private fun connect(lane: Lane, host: String, port: Int): Socket? {
        return try {
            val addrs = lane.handle.network.getAllByName(host)
            for (a in addrs) {
                val s = Socket()
                try {
                    lane.handle.network.bindSocket(s)
                    s.tcpNoDelay = true
                    s.connect(InetSocketAddress(a, port), 15000)
                    lane.failures = 0
                    return s
                } catch (e: Exception) {
                    runCatching { s.close() }
                }
            }
            lane.failures++
            if (lane.failures >= 3) lane.downUntil = System.currentTimeMillis() + 15000
            null
        } catch (e: Exception) {
            lane.failures++
            if (lane.failures >= 3) lane.downUntil = System.currentTimeMillis() + 15000
            null
        }
    }

    private fun connectAny(host: String, port: Int): Pair<Lane, Socket>? {
        for (l in order()) {
            val s = connect(l, host, port) ?: continue
            return l to s
        }
        return null
    }

    private fun readHead(input: InputStream): ByteArray? {
        val buf = ByteArrayOutputStream()
        var state = 0
        while (buf.size() < 65536) {
            val b = input.read()
            if (b < 0) return null
            buf.write(b)
            state = when {
                b == '\r'.code && (state == 0 || state == 2) -> state + 1
                b == '\n'.code && (state == 1 || state == 3) -> state + 1
                else -> 0
            }
            if (state == 4) return buf.toByteArray()
        }
        return null
    }

    private fun authorised(lines: List<String>): Boolean {
        val h = lines.drop(1).firstOrNull { it.substringBefore(':').trim().equals("proxy-authorization", ignoreCase = true) }
            ?: return false
        val v = h.substringAfter(':').trim()
        if (!v.startsWith("Basic ", ignoreCase = true)) return false
        val given = runCatching { String(Base64.decode(v.substring(6).trim(), Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
            ?: return false
        return MessageDigest.isEqual(given.toByteArray(), "mdm:$secret".toByteArray())
    }

    private fun handle(client: Socket) {
        client.tcpNoDelay = true
        val cin = BufferedInputStream(client.getInputStream(), 16384)
        val cout = client.getOutputStream()
        val head = readHead(cin) ?: return
        val lines = String(head, Charsets.ISO_8859_1).split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return
        val parts = lines[0].split(" ")
        if (parts.size < 3) return
        val method = parts[0]
        val target = parts[1]
        val version = parts[2]

        // Only the engine we started knows the password; any other app on the phone is turned away.
        if (!authorised(lines)) {
            cout.write(
                ("HTTP/1.1 407 Proxy Authentication Required\r\nProxy-Authenticate: Basic realm=\"masterdm\"\r\n" +
                    "Connection: close\r\nContent-Length: 0\r\n\r\n").toByteArray()
            )
            return
        }

        if (method.equals("CONNECT", ignoreCase = true)) {
            val host = target.substringBeforeLast(':').trim('[', ']')
            val port = target.substringAfterLast(':', "443").toIntOrNull() ?: 443
            val (lane, up) = connectAny(host, port) ?: run {
                cout.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                return
            }
            cout.write("HTTP/1.1 200 Connection established\r\n\r\n".toByteArray())
            cout.flush()
            pipe(lane, client, cin, cout, up)
            return
        }

        // Plain http: absolute URI in the request line.
        val uri = runCatching { URI(target) }.getOrNull()
        val host = uri?.host
        if (uri == null || host == null) {
            cout.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\n\r\n".toByteArray())
            return
        }
        val port = if (uri.port > 0) uri.port else 80
        val path = (uri.rawPath?.ifEmpty { "/" } ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
        val (lane, up) = connectAny(host, port) ?: run {
            cout.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
            return
        }
        val req = StringBuilder("$method $path $version\r\n")
        for (h in lines.drop(1)) {
            val name = h.substringBefore(':').trim().lowercase()
            if (name == "proxy-connection" || name == "connection" || name == "proxy-authorization") continue
            req.append(h).append("\r\n")
        }
        req.append("Connection: close\r\n\r\n")
        up.getOutputStream().write(req.toString().toByteArray(Charsets.ISO_8859_1))
        up.getOutputStream().flush()
        pipe(lane, client, cin, cout, up)
    }

    /** Copies both directions until one side ends. Bytes coming down are counted for the lane. */
    private fun pipe(lane: Lane, client: Socket, cin: InputStream, cout: OutputStream, up: Socket) {
        lane.active.incrementAndGet()
        try {
            val upIn = up.getInputStream()
            val upOut = up.getOutputStream()
            pool.execute {
                val b = ByteArray(16384)
                try {
                    while (true) {
                        val n = cin.read(b)
                        if (n < 0) break
                        upOut.write(b, 0, n)
                        upOut.flush()
                    }
                } catch (e: Exception) {
                } finally {
                    runCatching { up.close() }
                    runCatching { client.close() }
                }
            }
            val b = ByteArray(65536)
            try {
                while (true) {
                    val n = upIn.read(b)
                    if (n < 0) break
                    cout.write(b, 0, n)
                    lane.bytes.addAndGet(n.toLong())
                }
            } catch (e: Exception) {
            }
        } finally {
            lane.active.decrementAndGet()
            runCatching { up.close() }
            runCatching { client.close() }
        }
    }
}
