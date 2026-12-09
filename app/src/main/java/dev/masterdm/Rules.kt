package dev.masterdm

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager

/** The "only on Wi-Fi" and "only while charging" rules the user can switch on in Settings. */
object Rules {
    private fun onWifi(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun charging(ctx: Context): Boolean {
        val i: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
    }

    /** Why this download must wait right now, or null if it may start. A job with its own network choice ignores the Wi-Fi rule. */
    fun blockReason(ctx: Context, o: DlOptions): String? {
        if (AppSettings.wifiOnly(ctx) && NetMode.of(o.netMode) == NetMode.SYSTEM && !onWifi(ctx)) return "Waiting for Wi‑Fi"
        if (AppSettings.chargingOnly(ctx) && !charging(ctx)) return "Waiting for the charger"
        return null
    }
}
