package africa.wano.nativeapp

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private val STORY_PIN: Path by lazy { PathParser().parsePathString("M50 75 L66.77 55.24 A22 22 0 1 0 33.23 55.24 Z").toPath() }

/**
 * The first-open story, about 4.7 seconds, every one of the 50 pictures shown:
 *  1. four full-screen scenes, each pushing in slowly (a slow crossfade, never a hard flash),
 *  2. all 50 pictures as one wall: tiles rise in a diagonal wave. Nothing flashes full-screen, so it stays clear of the 3-per-second flash limit that protects people with photosensitive epilepsy,
 *  3. the WANO pin drops onto the wall, ripples spread, the wall dissolves into the app and the line "Everything near you." appears.
 * One bitmap per picture is decoded once, off the main thread; frames are only drawn from them. Tap anywhere to skip.
 */
@Composable
fun StoryIntro(onDone: () -> Unit) {
    val ctx = LocalContext.current; val view = LocalView.current
    val N = 50
    val anchors = remember { listOf(0, 10, 2, 14) }
    val pics by produceState<List<ImageBitmap>?>(null) {
        value = withContext(Dispatchers.Default) {
            try {
                (0 until N).map { i ->
                    val o = BitmapFactory.Options().apply { inSampleSize = if (i in anchors) 1 else 2; inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 }
                    ctx.assets.open("story/s%02d.webp".format(i)).use { BitmapFactory.decodeStream(it, null, o)!!.asImageBitmap() }
                }
            } catch (e: Throwable) { null }
        }
    }
    val total = 4700f
    val clock = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    fun finish() { if (!done) { done = true; try { ctx.getSharedPreferences("wano", 0).edit().putBoolean("story_seen", true).apply() } catch (e: Exception) { }; onDone() } }
    LaunchedEffect(pics) {
        if (pics == null) { finish(); return@LaunchedEffect }   // could not load: never block the app
        clock.animateTo(total, tween(total.toInt(), easing = LinearEasing)); finish()
    }
    // a click at each scene, three along the wave, and a firmer one when the pin lands
    val ticks = remember { floatArrayOf(0f, 400f, 800f, 1200f, 1900f, 2400f, 2900f, 3500f) }
    var tickAt by remember { mutableIntStateOf(0) }
    val t = clock.value
    LaunchedEffect(t > ticks.getOrElse(tickAt) { 1e9f }) { if (tickAt < ticks.size && t >= ticks[tickAt]) { Haptic.tick(ctx, view); tickAt++ } }
    val fade = if (t < 4000f) 1f else (1f - (t - 4000f) / 700f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade }.background(Color.Black).clickable(MutableInteractionSource(), null) { finish() }) {
        val bm = pics
        if (bm != null) Canvas(Modifier.fillMaxSize()) { drawStory(bm, anchors, t) }
        val tag = ((t - 3700f) / 400f).coerceIn(0f, 1f)
        if (tag > 0f) Box(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = tag; translationY = (1f - tag) * 20f }.padding(bottom = 150.dp)) {
            Text("Everything near you.", style = africa.wano.nativeapp.t(26, 400, Color.White))
        }
    }
}

private fun DrawScope.cover(img: ImageBitmap, dst: Offset, dsz: Size, alpha: Float, zoom: Float = 1f) {
    val ar = dsz.width / dsz.height; val iw = img.width.toFloat(); val ih = img.height.toFloat()
    var sw = iw; var sh = iw / ar
    if (sh > ih) { sh = ih; sw = ih * ar }
    sw /= zoom; sh /= zoom
    val sx = (iw - sw) / 2f; val sy = (ih - sh) / 2f
    drawImage(img, IntOffset(sx.roundToInt(), sy.roundToInt()), IntSize(sw.roundToInt(), sh.roundToInt()), IntOffset(dst.x.roundToInt(), dst.y.roundToInt()), IntSize(dsz.width.roundToInt(), dsz.height.roundToInt()), alpha = alpha.coerceIn(0f, 1f))
}

private fun DrawScope.drawStory(p: List<ImageBitmap>, anchors: List<Int>, t: Float) {
    val W = size.width; val H = size.height; val full = Size(W, H)
    // 1. scenes
    if (t < 1900f) {
        val k = min((t / 400f).toInt(), anchors.size - 1); val u = (t - k * 400f) / 400f
        if (k > 0 && u < .35f) cover(p[anchors[k - 1]], Offset.Zero, full, 1f, 1.08f)
        cover(p[anchors[k]], Offset.Zero, full, if (k == 0) 1f else (u / .35f).coerceIn(0f, 1f), 1f + .08f * u)
        if (t > 1600f) drawRect(Color.Black.copy(alpha = ((t - 1600f) / 300f).coerceIn(0f, 1f)))
    }
    // 2. the wall: 5 x 10 tiles, rising in a diagonal wave
    if (t >= 1600f) {
        val cols = 5; val rows = 10; val cw = W / cols; val ch = H / rows; val gap = 3f * (W / 1080f)
        val zoomAll = 1f + .06f * ((t - 1600f) / 2400f).coerceIn(0f, 1f)
        withTransform({ scale(zoomAll, zoomAll, Offset(W / 2f, H / 2f)) }) {
            for (i in 0 until cols * rows) {
                val r = i / cols; val c = i % cols
                val start = 1700f + (r + c) / (rows + cols - 2f) * 1100f
                val u = ((t - start) / 320f).coerceIn(0f, 1f); if (u <= 0f) continue
                val e = 1f - (1f - u) * (1f - u)
                val s = .55f + .45f * e
                val cx = c * cw + cw / 2f; val cy = r * ch + ch / 2f
                val tw = (cw - gap) * s; val th = (ch - gap) * s
                val off = Offset(cx - tw / 2f, cy - th / 2f); val sz = Size(tw, th)
                val path = Path().apply { addRoundRect(RoundRect(off.x, off.y, off.x + tw, off.y + th, CornerRadius(12f * (W / 1080f)))) }
                clipPath(path) { cover(p[i], off, sz, e) }
            }
        }
    }
    // 3. the pin drops, ripples spread
    if (t >= 3300f) {
        drawRect(Color.Black.copy(alpha = .5f * ((t - 3300f) / 300f).coerceIn(0f, 1f)))
        val d = ((t - 3400f) / 450f).coerceIn(0f, 1f); val bounce = if (d < 1f) 0f else Math.abs(Math.sin(((t - 3850f) / 260f).toDouble() * Math.PI)).toFloat() * (1f - ((t - 3850f) / 500f).coerceIn(0f, 1f)) * 26f
        val footY = H * .5f; val fx = W / 2f
        val pinH = W * .34f; val u100 = pinH / 100f
        val py = (-pinH + (footY - -pinH) * (d * d)) - bounce
        val rip = ((t - 3850f) / 850f).coerceIn(0f, 1f)
        if (rip > 0f) for (k in 0..2) { val q = (rip - k * .16f).coerceIn(0f, 1f); if (q > 0f) drawOval(Color(0xFFF27D6B).copy(alpha = .8f * (1f - q)), Offset(fx - W * .9f * q, footY - W * .26f * q), Size(W * 1.8f * q, W * .52f * q), style = Stroke(3f)) }
        withTransform({ translate(fx - 50f * u100, py - 75f * u100); scale(u100, u100, Offset.Zero) }) {
            drawPath(STORY_PIN, Color(0xFFF27D6B), style = Stroke(7f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            drawCircle(Color(0xFFF27D6B), 6.5f, Offset(50f, 41f))
        }
    }
}
