package dev.masterdm

import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Home: speed hero + new download
// ---------------------------------------------------------------------------

@Composable
fun HeroCard(jobs: List<DlJob>) {
    val history by DownloadManager.speedHistory.collectAsState()
    val running = jobs.filter { it.status == JobStatus.RUNNING }
    val speed = running.sumOf { it.speed }
    val wifi = running.flatMap { it.lanes }.filter { it.label.startsWith("Wi") }
    val cell = running.flatMap { it.lanes }.filter { it.label.startsWith("Mobile") }
    val brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))
    val on = MaterialTheme.colorScheme.onPrimary
    // One slim row: speed on the left, a small live graph on the right while something downloads.
    Row(
        Modifier.fillMaxWidth().background(brush, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (running.isEmpty()) "Idle" else formatBytes(speed) + "/s",
                color = on, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1
            )
            val sub = buildString {
                append(if (running.isEmpty()) "No active downloads" else "${running.size} active")
                if (wifi.isNotEmpty()) append("  •  Wi‑Fi ${formatBytes(wifi.sumOf { it.speed })}/s")
                if (cell.isNotEmpty()) append("  •  Data ${formatBytes(cell.sumOf { it.speed })}/s")
            }
            Text(sub, color = on.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
        }
        if (running.isNotEmpty() && history.size > 1) {
            Sparkline(history, on, Modifier.width(110.dp), height = 36.dp)
        }
    }
}

/** Home: what do you want to download? */
@Composable
fun HomeHub(jobs: List<DlJob>, onPick: (mode: String, url: String?) -> Unit) {
    val ctx = LocalContext.current
    var clip by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val t = runCatching { cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty() }.getOrDefault("")
        clip = Regex("""(?i)(https?|ftp)://\S+|magnet:\?\S+""").find(t)?.value
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeroCard(jobs)
        clip?.let { link ->
            SectionCard {
                Text("Copied link", style = MaterialTheme.typography.titleSmall)
                Text(link, fontSize = 12.sp, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onPick(if (isSocialLink(link)) "SOCIAL" else "FILE", link) }) { Text("Download this") }
                    TextButton(onClick = { clip = null }) { Text("Dismiss") }
                }
            }
        }
        Text("What do you want to download?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
        val tiles = listOf(
            Tile("\uD83C\uDFAC", "Social video & photo", "YouTube, Instagram, TikTok, Facebook, X and 1,000+ sites. Best quality, audio, whole profiles.", "SOCIAL"),
            Tile("\uD83D\uDD0D", "Find videos on a website", "Open any page, play the video, pick it from the list.", "BROWSER"),
            Tile("\u26A1", "Big file", "Six engines with many connections: apps, games, ISOs.", "FILE"),
            Tile("\uD83E\uDDF2", "Torrent or magnet", "Paste a magnet link; aria2 downloads it.", "FILE")
        )
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { t -> HubTile(t, Modifier.weight(1f)) { onPick(t.mode, null) } }
            }
        }
        Text(
            "Tip: share a link from any app to Master DM, or select a link and choose Master DM. It opens the right screen by itself.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class Tile(val icon: String, val title: String, val text: String, val mode: String)

@Composable
private fun HubTile(t: Tile, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 168.dp),
        shape = RoundedCornerShape(28.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = look.card ?: MaterialTheme.colorScheme.surfaceContainerHigh),
        border = look.border?.let { androidx.compose.foundation.BorderStroke(1.dp, it) }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(44.dp).background(
                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)),
                    RoundedCornerShape(14.dp)
                ),
                contentAlignment = Alignment.Center
            ) { Text(t.icon, fontSize = 22.sp) }
            Text(t.title, style = MaterialTheme.typography.titleMedium)
            Text(t.text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
        }
    }
}

@Composable
fun HomeScreen(shared: MutableState<String?>, jobs: List<DlJob>, onStarted: () -> Unit) {
    val ctx = LocalContext.current
    var o by remember { mutableStateOf(Prefs.load(ctx)) }
    var probe by remember { mutableStateOf<ProbeResult?>(null) }
    var probing by remember { mutableStateOf(false) }
    var showAdv by remember { mutableStateOf(false) }
    var showDirs by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { Engines.install(ctx) } }
        ready = true
    }
    val sharedVal = shared.value
    LaunchedEffect(sharedVal) {
        if (sharedVal != null) {
            o = o.copy(url = sharedVal, fileName = "")
            shared.value = null
        }
    }
    LaunchedEffect(o.url, o.headers, o.referer, o.cookie, o.userAgent) {
        probe = null
        val u = o.url.trim()
        if (!u.startsWith("http", ignoreCase = true)) return@LaunchedEffect
        delay(700)
        probing = true
        try {
            probe = probeUrl(u, Engines.headerList(o), o.userAgent)
        } finally {
            probing = false
        }
    }

    val name = o.fileName.ifBlank { probe?.name ?: deriveName(o.url) }
    val sp = Engines.spec(o.engine)
    val mode = NetMode.of(o.netMode)

    val limitBad = o.speedLimit.isNotBlank() && parseRate(o.speedLimit) == null
    fun start() {
        val u = o.url.trim()
        if (!Regex("""(?i)^((https?|ftp)://\S+|magnet:\?\S+)$""").matches(u)) {
            Toast.makeText(ctx, "Paste a valid http, https, ftp or magnet link first", Toast.LENGTH_SHORT).show()
            return
        }
        if (limitBad) {
            Toast.makeText(ctx, "Fix the speed limit first (like 500k or 5M)", Toast.LENGTH_SHORT).show()
            return
        }
        val finalName = sanitizeName(name).ifBlank { "download.bin" }
        // Torrents and magnet links only work with aria2, so switch to it (with its own saved settings).
        val base = if (isTorrent(u) && o.engine != EngineId.ARIA2) Engines.switchEngine(o, Prefs.loadFor(ctx, EngineId.ARIA2)) else o
        val fixed = base.copy(url = u, fileName = finalName)
        Prefs.save(ctx, fixed)
        DownloadManager.enqueue(fixed, finalName, probe?.size ?: 0)
        o = o.copy(url = "", fileName = "")
        onStarted()
    }

    Column(Modifier.fillMaxSize()) {
    // Everything above the Start button scrolls; the button itself stays pinned at the bottom.
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val trust = remember { Integrity.check(ctx) }
        if (trust.trust == Trust.UNOFFICIAL) {
            SectionCard {
                Text("Unofficial build", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                Text(
                    "${trust.note} Only trust Master DM from the official GitHub page. See the About tab for how to check.",
                    fontSize = 13.sp
                )
            }
        }

        SectionCard(title = "New download") {
            OutlinedTextField(
                value = o.url, onValueChange = { o = o.copy(url = it) },
                label = { Text("Paste the download link") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val t = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty().trim()
                    if (t.isNotEmpty()) o = o.copy(url = t, fileName = "")
                }) { Text("Paste") }
                OutlinedButton(onClick = { o = o.copy(url = "", fileName = "") }) { Text("Clear") }
            }
            val info = when {
                isTorrent(o.url) -> "Torrent / magnet link: aria2 will download it and stop sharing when it finishes."
                probing -> "Checking link..."
                probe?.error != null -> "Could not check the link: ${probe?.error} (you can still try)"
                probe != null -> buildString {
                    append(if (probe!!.size > 0) "Size ${formatBytes(probe!!.size)}" else "Size unknown")
                    append(if (probe!!.ranges) "  •  multi-connection and resume supported" else "  •  server may not allow multi-connection")
                }
                else -> ""
            }
            if (info.isNotEmpty()) Text(info, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(
                value = o.fileName, onValueChange = { o = o.copy(fileName = it) },
                label = { Text("File name") }, placeholder = { Text(name) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(20.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = o.dir, onValueChange = { o = o.copy(dir = it) },
                    label = { Text("Save to folder") }, modifier = Modifier.weight(1f), singleLine = true,
                    shape = RoundedCornerShape(20.dp)
                )
                FilledTonalButton(onClick = { showDirs = true }) { Text("Browse") }
            }
        }

        SectionCard(title = "Engine") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EngineId.values().forEach { id ->
                    val has = !ready || Engines.available(ctx, id)
                    FilterChip(
                        selected = o.engine == id,
                        onClick = {
                            if (o.engine != id) {
                                Prefs.save(ctx, o)
                                o = Engines.switchEngine(o, Prefs.loadFor(ctx, id))
                            }
                        },
                        label = { Text(id.label + if (has) "" else " (!)") }
                    )
                }
            }
            Text(sp.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!ready) Text("Preparing engines...", fontSize = 12.sp)
            else EngineId.values().filter { !Engines.available(ctx, it) }.takeIf { it.isNotEmpty() }?.let {
                Text("Missing in this build: ${it.joinToString { e -> e.label }}", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
        }

        SectionCard(title = "Network") {
            ChipRow(NetMode.values().map { it.label to it.name }, o.netMode) { o = o.copy(netMode = it) }
            when (mode) {
                NetMode.BOTH -> {
                    val per = o.connections.coerceAtLeast(1)
                    val total = Engines.forBalancer(o, 1, 2).connections
                    Text(
                        "Every connection goes out over whichever network has fewer open ones, so Wi‑Fi and mobile data " +
                            "each carry about $per. " + if (total < per * 2) "${o.engine.label} allows at most $total in total, so about ${total / 2} each." else "About $total connections in total.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NumField("Stop using mobile data after (MB, blank = no limit)", o.cellCapMb, Modifier.fillMaxWidth()) {
                        o = o.copy(cellCapMb = it)
                    }
                    Text(
                        "Uses your mobile data allowance. Some download sites lock a link to one IP address and will refuse the second network.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.error
                    )
                }
                NetMode.SYSTEM -> Text("Uses whatever connection Android is using now.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Text("Forces this download onto that network only.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (mode != NetMode.SYSTEM && o.proxy.isNotBlank()) {
                Text("A proxy is set under More options, so this choice will be ignored.", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
        }

        SectionCard(title = "${o.engine.label} settings") {
            if (sp.connMax > 1) {
                val lo = if (sp.allowAuto) 0 else sp.connMin
                val conn = o.connections.coerceIn(lo, sp.connMax)
                val label = sp.connLabel + (if (mode == NetMode.BOTH) ", per network" else "")
                Text(label + ": " + if (conn == 0) "Auto" else conn.toString(), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = conn.toFloat(),
                    onValueChange = { o = o.copy(connections = it.roundToInt()) },
                    valueRange = lo.toFloat()..sp.connMax.toFloat(),
                    steps = (sp.connMax - lo - 1).coerceAtLeast(0)
                )
            }
            EnginePanel(o) { o = it }
            val limitBad = o.speedLimit.isNotBlank() && parseRate(o.speedLimit) == null
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = o.speedLimit, onValueChange = { o = o.copy(speedLimit = it.trim()) },
                    label = { Text("Speed limit (blank = full speed)") }, placeholder = { Text("e.g. 5M or 500k") },
                    modifier = Modifier.weight(1f), singleLine = true, isError = limitBad, shape = RoundedCornerShape(20.dp),
                    supportingText = { if (limitBad) Text("Use a number with k, M or G, like 500k or 5M") }
                )
                FilledTonalButton(onClick = { o = Engines.maxSpeed(o) }) { Text("Max speed") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = showAdv, onCheckedChange = { showAdv = it })
                Text("More options (retries, timeouts, headers, login, proxy...)", Modifier.weight(1f), fontSize = 14.sp)
            }
            if (showAdv) {
                AdvancedOptions(o) { o = it }
                val preview = runCatching {
                    redact(Engines.buildCommand(ctx, o.copy(url = o.url.ifBlank { "URL" }), name).joinToString(" ") { quoteForDisplay(it) })
                }.getOrDefault("")
                Text("Command that will run:", style = MaterialTheme.typography.titleSmall)
                SelectionContainer { Text(preview, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
            }
        }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { sendToAdm(ctx, o.url.trim()) }
        ) { Text("Send link to ADM instead") }
    }

    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Button(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(24.dp),
            onClick = { start() }
        ) { Text("Start download with ${o.engine.label}", Modifier.padding(vertical = 6.dp), fontSize = 16.sp) }
    }
    }

    if (showDirs) {
        DirPicker(start = o.dir, onPick = { o = o.copy(dir = it); showDirs = false }, onDismiss = { showDirs = false })
    }
}

// ---------------------------------------------------------------------------
// Downloads list
// ---------------------------------------------------------------------------

@Composable
fun DownloadsScreen(jobs: List<DlJob>) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    if (jobs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No downloads yet.\nPaste a link on the Home tab.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(jobs, key = { it.id }) { JobCard(it, now) }
        item {
            if (jobs.any { it.status == JobStatus.DONE }) {
                TextButton(onClick = { DownloadManager.clearFinished() }) { Text("Clear finished") }
            }
        }
    }
}

@Composable
private fun JobCard(j: DlJob, now: Long) {
    val ctx = LocalContext.current
    var showLog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val running = j.status == JobStatus.RUNNING
    val frac = if (j.percent >= 0) (j.percent / 100f).coerceIn(0f, 1f) else -1f

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ProgressRing(frac, spinning = running)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(j.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(j.opts.engineLabel)
                    val nm = NetMode.of(j.opts.netMode)
                    if (nm != NetMode.SYSTEM) Pill(if (nm == NetMode.BOTH) "Wi‑Fi + Data" else nm.label)
                    val (txt, bg, fg) = when (j.status) {
                        JobStatus.DONE -> Triple("Done", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        JobStatus.FAILED -> Triple("Failed", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        JobStatus.PAUSED -> Triple("Paused", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        JobStatus.QUEUED -> Triple("Queued", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        JobStatus.RUNNING -> Triple("Downloading", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                    }
                    Pill(txt, bg, fg)
                }
            }
        }
        if (running || j.percent >= 0) {
            if (frac < 0) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
        }

        // size / speed / time left / elapsed
        val elapsed = if (running && j.startedAt > 0) formatDuration((now - j.startedAt) / 1000) else ""
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("Size", if (j.downloaded > 0 || j.total > 0) formatBytes(j.downloaded) + if (j.total > 0) " / ${formatBytes(j.total)}" else "" else "-")
            Stat("Speed", if (running && j.speed > 0) formatBytes(j.speed) + "/s" else "-")
            Stat("Left", if (running && j.eta.isNotBlank()) j.eta else "-")
            Stat("Elapsed", elapsed.ifEmpty { "-" })
        }

        if (running && j.lanes.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                j.lanes.forEach { l ->
                    Column(
                        Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp)).padding(10.dp)
                    ) {
                        Text(l.label + if (l.enabled) "" else " (paused)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("${formatBytes(l.speed)}/s  •  ${l.active} conn", fontSize = 12.sp)
                        Text("${formatBytes(l.bytes)} so far", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (j.message.isNotBlank()) {
            if (j.status == JobStatus.FAILED) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("⚠", color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 16.sp)
                    Text(j.message, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer, maxLines = 4)
                }
            } else {
                Text(j.message, fontSize = 12.sp, maxLines = 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // One main action on the left; everything else is in "Details" and the ⋮ menu, so the row never overflows.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            when (j.status) {
                JobStatus.RUNNING -> FilledTonalButton(onClick = { DownloadManager.pause(j.id) }) { Text("⏸  Pause", maxLines = 1) }
                JobStatus.DONE -> {}
                JobStatus.FAILED -> Button(onClick = { DownloadManager.start(j.id) }) { Text("↻  Retry", maxLines = 1) }
                JobStatus.QUEUED -> Button(onClick = { DownloadManager.start(j.id) }) { Text("▶  Start now", maxLines = 1) }
                else -> Button(onClick = { DownloadManager.start(j.id) }) { Text("▶  Resume", maxLines = 1) }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showLog = !showLog }) { Text(if (showLog) "Hide details" else "Details", maxLines = 1) }
            Box {
                TextButton(onClick = { menu = true }) { Text("⋮", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Copy path") }, onClick = {
                        menu = false
                        copy(ctx, "path", j.outPath, "Path copied")
                    })
                    if (j.status == JobStatus.FAILED) {
                        DropdownMenuItem(text = { Text("Copy error report") }, onClick = {
                            menu = false
                            copy(ctx, "Master DM report", Report.text(j), "Report copied. Links and logins are hidden.")
                        })
                        DropdownMenuItem(text = { Text("Report on GitHub") }, onClick = {
                            menu = false
                            if (!Report.openIssue(ctx, j)) copy(ctx, "Master DM report", Report.text(j), "No GitHub page set. Report copied instead.")
                        })
                    }
                    DropdownMenuItem(
                        text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; confirmDelete = true }
                    )
                }
            }
        }
        if (showLog) {
            Column(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Technical details", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SelectionContainer {
                    Text(
                        (listOf("$ " + j.command) + j.log.takeLast(60)).joinToString("\n"),
                        fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp
                    )
                }
                if (j.status == JobStatus.FAILED) {
                    OutlinedButton(onClick = { copy(ctx, "Master DM report", Report.text(j), "Report copied. Links and logins are hidden.") }) {
                        Text("Copy error report")
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove download?") },
            text = { Text(j.fileName) },
            confirmButton = {
                TextButton(onClick = { DownloadManager.remove(j.id, deleteFile = true); confirmDelete = false }) {
                    Text("Remove and delete file")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { DownloadManager.remove(j.id, deleteFile = false); confirmDelete = false }) { Text("Keep file") }
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                }
            }
        )
    }
}

private fun copy(ctx: Context, label: String, text: String, toast: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show()
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------------------
// Settings: engines and updates
// ---------------------------------------------------------------------------

@Composable
fun SettingsScreen(onLogin: (Media.Site) -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st by Updater.state.collectAsState()
    var auto by remember { mutableStateOf(AppSettings.autoUpdate(ctx)) }

    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Updater.refreshLocal(ctx) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        SectionCard(title = "Appearance") {
            AppTheme.values().forEach { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { ThemeState.set(ctx, t) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.RadioButton(selected = ThemeState.current == t, onClick = { ThemeState.set(ctx, t) })
                    Column(Modifier.weight(1f)) {
                        Text(t.label, fontWeight = FontWeight.SemiBold)
                        Text(t.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        var acctTick by remember { mutableStateOf(0) }
        SectionCard(title = "Accounts (optional)") {
            Text(
                "Only needed for private posts or when a site blocks apps that are not logged in. You log in on the site's own page; " +
                    "Master DM never sees your password and keeps the login only on this phone.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            key(acctTick) {
                Media.Site.values().forEach { site ->
                    val inn = Media.loggedIn(ctx, site)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(site.label, fontWeight = FontWeight.SemiBold)
                            Text(if (inn) "Logged in" else "Not logged in", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (inn) OutlinedButton(onClick = { Media.logOut(ctx, site); acctTick++ }) { Text("Log out") }
                        else FilledTonalButton(onClick = { onLogin(site) }) { Text("Log in") }
                    }
                }
            }
        }

        SectionCard(title = "Engines") {
            EngineId.values().forEach { id ->
                val have = Engines.available(ctx, id)
                val ver = st.installed[id.bin].orEmpty().ifBlank { if (have) "installed" else "missing" }
                val newer = st.availableVersions?.get(id.bin)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(id.label, fontWeight = FontWeight.SemiBold)
                        Text(ver, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (newer != null && newer != st.installed[id.bin]) Pill("new: $newer", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            listOf("yt-dlp" to "Videos from 1,000+ sites", "gallery-dl" to "Photos and whole profiles").forEach { (k, what) ->
                val ver = st.installed[k].orEmpty().ifBlank { "installed" }
                val newer = st.availableVersions?.get(k)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(k, fontWeight = FontWeight.SemiBold)
                        Text("$ver  \u2022  $what", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (newer != null && newer != st.installed[k]) Pill("new: $newer", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Text("Python 3.12, ffmpeg and QuickJS run the video tools inside the app.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (st.installedBundle.isNotBlank()) Text("Engine set ${st.installedBundle}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        var wifiOnly by remember { mutableStateOf(AppSettings.wifiOnly(ctx)) }
        var chargingOnly by remember { mutableStateOf(AppSettings.chargingOnly(ctx)) }
        var parallel by remember { mutableStateOf(AppSettings.maxParallel(ctx)) }
        SectionCard(title = "Download rules") {
            Text("Downloads at the same time: $parallel (the rest wait in the queue)", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = parallel.toFloat(), onValueChange = { parallel = it.roundToInt(); AppSettings.setMaxParallel(ctx, parallel) },
                valueRange = 1f..6f, steps = 4
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it; AppSettings.setWifiOnly(ctx, it) })
                Text("Only start downloads on Wi\u2011Fi (a download set to use mobile data on purpose ignores this)", Modifier.weight(1f), fontSize = 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = chargingOnly, onCheckedChange = { chargingOnly = it; AppSettings.setChargingOnly(ctx, it) })
                Text("Only start downloads while charging", Modifier.weight(1f), fontSize = 14.sp)
            }
            Text("The rules apply when a download starts. \"Start now\" on a waiting download skips them.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard(title = "Engine updates") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = auto, onCheckedChange = { auto = it; AppSettings.setAutoUpdate(ctx, it) })
                Text("Update engines automatically when a new version is out (checked when the app opens)", Modifier.weight(1f), fontSize = 14.sp)
            }
            if (st.status.isNotBlank()) Text(st.status, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            if (st.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(enabled = !st.busy, onClick = { scope.launch { Updater.check(ctx) } }) { Text("Check now") }
                if (st.availableVersions != null) {
                    Button(enabled = !st.busy, onClick = { scope.launch { Updater.apply(ctx) } }) { Text("Update") }
                }
                if (st.canRollBack) {
                    OutlinedButton(enabled = !st.busy, onClick = { scope.launch { Updater.rollBack(ctx) } }) { Text("Roll back") }
                }
            }
            Text(
                "A weekly GitHub build refreshes the engines. The app downloads them from the official Master DM " +
                    "repository, accepts them only if they carry the official signature, checks their SHA-256, " +
                    "tests that they start, and keeps the old set so Roll back works. Updating waits while a download is running.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
