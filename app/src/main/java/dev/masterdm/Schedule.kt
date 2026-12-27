package dev.masterdm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Downloads that start at a chosen time: one exact alarm, set for the earliest waiting one. */
object Schedule {
    private const val REQ = 4242

    fun label(t: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = t }
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
        return when {
            cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) && cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> "today at $time"
            cal.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR) && cal.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) -> "tomorrow at $time"
            else -> SimpleDateFormat("EEE d MMM 'at' HH:mm", Locale.getDefault()).format(Date(t))
        }
    }

    /** The next time hour:minute happens (today if still ahead, otherwise tomorrow). */
    fun nextAt(hour: Int, minute: Int): Long {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= System.currentTimeMillis() + 30_000) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun arm(ctx: Context, jobs: List<DlJob>) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(ctx, REQ, Intent(ctx, ScheduleReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val next = jobs.filter { it.status == JobStatus.QUEUED && it.startAt > System.currentTimeMillis() }.minOfOrNull { it.startAt }
        if (next == null) { am.cancel(pi); return }
        runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi) }
            .onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi) }
    }
}

/** Woken by the alarm (and after a restart): starts downloads whose time has come. */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                DownloadManager.wake(context.applicationContext)
                Thread.sleep(2500) // let the queue start them before the receiver ends
            } finally { pending.finish() }
        }.start()
    }
}
