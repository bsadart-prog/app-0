package africa.wano.nativeapp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/** The Home billboard's opening trailer: the supplied pictures cut about three a second, each slamming in with a word for the part of WANO it is, the WANO mark and splashes between. Plays first on every launch, then rides the rotation. */
internal const val TRAILER_TAG = "@trailer"
internal var trailerPlayed = false
internal val TRAILER_SLIDE = Slide(TRAILER_TAG, "", "", "", "teal", "", "WANO", true)
internal val HOUSE_SLIDES = listOf(TRAILER_SLIDE)
private const val T_LOGO = .8f

/** Every cut knows where its subject is: fx, fy = the subject's centre in the picture (0..1); mode A fills the billboard around that point, mode B shows the whole picture full-height (tall subjects: a bike with two riders, a person with a dog) beside a huge word. */
internal class Cut(val path: String, val word: String, val fx: Float, val fy: Float, val full: Boolean = false, val zoom: Float = 1f)
/** 33 cuts, one per part of WANO, then the blank-phone picture (last) which carries the logo on its screen. */
internal val TRAILER_CUTS = listOf(
    Cut("story/s00", "STREETS", 0.42f, 0.68f), Cut("bb/b01", "BODA", 0.5f, 0.6f, true), Cut("story/s02", "DELIVERY", 0.5f, 0.62f, true),
    Cut("story/s03", "CAB", 0.45f, 0.6f), Cut("story/s04", "COACH", 0.5f, 0.6f), Cut("story/s06", "BUS", 0.55f, 0.62f),
    Cut("story/s08", "HEAVY", 0.55f, 0.68f), Cut("story/s09", "FREIGHT", 0.6f, 0.66f), Cut("bb/b10", "FOOD", 0.55f, 0.66f),
    Cut("story/s12", "MEALS", 0.45f, 0.72f), Cut("story/s13", "PARTS", 0.5f, 0.62f, true), Cut("story/s14", "VILLAGE", 0.65f, 0.5f),
    Cut("bb/b15", "PHARMACY", 0.5f, 0.62f), Cut("story/s16", "DENTAL", 0.55f, 0.6f), Cut("story/s19", "CLINIC", 0.55f, 0.6f),
    Cut("bb/b20", "MONEY", 0.55f, 0.62f), Cut("story/s21", "BANK", 0.55f, 0.62f), Cut("story/s22", "WORK", 0.55f, 0.6f),
    Cut("bb/b25", "SCHOOL", 0.45f, 0.76f), Cut("story/s26", "CIVIC", 0.55f, 0.62f), Cut("story/s29", "WATER", 0.55f, 0.55f),
    Cut("bb/b31", "FARMING", 0.5f, 0.78f), Cut("story/s33", "DAIRY", 0.55f, 0.68f), Cut("story/s35", "GOATS", 0.5f, 0.7f),
    Cut("bb/b38", "PETS", 0.5f, 0.6f, true), Cut("story/s39", "DOGS", 0.5f, 0.65f, true), Cut("story/s40", "CATS", 0.4f, 0.62f, true),
    Cut("bb/b42", "STYLE", 0.5f, 0.6f), Cut("story/s43", "BEAUTY", 0.6f, 0.6f), Cut("story/s44", "FOOTBALL", 0.6f, 0.68f),
    Cut("story/s45", "HOOPS", 0.5f, 0.62f), Cut("story/s47", "BEACH", 0.6f, 0.6f), Cut("story/s48", "RALLY", 0.55f, 0.72f),
    Cut("story/s28", "", 0.5f, 0.55f))
private const val PHONE_AT = 33
private val GRADES = listOf(Color(0xFF14C8B0), Color(0xFFFFA860), Color(0xFFE0478C), Color(0xFF4A7BFF), Color(0xFF7BDC5A), Color(0xFFFF6B5A))
/** where the blank phone's screen sits inside its picture (fractions of width and height) */
private const val SCR_X0 = .298f; private const val SCR_X1 = .693f; private const val SCR_Y0 = .333f; private const val SCR_Y1 = .826f

/** The timeline: cuts flip like a deck of cards (about 4 a second at the start of each run, 16 at the end of it; the logo gets a pause after the 8th, 17th and 27th, and each run starts slow again, then the phone holds half a second. */
private class Beat(val kind: Int, val ci: Int, val dur: Float)   // kind 0 = cut, 1 = logo pause, 2 = phone
private val LOGO_PAUSE_AFTER = setOf(8, 17, 27)
private val BEATS: List<Beat> = ArrayList<Beat>().also { l ->
    val n = PHONE_AT
    // every run of cuts starts unhurried and sprints (about .26 s down to .06 s a cut), then drops into the logo pause; the next run starts slow again
    val cuts = LOGO_PAUSE_AFTER.sorted() + n
    var from = 0
    for (end in cuts) { val len = end - from
        for (j in 0 until len) { val q = if (len > 1) j / (len - 1f) else 1f
            // slow start, gradual pick-up to a peak in the middle of the run, then it eases off again on the way into the logo
            val base = .095f + .21f * Math.pow(Math.abs(2.0 * q - 1.0), 1.6).toFloat()
            val pic = TRAILER_CUTS[from + j].path
            val hold = if (pic == "story/s45" || pic == "story/s47") 1.9f else if (pic == "story/s44" || pic == "story/s48") 1.35f else 1f   // the netball, volleyball, football and rally cuts stay up longer
            l.add(Beat(0, from + j, base * hold)) }
        if (end in LOGO_PAUSE_AFTER) l.add(Beat(1, -1, .7f)); from = end }
    l.add(Beat(2, PHONE_AT, .5f))
}
private val BEAT_AT = FloatArray(BEATS.size + 1).also { a -> for (k in BEATS.indices) a[k + 1] = a[k] + BEATS[k].dur }
private val T_OUT = T_LOGO + BEAT_AT[BEATS.size]
private val T_END = T_OUT + 2.3f
internal val TRAILER_MS = ((T_END) * 1000f).toLong() + 400L

/** The mark hits the screen: it slams in large, the picture shakes and rings roll out; it then rings like struck metal. lt runs 0..1. */
private fun DrawScope.logoHit(c: Cx, x: Float, y: Float, w: Float, h: Float, lt: Float) {
    val cx = x + w / 2f; val cy = y + h / 2f
    val land = ease(lt * 5f)                      // slam in over the first fifth
    val sc = 1f + 1.5f * (1f - land) + .07f * Math.sin(lt * 42.0).toFloat() * (1f - lt) * (1f - lt) * (if (lt > .18f) 1f else 0f)   // overshoot, then reverberation
    val shk = if (lt > .16f) (1f - lt) * (1f - lt) * 20f * Math.sin(lt * 95.0).toFloat() else 0f
    withTransform({ translate(shk, -shk * .5f) }) {
        drawCircle(Brush.radialGradient(listOf(TEAL.copy(alpha = .6f * (1f - .5f * lt)), Color.Transparent), Offset(cx, cy), w * .8f), w * .8f, Offset(cx, cy))
        for (i in 0..2) { val q = ((lt - .14f - i * .09f) / .55f).coerceIn(0f, 1f); if (q > 0f && q < 1f) drawCircle(TEAL.copy(alpha = .8f * (1f - q)), w * (.08f + .75f * ease(q)), Offset(cx, cy), style = Stroke(4f - 2f * q)) }
        if (lt in .16f..0.5f) { val sp = (1f - (lt - .16f) / .34f) * 9f; logo(c, x + sp, cy - 36f, 60f, Color(0xFFFF4D5E), scale = sc, a = .55f, centerW = w); logo(c, x - sp, cy - 36f, 60f, Color(0xFF2DD6F0), scale = sc, a = .55f, centerW = w) }
        logo(c, x, cy - 36f, 60f, Color.White, scale = sc, a = ease(lt * 12f), centerW = w)
    }
    if (lt < .12f) drawRect(Color.White.copy(alpha = .8f * (1f - lt / .12f)), Offset(x, y), Size(w, h))
}

private val RED_F = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
private val CYAN_F = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))

private val TEAL = Color(0xFF2DD6C1); private val INK = Color(0xFF06110D)
private fun ease(x: Float): Float { val k = 1f - x.coerceIn(0f, 1f); return 1f - k * k * k }

private fun DrawScope.word(c: Cx, s: String, x: Float, y: Float, fs: Float, fw: Int, col: Color, scale: Float = 1f, a: Float = 1f, centerW: Float = 0f) {
    if (a <= 0f) return
    val lay = c.tm.measure(AnnotatedString(s), TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = FontWeight(fw)), maxLines = 1)
    val px = if (centerW > 0f) x + (centerW - lay.size.width) / 2f else x
    withTransform({ scale(scale, scale, Offset(px + lay.size.width / 2f, y + lay.size.height / 2f)) }) { drawText(lay, color = col.copy(alpha = a.coerceIn(0f, 1f)), topLeft = Offset(px, y)) }
}

/** the WANO word-logo: light WAN with its own pin standing as the O (never plain "WANO" text) */
private fun DrawScope.logo(c: Cx, x: Float, y: Float, fs: Float, col: Color, scale: Float = 1f, a: Float = 1f, centerW: Float = 0f) {
    if (a <= 0f) return
    val lay = c.tm.measure(AnnotatedString("WAN"), TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = FontWeight(300), letterSpacing = (fs * .04f / c.fontScalePx).sp), maxLines = 1)
    val ps = fs * 1.5f; val vis = ps * .5f; val gap = fs * .06f
    val tot = lay.size.width + gap + vis
    val px = if (centerW > 0f) x + (centerW - tot) / 2f else x
    val al = a.coerceIn(0f, 1f)
    withTransform({ scale(scale, scale, Offset(px + tot / 2f, y + lay.size.height / 2f)) }) {
        drawText(lay, color = col.copy(alpha = al), topLeft = Offset(px, y))
        val bx = px + lay.size.width + gap - ps * .26f; val by = y + lay.size.height * .52f - ps * .47f; val u = ps / 100f
        val path = Path().apply { moveTo(bx + 50f * u, by + 75f * u); lineTo(bx + 66.77f * u, by + 55.24f * u); arcTo(androidx.compose.ui.geometry.Rect(bx + 28f * u, by + 19f * u, bx + 72f * u, by + 63f * u), 40.3f, -260.6f, false); close() }
        val pc = Color(0xFFF27D6B).copy(alpha = al)
        drawPath(path, pc, style = Stroke(7f * u, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(pc, 6.5f * u, Offset(bx + 50f * u, by + 41f * u))
    }
}

private fun DrawScope.cover(img: androidx.compose.ui.graphics.ImageBitmap, sx: Float, sy: Float, sw: Float, sh: Float, x: Float, y: Float, w: Float, h: Float, dx: Float, split: Float) {
    val so = IntOffset(sx.toInt(), sy.toInt()); val ss = IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)); val dsz = IntSize(w.toInt(), h.toInt())
    if (split > .5f) {   // red and cyan layers slide apart and add back together: a colour-split jolt on the cut
        drawImage(img, so, ss, IntOffset((x + dx + split).toInt(), y.toInt()), dsz, colorFilter = RED_F, blendMode = BlendMode.Plus)
        drawImage(img, so, ss, IntOffset((x + dx - split).toInt(), y.toInt()), dsz, colorFilter = CYAN_F, blendMode = BlendMode.Plus)
    } else drawImage(img, so, ss, IntOffset((x + dx).toInt(), y.toInt()), dsz)
}

internal fun DrawScope.drawTrailer(c: Cx, x: Float, y: Float, w: Float, h: Float, t0: Float) {
    val t = t0.coerceIn(0f, T_END)
    clipRect(x, y, x + w, y + h) {
        drawRect(INK, Offset(x, y), Size(w, h))
        if (t < T_LOGO) {
            logoHit(c, x, y, w, h, t / T_LOGO)
        } else if (t < T_OUT) {
            val tt = t - T_LOGO; var bi = 0; while (bi < BEATS.size - 1 && tt >= BEAT_AT[bi + 1]) bi++
            val beat = BEATS[bi]; val lt = ((tt - BEAT_AT[bi]) / beat.dur).coerceIn(0f, 1f)
            if (beat.kind == 1) {
                logoHit(c, x, y, w, h, lt)
            } else if (beat.kind == 2) {
                // the blank phone wakes with the logo on its screen, then flashes into the outro
                val cut = TRAILER_CUTS[beat.ci]; val img = c.imgs["asset:${cut.path}"]
                if (img != null) {
                    val iw = img.width.toFloat(); val ih = img.height.toFloat(); val kb = max(w / iw, h / ih); val z = 1.0f + .14f * lt
                    val sw = w / (kb * z); val sh = h / (kb * z)
                    val sx = (cut.fx * iw - sw / 2f).coerceIn(0f, iw - sw); val sy = (cut.fy * ih - sh / 2f).coerceIn(0f, ih - sh)
                    cover(img, sx, sy, sw, sh, x, y, w, h, 0f, 0f)
                    val k2 = w / sw; val ox = x + (SCR_X0 * iw - sx) * k2; val oy = y + (SCR_Y0 * ih - sy) * (h / sh)
                    val scw = (SCR_X1 - SCR_X0) * iw * k2; val sch = (SCR_Y1 - SCR_Y0) * ih * (h / sh)
                    drawRoundRect(INK, Offset(ox, oy), Size(scw, sch), CornerRadius(scw * .08f))
                    drawRoundRect(Brush.radialGradient(listOf(TEAL.copy(alpha = .75f * ease(lt * 2f)), Color.Transparent), Offset(ox + scw / 2, oy + sch * .5f), scw * .9f), Offset(ox, oy), Size(scw, sch), CornerRadius(scw * .08f))
                    logo(c, ox, oy + sch * .5f - scw * .14f, scw * .26f, Color.White, scale = .6f + .4f * ease(lt * 2.6f), a = ease(lt * 4f), centerW = scw)
                }
                if (lt > .82f) drawRect(Color.White.copy(alpha = (lt - .82f) / .18f * .9f), Offset(x, y), Size(w, h))
            } else {
                val k = beat.ci; val cut = TRAILER_CUTS[k]; val label = cut.word
                val img = c.imgs["asset:${cut.path}"]
                val dirn = if (k % 2 == 0) 1f else -1f
                val shake = if (lt < .22f) (1f - lt / .22f) * 5f * dirn else 0f
                val split = if (lt < .2f) (1f - lt / .2f) * 10f else 0f
                if (img != null) {
                    val iw = img.width.toFloat(); val ih = img.height.toFloat(); val kb = max(w / iw, h / ih)
                    if (!cut.full) {
                        val z = cut.zoom * (1.02f + .12f * lt)
                        val sw = w / (kb * z); val sh = h / (kb * z)
                        val sx = (cut.fx * iw - sw / 2f + dirn * (lt - .5f) * (iw - sw) * .25f).coerceIn(0f, iw - sw)
                        val sy = (cut.fy * ih - sh / 2f).coerceIn(0f, ih - sh)
                        cover(img, sx, sy, sw, sh, x, y, w, h, shake, split)
                    } else {
                        val z0 = 1.5f; val bw = w / (kb * z0); val bh = h / (kb * z0)
                        drawImage(img, IntOffset(((iw - bw) / 2f).toInt(), ((cut.fy * ih - bh / 2f).coerceIn(0f, ih - bh)).toInt()), IntSize(bw.toInt(), bh.toInt()), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), h.toInt()))
                        drawRect(INK.copy(alpha = .72f), Offset(x, y), Size(w, h))
                        val pz = 1.07f - .07f * ease(lt * 1.5f); val ph = h * pz; val pw = ph * iw / ih; val px = x + w - pw + (1f - ease(lt * 1.6f)) * 40f
                        drawImage(img, IntOffset.Zero, IntSize(iw.toInt(), ih.toInt()), IntOffset(px.toInt(), (y + (h - ph) / 2f).toInt()), IntSize(pw.toInt(), ph.toInt()))
                        drawRect(Brush.horizontalGradient(listOf(INK.copy(alpha = .95f), Color.Transparent), startX = px - 6f, endX = px + pw * .35f), Offset(px - 6f, y), Size(pw * .35f + 6f, h))
                    }
                }
                // each picture gets its own look: a grade colour, and one of six treatments (iris, side wipe, drawn frame, light sweep, slat flash, corner marks)
                val gr = GRADES[k % GRADES.size]; drawRect(gr.copy(alpha = .15f), Offset(x, y), Size(w, h))
                run { val lx = x - w * .4f + (lt * 1.8f) * w; drawRect(Brush.horizontalGradient(listOf(Color.Transparent, gr.copy(alpha = .26f * Math.sin(Math.PI * lt).toFloat()), Color.Transparent), startX = lx, endX = lx + w * .55f), Offset(x, y), Size(w, h)) }   // a slow light leak drifts across each picture
                when (k % 6) {
                    0 -> if (lt < .5f) { val o = ease(lt / .5f); val r = max(w, h) * .75f * o; drawRect(Brush.radialGradient(listOf(Color.Transparent, INK.copy(alpha = .9f)), Offset(x + w / 2, y + h * .45f), max(r, 1f) * 1.02f, androidx.compose.ui.graphics.TileMode.Clamp), Offset(x, y), Size(w, h)) }
                    1 -> if (lt < .4f) { val o = 1f - ease(lt / .4f); drawRect(INK, Offset(x, y), Size(w * o, h)) }
                    2 -> { val e = ease(lt * 2.2f); drawRect(Color.White.copy(alpha = .55f * (1f - e)), Offset(x + 14f, y + 14f), Size(w - 28f, h - 28f), style = Stroke(2.5f)) }
                    3 -> if (lt < .6f) { val sx1 = x - w * .3f + ease(lt / .6f) * w * 1.6f; drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .3f * (1f - lt / .6f)), Color.Transparent), startX = sx1, endX = sx1 + w * .3f), Offset(sx1, y), Size(w * .3f, h)) }
                    4 -> if (lt < .3f) { val on = (lt * 40f).toInt() % 2 == 0; if (on) for (i in 0..8) drawRect(gr.copy(alpha = .35f), Offset(x, y + i * h / 9f), Size(w, h / 18f)) }
                    else -> { val a2 = .8f * (1f - ease(lt * 1.6f)); val L = w * .09f; for (cx in listOf(x + 16f, x + w - 16f)) for (cy in listOf(y + 16f, y + h - 16f)) { val sx2 = if (cx < x + w / 2) 1f else -1f; val sy2 = if (cy < y + h / 2) 1f else -1f
                        drawLine(Color.White.copy(alpha = a2), Offset(cx, cy), Offset(cx + sx2 * L, cy), 3f); drawLine(Color.White.copy(alpha = a2), Offset(cx, cy), Offset(cx, cy + sy2 * L), 3f) } }
                }
                drawRect(Brush.radialGradient(listOf(Color.Transparent, INK.copy(alpha = .78f)), Offset(x + w / 2f, y + h * .45f), max(w, h) * .68f), Offset(x, y), Size(w, h))   // vignette
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, INK.copy(alpha = .86f)), startY = y + h * .35f, endY = y + h), Offset(x, y + h * .35f), Size(w, h * .65f))
                if (k % 3 == 1 && lt < .45f) {   // blinds: five dark slats close open
                    val o = 1f - ease(lt / .45f)
                    for (i in 0..4) drawRect(INK, Offset(x + i * w / 5f, y), Size(w / 5f * o, h))
                }
                if (k % 4 == 0 && lt < .55f) {   // a teal splash wipes across on every fourth cut
                    val sx0 = x - w * .5f + ease(lt / .55f) * w * 2f
                    drawPath(Path().apply { moveTo(sx0, y); lineTo(sx0 + w * .38f, y); lineTo(sx0 + w * .22f, y + h); lineTo(sx0 - w * .16f, y + h); close() }, TEAL.copy(alpha = .8f * (1f - lt / .55f)))
                }
                if (lt < .16f) drawRect(Color.White.copy(alpha = .42f * (1f - lt / .16f)), Offset(x, y), Size(w, h))
                val slam = ease(lt / .3f)
                word(c, label, x + 20f, if (cut.full) y + h * .36f else y + h - 96f, if (cut.full) 58f else 54f, 900, Color.White, scale = 1.7f - .7f * slam, a = slam)
                drawRect(TEAL, Offset(x + 22f, if (cut.full) y + h * .36f + 72f else y + h - 30f), Size(90f * slam, 5f))
                logo(c, x, y + h - 36f, 13f, Color.White, a = .8f, centerW = w - 22f)
            }
            val bar = h * .035f   // thin cinematic bars frame every beat
            drawRect(INK, Offset(x, y), Size(w, bar)); drawRect(INK, Offset(x, y + h - bar), Size(w, bar))
        } else {
            val p = ease((t - T_OUT) / .5f)
            // the mark lands alone; only after it has rung does it lift, and "Get It" arrives on its own: a teal wipe reveals it, then it settles
            val q = ease((t - T_OUT - .9f) / .55f)
            val lift = ease((t - T_OUT - .8f) / .5f)
            drawRect(Brush.radialGradient(listOf(TEAL.copy(alpha = .35f * p), Color.Transparent), Offset(x + w / 2, y + h * .45f), w * .75f), Offset(x, y), Size(w, h))
            logo(c, x, y + h * (.40f - .11f * lift), 70f, Color.White, scale = (.9f + .1f * p) * (1f - .12f * lift), a = p, centerW = w)
            if (q > 0f) {
                val gy = y + h * .5f
                clipRect(x, gy - 20f, x + w * q, gy + 120f) { word(c, "Get It", x, gy + 10f * (1f - q), 62f, 900, Color.White, scale = 1f + .18f * (1f - q), a = 1f, centerW = w) }
                drawRect(TEAL, Offset(x + w * .5f - 46f * q, gy + 86f), Size(92f * q, 5f))
                val sw = ease((t - T_OUT - 1.5f) / .5f); if (sw in .01f..0.99f) drawRect(Color.White.copy(alpha = .5f * Math.sin(sw * Math.PI).toFloat()), Offset(x + w * sw - 20f, gy - 6f), Size(26f, 92f))
            }
        }
        drawRect(TEAL, Offset(x, y + h - 3f), Size(w * (t / T_END), 3f))
    }
}
