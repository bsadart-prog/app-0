package africa.wano.nativeapp

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** One vehicle at a time. Swipe or tap either side and the dial turns to the next; the chosen one sits big in the middle. */
@Composable
fun VehicleDial(slugs: List<String>, names: List<String>, sel: Int, accent: Color, ink: Color, aspect: List<Float>, onSel: (Int) -> Unit) {
    val ctx = LocalContext.current
    val pos by animateFloatAsState(sel.toFloat(), tween(260, easing = FastOutSlowInEasing), label = "dial")
    val n = slugs.size
    val hv = androidx.compose.ui.platform.LocalView.current
    fun step(by: Int) { Haptic.tick(ctx, hv); onSel(((sel + by) % n + n) % n) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(66.dp).pointerInput(sel, n) { var acc = 0f; detectHorizontalDragGestures(onDragStart = { acc = 0f }, onDragEnd = { if (acc < -40f) step(1) else if (acc > 40f) step(-1) }) { _, dx -> acc += dx } },
            contentAlignment = Alignment.Center) {
            for (i in 0 until n) {
                val rel = i - pos; val ar = kotlin.math.abs(rel); if (ar > 1.3f) continue
                val bm = remember(slugs[i]) { try { ctx.assets.open("goico/" + slugs[i] + ".webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Throwable) { null } } ?: continue
                val sc = 1f - .42f * minOf(ar, 1f); val al = (1f - .72f * minOf(ar, 1f)).coerceIn(0f, 1f)
                val h = 62.dp; val w = h * aspect[i]
                Image(bm, names[i], Modifier.size(w, h).graphicsLayer { translationX = rel * 150.dp.toPx(); scaleX = sc; scaleY = sc; alpha = al }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (i != sel) onSel(i) }, contentScale = ContentScale.Fit)
            }
            Box(Modifier.align(Alignment.CenterStart).size(36.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { step(-1) }, contentAlignment = Alignment.Center) { Text("‹", style = t(26, 600, accent)) }
            Box(Modifier.align(Alignment.CenterEnd).size(36.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { step(1) }, contentAlignment = Alignment.Center) { Text("›", style = t(26, 600, accent)) }
        }
        Text(names[sel.coerceIn(0, n - 1)], style = t(15, 700, ink))
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (i in 0 until n) Box(Modifier.size(6.dp).clip(CircleShape).background(if (i == sel) accent else ink.copy(alpha = .25f))) }
    }
}
