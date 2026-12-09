package dev.masterdm

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * A problem report someone can paste into a GitHub issue. Links keep only their host,
 * the file name is hidden, and logins/cookies are already masked by [redact].
 */
object Report {
    private val URL = Regex("""\b((?:https?|ftp|sftp|magnet):/{0,2})([^/\s"'?&]*)[^\s"']*""", RegexOption.IGNORE_CASE)

    private fun scrub(s: String, job: DlJob): String {
        var t = redact(s).replace(URL) { m -> "${m.groupValues[1]}${m.groupValues[2]}/…" }
        if (job.fileName.length > 2) t = t.replace(job.fileName, "<file>")
        return t
    }

    fun text(job: DlJob): String = buildString {
        appendLine("Master DM ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Engine: ${job.opts.engine.label}   Network: ${NetMode.of(job.opts.netMode).label}")
        appendLine("Status: ${job.status.name.lowercase()}")
        appendLine("Error: ${scrub(job.message, job)}")
        appendLine()
        appendLine("Command:")
        appendLine(scrub(job.command, job))
        appendLine()
        appendLine("Last output:")
        job.log.takeLast(40).forEach { appendLine(scrub(it, job)) }
    }.trimEnd()

    /** Opens a new GitHub issue with the report filled in. False if no repository is known. */
    fun openIssue(ctx: Context, job: DlJob): Boolean {
        val repo = AppSettings.repo(ctx)
        if (repo.isBlank()) return false
        val title = "${job.opts.engine.label}: ${scrub(job.message, job).take(80)}"
        val body = "**What happened**\n\n(describe what you did)\n\n**Report**\n\n```\n${text(job).take(6000)}\n```\n"
        val url = "https://github.com/$repo/issues/new?title=${Uri.encode(title)}&body=${Uri.encode(body)}"
        return runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }
}
