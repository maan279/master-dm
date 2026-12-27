package dev.masterdm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** A rounded, softly tinted surface that groups one topic. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val look = LocalLook.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = look.card ?: MaterialTheme.colorScheme.surfaceContainerHigh),
        border = look.border?.let { androidx.compose.foundation.BorderStroke(1.dp, it) }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** Circular progress with the percentage in the middle. [progress] below 0 = unknown, spins. */
@Composable
fun ProgressRing(progress: Float, spinning: Boolean, size: Dp = 64.dp, color: Color = MaterialTheme.colorScheme.primary) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (progress < 0f) {
            if (spinning) CircularProgressIndicator(Modifier.size(size - 8.dp), strokeWidth = 5.dp)
            else Canvas(Modifier.size(size - 8.dp)) {
                drawArc(track, 0f, 360f, false, style = Stroke(width = 5.dp.toPx()))
            }
        } else {
            Canvas(Modifier.size(size - 8.dp)) {
                val w = 6.dp.toPx()
                val s = Size(this.size.width - w, this.size.height - w)
                val tl = Offset(w / 2, w / 2)
                drawArc(track, 0f, 360f, false, tl, s, style = Stroke(width = w))
                drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, s, style = Stroke(width = w, cap = StrokeCap.Round))
            }
            Text("${(progress * 100).roundToInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A small line graph of recent values, scaled to its own maximum. */
@Composable
fun Sparkline(values: List<Long>, color: Color, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (values.size < 2) return@Canvas
        val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val stepX = size.width / (values.size - 1)
        fun y(v: Long) = size.height - (v / max) * (size.height - 6.dp.toPx()) - 3.dp.toPx()
        val line = Path().apply {
            moveTo(0f, y(values[0]))
            for (i in 1 until values.size) lineTo(stepX * i, y(values[i]))
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, color.copy(alpha = 0.18f))
        drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Little coloured label, e.g. the engine name or "Wi-Fi + Data". */
@Composable
fun Pill(text: String, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Box(Modifier.background(container, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text, fontSize = 11.sp, color = content, fontWeight = FontWeight.Medium)
    }
}
