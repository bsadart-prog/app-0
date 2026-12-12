package africa.wano.nativeapp

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/* The three billboard heroes, drawn from scratch (no web capture): 1 WANO's three worlds (about 7.5 s), 2 rent from 1,200 UGX a day, 3 advertise on the big billboard. */
internal class HeroClock { var page = -1; var t0 = 0L }
internal const val HERO_N = 4
internal val HERO_DWELL_MS = longArrayOf(8600L, 11500L, 10500L, 11500L)

private val MINT = Color(0xFF2DD6C1); private val CORAL = Color(0xFFFF7A59); private val GOLD = Color(0xFFF3E6C8); private val LEAF = Color(0xFF4ADE80); private val PALE = Color(0xFFEAFFF5)
private var LT = false
private fun inkW(alpha: Float): Color = if (LT) Color(0xFF0B2A22).copy(alpha = alpha) else Color.White.copy(alpha = alpha)
private fun inkS(a: Float): Color = if (LT) Color(0xFF33564C).copy(alpha = a) else Color(0xFFEEF7F4).copy(alpha = a)
private fun sm(t: Float, a: Float, b: Float): Float { val u = ((t - a) / (b - a)).coerceIn(0f, 1f); return u * u * (3f - 2f * u) }
private fun back(u: Float): Float { val v = u.coerceIn(0f, 1f) - 1f; return 1f + 2.70158f * v * v * v + 1.70158f * v * v }
private fun fr(v: Float): Float = v - kotlin.math.floor(v)
private val moped: Path by lazy { PathParser().parsePathString("M19 5c0-1.1-.9-2-2-2h-3v2h3v2.65L13.5 12H10V7H6c-2.21 0-4 1.79-4 4v3h2c0 1.66 1.34 3 3 3s3-1.34 3-3h4.5L19 8.35zM7 15c-.55 0-1-.45-1-1h2c0 .55-.45 1-1 1M5 4h5v2H5zm14 7c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3m0 4c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1M7 20h4v-2l6 3h-4v2z").toPath() }

private fun DrawScope.bg(x: Float, y: Float, w: Float, h: Float, t: Float, a: Color) {
    drawRect(Brush.linearGradient(if (LT) listOf(Color(0xFFF4FBF6), Color(0xFFD5EFE3)) else listOf(Color(0xFF1B3A31), Color(0xFF06100C)), Offset(x, y), Offset(x + w * .45f, y + h)), Offset(x, y), Size(w, h))
    val gx = x + w * (.5f + .2f * sin(t * .6f)); val gy = y + 215f
    drawCircle(Brush.radialGradient(listOf(a.copy(alpha = .30f), Color.Transparent), Offset(gx, gy), 240f), 240f, Offset(gx, gy))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, if (LT) Color(0x66A8D9C4) else Color(0xB006100C)), startY = y + h * .45f, endY = y + h), Offset(x, y + h * .45f), Size(w, h * .55f))
}

private fun DrawScope.rings(cx: Float, cy: Float, t: Float, col: Color, n: Int = 3, period: Float = 2.4f, maxR: Float = 130f) {
    for (k in 0 until n) { val p = fr(t / period + k.toFloat() / n); drawCircle(col.copy(alpha = .45f * (1f - p) * (1f - p)), 16f + (maxR - 16f) * p, Offset(cx, cy), style = Stroke(1.6f)) }
}

private fun DrawScope.words(c: Cx, head: String, sub: String, x: Float, y: Float, w: Float, a: Float, hs: Float = 30f) {
    if (a <= .01f) return
    val dy = (1f - a) * 16f
    val hh = adText(c, head, x + 20f, y + dy, w - 40f, hs, 600, inkW(alpha = a), 2)
    adText(c, sub, x + 20f, y + dy + hh + 6f, w - 40f, 15f, 400, inkS(a * .92f), 2)
}

/* ---------- hero 1 art ---------- */
private fun DrawScope.shopArt(cx: Float, cy: Float, p: Float, t: Float) {
    val sc = back(p)
    withTransform({ scale(sc, sc, Offset(cx, cy + 70f)) }) {
        drawRoundRect(Color(0xFF123D35), Offset(cx - 70f, cy - 8f), Size(140f, 78f), CornerRadius(8f))
        drawRoundRect(MINT.copy(alpha = .55f), Offset(cx - 70f, cy - 8f), Size(140f, 78f), CornerRadius(8f), style = Stroke(1.5f))
        drawRoundRect(Color(0xFF0A1F1B), Offset(cx - 14f, cy + 20f), Size(28f, 50f), CornerRadius(5f))
        val glow = .55f + .25f * sin(t * 4f)
        drawRoundRect(GOLD.copy(alpha = glow), Offset(cx - 60f, cy + 14f), Size(34f, 30f), CornerRadius(4f))
        drawRoundRect(GOLD.copy(alpha = .8f - (glow - .55f)), Offset(cx + 26f, cy + 14f), Size(34f, 30f), CornerRadius(4f))
        for (i in 0 until 8) {
            val x0 = cx - 80f + i * 20f; val col = if (i % 2 == 0) MINT else PALE
            val pth = Path().apply { moveTo(x0 + 3f, cy - 40f); lineTo(x0 + 17f, cy - 40f); lineTo(x0 + 20f, cy - 8f); lineTo(x0, cy - 8f); close() }
            drawPath(pth, col)
            drawCircle(col, 10f, Offset(x0 + 10f, cy - 8f))
        }
        drawRoundRect(CORAL, Offset(cx - 22f, cy - 62f), Size(44f, 18f), CornerRadius(5f))
        for (k in 0..2) {
            val q = fr(t * .8f + k / 3f); val gx = cx + 52f + k * 15f - 15f
            drawCircle(GOLD.copy(alpha = (1f - q) * min(1f, p * 3f)), 7f, Offset(gx, cy - 40f - q * 66f))
            drawCircle(Color(0xFF8A6B1E).copy(alpha = (1f - q) * min(1f, p * 3f)), 7f, Offset(gx, cy - 40f - q * 66f), style = Stroke(1.2f))
        }
    }
}

private fun DrawScope.civicArt(cx: Float, cy: Float, p: Float, t: Float) {
    val gold = Color(0xFFE9C46A)
    val grow = sm(p, 0f, 1f)
    drawRoundRect(gold.copy(alpha = .9f), Offset(cx - 84f, cy + 66f), Size(168f, 8f), CornerRadius(3f))
    drawRoundRect(gold.copy(alpha = .75f), Offset(cx - 76f, cy + 58f), Size(152f, 8f), CornerRadius(3f))
    for (i in 0 until 5) {
        val x0 = cx - 60f + i * 30f; val hh = 52f * sm(p, i * .05f, .6f + i * .05f)
        drawRoundRect(PALE.copy(alpha = .92f), Offset(x0 - 6f, cy + 58f - hh), Size(12f, hh), CornerRadius(3f))
    }
    val roof = Path().apply { moveTo(cx - 78f, cy + 2f); lineTo(cx, cy - 46f * grow + 2f); lineTo(cx + 78f, cy + 2f); close() }
    drawPath(roof, gold.copy(alpha = grow))
    drawRoundRect(gold.copy(alpha = grow), Offset(cx - 70f, cy + 2f), Size(140f, 6f), CornerRadius(2f))
    val pc = Offset(cx, cy - 18f)
    for (k in 0..1) { val q = fr(t / 2.2f + k * .5f); drawCircle(MINT.copy(alpha = .6f * (1f - q) * grow), 8f + 36f * q, pc, style = Stroke(1.6f)) }
    drawCircle(MINT.copy(alpha = grow), 7f, pc)
    drawCircle(Color(0xFF06100C).copy(alpha = grow), 3f, pc)
}

private fun DrawScope.rideArt(cx: Float, cy: Float, u: Float, t: Float, x: Float, w: Float) {
    val ry = cy + 64f
    for (i in 0 until 12) { val xx = ((i * 38f - t * 120f) % 456f + 456f) % 456f - 22f; drawLine(inkW(alpha = .35f), Offset(x + xx, ry + 22f), Offset(x + xx + 18f, ry + 22f), 3f, StrokeCap.Round) }
    val gx = x + w - 54f; val gy = ry - 70f
    for (k in 0..2) { val q = fr(t / 1.8f + k / 3f); drawCircle(CORAL.copy(alpha = .6f * (1f - q)), 8f + 32f * q, Offset(gx, ry + 8f), style = Stroke(1.6f)) }
    drawCircle(CORAL, 7f, Offset(gx, ry + 8f)); drawCircle(Color(0xFF06100C), 3f, Offset(gx, ry + 8f))
    val rx = x - 70f + (w * .62f + 70f) * sm(u, 0f, .55f) + (if (u > .55f) 30f * (u - .55f) else 0f)
    val bob = 2.5f * sin(t * 14f)
    for (k in 1..4) drawLine(inkW(alpha = .5f - k * .1f), Offset(rx - 6f - k * 16f, ry - 28f + k * 7f + bob), Offset(rx - 30f - k * 16f, ry - 28f + k * 7f + bob), 3f, StrokeCap.Round)
    withTransform({ translate(rx, ry - 70f + bob); scale(5f, 5f, Offset.Zero) }) { drawPath(moped, PALE) }
}

private fun DrawScope.mini(i: Int, cx: Float, cy: Float, p: Float, t: Float, x: Float, w: Float) {
    withTransform({ scale(.5f, .5f, Offset(cx, cy)) }) {
        when (i) { 0 -> shopArt(cx, cy, p, t); 1 -> civicArt(cx, cy, p, t); else -> withTransform({ translate(cx - 38f, cy - 24f); scale(4f, 4f, Offset.Zero) }) { drawPath(moped, PALE) } }
    }
}

private fun DrawScope.hero1(c: Cx, x: Float, y: Float, w: Float, h: Float, t0: Float) {
    val tt = t0 % 8.4f
    val sceneCol = when { tt < 2.4f -> MINT; tt < 4.6f -> Color(0xFFE9C46A); tt < 6.8f -> CORAL; else -> MINT }
    bg(x, y, w, h, tt, sceneCol)
    val cx = x + w / 2f; val cy = y + 196f
    rings(cx, cy + 8f, tt, sceneCol)
    // three progress bars under the header
    val names = listOf(MINT, Color(0xFFE9C46A), CORAL)
    for (k in 0..2) { val on = if (tt < 6.8f) (tt >= .2f + k * 2.2f) else true; val prog = if (tt >= .2f + k * 2.2f && tt < 2.4f + k * 2.2f) ((tt - .2f - k * 2.2f) / 2.2f) else if (on) 1f else 0f
        val bx = x + 20f + k * 62f; drawRoundRect(inkW(alpha = .22f), Offset(bx, y + 142f), Size(54f, 4f), CornerRadius(2f)); drawRoundRect(names[k], Offset(bx, y + 142f), Size(54f * prog, 4f), CornerRadius(2f)) }
    val heads = listOf("Your Growth is our business." to "Shops, fundis and deals in your village.", "Your community, connected." to "Faith, leaders and safety, near you.", "Move with Go." to "Boda rides, parcels and errands. Rent, never commission.")
    for (k in 0..2) {
        val st = .2f + k * 2.2f; val u = (tt - st) / 2.2f
        if (u < 0f || u > 1f || tt >= 6.8f) continue
        val ein = sm(u, 0f, .16f); val eout = 1f - sm(u, .88f, 1f); val a = ein * eout
        if (a <= .01f) continue
        withTransform({ translate(-(1f - eout) * 50f, 0f) }) {
            if (a < 1f) drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(x, y, x + w, y + h), androidx.compose.ui.graphics.Paint().apply { alpha = a })
            when (k) { 0 -> shopArt(cx, cy, ein, tt); 1 -> civicArt(cx, cy, ein, tt); else -> rideArt(cx, cy, u, tt, x, w) }
            if (a < 1f) drawContext.canvas.restore()
        }
        words(c, heads[k].first, heads[k].second, x, y + 286f, w, ein * eout)
    }
    if (tt >= 6.7f) {
        val f = sm(tt, 6.7f, 7.3f)
        val sp = 74f
        for (i in 0..2) { val ix = cx + (i - 1) * sp * 1.2f; withTransform({ translate(0f, (1f - f) * 18f) }) { drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(x, y, x + w, y + h), androidx.compose.ui.graphics.Paint().apply { alpha = f }); mini(i, ix, cy + 6f, 1f, tt, x, w); drawContext.canvas.restore() } }
        words(c, "My Block. My Way.", "Business. Civil. Mobility. One app.", x, y + 286f, w, f)
    }
}

/* ---------- hero 2: rent from 1,200 a day ---------- */
private fun fmt(n: Int): String = if (n >= 1000) "${n / 1000},${(n % 1000).toString().padStart(3, '0')}" else n.toString()

private fun DrawScope.hero2(c: Cx, x: Float, y: Float, w: Float, h: Float, t0: Float) {
    val tt = t0 % 8f
    bg(x, y, w, h, tt, CORAL)
    for (k in 0 until 16) {
        val sd = k * 12.9898f; val px = x + fr(sin(sd) * 43758.5f) * w; val sp = 36f + 40f * fr(sin(sd * 1.7f) * 12345.6f); val ph = fr(sin(sd * 2.3f) * 999.1f)
        val py = y + 120f + ((ph * 400f + tt * sp) % 330f); val sx = abs(cos(tt * 2.2f + k)).coerceAtLeast(.18f)
        withTransform({ scale(sx, 1f, Offset(px, py)) }) { drawCircle(GOLD.copy(alpha = .38f), 6f, Offset(px, py)); drawCircle(Color(0xFFB88A2A).copy(alpha = .38f), 6f, Offset(px, py), style = Stroke(1f)) }
    }
    val cx = x + w / 2f; val pw = 236f; val ph = 124f; val px = cx - pw / 2f; val py = y + 172f
    val pivotY = y + 118f
    val enter = sm(tt, 0f, .7f)
    val ang = (11f * (1f - sm(tt, 0f, 3.5f)) + 2.2f) * sin(tt * 2.1f) * enter
    withTransform({ translate(0f, -(1f - enter) * 120f); rotate(ang, Offset(cx, pivotY)) }) {
        drawLine(GOLD.copy(alpha = .9f), Offset(px + 30f, pivotY), Offset(px + 30f, py + 6f), 2.4f); drawLine(GOLD.copy(alpha = .9f), Offset(px + pw - 30f, pivotY), Offset(px + pw - 30f, py + 6f), 2.4f)
        drawRoundRect(Color(0x55000000), Offset(px + 4f, py + 8f), Size(pw, ph), CornerRadius(20f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF6DD), Color(0xFFEBD49C)), startY = py, endY = py + ph), Offset(px, py), Size(pw, ph), CornerRadius(20f))
        drawRoundRect(Color(0xFF8A6B1E).copy(alpha = .5f), Offset(px + 6f, py + 6f), Size(pw - 12f, ph - 12f), CornerRadius(15f), style = Stroke(1.4f))
        drawCircle(Color(0xFF6B5115), 4f, Offset(px + 30f, py + 6f)); drawCircle(Color(0xFF6B5115), 4f, Offset(px + pw - 30f, py + 6f))
        val n = (1200f * sm(tt, .5f, 2.2f)).toInt()
        val ink = Color(0xFF3A2A0B)
        val lay1 = c.tm.measure(androidx.compose.ui.text.AnnotatedString("from"), androidx.compose.ui.text.TextStyle(fontFamily = Figtree, fontSize = (14f / c.fontScalePx).sp, fontWeight = wt(600)), maxLines = 1)
        drawText(lay1, color = ink.copy(alpha = .8f), topLeft = Offset(px + 18f, py + 14f))
        val big = c.tm.measure(androidx.compose.ui.text.AnnotatedString(fmt(n) + "/-"), androidx.compose.ui.text.TextStyle(fontFamily = Figtree, fontSize = (50f / c.fontScalePx).sp, fontWeight = wt(900)), maxLines = 1)
        drawText(big, color = ink, topLeft = Offset(cx - big.size.width / 2f, py + 30f))
        val lay2 = c.tm.measure(androidx.compose.ui.text.AnnotatedString("per day"), androidx.compose.ui.text.TextStyle(fontFamily = Figtree, fontSize = (14f / c.fontScalePx).sp, fontWeight = wt(600)), maxLines = 1)
        drawText(lay2, color = ink.copy(alpha = .8f), topLeft = Offset(px + pw - 18f - lay2.size.width, py + ph - 14f - lay2.size.height))
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(px, py, px + pw, py + ph, CornerRadius(20f))) }
        clipPath(clip) { val sx = px - 80f + (pw + 160f) * fr(tt / 3f); withTransform({ rotate(18f, Offset(sx, py + ph / 2f)) }) { drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .55f), Color.Transparent), startX = sx - 24f, endX = sx + 24f), Offset(sx - 24f, py - 40f), Size(48f, ph + 80f)) } }
    }
    words(c, "Just Rent. No fuss.", "", x, y + 318f, w, sm(tt, .6f, 1.3f), 30f)
}

/* ---------- hero 3: advertise on the big billboard ---------- */
private val megaGlyph: Path by lazy { PathParser().parsePathString("M12 8H4a2 2 0 0 0-2 2v4a2 2 0 0 0 2 2h1v4a1 1 0 0 0 1 1h2a1 1 0 0 0 1-1v-4h3l5 4V4zm3 7.6L13 14H4v-4h9l2-1.6zm6.5-3.6c0 1.71-.96 3.26-2.5 4V8c1.53.75 2.5 2.3 2.5 4").toPath() }

/* hero 3, as the web's own billboard slide (bbS3): radial teal wash, faint rays from the mega point, three ripple rings, the bobbing megaphone, and its copy. */
private fun DrawScope.hero3(c: Cx, x: Float, y: Float, w: Float, h: Float, t0: Float) {
    val tt = t0 % 8f
    val b1 = if (LT) Color(0xFFBFE3DA) else Color(0xFF1B3A31); val b2 = if (LT) Color(0xFFDCEFEA) else Color(0xFF0D1C17); val b3 = if (LT) Color(0xFFF1F7F5) else Color(0xFF06100C)
    val ctr = Offset(x + w * .78f, y + h * .26f); val rad = max(w, h) * .9f
    drawRect(Brush.radialGradient(0f to b1, .6f to b2, 1f to b3, center = ctr, radius = rad), Offset(x, y), Size(w, h))
    val ink = if (LT) Color(0xFF0B7D70) else Color(0xFF9FF3E6)
    // rays from (310,150) of the 400x410 art, scaled the way the web slices it
    val k = max(w / 400f, h / 410f); val ax = x + (w - 400f * k) / 2f; val ay = y + (h - 410f * k) / 2f
    fun P(px: Float, py: Float) = Offset(ax + px * k, ay + py * k)
    for ((ex, ey) in listOf(-20f to 20f, -20f to 130f, -20f to 250f, 40f to 410f, 190f to 420f, 420f to -10f)) drawLine(ink.copy(alpha = .14f), P(310f, 150f), P(ex, ey), 1f * k)
    // waves: three rings 68px around (310,210), 2.8 s, staggered .9 s
    val wc = Offset(x + 276f + 34f, y + 176f + 34f)
    for (n in 0..2) { val q = fr((tt - n * .9f) / 2.8f); val sc = .5f + 2.1f * q; val al = (.8f * (1f - q)).coerceAtLeast(0f); if (tt >= n * .9f || t0 >= 8f) drawCircle(ink.copy(alpha = al), 34f * sc, wc, style = Stroke(1.5f)) }
    // megaphone 84px at (268,168), bobbing -14px with a slight tilt
    val bob = (1f - cos(tt / 3.2f * 2f * Math.PI.toFloat())) / 2f
    withTransform({ translate(0f, -14f * bob); rotate(-4f + 9f * bob, Offset(x + 268f + 42f, y + 168f + 42f)); translate(x + 268f, y + 168f); scale(84f / 24f, 84f / 24f, Offset.Zero) }) {
        drawPath(megaGlyph, ink.copy(alpha = .14f)); drawPath(megaGlyph, ink, style = Stroke(1.5f / 3.5f))
    }
    // copy, bottom-anchored 62px up the way the web sets it, so it always clears the curved sheet
    val inkT = if (LT) Color(0xFF10201B) else Color(0xFFEEF7F4)
    val b = y + h - 62f; val ctaH = 34f
    val ctaY = b - ctaH; val footY = ctaY - 23f; val h1Y = footY - 51f; val kickY = h1Y - 28f
    val a = sm(tt, 0f, .6f)
    adText(c, "Get your business on the big screen", x + 18f, kickY, w - 36f, 15f, 500, inkT.copy(alpha = (if (LT) .88f else .9f) * a), 1)
    adText(c, "Right here.", x + 18f, h1Y, w - 36f, 42f, 700, inkT.copy(alpha = a), 1)
    adText(c, "Ad", x + 18f, footY, w - 36f, 10.5f, 400, inkT.copy(alpha = (if (LT) .72f else .6f) * a), 1)
    val lay = c.tm.measure(androidx.compose.ui.text.AnnotatedString("Show my business here"), androidx.compose.ui.text.TextStyle(fontFamily = Figtree, fontSize = (12.5f / c.fontScalePx).sp, fontWeight = wt(500)), maxLines = 1)
    val bw = lay.size.width + 32f
    drawRoundRect(if (LT) Color(0x1410201B) else Color(0x1FFFFFFF), Offset(x + 18f, ctaY), Size(bw, ctaH), CornerRadius(ctaH / 2f))
    drawRoundRect(if (LT) Color(0x6610201B) else Color(0x66FFFFFF), Offset(x + 18.5f, ctaY + .5f), Size(bw - 1f, ctaH - 1f), CornerRadius(ctaH / 2f), style = Stroke(1f))
    drawText(lay, color = inkT.copy(alpha = a), topLeft = Offset(x + 34f, ctaY + (ctaH - lay.size.height) / 2f))
}

/* ---------- hero 0: the hook. Four pillars, each slammed onto the screen: Work. Community. Faith. Mobility. ---------- */
private fun DrawScope.heroPound(c: Cx, x: Float, y: Float, w: Float, h: Float, t0: Float) {
    val tt = t0 % 8.4f
    val words = listOf("WORK", "Community", "Faith", "Mobility")
    val cols = listOf(CORAL, MINT, Color(0xFFE9C46A), LEAF)
    val fams = listOf(androidx.compose.ui.text.font.FontFamily.Monospace, Figtree, androidx.compose.ui.text.font.FontFamily.Serif, androidx.compose.ui.text.font.FontFamily.SansSerif)
    val wts = listOf(androidx.compose.ui.text.font.FontWeight.W900, androidx.compose.ui.text.font.FontWeight.W900, androidx.compose.ui.text.font.FontWeight.W600, androidx.compose.ui.text.font.FontWeight.W900)
    val sizes = listOf(104f, 60f, 100f, 66f)
    val k = min(3, (tt / 1.75f).toInt()); val u = tt - k * 1.75f
    val col = cols[k]
    bg(x, y, w, h, tt, col)
    val cx = x + w / 2f; val cy = y + 214f
    val hit = .2f; val post = (u - hit).coerceAtLeast(0f)
    val fin = tt >= 7.0f
    if (!fin) {
        // pounding: huge and late, then slams in to size with a bounce, a shake and a flash
        val scl = if (u < hit) 1f + 1.7f * (1f - sm(u, 0f, hit)) else 1f + .07f * sin(post * 26f) * max(0f, 1f - post * 3.2f)
        val amp = if (u >= hit) 15f * max(0f, 1f - post / .38f) else 0f
        val shx = sin(u * 95f) * amp; val shy = cos(u * 71f) * amp * .6f
        val aIn = sm(u, 0f, .05f) * (1f - sm(u, 1.52f, 1.74f))
        val fam = fams[k]
        val st = androidx.compose.ui.text.TextStyle(fontFamily = fam, fontSize = (sizes[k] / c.fontScalePx).sp, fontWeight = wts[k],
            fontStyle = if (k == 2) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
            letterSpacing = if (k == 0) 4.sp else if (k == 3) (-1).sp else 0.sp,
            shadow = androidx.compose.ui.graphics.Shadow(col.copy(alpha = if (LT) .55f else .9f), Offset.Zero, 34f))
        var lay = c.tm.measure(androidx.compose.ui.text.AnnotatedString(words[k]), st, maxLines = 1)
        val fit = min(1f, (w - 40f) / lay.size.width)
        // effects, per word
        val ec = Offset(cx, cy)
        if (u >= hit) {
            val ring = post / .9f
            if (ring < 1f) drawCircle(col.copy(alpha = .7f * (1f - ring)), 30f + 330f * ring, ec, style = Stroke(3f * (1f - ring) + 1f))
            if (k == 1) for (q in 1..3) { val r2 = ((post - q * .12f) / .9f); if (r2 in 0f..1f) drawCircle(col.copy(alpha = .5f * (1f - r2)), 20f + 280f * r2, ec, style = Stroke(2f)) }
            val flash = 1f - sm(post, 0f, .16f); if (flash > 0f) drawRect(Color.White.copy(alpha = .45f * flash), Offset(x, y), Size(w, h))
            for (i in 0 until 22) {
                val ang = i * 0.2856f + k; val rr = .55f + .45f * fr(sin(i * 12.9898f + k) * 43758.5f)
                val d0 = 70f + 250f * sm(post, 0f, .8f) * rr; val len = 20f * (1f - sm(post, .2f, .9f))
                val sa = (1f - sm(post, .25f, .9f)) * aIn
                drawLine((if (i % 3 == 0) Color.White else if (k == 2) GOLD else col).copy(alpha = sa), Offset(ec.x + cos(ang) * d0, ec.y + sin(ang) * d0), Offset(ec.x + cos(ang) * (d0 + len), ec.y + sin(ang) * (d0 + len)), 2.6f, StrokeCap.Round)
            }
        }
        when (k) {
            0 -> { // lightning from the top onto the word
                val lf = sm(u, .02f, .12f) * (1f - sm(u, .16f, .34f))
                if (lf > 0f) { val pth = Path().apply { var px2 = cx + 30f; var py2 = y; moveTo(px2, py2); for (j in 1..7) { px2 += (fr(sin(j * 7.1f) * 999f) - .5f) * 80f; py2 = y + (cy - y) * j / 7f; lineTo(px2, py2) } }
                    drawPath(pth, Color.White.copy(alpha = lf), style = Stroke(4f, cap = StrokeCap.Round)); drawPath(pth, col.copy(alpha = lf * .6f), style = Stroke(12f, cap = StrokeCap.Round)) }
            }
            2 -> { // light rays turning behind the word
                val ra = aIn * sm(u, hit, hit + .4f)
                for (i in 0 until 14) { val a0 = i * (2f * Math.PI.toFloat() / 14f) + tt * .5f; val p = Path().apply { moveTo(cx, cy); lineTo(cx + cos(a0 - .06f) * 340f, cy + sin(a0 - .06f) * 340f); lineTo(cx + cos(a0 + .06f) * 340f, cy + sin(a0 + .06f) * 340f); close() }
                    drawPath(p, col.copy(alpha = .13f * ra)) }
            }
            3 -> { // speed streaks racing past
                for (i in 0 until 9) { val yy = y + 110f + i * 30f; val sx = ((tt * 900f * (0.7f + i % 3 * .25f)) % (w + 240f)) - 120f; drawLine(Color.White.copy(alpha = .35f * aIn), Offset(x + w - sx, yy), Offset(x + w - sx + 90f, yy), 3f, StrokeCap.Round) }
            }
        }
        withTransform({ translate(shx, shy); scale(scl * fit, scl * fit, ec) }) {
            if (k == 3) { for (g in 3 downTo 1) drawText(lay, color = col.copy(alpha = .14f * aIn * (if (u < hit + .6f) 1f else 0f)), topLeft = Offset(cx - lay.size.width / 2f - g * 16f, cy - lay.size.height / 2f)) }
            drawText(lay, color = (if (LT) (if (k == 2) Color(0xFF6B4E0B) else Color(0xFF0B2A22)) else (if (k == 2) Color(0xFFFFF3CF) else Color.White)).copy(alpha = aIn), topLeft = Offset(cx - lay.size.width / 2f, cy - lay.size.height / 2f))
        }
    } else {
        // the four pillars together
        val f = sm(tt, 7.0f, 7.5f)
        for (i in 0..3) {
            val st = androidx.compose.ui.text.TextStyle(fontFamily = fams[i], fontSize = (30f / c.fontScalePx).sp, fontWeight = wts[i], fontStyle = if (i == 2) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal)
            val lay = c.tm.measure(androidx.compose.ui.text.AnnotatedString(if (i == 0) "Work" else words[i]), st, maxLines = 1)
            drawText(lay, color = (if (LT) listOf(Color(0xFFC2432A), Color(0xFF0B7D70), Color(0xFF9A6F08), Color(0xFF1E8F4A))[i] else cols[i]).copy(alpha = f), topLeft = Offset(cx - lay.size.width / 2f, y + 128f + i * 44f + (1f - f) * 20f))
        }
    }
}

internal fun DrawScope.drawHero(i: Int, x: Float, y: Float, w: Float, h: Float, t: Float, c: Cx) {
    LT = c.light
    clipRect(x, y, x + w, y + h) { when (i) { 0 -> heroPound(c, x, y, w, h, t); 1 -> hero1(c, x, y, w, h, t); 2 -> hero2(c, x, y, w, h, t); else -> hero3(c, x, y, w, h, t) } }
}
