package dev.masterdm

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A Wi-Fi or mobile-data network that Android has agreed to keep available for us. */
class NetHandle(
    val network: Network,
    private val cm: ConnectivityManager,
    private val callback: ConnectivityManager.NetworkCallback
) {
    fun release() {
        runCatching { cm.unregisterNetworkCallback(callback) }
    }
}

object Networks {
    /**
     * Asks Android for one specific kind of network (Wi-Fi or cellular) and waits for it.
     * Returns null when that network is not there (Wi-Fi off, mobile data off, no signal).
     * Blocking: call from a background thread only.
     */
    fun acquire(ctx: Context, transport: Int, timeoutMs: Long = 8000): NetHandle? {
        val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val req = NetworkRequest.Builder()
            .addTransportType(transport)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val latch = CountDownLatch(1)
        var found: Network? = null
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                found = network
                latch.countDown()
            }
        }
        return try {
            cm.requestNetwork(req, cb)
            if (latch.await(timeoutMs, TimeUnit.MILLISECONDS) && found != null) {
                NetHandle(found!!, cm, cb)
            } else {
                runCatching { cm.unregisterNetworkCallback(cb) }
                null
            }
        } catch (e: Exception) {
            runCatching { cm.unregisterNetworkCallback(cb) }
            null
        }
    }

    fun wifi(ctx: Context) = acquire(ctx, NetworkCapabilities.TRANSPORT_WIFI)
    fun cellular(ctx: Context) = acquire(ctx, NetworkCapabilities.TRANSPORT_CELLULAR)
}
