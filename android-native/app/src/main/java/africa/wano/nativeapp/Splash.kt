package africa.wano.nativeapp

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlin.math.max

private val PIN: Path by lazy { PathParser().parsePathString("M50 75 L66.77 55.24 A22 22 0 1 0 33.23 55.24 Z").toPath() }

/** App-open intro: the WANO favicon (coral pin, beating dot, ripples on the ground) blown up large with ripples spreading across the page.
 *  It plays while the landing loads (at least ~1.2 s); when the page is ready the pin shrinks and flies up to where the logo sits in the header, and the intro dissolves. */
@Composable
fun Splash(ready: Boolean, onDone: () -> Unit) {
    val clock = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    var minDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { clock.animateTo(120f, tween(120_000, easing = LinearEasing)) }
    LaunchedEffect(Unit) { delay(1200); minDone = true }
    LaunchedEffect(ready, minDone) { if (ready && minDone) { leave.animateTo(1f, tween(620, easing = FastOutSlowInEasing)); onDone() } }
    val dn = LocalDensity.current.density
    val coral = Color(0xFFF27D6B); val mint = Color(0xFF2DD6C1)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value; val e = leave.value
            val w = size.width; val h = size.height
            val bgA = 1f - ((e - .05f) / .55f).coerceIn(0f, 1f)
            val cx0 = w / 2f; val cy0 = h * .42f
            val k0 = w * .0085f
            // flight to the header logo (the pin that is the O of WANO), top-left area
            val tx = w * .345f; val ty = 56f * dn
            val f = e * e * (3f - 2f * e)
            val k = k0 + (w * .00075f - k0) * f
            val cx = cx0 + (tx - cx0) * f; val cy = cy0 + (ty - cy0) * f
            if (bgA > 0f) {
                drawRect(Color(0xFF0B1F18).copy(alpha = bgA))
                drawRect(Brush.radialGradient(listOf(Color(0xFF16392E).copy(alpha = bgA), Color.Transparent), Offset(cx0, cy0), h * .6f))
                val maxR = max(w, h) * .8f
                for (q in 0 until 6) {
                    val p = ((t / 2.6f) + q / 6f) % 1f
                    drawCircle((if (q % 2 == 0) mint else coral).copy(alpha = .30f * (1f - p) * (1f - p) * bgA), 30f + (maxR - 30f) * p, Offset(cx0, cy0 + 27f * k0), style = Stroke(2.2f))
                }
            }
            val inn = (t / .6f).coerceIn(0f, 1f); val bk = 1f + 2.7f * ((inn - 1f) * (inn - 1f) * (inn - 1f)) + 1.7f * ((inn - 1f) * (inn - 1f))  // back-out overshoot
            val pa = (inn * 1.6f).coerceIn(0f, 1f) * (1f - ((e - .8f) / .2f).coerceIn(0f, 1f))
            val kk = k * (if (e > 0f) 1f else bk)
            withTransform({ translate(cx, cy); scale(kk, kk, Offset.Zero); translate(-50f, -48f) }) {
                // the ripples on the ground, as in the favicon, but wider
                for (q in 0..1) {
                    val p = ((t / 2.6f) + q * .5f) % 1f
                    val sc = .12f + .88f * p
                    withTransform({ scale(sc * 2.6f, sc * 2.6f, Offset(50f, 77f)) }) {
                        drawOval(coral.copy(alpha = .9f * (1f - p) * pa), Offset(50f - 26f, 77f - 7.5f), Size(52f, 15f), style = Stroke(2.2f / (sc * 2.6f).coerceAtLeast(.4f)))
                    }
                }
                drawPath(PIN, coral.copy(alpha = pa), style = Stroke(7f, join = StrokeJoin.Round))
                val beat = 1f + .3f * (.5f - .5f * kotlin.math.cos(t * 2f * Math.PI.toFloat() / 2.6f))
                drawCircle(coral.copy(alpha = pa), 6.5f * beat, Offset(50f, 41f))
            }
        }
    }
}


/** The WANO favicon as the "working on it" state: the coral pin, its beating dot and the ripples on the ground, in place of any plain "Loading" text. */
@Composable
fun WanoLoader(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 56.dp) {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(3600f, tween(3_600_000, easing = LinearEasing)) }
    val coral = Color(0xFFF27D6B)
    Canvas(modifier.size(size)) {
        val t = clock.value; val k = this.size.width / 100f
        withTransform({ scale(k, k, Offset.Zero) }) {
            for (q in 0..1) {
                val p = ((t / 2.0f) + q * .5f) % 1f; val sc = .12f + .88f * p
                withTransform({ scale(sc * 2.2f, sc * 2.2f, Offset(50f, 84f)) }) { drawOval(coral.copy(alpha = .9f * (1f - p)), Offset(50f - 26f, 84f - 7.5f), Size(52f, 15f), style = Stroke(2.4f / (sc * 2.2f).coerceAtLeast(.4f))) }
            }
            withTransform({ translate(0f, 6f); scale(.88f, .88f, Offset(50f, 48f)) }) {
                drawPath(PIN, coral, style = Stroke(7f, join = StrokeJoin.Round))
                val beat = 1f + .3f * (.5f - .5f * kotlin.math.cos(t * 2f * Math.PI.toFloat() / 2.0f))
                drawCircle(coral, 6.5f * beat, Offset(50f, 41f))
            }
        }
    }
}
