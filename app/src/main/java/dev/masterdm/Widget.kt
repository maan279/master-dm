package dev.masterdm

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

/** Home-screen widget: what is downloading and how fast, plus "Paste & download". */
class DownloadsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        DownloadManager.init(context.applicationContext)
        Widget.refresh(context, DownloadManager.jobs.value, force = true)
    }
}

object Widget {
    const val ACTION_PASTE = "dev.masterdm.PASTE"
    const val ACTION_DOWNLOADS = "dev.masterdm.DOWNLOADS"
    @Volatile private var last = ""

    private fun open(ctx: Context, action: String, req: Int): PendingIntent =
        PendingIntent.getActivity(ctx, req,
            Intent(ctx, MainActivity::class.java).setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Redraws the widgets when what they show has changed (cheap to call every couple of seconds). */
    fun refresh(ctx: Context, jobs: List<DlJob>, force: Boolean = false) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = runCatching { mgr.getAppWidgetIds(ComponentName(ctx, DownloadsWidget::class.java)) }.getOrNull()
        if (ids == null || ids.isEmpty()) return
        val running = jobs.filter { it.status == JobStatus.RUNNING }
        val waiting = jobs.count { it.status == JobStatus.QUEUED }
        val status = when {
            running.isNotEmpty() -> "${running.size} downloading \u00B7 ${formatBytes(running.sumOf { it.speed })}/s" +
                if (waiting > 0) " \u00B7 $waiting waiting" else ""
            waiting > 0 -> "$waiting waiting" + (jobs.filter { it.status == JobStatus.QUEUED && it.startAt > 0 }
                .minOfOrNull { it.startAt }?.let { " \u00B7 next " + Schedule.label(it) } ?: "")
            else -> "No active downloads"
        }
        val top = running.firstOrNull()
        val pct = top?.percent?.takeIf { it >= 0 }?.toInt()
        val file = top?.let { it.fileName + (pct?.let { p -> "  \u00B7  $p%" } ?: "") }.orEmpty()
        val key = "$status|$file"
        if (!force && key == last) return
        last = key
        val v = RemoteViews(ctx.packageName, R.layout.widget_downloads).apply {
            setTextViewText(R.id.w_status, status)
            setViewVisibility(R.id.w_file, if (top != null) View.VISIBLE else View.GONE)
            setTextViewText(R.id.w_file, file)
            setViewVisibility(R.id.w_progress, if (top != null) View.VISIBLE else View.GONE)
            setProgressBar(R.id.w_progress, 100, pct ?: 0, top != null && pct == null)
            setOnClickPendingIntent(R.id.w_paste, open(ctx, ACTION_PASTE, 1))
            setOnClickPendingIntent(R.id.w_open, open(ctx, ACTION_DOWNLOADS, 2))
            setOnClickPendingIntent(R.id.w_root, open(ctx, ACTION_DOWNLOADS, 2))
        }
        runCatching { mgr.updateAppWidget(ids, v) }
    }
}
