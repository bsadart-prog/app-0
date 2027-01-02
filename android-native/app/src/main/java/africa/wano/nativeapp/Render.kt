package africa.wano.nativeapp

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.roundToInt

internal class Cx(val tm: TextMeasurer, val fontScalePx: Float, val imgs: SnapshotStateMap<String, ImageBitmap>, val hs: SnapshotStateMap<Int, Float>) {
    val paths = HashMap<String, Path>(); val texts = HashMap<Int, TextLayoutResult>()
    val kitCurS = androidx.compose.runtime.mutableIntStateOf(0)   // the roulette card in front, so its dots follow the finger
    var nativeKit = false
    var heroId = -1; var heroImgs: List<ImageBitmap> = emptyList(); var heroPlain = false   // plain: pictures shown whole (vehicles) with no wash, instead of a covered banner
    var logoAc: Color? = null; var skipInert = false; var cullTop = -1e9f; var cullBot = 1e9f; val skipAnim = HashSet<Int>(); val vy = androidx.compose.runtime.mutableStateMapOf<Int, Float>(); var qdAnim = false; var fixedLayerDraw = false; var time = 0f; var anim = false; var hdrA = 1f; var noRootBg = false; var rootId = -1
    var llCx = Float.NaN; var hideTk = false; var obIn = false; var llIn = false; var ghIn = false; var light = false; var icoDefer = false; var pop = 1f; val over = HashMap<Int, String>()
    var goLive = true; var fabLayer = false; var tint: Color? = null; var bare = false; var bareCards = false; val skip = HashSet<Int>(); var pageW = 412f; var pageCount = 1; var trackId = -1; var l1 = false; var suspend = false
    var gctx: androidx.compose.ui.graphics.GraphicsContext? = null; var noLayers = false; private val layers = HashMap<Int, androidx.compose.ui.graphics.layer.GraphicsLayer>()
    /** one off-screen layer per roulette card, for the blur of the cards out of focus (needs Android 12+; older phones just see them faded) */
    fun layerFor(id: Int): androidx.compose.ui.graphics.layer.GraphicsLayer? { if (noLayers || android.os.Build.VERSION.SDK_INT < 31) return null; val g = gctx ?: return null; return layers.getOrPut(id) { g.createGraphicsLayer() } }
    private val shCache = HashMap<String, ImageBitmap>()
    /** the blurred silhouette of a rounded box, made once and kept (white at full strength: the caller tints it with alpha) */
    fun shadowImg(w: Float, h: Float, r: Float, blur: Float, col: Color, pad: Float): ImageBitmap? {
        val key = "${w.toInt()}x${h.toInt()}r${r.toInt()}b${blur.toInt()}c${col.toArgb()}"
        shCache[key]?.let { return it }
        return try {
            val bw = Math.ceil((w + 2 * pad).toDouble()).toInt().coerceAtLeast(2); val bh = Math.ceil((h + 2 * pad).toDouble()).toInt().coerceAtLeast(2)
            val bm = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = col.toArgb(); maskFilter = android.graphics.BlurMaskFilter((blur / 2f).coerceAtLeast(1f), android.graphics.BlurMaskFilter.Blur.NORMAL) }
            android.graphics.Canvas(bm).drawRoundRect(pad, pad, pad + w, pad + h, r.coerceAtMost(minOf(w, h) / 2f), r.coerceAtMost(minOf(w, h) / 2f), p)
            if (shCache.size > 160) shCache.clear()
            bm.asImageBitmap().also { shCache[key] = it }
        } catch (e: Throwable) { null }
    }
    val redraw = androidx.compose.runtime.mutableIntStateOf(0)   // bump to repaint cached screens after an override changed
    val rep = HashMap<Int, Node>()                       // nodes swapped for another look (the hub panel of the hub in front)
    val gaps = ArrayList<Pair<Float, Float>>()           // (y, dy): everything from y down moves by dy (hidden ticker slot, opened hub panel)
    val tick = mutableIntStateOf(0)                      // 30 fps heartbeat for the radar
    fun dyFor(k: Node, n: Node): Float { if (suspend) return 0f; var d = 0f; for ((gy, dy) in gaps) if (k.y >= gy && n.y < gy) d += dy; return d }
}

private fun rr(n: Node, ox: Float): RoundRect {
    val r = n.r
    return if (r == null) RoundRect(n.x + ox, n.y, n.x + ox + n.w, n.y + n.h, CornerRadius.Zero)
    else RoundRect(n.x + ox, n.y, n.x + ox + n.w, n.y + n.h, CornerRadius(r[0]), CornerRadius(r[1]), CornerRadius(r[2]), CornerRadius(r[3]))
}
private fun path(n: Node, ox: Float) = Path().apply { addRoundRect(rr(n, ox)) }

/** the colour the page really has behind the category list; the end-of-list fade melts into it instead of the web's sheet colour, so no seam shows */
internal var fadeTo: Color? = null

/** The web's list-end strip: a short, wide, empty node whose background runs from transparent to the solid page colour. */
internal fun isFadeStrip(n: Node): Boolean = n.tx == null && n.ch.isEmpty() && n.w in 300f..400f && n.h in 30f..60f && n.bg.any { b -> b.kind == 'l' && b.st.size == 2 && b.st[0].c.alpha == 0f && b.st[1].c.alpha > .95f }

private fun brush(b: Bg, n: Node, ox: Float): Brush? {
    val st = b.st.map { it.p.coerceIn(0f, 1f) to it.c }.toTypedArray()
    val ft = fadeTo
    if (ft != null && b.kind == 'l' && st.size == 2 && n.tx == null && n.ch.isEmpty() && n.w in 300f..400f && n.h in 30f..60f && st[0].second.alpha == 0f && st[1].second.alpha > .95f) {
        val cx = n.x + ox + n.w / 2
        return Brush.verticalGradient(0f to ft.copy(alpha = 0f), 1f to ft.copy(alpha = .8f), startY = n.y, endY = n.y + n.h)
    }
    if (st.size < 2) return null
    return if (b.kind == 'l') {
        val a = Math.toRadians(b.a.toDouble()); val sx = sin(a).toFloat(); val sy = -cos(a).toFloat()
        val cx = n.x + ox + n.w / 2; val cy = n.y + n.h / 2; val l = abs(n.w * sx) + abs(n.h * sy)
        Brush.linearGradient(colorStops = st, start = Offset(cx - sx * l / 2, cy - sy * l / 2), end = Offset(cx + sx * l / 2, cy + sy * l / 2))
    } else Brush.radialGradient(colorStops = st, center = Offset(n.x + ox + b.cx * n.w, n.y + b.cy * n.h), radius = max(b.r, 1f))
}

private fun DrawScope.animNode(n: Node, ox: Float, a0: Float, c: Cx, fp: Boolean, i: Int) {
    if (i >= n.an.size) { drawNode(n, ox, a0, c, fp, true); return }
    val an = n.an[i]; val v = evalAnim(an, c.time)
    if (v == null) { animNode(n, ox, a0, c, fp, i + 1); return }
    val p = Offset(n.x + ox + an.ox, n.y + an.oy)
    withTransform({ translate(v[0], v[1]); rotate(v[4], p); scale(v[2], v[3], p) }) { animNode(n, ox, a0 * animAlpha(an, v), c, fp, i + 1) }
}

internal fun DrawScope.drawNode(n: Node, ox: Float, a0: Float, c: Cx, fixedPass: Boolean, noAn: Boolean = false) {
    if (c.nativeKit && (n.eid == "hbKit" || n.eid == "hbDots")) return   // the roulette is drawn natively over this spot
    if (n.act?.id == "openhub" && n.bd != null) {   // the Open hub pill breathes: a soft glow that swells and fades
        val ph = ((System.nanoTime() / 1_000_000L) % 2400L) / 2400f; val pu = (0.5f + 0.5f * kotlin.math.sin(ph * 6.2831855f))
        val gc = n.bd.second.copy(alpha = 1f)
        for (i in 1..3) drawRoundRect(gc.copy(alpha = (.16f - i * .04f) * (.35f + .65f * pu) * a0), Offset(n.x + ox - i * 2.2f * (.5f + pu), n.y - i * 2.2f * (.5f + pu)), androidx.compose.ui.geometry.Size(n.w + i * 4.4f * (.5f + pu), n.h + i * 4.4f * (.5f + pu)), androidx.compose.ui.geometry.CornerRadius(n.h / 2f + i * 2.2f))
    }
    if (n.fixed && !fixedPass) return
    if (c.hideTk && n.eid == "tk") return
    if (n.eid == "ghGo" && !c.ghIn && !c.bare) {
        // the Go button is alive: a soft halo breathes out from it and the button itself swells a touch, so it reads as ready
        val ph = (c.time / 1.6f) % 1f; val col = n.bg.firstOrNull { it.kind == 'c' }?.c ?: Color(0xFFFF7A59); val r0 = (n.r?.maxOrNull() ?: (n.h / 2f)).coerceAtMost(n.h / 2f)
        val g = 16f * ph
        drawRoundRect(col.copy(alpha = .38f * (1f - ph) * a0), Offset(n.x + ox - g, n.y - g), androidx.compose.ui.geometry.Size(n.w + 2 * g, n.h + 2 * g), CornerRadius(r0 + g))
        val sc = 1f + .04f * kotlin.math.sin(c.time * 2f * Math.PI.toFloat() / 1.6f)
        c.ghIn = true; try { withTransform({ scale(sc, sc, Offset(n.x + ox + n.w / 2f, n.y + n.h / 2f)) }) { drawNode(n, ox, a0, c, fixedPass, noAn) } } finally { c.ghIn = false }
        return
    }
    if (n.eid == "localityLabel" && !c.llIn) {
        // the village name under the logo, a tidy bit larger (1.16x), growing from its left edge so it stays under the W
        val tn = n.ch.firstOrNull { it.tx != null }
        // the text is drawn from its left edge, so the centre must come from the width of the name actually shown (a long village is wider than the compiled placeholder)
        val tw = if (tn?.tx != null) { val t0 = tn.tx; val s = c.over[tn.id] ?: t0.t; val lay = c.tm.measure(androidx.compose.ui.text.AnnotatedString(s), TextStyle(fontFamily = Figtree, fontSize = (t0.fs / c.fontScalePx).sp, fontWeight = FontWeight(t0.fw.coerceIn(100, 900)), letterSpacing = (t0.ls / c.fontScalePx).sp), softWrap = false, maxLines = 1, overflow = TextOverflow.Visible); lay.size.width.toFloat() } else 0f
        val mid = if (tn != null) tn.x + ox + tw / 2f else n.x + ox + 3.8f
        val dx = if (!c.llCx.isNaN() && tn != null) c.llCx - mid else 0f   // dead centre under the logo above it
        c.llIn = true; try { withTransform({ translate(dx, 0f); scale(1.16f, 1.16f, Offset(mid, n.y + n.h / 2f)) }) { drawNode(n, ox, a0, c, fixedPass, noAn) } } finally { c.llIn = false }
        return
    }
    if (n.eid == "obOpen" && !c.obIn && !c.bare) {
        // the hub arrow: the button as compiled, then two chevrons cascading down (web obCh 1.3 s, the second .22 s behind). The page was compiled with the list open, where the web pauses them; here they always run.
        val kids = n.ch.map { it.id }; c.obIn = true; c.skip.addAll(kids); try { drawNode(n, ox, a0, c, fixedPass, noAn) } finally { c.skip.removeAll(kids.toSet()); c.obIn = false }
        val a = a0 * n.o
        val ox0 = n.x + ox + (n.w - 24f) / 2f; val oy0 = n.y + (n.h - 24f) / 2f
        for (k in 0..1) {
            val ph = (((c.time - k * .22f) / 1.3f) % 1f + 1f) % 1f
            val op = .2f + .8f * (1f - kotlin.math.abs(2f * ph - 1f)); val dy = -3f + 7f * ph
            val ch = Path().apply { moveTo(ox0 + 6.5f, oy0 + 6.5f + 6f * k); relativeLineTo(5.5f, 5f); relativeLineTo(5.5f, -5f) }
            withTransform({ translate(0f, dy) }) { drawPath(ch, Color(0xFF06110D).copy(alpha = op * a), style = Stroke(2.6f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)) }
        }
        return
    }
    if (n.eid == "fab" && !c.fabLayer) return          // the Go button lives on its own layer: spinning ring, beacons, pulse
    if (c.skip.contains(n.id)) return
    // the Go card button is a dark enamel disc in both themes: its glyph is always mint-white (the compiled light spec reads the symbol in ink colour)
    if (n.eid == "frGoG" && c.light && c.tint == null) { c.tint = Color(0xFFEAFFF5); try { drawNode(n, ox, a0, c, fixedPass, noAn) } finally { c.tint = null }; return }
    if (n.eid == "hdrBg" && c.hdrA <= 0.01f) return
    if (!noAn && (c.anim || c.qdAnim) && n.an.isNotEmpty()) { animNode(n, ox, a0, c, fixedPass, 0); return }
    if (c.bareCards && isChildCard(n)) { drawChildCard(n, ox, a0 * n.o, c, fixedPass); return }
    if (!c.l1 && (n.eid == "bbTrack" || n.eid == "bbDots")) return      // the billboard is drawn on its own layer so swiping it does not repaint the page
    val rp = c.rep[n.id]
    if (rp != null) { val s0 = c.suspend; val an0 = c.anim; c.suspend = true; c.anim = true; val bc0 = c.bareCards; c.bareCards = true; drawNode(rp, ox, a0, c, fixedPass); c.bareCards = bc0; c.suspend = s0; c.anim = an0; return }   // the hub panel keeps its own motion (pointer chevrons, nudges)
    if (n.eid == "bbRadar") { drawRadar(n, ox, a0 * n.o, c); return }
    if (n.ell) {   // the orbit's guide ellipses: the web draws them dashed and tilted; here they stay barely visible
        val col = n.bd?.second ?: Color.Gray
        withTransform({ rotate(n.rot, Offset(n.x + ox + n.w / 2f, n.y + n.h / 2f)) }) {
            drawOval(col.copy(alpha = (col.alpha * a0 * n.o * .5f).coerceIn(0f, 1f)), Offset(n.x + ox, n.y), Size(n.w, n.h), style = androidx.compose.ui.graphics.drawscope.Stroke(1f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 6f))))
        }
        return
    }
    var a = a0 * n.o * (if (n.eid == "hdrBg") c.hdrA else 1f)
    val hp = n.eid
    if (hp != null && hp.startsWith("hph")) {   // the hero's three phrases take turns: each holds, then fades into the next
        val u = hp.substring(3).split('_'); val i = u[0].toIntOrNull() ?: 0; val cnt = (u.getOrNull(1)?.toIntOrNull() ?: 1).coerceAtLeast(1)
        val ph = (c.time / 3f) % cnt; var dd = Math.abs(ph - i); if (dd > cnt / 2f) dd = cnt - dd
        a *= ((.5f - dd) / .15f).coerceIn(0f, 1f)
    }
    if (n.w <= 0f && n.h <= 0f && n.tx == null && n.ch.isEmpty()) return
    if (n.svg != null && n.eid == "srchG") { val im = c.imgs["srch"]; if (im != null) { val r = n.w * .86f; val cc = Offset(n.x + ox + n.w / 2f, n.y + n.h / 2f); drawCircle(Brush.linearGradient(listOf(Color.White.copy(alpha = .96f * a), Color(0xFFD9DEE2).copy(alpha = a)), Offset(cc.x - r, cc.y - r), Offset(cc.x + r, cc.y + r)), r, cc); val side = r * 1.5f; val sc = min(side / im.width, side / im.height); val dw = (im.width * sc).toInt().coerceAtLeast(1); val dh = (im.height * sc).toInt().coerceAtLeast(1); drawImage(im, dstOffset = IntOffset((cc.x - dw / 2f).toInt(), (cc.y - dh / 2f).toInt()), dstSize = androidx.compose.ui.unit.IntSize(dw, dh), alpha = a, filterQuality = androidx.compose.ui.graphics.FilterQuality.High); return } }
    if (n.svg != null && n.id >= 1000000) c.imgs["ico:" + n.id]?.let { im -> if (!c.icoDefer) drawIco(n, im, ox, a, 1.7f, .12f); return }
    // soft shadows / glows: a few widening translucent layers. The header sheet casts none (CnB: no shadow under the top nav, ever).
    val shs = if (n.eid == "hdrBg" || n.eid == "menuBtn" || n.eid == "hmSheet") emptyList() else n.sh
    // soft shadows, drawn the cheap way: a few widening rounded rects, no per-frame objects, no blur filters (those froze the phone). A box with an opaque fill hides what is under it, so only see-through boxes need the shadow cut away from their inside.
    val seeThrough = n.bg.none { it.kind == 'c' && it.c.alpha > .98f }
    for (s in shs) {
        if (c.bare || s.inset || s.c.alpha <= 0f) continue
        val dark = if (s.c.red + s.c.green + s.c.blue < .9f) .55f else 1f
        val cr = (n.r?.maxOrNull() ?: 0f)
        val draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            if (s.b <= 2f) {
                val g = s.s
                drawRoundRect(s.c.copy(alpha = (s.c.alpha * a * dark).coerceIn(0f, 1f)), Offset(n.x + ox + s.x - g, n.y + s.y - g), androidx.compose.ui.geometry.Size(n.w + 2 * g, n.h + 2 * g), CornerRadius(cr + g))
            } else {
                // a real gaussian shadow, rendered once per size/colour into a small picture and reused: smooth, follows the card's own corners, costs one drawImage per frame
                val sp = s.s; val pad = (s.b * 1.6f).coerceAtLeast(4f)
                val bw = n.w + 2 * sp; val bh = n.h + 2 * sp
                val img = if ((bw + 2 * pad) * (bh + 2 * pad) <= 420_000f) c.shadowImg(bw, bh, cr + sp, s.b, s.c.copy(alpha = 1f), pad) else null
                if (img != null) drawImage(img, androidx.compose.ui.unit.IntOffset(Math.round(n.x + ox + s.x - sp - pad), Math.round(n.y + s.y - sp - pad)), alpha = (s.c.alpha * a * dark).coerceIn(0f, 1f))
                else {
                    val steps = 9
                    for (i in steps downTo 1) {
                        val t = i / steps.toFloat()
                        val g = s.b * t * .62f + s.s
                        val al = s.c.alpha * a * dark * (1.6f / steps) * (1f - t * .55f)
                        drawRoundRect(s.c.copy(alpha = al.coerceIn(0f, 1f)), Offset(n.x + ox + s.x - g, n.y + s.y - g), androidx.compose.ui.geometry.Size(n.w + 2 * g, n.h + 2 * g), CornerRadius(cr + g))
                    }
                }
            }
        }
        // a glow with a negative spread belongs under its card (the hero's yellow one): never let it show above or beside it
        val boxed: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = if (s.s < 0f) ({ clipRect(n.x + ox + 12f, n.y + n.h * .5f, n.x + ox + n.w - 12f, n.y + n.h + maxOf(0f, s.y) + s.b) { draw() } }) else draw
        if (seeThrough) clipPath(path(n, ox), androidx.compose.ui.graphics.ClipOp.Difference) { boxed() } else boxed()
    }
    for (s in (if (n.eid == "menuBtn") emptyList() else n.sh)) {
        if (c.bare || !s.inset || s.c.alpha <= 0f) continue
        // inset shadow with no blur: the theme stripe along the top of the bottom bar
        val outer = RoundRect(n.x + ox, n.y, n.x + ox + n.w, n.y + n.h, CornerRadius.Zero)
        clipPath(path(n, ox)) {
            val ring = Path().apply {
                fillType = PathFillType.EvenOdd; addRoundRect(RoundRect(outer.left - 40f, outer.top - 40f, outer.right + 40f, outer.bottom + 40f, CornerRadius.Zero))
                addRoundRect(RoundRect(outer.left + s.x + s.s, outer.top + s.y + s.s, outer.right + s.x - s.s, outer.bottom + s.y - s.s, CornerRadius(max(0f, (n.r?.maxOrNull() ?: 0f) - s.s))))
            }
            drawPath(ring, s.c.copy(alpha = s.c.alpha * a))
        }
    }
    if (!c.bare && n.eid != "menuBtn" && n.bg.isNotEmpty() && !(c.noRootBg && (n.id == c.rootId || (n.eid == "bb" && !c.l1))) ) {
        val p = path(n, ox)
        val sheet = c.noRootBg && !c.fixedLayerDraw && n.w >= c.pageW - 1f && n.h >= 900f   // the page sheet keeps its curved top; it is a little see-through so the background wash shows
        val ba = if (sheet) a * .8f else a
        for (b in n.bg) {
            if (b.kind == 'c') { if (b.c.alpha > 0f) drawPath(p, b.c, alpha = ba) }
            else brush(b, n, ox)?.let { drawPath(p, it, alpha = ba) }
        }
    }
    if (n.id == c.heroId && c.heroImgs.isNotEmpty() && !c.bare) {
        // the category's own pictures (uploaded in the admin app) fade into one another behind the banner; a wash on the text side keeps the title readable in either theme
        val k = c.heroImgs.size; val per = 5f; val ph = (c.time % (per * k)); val i = (ph / per).toInt().coerceIn(0, k - 1); val fr = ph - i * per
        val nx = fr - (per - 1f)
        if (c.heroPlain) {
            drawImg(c.heroImgs[i], n, ox, a * (if (k > 1 && nx > 0f) 1f - nx.coerceIn(0f, 1f) else 1f), "contain")
            if (k > 1 && nx > 0f) drawImg(c.heroImgs[(i + 1) % k], n, ox, a * nx.coerceIn(0f, 1f), "contain")
            if (k > 1) for (d in 0 until k) { val on = d == i; drawRoundRect(if (on) Color(0xFFFFFFFF).copy(alpha = .95f * a) else Color(0xFFFFFFFF).copy(alpha = .45f * a), Offset(n.x + ox + n.w / 2f - k * 7f + d * 14f, n.y + n.h + 4f), androidx.compose.ui.geometry.Size(if (on) 10f else 6f, 6f), CornerRadius(3f)) }
        } else clipPath(path(n, ox)) {
            drawImg(c.heroImgs[i], n, ox, a, "cover")
            if (k > 1 && nx > 0f) drawImg(c.heroImgs[(i + 1) % k], n, ox, a * nx.coerceIn(0f, 1f), "cover")
            val wash = if (c.light) Color(0xFFF6F4EF) else Color(0xFF0B1512)
            drawRect(Brush.horizontalGradient(listOf(wash.copy(alpha = .86f * a), wash.copy(alpha = .55f * a), wash.copy(alpha = .08f * a)), startX = n.x + ox, endX = n.x + ox + n.w), Offset(n.x + ox, n.y), androidx.compose.ui.geometry.Size(n.w, n.h))
            if (k > 1) for (d in 0 until k) { val on = d == i; drawRoundRect(if (on) Color.White.copy(alpha = .95f * a) else Color.White.copy(alpha = .5f * a), Offset(n.x + ox + n.w - 18f - (k - d) * 12f - (if (on) 6f else 0f), n.y + n.h - 16f), androidx.compose.ui.geometry.Size(if (on) 14f else 6f, 6f), CornerRadius(3f)) }
        }
    }
    n.bgImg?.let { u -> c.imgs[u]?.let { drawImg(it, n, ox, a, "cover") } }
    if (!(c.heroPlain && n.id == c.heroId)) n.img?.let { u -> c.imgs[u]?.let { drawImg(it, n, ox, a, if (u.startsWith("asset:")) "contain" else "cover") } }
    n.cv?.let { u -> c.imgs[u.take(80) + u.length]?.let { drawImg(it, n, ox, a, "fill") } }
    n.bd?.let { (w, col) -> if (!c.bare && n.eid != "menuBtn" && w > 0f && col.alpha > 0f) {
        val inner = RoundRect(n.x + ox + w / 2, n.y + w / 2, n.x + ox + n.w - w / 2, n.y + n.h - w / 2, CornerRadius(max(0f, (n.r?.maxOrNull() ?: 0f) - w / 2)))
        drawPath(Path().apply { addRoundRect(inner) }, col, alpha = a, style = Stroke(w))
    } }
    n.bds?.let { b -> if (!c.bare) clipPath(path(n, ox)) {   // per-side borders (top rule on a row, bottom hairline...): the web paints each as a strip along its edge
        val x0 = n.x + ox; val x1 = x0 + n.w; val y0 = n.y; val y1 = y0 + n.h
        b.forEachIndexed { i, (w, col) -> if (w > 0f && col.alpha > 0f) {
            val cc = col.copy(alpha = (col.alpha * a).coerceIn(0f, 1f))
            when (i) { 0 -> drawRect(cc, Offset(x0, y0), Size(n.w, w)); 1 -> drawRect(cc, Offset(x1 - w, y0), Size(w, n.h)); 2 -> drawRect(cc, Offset(x0, y1 - w), Size(n.w, w)); else -> drawRect(cc, Offset(x0, y0), Size(w, n.h)) } } }
    } }
    (if (n.eid == "frSC" || isStockCab(n.svg)) wanoCab(n.svg) else n.svg)?.let { sv ->
        // the menu is a bare, slightly larger glyph (24 / stroke 2) with no box around it
        if (n.eid == "menuBtn") withTransform({ scale(1.2f, 1.2f, Offset(n.x + ox + n.w / 2f, n.y + n.h / 2f)) }) { drawSvg(sv, n, ox, a, c) }
        else drawSvg(sv, n, ox, if (c.bare) a * .6f else a, c)
    }
    n.tx?.let { drawTx(it, n, ox, a, c) }
    if (n.eid == "bbTrack" && n.ch.isNotEmpty()) {
        // the hero billboard morphs: neighbouring slides sit on top of each other, scale 1 -> 1.045 and cross-fade as the page index moves (same law as the web feel.js)
        val t = (c.hs[n.id] ?: 0f) / c.pageW; val pc = max(1, c.pageCount)
        val mx = n.x + ox + n.w / 2; val my = n.y + n.h / 2
        val p0 = kotlin.math.floor(t).toInt()
        clipPath(path(n, ox)) {
            listOf(p0, p0 + 1).sortedByDescending { abs(it - t) }.forEach { p ->
                val q = min(1f, abs(p - t)); val ci = ((p % pc) + pc) % pc
                if (q < 1f && ci < n.ch.size) { val f = 1f + .045f * q; withTransform({ scale(f, f, Offset(mx, my)) }) { drawNode(n.ch[ci], ox - ci * c.pageW, a * min(1f, 2f * (1f - q)), c, fixedPass) } }
            }
        }
        return
    }
    if (n.eid == "hbDots" && n.ch.size >= 2) {
        val cur = c.kitCurS.intValue.coerceIn(0, n.ch.size - 1); val a0 = n.ch[0]; val i0 = n.ch[1]
        val actC = a0.bg.firstOrNull()?.c ?: Color.White; val idC = i0.bg.firstOrNull()?.c ?: Color.Gray; val gap = i0.x - (a0.x + a0.w); var x = a0.x + ox
        for (i in n.ch.indices) { val w = if (i == cur) a0.w else i0.w; val col = if (i == cur) actC else idC
            drawRoundRect(col.copy(alpha = (col.alpha * a * (if (i == cur) a0.o else i0.o)).coerceIn(0f, 1f)), Offset(x, a0.y), androidx.compose.ui.geometry.Size(w, a0.h), androidx.compose.ui.geometry.CornerRadius(a0.h / 2f)); x += w + gap }
        return
    }
    if (n.ch.isNotEmpty()) {
        val shift = if (n.hs != null) -(c.hs[n.id] ?: 0f) else 0f
        val track = n.eid == "bbTrack"
        val sub: DrawScope.(Node, Int) -> Unit = { k, i ->
            val po = if (track) i * c.pageW else 0f
            if (n.eid == "frCard" && i > 0 && c.goLive) { }
            else if (track && abs(po + shift) > c.pageW) { }      // a slide that is two pages away is not drawn
            else if (!fixedPass && !k.fixed && c.cullBot > c.cullTop && k.y + c.dyFor(k, n) + k.h + 90f < c.cullTop || !fixedPass && !k.fixed && c.cullBot > c.cullTop && k.y + c.dyFor(k, n) - 90f > c.cullBot) { }   // far above or below the screen: not recorded at all (landing only)
            else {
                val g = if (!fixedPass && !k.fixed) c.dyFor(k, n) else 0f
                if (n.eid == "hbKit") {
                    // "Carousel depth" (the transition video, item 9): the card in the middle is full size, sharp, lifted on a soft shadow; its neighbours are smaller, faded and out of focus, tucked part-way behind it. No tilt. Nearest is drawn last.
                    val kw = k.w; val mx = k.x + ox + shift + kw / 2f
                    val aa = ((mx - (n.x + ox + n.w / 2f)) / kw).coerceIn(-3f, 3f); val ab = abs(aa); val q1 = min(1f, ab); val q2 = (ab - 1f).coerceIn(0f, 1f)
                    val dist = if (ab <= 1f) .9f * kw * ab else .9f * kw + (ab - 1f) * .62f * kw   // the next cards peek out far enough to show there are more
                    val dx = (if (aa < 0f) -dist else dist) - aa * kw
                    val sc = 1.1f - .3f * q1 - .1f * q2; val al = a * (1f - .08f * q1 - .14f * q2); val blur = .3f * q1 + .6f * q2   // the card in the middle is taller (1.1x) and sharp; neighbours stay clearly readable, only a touch out of focus
                    val cxm = mx + dx; val cym = k.y + k.h / 2f
                    if (q1 < .5f) { val sh = (1f - q1 * 2f) * .035f
                        // the shadow is only ever seen AROUND the card: the card is translucent in the light theme, so a shadow under it greyed the whole card and the words on it
                        val hole = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(k.x + ox + shift, k.y + g, k.x + ox + shift + kw, k.y + g + k.h, androidx.compose.ui.geometry.CornerRadius(22f))) }
                        clipPath(hole, androidx.compose.ui.graphics.ClipOp.Difference) { for (i in 1..3) drawRoundRect(Color.Black.copy(alpha = sh), Offset(k.x + ox + shift + 4f - i * 2f, k.y + g + 4f + i * 2f), androidx.compose.ui.geometry.Size(kw - 10f + i * 4f, k.h - 6f), androidx.compose.ui.geometry.CornerRadius(20f)) } }
                    val gl = if (blur > .2f) c.layerFor(k.id) else null
                    var done = false
                    if (gl != null) try {
                        val lw = Math.ceil(kw.toDouble()).toInt() + 40; val lh = Math.ceil(k.h.toDouble()).toInt() + 40
                        gl.record(androidx.compose.ui.unit.IntSize(lw, lh)) { withTransform({ translate(20f - (k.x + ox + shift + po), 20f - k.y) }) { drawNode(k, ox + shift + po, 1f, c, fixedPass) } }
                        gl.topLeft = androidx.compose.ui.unit.IntOffset(Math.round(cxm - kw / 2f - 20f), Math.round(k.y + g - 20f))
                        gl.pivotOffset = Offset(20f + kw / 2f, 20f + k.h / 2f); gl.scaleX = sc; gl.scaleY = sc; gl.alpha = al.coerceIn(0f, 1f)
                        gl.renderEffect = androidx.compose.ui.graphics.BlurEffect(blur, blur, androidx.compose.ui.graphics.TileMode.Decal)
                        drawLayer(gl); done = true
                    } catch (e: Throwable) { c.noLayers = true }
                    if (!done) withTransform({ translate(dx, g); scale(sc, sc, Offset(mx, cym)) }) { drawNode(k, ox + shift + po, al, c, fixedPass) }
                }
                else if (g != 0f) withTransform({ translate(0f, g) }) { drawNode(k, ox + shift + po, a, c, fixedPass) }
                else drawNode(k, ox + shift + po, a, c, fixedPass)
            }
        }
        val q0 = c.qdAnim; if (n.eid == "qd") c.qdAnim = true   // the four Quattro cards keep hopping, eager to shuffle out, like the web's qc-eager
        // a list that fades into the page (the web's bottom "mask" strip): instead of painting a colour over it, which never matches the page behind (a seam in the dark theme), what was drawn before the strip is faded out in place, so the real page shows through
        val fi = if (fixedPass || c.bare) -1 else n.ch.indexOfFirst { isFadeStrip(it) }
        val kitOrder = if (n.eid == "hbKit") n.ch.indices.sortedByDescending { abs((n.ch[it].x + ox + shift + n.ch[it].w / 2f) - (n.x + ox + n.w / 2f)) } else emptyList()
        val body: DrawScope.() -> Unit = if (fi < 0) { { if (kitOrder.isNotEmpty()) kitOrder.forEach { sub(n.ch[it], it) } else n.ch.forEachIndexed { i, k -> sub(k, i) } } } else { {
            val f = n.ch[fi]; val gF = c.dyFor(f, n)
            drawIntoCanvas { cv ->
                val bounds = androidx.compose.ui.geometry.Rect(-20000f, -20000f, 20000f, 40000f)
                cv.saveLayer(bounds, Paint())
                n.ch.forEachIndexed { i, k -> if (i < fi) sub(k, i) }
                val top = f.y + gF; val bot = top + f.h
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = top, endY = bot), Offset(-20000f, top), androidx.compose.ui.geometry.Size(40000f, f.h), blendMode = BlendMode.DstOut)
                drawRect(Color.Black, Offset(-20000f, bot), androidx.compose.ui.geometry.Size(40000f, 20000f), blendMode = BlendMode.DstOut)
                cv.restore()
            }
            n.ch.forEachIndexed { i, k -> if (i > fi) sub(k, i) }
        } }
        val vo = if (n.vs > 0f) (c.vy[n.id] ?: 0f).coerceIn(0f, n.vs) else 0f
        val body2: DrawScope.() -> Unit = if (vo != 0f) { { withTransform({ translate(0f, -vo) }) { body() } } } else body
        if (n.clip) clipPath(path(n, ox)) { body2() } else body2()
        c.qdAnim = q0
    }
}

private fun DrawScope.drawImg(img: ImageBitmap, n: Node, ox: Float, a: Float, fit: String) {
    val iw = img.width.toFloat(); val ih = img.height.toFloat()
    var sx = 0f; var sy = 0f; var sw = iw; var sh = ih
    if (fit == "contain") {   // his transparent pictures keep their whole shape, centred
        val k = min(n.w / iw, n.h / ih); val dw = iw * k; val dh = ih * k
        drawImage(img, IntOffset.Zero, IntSize(iw.toInt(), ih.toInt()), IntOffset((n.x + ox + (n.w - dw) / 2f).toInt(), (n.y + (n.h - dh) / 2f).toInt()), IntSize(dw.toInt().coerceAtLeast(1), dh.toInt().coerceAtLeast(1)), alpha = a, filterQuality = FilterQuality.High); return
    }
    if (fit == "cover") { val k = max(n.w / iw, n.h / ih); sw = n.w / k; sh = n.h / k; sx = (iw - sw) / 2; sy = (ih - sh) / 2 }
    clipPath(path(n, ox)) {
        drawImage(img, IntOffset(sx.toInt(), sy.toInt()), IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)), IntOffset((n.x + ox).toInt(), n.y.toInt()), IntSize(n.w.toInt().coerceAtLeast(1), n.h.toInt().coerceAtLeast(1)), alpha = a)
    }
}

private fun DrawScope.drawSvg(s: Svg, n: Node, ox: Float, a: Float, c: Cx) {
    val vw = s.vb[2]; val vh = s.vb[3]; if (vw <= 0f || vh <= 0f) return
    val sc = if (s.slice) max(n.w / vw, n.h / vh) else min(n.w / vw, n.h / vh)
    val isLogo = c.logoAc != null && n.h in 10f..40f && n.w in 36f..120f && n.y < 120f && vw in 280f..360f
    withTransform({
        if (s.slice) clipRect(n.x + ox, n.y, n.x + ox + n.w, n.y + n.h)
        translate(n.x + ox + (n.w - vw * sc) / 2, n.y + (n.h - vh * sc) / 2); scale(sc, sc, Offset.Zero); translate(-s.vb[0], -s.vb[1])
    }) {
        for (sh in s.shapes) {
            if (!c.anim && sh.an.isNotEmpty() && n.id in c.skipAnim) continue   // the header logo's frozen ripple frames: the app draws the live ripple under the pin tip itself
            val p = c.paths.getOrPut(sh.d) { try { PathParser().parsePathString(sh.d).toPath() } catch (e: Exception) { Path() } }
            p.fillType = if (sh.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
            val fa = if (c.anim && sh.an.isNotEmpty()) shapeAnim(sh, c.time).second else 1f
            // the header logo: its dot keeps the original coral, but the ripples leaving the pin take the colour of the screen (stroke-only animated shapes)
            val stk = if (isLogo && sh.an.isNotEmpty() && (sh.fill == null || sh.fill.alpha == 0f) && sh.stroke != null) c.logoAc!!.copy(alpha = sh.stroke.alpha) else sh.stroke
            val draw: DrawScope.() -> Unit = {
                (c.tint ?: sh.fill)?.let { if (it.alpha > 0f) drawPath(p, it, alpha = a * sh.o * fa) }
                if (stk != null && sh.sw > 0f && stk.alpha > 0f) drawPath(p, stk, alpha = a * sh.o * fa, style = Stroke(sh.sw, pathEffect = sh.da?.let { d0 -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(if (d0.size % 2 == 1) d0 + d0 else d0, if (c.anim && sh.dsp != 0f) -((c.time * sh.dsp) % d0.sum().let { if (d0.size % 2 == 1) it * 2 else it }) else 0f) }, cap = if (sh.cap == "round") StrokeCap.Round else StrokeCap.Butt, join = if (sh.join == "round") StrokeJoin.Round else StrokeJoin.Miter))
            }
            val an = if (c.anim && sh.an.isNotEmpty()) shapeAnim(sh, c.time) else null
            val m = an?.first ?: sh.m
            if (m != null) {
                val mat = Matrix(); mat.values[0] = m[0]; mat.values[1] = m[1]; mat.values[4] = m[2]; mat.values[5] = m[3]; mat.values[12] = m[4]; mat.values[13] = m[5]
                withTransform({ transform(mat) }) { draw() }
            } else draw()
        }
    }
}

private fun DrawScope.drawTx(t0: Tx, n: Node, ox: Float, a: Float, c: Cx) {
    val ov = c.over[n.id]
    val t = if (ov != null) Tx(ov, t0.fs, t0.fw, t0.c, t0.ls, t0.italic, t0.underline, t0.ff) else t0
    val lay0 = c.texts.getOrPut(n.id * 31 + t.t.hashCode() * 17 + t.fs.hashCode() + t.ff * 7) {
        c.tm.measure(
            androidx.compose.ui.text.AnnotatedString(t.t),
            TextStyle(fontFamily = if (t.ff == 2) BlackOps else Figtree, fontSize = (t.fs / c.fontScalePx).sp, fontWeight = if (t.ff == 2) FontWeight.Normal else FontWeight(t.fw.coerceIn(100, 900)), letterSpacing = (t.ls / c.fontScalePx).sp,
                fontStyle = if (t.italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal, textDecoration = if (t.underline) TextDecoration.Underline else null),
            softWrap = false, maxLines = 1, overflow = TextOverflow.Visible
        )
    }
    // the app's font runs a little wider than the one the web page was measured with; a one-line text that would spill past its own box (and over its neighbour) is set slightly smaller instead
    val lay = if (t.t.length > 2 && n.w > 6f && lay0.size.width > n.w * 1.03f && n.h < t.fs * 2.2f && t.ff != 2) {
        val k = (n.w / lay0.size.width).coerceIn(.76f, 1f)
        c.texts.getOrPut(n.id * 31 + t.t.hashCode() * 17 + (t.fs * k).hashCode() + 5) {
            c.tm.measure(androidx.compose.ui.text.AnnotatedString(t.t), TextStyle(fontFamily = Figtree, fontSize = (t.fs * k / c.fontScalePx).sp, fontWeight = FontWeight(t.fw.coerceIn(100, 900)), letterSpacing = (t.ls * k / c.fontScalePx).sp), softWrap = false, maxLines = 1, overflow = TextOverflow.Visible)
        }
    } else lay0
    val tl = Offset(n.x + ox, n.y + (n.h - lay.size.height) / 2f)
    if (t.c.alpha == 0f) {
        // section headings are gradient-clipped text on the web (ink with a teal shine sweeping across); the capture records them as transparent, so they are painted here
        val ink = if (c.light) Color(0xFF10201B) else Color(0xFFEEF7F4); val teal = if (c.light) Color(0xFF0B9D8B) else Color(0xFF2DD6C1)
        val lw = lay.size.width.toFloat().coerceAtLeast(1f); val ph = ((c.time / 3.6f) % 1f)
        val sx = tl.x + (ph * 1.7f - .35f) * lw
        drawText(lay, brush = Brush.horizontalGradient(listOf(ink, teal, ink), startX = sx - lw * .32f, endX = sx + lw * .32f), topLeft = tl, alpha = a)
    } else drawText(lay, color = t.c, topLeft = tl, alpha = a)
}

internal fun collect(n: Node, out: MutableSet<String>) {
    n.img?.let { if (it.isNotBlank()) out.add(it) }; n.bgImg?.let { if (it.isNotBlank()) out.add(it) }; n.cv?.let { out.add(it) }
    n.ch.forEach { collect(it, out) }
}
internal fun vscrolls(n: Node, out: MutableList<Node>, intoFixed: Boolean) { if (n.vs > 0f) out.add(n); n.ch.forEach { if (intoFixed || !it.fixed) vscrolls(it, out, intoFixed) } }
internal fun hscrolls(n: Node, out: MutableList<Node>) { if (n.hs != null) out.add(n); n.ch.forEach { hscrolls(it, out) } }

internal fun hit(n0: Node, x: Float, y: Float, ox: Float, c: Cx, fixedPass: Boolean, ng: Boolean = false): Act? {
    if (n0.fixed && !fixedPass) return null
    val rp = c.rep[n0.id]; if (rp != null) return hit(rp, x, y, ox, c, fixedPass, true)
    val n = n0
    val inside = x >= n.x + ox && x <= n.x + ox + n.w && y >= n.y && y <= n.y + n.h
    if (n.clip && !inside) return null
    val track = n.eid == "bbTrack"
    val vyOf = if (n.vs > 0f) (c.vy[n.id] ?: 0f).coerceIn(0f, n.vs) else 0f
    val shift = if (n.hs != null && !track) -(c.hs[n.id] ?: 0f) else 0f
    val cur = if (track) (((c.hs[n.id] ?: 0f) / c.pageW).roundToInt() % max(1, c.pageCount) + max(1, c.pageCount)) % max(1, c.pageCount) else -1
    for (i in n.ch.indices.reversed()) {
        if (track && i != cur) continue
        if (n.eid == "frCard" && i > 0 && c.goLive) continue
        val k = n.ch[i]; val g = if (ng || fixedPass || k.fixed) 0f else c.dyFor(k, n); val po = if (track) -i * c.pageW else 0f
        hit(k, x, y - g + vyOf, ox + shift + po, c, fixedPass, ng)?.let { return it }
    }
    return if (inside) n.act?.takeIf { !c.skipInert || it.sheet != null || it.id != null || it.href != null } else null   // screens only: a button with nothing behind it lets the tap fall to the card under it (the nav bar keeps its label-only acts)
}


/** A product picture standing where the web draws a hub glyph. k = how much larger than the glyph slot, lift = share of the slot it rises. */
internal fun DrawScope.drawIco(n: Node, im: ImageBitmap, ox: Float, a: Float, k: Float, lift: Float) {
    val w = n.w * k; val h = n.h * k; val side = min(w / im.width, h / im.height)
    val dw = (im.width * side).toInt().coerceAtLeast(1); val dh = (im.height * side).toInt().coerceAtLeast(1)
    drawImage(im, dstOffset = IntOffset((n.x + ox + n.w / 2 - dw / 2f).toInt(), (n.y + n.h / 2 - dh / 2f - n.h * lift).toInt()), dstSize = androidx.compose.ui.unit.IntSize(dw, dh), alpha = a, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
}

/* a category row inside the opened hub: no card, no folder tab, no tile behind the picture; the picture (or its glyph) and the name only */
private fun isChildCard(n: Node) = n.eid == null && n.bd != null && n.bg.isNotEmpty() && n.w in 150f..230f && n.h in 44f..64f && n.ch.size >= 3
private fun txName(n: Node): String? { n.tx?.let { return it.t }; for (k in n.ch) txName(k)?.let { return it }; return null }
private fun DrawScope.drawChildCard(n: Node, ox: Float, a: Float, c: Cx, fp: Boolean) {
    val tile = n.ch.firstOrNull { it.w == 36f && it.h == 36f }
    val lab = n.ch.last()
    val im = txName(lab)?.let { catSlug(it) }?.let { c.imgs["cat:$it"] }
    if (tile != null) {
        if (im != null) { val sc = min(44f / im.width, 44f / im.height); val dw = (im.width * sc).toInt().coerceAtLeast(1); val dh = (im.height * sc).toInt().coerceAtLeast(1)   // fit inside the 44 box, never stretched
            drawImage(im, dstOffset = IntOffset((tile.x + ox - 4f + (44 - dw) / 2f).toInt(), (tile.y - 5f + (44 - dh) / 2f).toInt()), dstSize = IntSize(dw, dh), alpha = a, filterQuality = androidx.compose.ui.graphics.FilterQuality.High) }
        else for (k in tile.ch) drawNode(k, ox, a, c, fp)
    }
    drawNode(lab, ox, a, c, fp)
}

/** The Go landing's little map, drawn on its own layer with its animations running (dotted route flowing, riders drifting, rings leaving the green dot) */
internal fun DrawScope.drawLiveSvg(sv: Svg, n: Node, c: Cx) = drawSvg(sv, n, 0f, 1f, c)
