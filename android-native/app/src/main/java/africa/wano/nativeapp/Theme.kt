package africa.wano.nativeapp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

class WanoColors(val dark: Boolean, val bg: Color, val surface: Color, val surface2: Color, val line: Color, val text: Color, val muted: Color, val accent: Color, val teal: Color)

val DarkColors = WanoColors(true, Color(0xFF0A1410), Color(0xFF101F19), Color(0xFF16291F), Color(0x1AFFFFFF), Color(0xFFF1F5F3), Color(0xFF9FB3AA), Color(0xFFF27D6B), Color(0xFF2DD6C1))
val LightColors = WanoColors(false, Color(0xFFF6F4EF), Color(0xFFFFFFFF), Color(0xFFEFEBE3), Color(0x1A0A1410), Color(0xFF0A1410), Color(0xFF5A6B63), Color(0xFFE0604D), Color(0xFF0F8F80))
val LocalWano = staticCompositionLocalOf { DarkColors }

val BlackOps = FontFamily(Font(R.font.blackopsone, FontWeight.Normal))

val Figtree = FontFamily(
    Font(R.font.figtree_w300, FontWeight.W300), Font(R.font.figtree_w400, FontWeight.W400), Font(R.font.figtree_w500, FontWeight.W500),
    Font(R.font.figtree_w600, FontWeight.W600), Font(R.font.figtree_w700, FontWeight.W700), Font(R.font.figtree_w800, FontWeight.W800), Font(R.font.figtree_w900, FontWeight.W900)
)

/** Anything that forgets to name a font (dialogs, buttons, toasts' text) still gets Figtree, never the phone's default. */
private val FigtreeType = androidx.compose.material3.Typography().let { b ->
    fun s(x: TextStyle) = x.copy(fontFamily = Figtree)
    androidx.compose.material3.Typography(s(b.displayLarge), s(b.displayMedium), s(b.displaySmall), s(b.headlineLarge), s(b.headlineMedium), s(b.headlineSmall), s(b.titleLarge), s(b.titleMedium), s(b.titleSmall), s(b.bodyLarge), s(b.bodyMedium), s(b.bodySmall), s(b.labelLarge), s(b.labelMedium), s(b.labelSmall))
}

/** The landing sets the weights: body 400, labels 500, titles 600-700. Everything WANO draws itself goes through this one scale, one step lighter than it was asked for, so nothing reads heavier than the landing. */
fun wt(w: Int): FontWeight = FontWeight(when { w <= 500 -> 400; w <= 600 -> 500; w <= 700 -> 600; w <= 800 -> 700; else -> 800 })

fun t(size: Int, w: Int = 500, c: Color = Color.Unspecified, ls: Double = 0.0) =
    TextStyle(fontFamily = Figtree, fontSize = size.sp, fontWeight = wt(w), color = c, letterSpacing = ls.sp, lineHeight = (size * 1.25).sp)

/** The person's own light/dark choice (the search bar's tools slot); null follows the phone. */
object ThemePref {
    var dark by mutableStateOf<Boolean?>(null)
    fun load(ctx: android.content.Context) { val v = ctx.getSharedPreferences("wano", 0).getInt("theme", -1); dark = if (v < 0) null else v == 1 }
    fun set(ctx: android.content.Context, d: Boolean) { dark = d; ctx.getSharedPreferences("wano", 0).edit().putInt("theme", if (d) 1 else 0).apply() }
}

@Composable
fun WanoTheme(content: @Composable () -> Unit) {
    val c = if (ThemePref.dark ?: isSystemInDarkTheme()) DarkColors else LightColors
    val scheme = if (c.dark) darkColorScheme(background = c.bg, surface = c.surface, primary = c.accent, onBackground = c.text, onSurface = c.text)
    else lightColorScheme(background = c.bg, surface = c.surface, primary = c.accent, onBackground = c.text, onSurface = c.text)
    CompositionLocalProvider(LocalWano provides c) { MaterialTheme(colorScheme = scheme, typography = FigtreeType, content = content) }
}
