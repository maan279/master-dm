package dev.masterdm

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** The looks the user can pick under Settings → Appearance. */
enum class AppTheme(val label: String, val note: String) {
    SYSTEM("Material You", "Colours from your wallpaper"),
    LIGHT("Light", "Bright and clean"),
    DARK("Dark", "Easy on the eyes"),
    AMOLED("Pure black", "Saves battery on OLED screens"),
    GLASS("Glass", "Frosted panels over soft colour"),
    GALAXY("Galaxy", "Deep space with twinkling stars"),
    SUPERNOVA("Supernova", "Dark with a fiery glow");

    val fancy get() = this == GLASS || this == GALAXY || this == SUPERNOVA
}

/** Current theme; changing it recolours the app at once. */
object ThemeState {
    var current by mutableStateOf(AppTheme.SYSTEM)
    fun load(ctx: Context) { current = runCatching { AppTheme.valueOf(AppSettings.theme(ctx)) }.getOrDefault(AppTheme.SYSTEM) }
    fun set(ctx: Context, t: AppTheme) { current = t; AppSettings.setTheme(ctx, t.name) }
}

/** Card and bar colours that the fancy themes make translucent. */
data class Look(val card: Color?, val border: Color?, val bar: Color?)
val LocalLook = staticCompositionLocalOf { Look(null, null, null) }

private val Light = lightColorScheme(
    primary = Color(0xFF4F5BD5), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E0FF), onPrimaryContainer = Color(0xFF00006E),
    secondary = Color(0xFF5B5D72), tertiary = Color(0xFF9A3FA8),
    background = Color(0xFFFBF8FF), surface = Color(0xFFFBF8FF)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFBDC2FF), onPrimary = Color(0xFF1B2294),
    primaryContainer = Color(0xFF343DBC), onPrimaryContainer = Color(0xFFE0E0FF),
    secondary = Color(0xFFC4C5DD), tertiary = Color(0xFFF1B0FF),
    background = Color(0xFF121318), surface = Color(0xFF121318)
)
private val Amoled = Dark.copy(
    background = Color.Black, surface = Color.Black,
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0A0A0C),
    surfaceContainer = Color(0xFF101014), surfaceContainerHigh = Color(0xFF16161B), surfaceContainerHighest = Color(0xFF1E1E24)
)

private fun spaceScheme(primary: Color, onPrimary: Color, container: Color, tertiary: Color, base: Color, card: Color) = darkColorScheme(
    primary = primary, onPrimary = onPrimary,
    primaryContainer = container, onPrimaryContainer = Color.White,
    secondary = primary.copy(alpha = 0.85f), secondaryContainer = container.copy(alpha = 0.7f), onSecondaryContainer = Color.White,
    tertiary = tertiary, tertiaryContainer = tertiary.copy(alpha = 0.35f), onTertiaryContainer = Color.White,
    // Scaffold paints "background": leave it clear so the drawn sky shows through.
    background = Color.Transparent, surface = base, onSurface = Color(0xFFF1F0FF), onBackground = Color(0xFFF1F0FF),
    onSurfaceVariant = Color(0xFFC9C6E6), surfaceVariant = card,
    surfaceContainerLowest = base, surfaceContainerLow = card, surfaceContainer = card,
    surfaceContainerHigh = card, surfaceContainerHighest = card.copy(alpha = 1f).let { Color(it.red * 1.25f, it.green * 1.25f, it.blue * 1.25f) },
    outline = primary.copy(alpha = 0.5f), outlineVariant = primary.copy(alpha = 0.25f)
)

private val Glass = spaceScheme(Color(0xFF8BE9FD), Color(0xFF00363F), Color(0xFF155E75), Color(0xFFF9A8D4), Color(0xFF101528), Color(0xFF1B2140))
private val Galaxy = spaceScheme(Color(0xFFA5B4FC), Color(0xFF1E1B4B), Color(0xFF3730A3), Color(0xFFF0ABFC), Color(0xFF0B1026), Color(0xFF151B3D))
private val Supernova = spaceScheme(Color(0xFFFFA45C), Color(0xFF3B1500), Color(0xFF9A3412), Color(0xFFFF5C93), Color(0xFF140A0A), Color(0xFF241313))

@Composable
fun MasterTheme(content: @Composable () -> Unit) {
    val t = ThemeState.current
    val sysDark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme: ColorScheme = when (t) {
        AppTheme.SYSTEM -> when {
            Build.VERSION.SDK_INT >= 31 -> if (sysDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            sysDark -> Dark
            else -> Light
        }
        AppTheme.LIGHT -> Light
        AppTheme.DARK -> Dark
        AppTheme.AMOLED -> Amoled
        AppTheme.GLASS -> Glass
        AppTheme.GALAXY -> Galaxy
        AppTheme.SUPERNOVA -> Supernova
    }
    val look = when (t) {
        AppTheme.GLASS -> Look(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.22f), Color(0xCC0E1326))
        AppTheme.GALAXY -> Look(Color(0xB3131A3A), Color(0x33A5B4FC), Color(0xE6080C20))
        AppTheme.SUPERNOVA -> Look(Color(0xB3201010), Color(0x40FF8A3D), Color(0xE60E0606))
        else -> Look(null, null, null)
    }
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(28.dp),
            extraLarge = RoundedCornerShape(36.dp)
        ),
        typography = Typography(
            headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
            titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            bodyMedium = TextStyle(fontSize = 14.sp),
            bodySmall = TextStyle(fontSize = 12.sp),
            labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
        )
    ) {
        CompositionLocalProvider(LocalLook provides look, androidx.compose.material3.LocalContentColor provides scheme.onBackground) {
            Box(Modifier.fillMaxSize()) {
                if (t.fancy) ThemeBackdrop(t) else Box(Modifier.fillMaxSize().background(scheme.background))
                content()
            }
        }
    }
}

/** The painted sky behind the fancy themes. */
@Composable
private fun ThemeBackdrop(t: AppTheme) {
    val stars = remember { val r = Random(7); List(150) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    val tw by rememberInfiniteTransition(label = "tw").animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "a"
    )
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (t) {
            AppTheme.GLASS -> {
                drawRect(Color(0xFF0B1020))
                drawCircle(Brush.radialGradient(listOf(Color(0xCC2DD4BF), Color.Transparent), Offset(w * 0.1f, h * 0.15f), w * 0.8f), w * 0.8f, Offset(w * 0.1f, h * 0.15f))
                drawCircle(Brush.radialGradient(listOf(Color(0xB38B5CF6), Color.Transparent), Offset(w * 0.95f, h * 0.45f), w * 0.85f), w * 0.85f, Offset(w * 0.95f, h * 0.45f))
                drawCircle(Brush.radialGradient(listOf(Color(0x99F472B6), Color.Transparent), Offset(w * 0.25f, h * 0.9f), w * 0.8f), w * 0.8f, Offset(w * 0.25f, h * 0.9f))
            }
            AppTheme.GALAXY -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF050816), Color(0xFF0A0F2C), Color(0xFF050816))))
                drawCircle(Brush.radialGradient(listOf(Color(0x8C6D28D9), Color.Transparent), Offset(w * 0.15f, h * 0.2f), w * 0.9f), w * 0.9f, Offset(w * 0.15f, h * 0.2f))
                drawCircle(Brush.radialGradient(listOf(Color(0x731D4ED8), Color.Transparent), Offset(w * 0.9f, h * 0.75f), w * 0.9f), w * 0.9f, Offset(w * 0.9f, h * 0.75f))
                stars.forEachIndexed { i, (x, y, s) ->
                    val a = if (i % 3 == 0) tw else if (i % 3 == 1) 1.35f - tw else 0.8f
                    drawCircle(Color.White.copy(alpha = (a * (0.4f + s * 0.6f)).coerceIn(0f, 1f)), (0.6f + s * 1.6f) * density, Offset(x * w, y * h))
                }
            }
            else -> { // SUPERNOVA
                drawRect(Color(0xFF080404))
                val c = Offset(w * 0.5f, h * 0.12f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD08A), Color(0xD9FF6A00), Color(0x99FF2D75), Color(0x332A0A3D), Color.Transparent), c, w * 1.05f), w * 1.05f, c)
                drawCircle(Color.White.copy(alpha = 0.10f * tw), w * 0.34f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(2f * density))
                stars.take(70).forEach { (x, y, s) ->
                    drawCircle(Color(0xFFFFE2C2).copy(alpha = 0.25f + s * 0.5f), (0.5f + s) * density, Offset(x * w, h * 0.3f + y * h * 0.7f))
                }
            }
        }
    }
}
