package dev.masterdm

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TIPS = listOf(
    "Big file, slow server? Try a different engine. They really do behave differently.",
    "Share a link from your browser straight to Master DM, no copy and paste needed.",
    "Wi‑Fi + mobile data can add up, but keep an eye on your data pack.",
    "Pause is not cancel. Resume picks up exactly where the file stopped.",
    "A checksum check takes seconds and saves you from broken downloads.",
    "Slow downloads are often the server, not you. More connections help when the server allows them.",
    "Charging and on Wi‑Fi at night is the happiest time for a 10 GB file."
)

private data class Credit(val name: String, val licence: String, val what: String)

private val CREDITS = listOf(
    Credit("Hydra", "GPL-3.0", "Fast multi-connection downloader written in Rust"),
    Credit("aria2", "GPL-2.0 or later", "The classic: HTTP, FTP, torrents, many pieces at once"),
    Credit("Wget2", "GPL-3.0 or later", "Threaded successor of GNU Wget"),
    Credit("Axel", "GPL-2.0 or later", "Small, light, honest accelerator"),
    Credit("lftp", "GPL-3.0 or later", "Sophisticated file transfer with parallel pget"),
    Credit("curl", "curl licence (MIT style)", "The Swiss army knife of transfers")
)

@Composable
fun AboutScreen() {
    val ctx = LocalContext.current
    val trust = remember { Integrity.check(ctx) }
    val tip = remember { TIPS.random() }
    val repo = AppSettings.repo(ctx)

    fun open(url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))
        val on = MaterialTheme.colorScheme.onPrimary
        Box(Modifier.fillMaxWidth().background(brush, RoundedCornerShape(32.dp)).padding(24.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("⬇", fontSize = 44.sp, color = on)
                Text("Master DM", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = on)
                Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = on.copy(alpha = 0.85f))
                Text(
                    "Built by MaaNn", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = on,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Text(
                    "made with patience, stubbornness and a lot of chai",
                    fontSize = 12.sp, color = on.copy(alpha = 0.85f), textAlign = TextAlign.Center
                )
            }
        }

        SectionCard(title = "Hello, and thank you for being here") {
            Text(
                "Master DM exists for one simple reason: waiting for a download is no fun. So it puts six of the best " +
                    "download engines under one roof, lets them pull your file in many pieces at once, and can even use " +
                    "Wi‑Fi and mobile data together. You paste a link, tap start, and go enjoy your day.",
                fontSize = 14.sp
            )
            Text("I hope every file you grab with it arrives faster than your tea cools. ☕", fontSize = 14.sp)
        }

        SectionCard(title = "Little promises") {
            listOf(
                "No ads. Not now, not later.",
                "No trackers, no accounts, no sign-ups.",
                "Your links, files and logins stay on your phone.",
                "It only talks to the internet to download what you asked for, and to check for engine updates.",
                "Free and open source, forever."
            ).forEach { Text("•  $it", fontSize = 14.sp) }
        }

        SectionCard(title = "Is this the real Master DM?") {
            val (label, bg, fg) = when (trust.trust) {
                Trust.OFFICIAL -> Triple("Official build", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                Trust.UNOFFICIAL -> Triple("Unofficial build", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                Trust.UNKNOWN -> Triple("Test build", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Pill(label, bg, fg)
            Text(trust.note, fontSize = 13.sp)
            if (trust.certSha256.isNotEmpty()) {
                Text("This app's signing fingerprint (SHA-256):", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(trust.certSha256.chunked(8).joinToString(" "), fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
            Text(
                "Compare it with the fingerprint on the official GitHub release page. If they differ, uninstall and download again from there.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(title = "The engines inside") {
            CREDITS.forEach { c ->
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontWeight = FontWeight.SemiBold)
                        Pill(c.licence)
                    }
                    Text(c.what, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "All credit to their authors. Master DM is released under the GPL-3.0 licence, and its source code is on GitHub.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(title = "Did you know?") { Text(tip, fontSize = 14.sp) }

        if (repo.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { open("https://github.com/$repo") }, modifier = Modifier.weight(1f)) { Text("Source on GitHub") }
                FilledTonalButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Master DM, a fast download manager: https://github.com/$repo/releases/latest")
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share Master DM").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }, modifier = Modifier.weight(1f)) { Text("Share the app") }
            }
        }
        Text(
            "Made with ♥ by MaaNn", fontSize = 13.sp, modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
