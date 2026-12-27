package dev.masterdm

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

internal fun sendToAdm(ctx: Context, url: String) {
    if (url.isBlank()) {
        Toast.makeText(ctx, "Paste a link first", Toast.LENGTH_SHORT).show()
        return
    }
    for (pkg in listOf("com.dv.adm", "com.dv.adm.pay")) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
    Toast.makeText(ctx, "ADM is not installed", Toast.LENGTH_SHORT).show()
}

@Composable
internal fun <T> ChipRow(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    // Wraps onto more lines instead of hiding options off the edge of the screen.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (label, v) ->
            FilterChip(selected = selected == v, onClick = { onSelect(v) }, label = { Text(label) })
        }
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
    }
}

@Composable
internal fun NumField(label: String, value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = if (value == 0) "" else value.toString(),
        onValueChange = { onChange(it.filter(Char::isDigit).take(6).toIntOrNull() ?: 0) },
        modifier = modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

/** The settings that only the selected engine has. */
@Composable
internal fun EnginePanel(o: DlOptions, set: (DlOptions) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${o.engine.label} settings", style = MaterialTheme.typography.titleSmall)
        when (o.engine) {
            EngineId.HYDRA -> {
                SwitchRow("Adaptive: use the slider as a ceiling and let Hydra measure (--adaptive)", o.adaptive, enabled = !o.polite) {
                    set(o.copy(adaptive = it))
                }
                SwitchRow("Polite: one connection per host, ignores the slider (--polite)", o.polite) { set(o.copy(polite = it)) }
                SwitchRow("Resume a partial file (-c)", o.resume) { set(o.copy(resume = it)) }
                SwitchRow("IPv4 only (-4)", o.ipv4Only) { set(o.copy(ipv4Only = it)) }
                NumField("Max redirects (default 8)", o.maxRedirects, Modifier.fillMaxWidth()) { set(o.copy(maxRedirects = it)) }
            }

            EngineId.ARIA2 -> {
                Text("Split into pieces (-s): ${o.split.coerceIn(1, 16)}")
                Slider(
                    value = o.split.coerceIn(1, 16).toFloat(), onValueChange = { set(o.copy(split = it.roundToInt())) },
                    valueRange = 1f..16f, steps = 14
                )
                Text("Minimum split size (-k), aria2c's own default is 20M")
                ChipRow(listOf("1M" to 1, "5M" to 5, "10M" to 10, "20M" to 20), o.minSplitMb) { set(o.copy(minSplitMb = it)) }
                Text("File allocation (--file-allocation), aria2c's own default is prealloc")
                ChipRow(
                    listOf("none" to "none", "prealloc" to "prealloc", "trunc" to "trunc", "falloc" to "falloc"),
                    o.fileAlloc
                ) { set(o.copy(fileAlloc = it)) }
                SwitchRow("Resume a partial file (-c)", o.resume) { set(o.copy(resume = it)) }
                SwitchRow("IPv4 only (--disable-ipv6)", o.ipv4Only) { set(o.copy(ipv4Only = it)) }
                OutlinedTextField(
                    o.lowestSpeed, { set(o.copy(lowestSpeed = it.trim())) }, Modifier.fillMaxWidth(),
                    label = { Text("Drop slow connections below (--lowest-speed-limit, e.g. 20K)") }, singleLine = true
                )
            }

            EngineId.WGET2 -> {
                Text("Chunk size (--chunk-size): splits one file across the threads. Off = a single stream.")
                ChipRow(
                    listOf("Off" to 0, "1M" to 1, "2M" to 2, "4M" to 4, "8M" to 8, "16M" to 16),
                    o.chunkMb
                ) { set(o.copy(chunkMb = it)) }
                SwitchRow("HTTP/2 (--http2)", o.http2) { set(o.copy(http2 = it)) }
                SwitchRow("TCP Fast Open (--tcp-fastopen)", o.tcpFastOpen) { set(o.copy(tcpFastOpen = it)) }
                SwitchRow("Resume a partial file (-c)", o.resume) { set(o.copy(resume = it)) }
                SwitchRow("IPv4 only (-4)", o.ipv4Only) { set(o.copy(ipv4Only = it)) }
            }

            EngineId.LFTP -> {
                Text(
                    "lftp pget splits the file into the pieces set above and keeps its own status file to resume. " +
                        "Custom request headers are not supported by lftp.",
                    fontSize = 13.sp
                )
                SwitchRow("Resume a partial file (pget -c)", o.resume) { set(o.copy(resume = it)) }
                SwitchRow("IPv4 only", o.ipv4Only) { set(o.copy(ipv4Only = it)) }
            }

            EngineId.CURL -> {
                Text("curl uses one connection. It is the most compatible choice and shows an accurate % bar.", fontSize = 13.sp)
                SwitchRow("Resume a partial file (-C -)", o.resume) { set(o.copy(resume = it)) }
                SwitchRow("IPv4 only (-4)", o.ipv4Only) { set(o.copy(ipv4Only = it)) }
                NumField("Max redirects (0 = curl default)", o.maxRedirects, Modifier.fillMaxWidth()) { set(o.copy(maxRedirects = it)) }
            }

            EngineId.AXEL -> {
                Text("Axel resumes by itself when it finds its state file, so there is no resume switch.", fontSize = 13.sp)
                SwitchRow("IPv4 only (-4)", o.ipv4Only) { set(o.copy(ipv4Only = it)) }
                NumField("Max redirects (default 20)", o.maxRedirects, Modifier.fillMaxWidth()) { set(o.copy(maxRedirects = it)) }
            }
        }
    }
}

/** Retries, timeouts and request options, each shown only if the selected engine supports it. */
@Composable
internal fun AdvancedOptions(o: DlOptions, set: (DlOptions) -> Unit) {
    val w = Modifier.fillMaxWidth()
    val sp = Engines.spec(o.engine)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Reliability", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (sp.supportsRetries) {
                val label = when (o.engine) {
                    EngineId.ARIA2 -> "Retries (0 = unlimited, default 5)"
                    EngineId.WGET2 -> "Retries (default 20)"
                    EngineId.LFTP -> "Retries (0 = unlimited)"
                    else -> "Retries"
                }
                NumField(label, o.retries, Modifier.weight(1f)) { set(o.copy(retries = it)) }
            }
            NumField("Timeout (s)", o.timeoutSec, Modifier.weight(1f)) { set(o.copy(timeoutSec = it)) }
        }
        if (sp.supportsConnectTimeout) {
            NumField("Connect timeout (s, blank = engine default)", o.connectTimeoutSec, w) { set(o.copy(connectTimeoutSec = it)) }
        }

        Text("Request", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(o.userAgent, { set(o.copy(userAgent = it)) }, w, label = { Text("User agent") }, singleLine = true)
        OutlinedTextField(o.referer, { set(o.copy(referer = it)) }, w, label = { Text("Referer") }, singleLine = true)
        OutlinedTextField(o.cookie, { set(o.copy(cookie = it)) }, w, label = { Text("Cookie") }, singleLine = true)
        OutlinedTextField(
            o.headers, { set(o.copy(headers = it)) }, w,
            label = { Text("Extra headers (one per line, Name: value)") }, minLines = 2
        )
        OutlinedTextField(
            o.login, { set(o.copy(login = it)) }, w, label = { Text("Login (user:password)") }, singleLine = true,
            supportingText = { if (sp.loginNote.isNotEmpty()) Text(sp.loginNote) }
        )
        OutlinedTextField(
            o.proxy, { set(o.copy(proxy = it)) }, w,
            label = { Text("Proxy (http://host:port or socks5://host:port)") }, singleLine = true
        )
        SwitchRow("Ignore certificate errors", o.insecure) { set(o.copy(insecure = it)) }

        Text("After download", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            o.checksum, { set(o.copy(checksum = it)) }, w,
            label = { Text("Verify checksum (sha256:... / sha1:... / md5:...)") }, singleLine = true
        )
        OutlinedTextField(
            o.extraArgs, { set(o.copy(extraArgs = it)) }, w,
            label = { Text("Extra ${o.engine.label} arguments (advanced)") }, singleLine = true
        )
    }
}

@Composable
internal fun DirPicker(start: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    fun firstExisting(path: String): File {
        var f: File? = File(path)
        while (f != null && !f.isDirectory) f = f.parentFile
        return f ?: Environment.getExternalStorageDirectory()
    }

    var cur by remember { mutableStateOf(firstExisting(start)) }
    var newName by remember { mutableStateOf("") }
    val subs = remember(cur) {
        cur.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose folder") },
        text = {
            Column {
                Text(cur.path, fontSize = 12.sp)
                TextButton(onClick = { cur.parentFile?.let { cur = it } }) { Text("Up one level") }
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(subs) { f ->
                        Text(
                            f.name,
                            Modifier.fillMaxWidth().clickable { cur = f }.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        newName, { newName = it }, Modifier.weight(1f),
                        label = { Text("New folder") }, singleLine = true
                    )
                    TextButton(onClick = {
                        if (newName.isNotBlank()) {
                            val d = File(cur, sanitizeName(newName))
                            d.mkdirs()
                            if (d.isDirectory) {
                                cur = d
                                newName = ""
                            }
                        }
                    }) { Text("Create") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(cur.path) }) { Text("Use this folder") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/** Shows the phone's clock picker; the chosen time is today if still ahead, otherwise tomorrow. */
internal fun pickStartTime(ctx: android.content.Context, onPicked: (Long) -> Unit) {
    val c = java.util.Calendar.getInstance().apply { add(java.util.Calendar.HOUR_OF_DAY, 1) }
    android.app.TimePickerDialog(ctx, { _, h, m ->
        val t = Schedule.nextAt(h, m)
        onPicked(t)
        android.widget.Toast.makeText(ctx, "Starts " + Schedule.label(t), android.widget.Toast.LENGTH_SHORT).show()
    }, c.get(java.util.Calendar.HOUR_OF_DAY), 0, android.text.format.DateFormat.is24HourFormat(ctx)).show()
}

/** "Now" or "Later (pick a time)" for a new download; [startAt] 0 = now. */
@Composable
internal fun WhenRow(startAt: Long, onChange: (Long) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Start", fontSize = 14.sp, modifier = Modifier.padding(end = 4.dp))
        FilterChip(selected = startAt == 0L, onClick = { onChange(0) }, label = { Text("Now") })
        FilterChip(selected = startAt > 0L, onClick = { pickStartTime(ctx) { onChange(it) } },
            label = { Text(if (startAt > 0) Schedule.label(startAt) else "Later\u2026") })
    }
}
