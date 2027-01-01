package africa.wano.nativeapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt

private fun fixedBottom(n: Node, out: MutableList<Node>) { if (n.fixed) { if (n.fromBottom) out.add(n) } else n.ch.forEach { fixedBottom(it, out) } }
private fun findNav(n: Node): Node? { if (n.fixed || n.fromBottom) { val r = n.r; if (r != null && r.size == 4 && r[0] == 30f && n.h in 60f..90f && n.w > 300f) return n }; for (k in n.ch) findNav(k)?.let { return it }; return null }

/** The dominant accent of the screen on top: the bottom bar's top seam takes it (the landing keeps the teal). Each open screen registers itself; the last one wins, and leaving a screen hands back to the one below. */
internal object Accent { val stack = androidx.compose.runtime.mutableStateListOf<Pair<Any, Color>>() }

/** The colour that covers the most area among the screen's saturated fills and borders (page background and greys ignored). */
internal fun accentOf(spec: Spec): Color? {
    spec.ac?.let { return it }   // the screen's own colour (GoBus ocean blue, GoRelay purple...), as the web paints it
    val acc = HashMap<Int, Float>(); val col = HashMap<Int, Color>()
    fun hsv(c: Color): FloatArray { val h = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), h); return h }
    fun add(c: Color, w: Float) { if (c.alpha < .12f) return; val h = hsv(c); if (h[1] < .38f || h[2] < .45f) return; val q = ((h[0] / 12f).toInt() shl 8) or (h[1] * 4).toInt(); acc[q] = (acc[q] ?: 0f) + w * c.alpha; if (!col.containsKey(q)) col[q] = c }
    fun walk(n: Node, d: Int) {
        if (d > 40) return
        val a = (n.w * n.h).coerceAtMost(60000f)
        n.bg.forEach { b -> if (b.kind == 'c') add(b.c, a) else b.st.firstOrNull()?.let { add(it.c, a * .5f) } }
        n.bd?.let { (w, c0) -> add(c0, (n.w + n.h) * 2f * w * 3f) }
        n.ch.forEach { walk(it, d + 1) }
    }
    walk(spec.root, 0)
    val best = acc.maxByOrNull { it.value } ?: return null
    return col[best.key]
}

/**
 * The landing's bottom bar and Go button, drawn from the landing's own spec, laid over every screen of the app (the WANO admin excepted).
 * Everything about it is the landing's; only the strip above the bar takes the colour of the screen it sits on.
 */
/** How many sheets are open right now: while any is, the bottom bar steps aside so a sheet's last button is never hidden behind it. */
/** Height (px) of the bottom bar + Go button from the screen bottom: every sheet ends above it, so nothing ever covers the bar. */
object NavGeo { var px by androidx.compose.runtime.mutableFloatStateOf(0f) }
object SheetUp { val n = androidx.compose.runtime.mutableIntStateOf(0) }

@Composable
internal fun NavLayer(spec: Spec, bottomInsetPx: Int, onNav: (String) -> Unit) {
    val c = LocalWano.current; val d = LocalDensity.current; val tm = rememberTextMeasurer()
    val imgs = remember(spec) { mutableStateMapOf<String, ImageBitmap>() }
    val hs = remember(spec) { mutableStateMapOf<Int, Float>() }
    val cx = remember(spec, c.dark) { Cx(tm, d.density * d.fontScale, imgs, hs).also { it.pageW = spec.w; it.light = !c.dark } }
    val nodes = remember(spec) { ArrayList<Node>().also { fixedBottom(spec.root, it) } }
    val fabN = remember(spec) { findEid(spec.root, "fab") }
    val navN = remember(spec) { findNav(spec.root) }
    val tick = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(33); tick.intValue++ } }
    val hold = rememberFabHold({ onNav("FabHold") }, { onNav("FabSwipe") })
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = with(d) { maxWidth.toPx() }; val hPx = with(d) { maxHeight.toPx() }
        val s = wPx / spec.w
        val shift = (hPx / s - spec.vh) - bottomInsetPx / s
        val topU = minOf(navN?.y ?: 9999f, fabN?.y ?: 9999f) + shift - 8f
        // the strip above the bar takes this screen's own colour, so no screen shows a foreign seam
        Canvas(Modifier.fillMaxSize().perf("navbar")) {
            // drawn once and kept: only the Go button's rings move (they have their own small layer below). Redrawing the whole bar 30 times a second was the standing cost on every screen.
            cx.anim = true; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f
            withTransform({ scale(s, s, Offset.Zero) }) {
                val gb = hPx / s; val gt = gb - (84f + bottomInsetPx / s); val base = c.bg.copy(alpha = if (c.dark) .88f else .92f)
                drawRect(Brush.verticalGradient(0f to Color.Transparent, .55f to base, 1f to base, startY = gt, endY = gb), Offset(0f, gt), androidx.compose.ui.geometry.Size(spec.w, gb - gt))
                nodes.forEach { n -> withTransform({ translate(0f, shift) }) { drawNode(n, 0f, 1f, cx, true) } }
                if (navN != null) withTransform({ translate(0f, shift) }) {
                    val rr = androidx.compose.ui.geometry.RoundRect(navN.x, navN.y, navN.x + navN.w, navN.y + navN.h, CornerRadius(30f))
                    val cres = Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, Path().apply { addRoundRect(rr) }, Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(navN.x, navN.y + 2.4f, navN.x + navN.w, navN.y + navN.h + 2.4f, CornerRadius(30f))) })
                    val ac = Accent.stack.lastOrNull()?.second
                    drawPath(cres, if (ac != null) (if (c.dark) ac.copy(alpha = .75f) else androidx.compose.ui.graphics.lerp(ac, Color.Black, .28f).copy(alpha = .8f)) else if (c.dark) Color(0xBF2DD6C1) else Color(0xCC0B7D70))
                }
            }
        }
        if (fabN != null) {
            Canvas(Modifier.perf("navfab").absoluteOffset { IntOffset(((fabN.x - 48f) * s).roundToInt(), ((fabN.y + shift - 48f) * s).roundToInt()) }.size(with(d) { ((fabN.w + 96f) * s).toDp() }, with(d) { ((fabN.h + 96f) * s).toDp() })) {
                tick.intValue; cx.anim = true; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f
                withTransform({ scale(s, s, Offset.Zero); translate(-(fabN.x - 48f), -(fabN.y - 48f)) }) { drawFab(fabN, cx, cx.time) }
            }
        }
        // touches: only the bar's own strip takes them, everything above stays with the screen underneath
        Box(Modifier.absoluteOffset { IntOffset(0, (topU * s).roundToInt()) }.size(with(d) { wPx.toDp() }, with(d) { (hPx - topU * s).toDp() }).then(hold)
            .pointerInput(spec) {
                detectTapGestures { o ->
                    if (FabState.fired) return@detectTapGestures
                    val fx = o.x / s; val fy = o.y / s + topU
                    if (fabN != null && fx >= fabN.x - 6f && fx <= fabN.x + fabN.w + 6f && fy - shift >= fabN.y - 6f && fy - shift <= fabN.y + fabN.h + 24f) { onNav("Go"); return@detectTapGestures }
                    val a = nodes.asReversed().firstNotNullOfOrNull { n -> hit(n, fx, fy - shift, 0f, cx, true) }
                    // a thumb is wider than a glyph: anywhere on the bar, the nearest button by column answers (Go keeps its own round hit)
                    val bar = navN
                    val near = if (a == null && bar != null && fy - shift >= bar.y - 14f && fy - shift <= bar.y + bar.h + 14f && fx >= bar.x - 8f && fx <= bar.x + bar.w + 8f)
                        bar.ch.filter { it.act != null }.minByOrNull { Math.abs(it.x + it.w / 2f - fx) }?.act else null
                    Dbg.i("NAV tap fx=${fx.toInt()} fy=${fy.toInt()} act=${a?.label} near=${near?.label}")
                    val a2 = a ?: near
                    if (a2 != null) onNav(a2.label)
                }
            })
    }
}
