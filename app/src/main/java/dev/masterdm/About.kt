package dev.masterdm

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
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
    "Charging and on Wi‑Fi at night is the happiest time for a 10 GB file.",
    "A download failed? Open ⋮ and tap Report on GitHub. Links and logins are hidden for you."
)

private data class Credit(val name: String, val licence: String, val what: String)

private val CREDITS = listOf(
    Credit("Hydra", "GPL-3.0", "Fast multi-connection downloader written in Rust"),
    Credit("aria2", "GPL-2.0+", "The classic: HTTP, FTP, torrents, many pieces at once"),
    Credit("Wget2", "GPL-3.0+", "Threaded successor of GNU Wget"),
    Credit("Axel", "GPL-2.0+", "Small, light, honest accelerator"),
    Credit("lftp", "GPL-3.0+", "Sophisticated file transfer with parallel pget"),
    Credit("curl", "curl (MIT style)", "The Swiss army knife of transfers"),
    Credit("yt-dlp", "Unlicense", "Videos and audio from 1,000+ sites"),
    Credit("gallery-dl", "GPL-2.0", "Photos, galleries and whole profiles"),
    Credit("FFmpeg", "LGPL/GPL", "Joins video and audio, converts formats"),
    Credit("Python + QuickJS", "PSF / MIT", "Run the video tools (via youtubedl-android, GPL-3.0)")
)

private const val MAKER = "MaaNn"
private const val MAKER_GITHUB = "maan279"

@Composable
fun AboutScreen() {
    val ctx = LocalContext.current
    val trust = remember { Integrity.check(ctx) }
    val tip = remember { TIPS.random() }
    val repo = AppSettings.repo(ctx)
    val cs = MaterialTheme.colorScheme

    fun open(url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- hero --------------------------------------------------------------
        val brush = Brush.linearGradient(listOf(cs.primary, cs.tertiary))
        val on = cs.onPrimary
        Box(Modifier.fillMaxWidth().background(brush, RoundedCornerShape(32.dp)).padding(vertical = 28.dp, horizontal = 20.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Logo(Modifier.size(84.dp))
                Spacer(Modifier.height(12.dp))
                Text("Master DM", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = on)
                Text(
                    "Six engines, videos from 1,000+ sites. One calm app.", fontSize = 14.sp,
                    color = on.copy(alpha = 0.9f), textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Box(Modifier.background(on.copy(alpha = 0.18f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 5.dp)) {
                    Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = on, fontWeight = FontWeight.Medium)
                }
            }
        }

        // ---- quick facts --------------------------------------------------------
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Fact("6", "engines", Modifier.weight(1f))
            Fact("0", "ads", Modifier.weight(1f))
            Fact("0", "trackers", Modifier.weight(1f))
        }

        // ---- the maker ------------------------------------------------------------
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(56.dp).background(Brush.linearGradient(listOf(cs.tertiary, cs.primary)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(MAKER.take(1), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary)
                }
                Column {
                    Text(MAKER, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Maker of Master DM", fontSize = 13.sp, color = cs.onSurfaceVariant)
                }
            }
            Text(
                "Hi, I'm $MAKER. I build small, honest Android tools that I want on my own phone. Master DM started " +
                    "as a fix for slow, fragile downloads and grew into a home for six great engines.",
                fontSize = 14.sp
            )
            Text(
                "Made with patience, stubbornness and a lot of chai. ☕",
                fontSize = 13.sp, color = cs.onSurfaceVariant
            )
            FilledTonalButton(onClick = { open("https://github.com/$MAKER_GITHUB") }, modifier = Modifier.fillMaxWidth()) {
                Text("@$MAKER_GITHUB on GitHub")
            }
        }

        // ---- promises -------------------------------------------------------------
        SectionCard(title = "Little promises") {
            listOf(
                "No ads. Not now, not later.",
                "No trackers, and no Master DM account or sign-up.",
                "Optional site logins (like Instagram) stay only on this phone, and Master DM never sees your password.",
                "Your links, files and logins stay on your phone. Optional site logins happen on the site's own page.",
                "It only goes online to download what you asked for and to check for engine updates.",
                "Free and open source, forever."
            ).forEach { CheckLine(it) }
        }

        // ---- official build -------------------------------------------------------
        SectionCard(title = "Is this the real Master DM?") {
            val (label, bg, fg) = when (trust.trust) {
                Trust.OFFICIAL -> Triple("✓  Official build", cs.primaryContainer, cs.onPrimaryContainer)
                Trust.UNOFFICIAL -> Triple("!  Unofficial build", cs.errorContainer, cs.onErrorContainer)
                Trust.UNKNOWN -> Triple("Test build", cs.surfaceVariant, cs.onSurfaceVariant)
            }
            Pill(label, bg, fg)
            Text(trust.note, fontSize = 13.sp)
            if (trust.certSha256.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().background(cs.surfaceContainerHighest, RoundedCornerShape(14.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Signing fingerprint (SHA-256)", fontSize = 11.sp, color = cs.onSurfaceVariant)
                    Text(trust.certSha256.chunked(8).joinToString(" "), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
            Text(
                "Compare it with the fingerprint on the official GitHub release page. If they differ, uninstall and download again from there.",
                fontSize = 12.sp, color = cs.onSurfaceVariant
            )
        }

        // ---- engines --------------------------------------------------------------
        SectionCard(title = "The engines inside") {
            CREDITS.forEachIndexed { i, c ->
                val tint = if (i % 2 == 0) cs.primaryContainer else cs.tertiaryContainer
                val onTint = if (i % 2 == 0) cs.onPrimaryContainer else cs.onTertiaryContainer
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(38.dp).background(tint, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text(c.name.take(1), fontWeight = FontWeight.Bold, color = onTint)
                    }
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, fontWeight = FontWeight.SemiBold)
                            Pill(c.licence)
                        }
                        Text(c.what, fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
            Text(
                "All credit to their authors. Master DM is released under the GPL-3.0 licence, and its source code is on GitHub.",
                fontSize = 12.sp, color = cs.onSurfaceVariant
            )
        }

        // ---- tip ------------------------------------------------------------------
        Row(
            Modifier.fillMaxWidth().background(cs.tertiaryContainer, RoundedCornerShape(24.dp)).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("💡", fontSize = 20.sp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Did you know?", fontWeight = FontWeight.SemiBold, color = cs.onTertiaryContainer)
                Text(tip, fontSize = 14.sp, color = cs.onTertiaryContainer)
            }
        }

        // ---- links ----------------------------------------------------------------
        if (repo.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { open("https://github.com/$repo") }, modifier = Modifier.weight(1f)) { Text("Source code", maxLines = 1) }
                OutlinedButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Master DM, a fast download manager: https://github.com/$repo/releases/latest")
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share Master DM").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }, modifier = Modifier.weight(1f)) { Text("Share the app", maxLines = 1) }
            }
            OutlinedButton(onClick = { open("https://github.com/$repo/issues/new") }, modifier = Modifier.fillMaxWidth()) {
                Text("Report a problem or idea")
            }
        }
        Text(
            "Made with ♥ by $MAKER", fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            textAlign = TextAlign.Center, color = cs.onSurfaceVariant
        )
    }
}

/** The app icon, "Six Streams": six connections (one colour per engine) pour into one download. */
@Composable
private fun Logo(modifier: Modifier) {
    val streams = listOf(28f, 38f, 48f, 60f, 70f, 80f)
    val colors = listOf(0xFF22D3EE, 0xFF38BDF8, 0xFF818CF8, 0xFFC084FC, 0xFFF472B6, 0xFFFB7185).map { Color(it) }
    Canvas(modifier) {
        val u = size.minDimension / 72f          // the launcher shows 72 of the icon's 108 units
        fun x(v: Float) = (54f + (v - 54f) * 0.8f - 18f) * u
        fun y(v: Float) = (54f + (v - 54f) * 0.8f - 18f) * u
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF312E81), Color(0xFF7C3AED)), Offset.Zero, Offset(size.width, size.height)),
            cornerRadius = CornerRadius(20f * u)
        )
        streams.forEachIndexed { i, sx ->
            val ex = 54f + (sx - 54f) * 0.22f
            val path = Path().apply {
                moveTo(x(sx), y(22f))
                cubicTo(x(sx), y(42f), x(ex), y(40f), x(ex), y(56f))
            }
            drawPath(
                path,
                Brush.verticalGradient(listOf(colors[i].copy(alpha = 0f), colors[i]), y(22f), y(56f)),
                style = Stroke(width = 4.2f * 0.8f * u, cap = StrokeCap.Round)
            )
        }
        val chevron = Path().apply { moveTo(x(41f), y(56f)); lineTo(x(54f), y(70f)); lineTo(x(67f), y(56f)) }
        drawPath(chevron, Color.White, style = Stroke(width = 7f * 0.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(
            Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFFF472B6)), x(40f), x(68f)),
            Offset(x(40f), y(78f)), Offset(x(68f), y(78f)), strokeWidth = 5.5f * 0.8f * u, cap = StrokeCap.Round
        )
    }
}

@Composable
private fun Fact(big: String, small: String, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.background(cs.surfaceContainerHigh, RoundedCornerShape(22.dp)).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(big, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = cs.primary)
        Text(small, fontSize = 12.sp, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun CheckLine(text: String) {
    val cs = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 1.dp).size(20.dp).background(cs.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
        }
        Text(text, fontSize = 14.sp)
    }
}
