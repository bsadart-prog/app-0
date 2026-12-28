package africa.wano.nativeapp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
internal const val TRAILER_MS = 7600L
private const val T_LOGO = .7f; private const val T_CUT = .3375f; private const val T_OUT = T_LOGO + 16 * T_CUT
private const val T_END = 7.5f

/** Every cut knows where its subject is: fx, fy = the subject's centre in the picture (0..1); mode A fills the billboard around that point, mode B shows the whole picture full-height (tall subjects: a bike with two riders, a person with a dog) beside a huge word. */
internal class Cut(val path: String, val word: String, val fx: Float, val fy: Float, val full: Boolean = false)
internal val TRAILER_CUTS = listOf(
    Cut("story/s00", "STREETS", .45f, .70f), Cut("bb/b01", "BODA", .5f, .6f, true), Cut("story/s05", "BUS", .55f, .60f), Cut("bb/b10", "FOOD", .55f, .66f),
    Cut("story/s12", "MEALS", .45f, .72f), Cut("bb/b15", "PHARMACY", .5f, .62f), Cut("story/s17", "CARE", .55f, .62f), Cut("bb/b20", "MONEY", .55f, .62f),
    Cut("bb/b25", "SCHOOL", .45f, .76f), Cut("story/s26", "CIVIC", .55f, .62f), Cut("bb/b31", "FARMING", .5f, .78f), Cut("story/s33", "LIVESTOCK", .55f, .72f),
    Cut("bb/b38", "PETS", .5f, .6f, true), Cut("bb/b42", "STYLE", .5f, .6f), Cut("story/s44", "SPORT", .58f, .68f), Cut("story/s48", "RALLY", .55f, .72f))

private val TEAL = Color(0xFF2DD6C1); private val INK = Color(0xFF06110D)
private fun ease(x: Float): Float { val k = 1f - x.coerceIn(0f, 1f); return 1f - k * k * k }

private fun DrawScope.word(c: Cx, s: String, x: Float, y: Float, fs: Float, fw: Int, col: Color, scale: Float = 1f, a: Float = 1f, centerW: Float = 0f) {
    if (a <= 0f) return
    val lay = c.tm.measure(AnnotatedString(s), TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = FontWeight(fw)), maxLines = 1)
    val px = if (centerW > 0f) x + (centerW - lay.size.width) / 2f else x
    withTransform({ scale(scale, scale, Offset(px + lay.size.width / 2f, y + lay.size.height / 2f)) }) { drawText(lay, color = col.copy(alpha = a.coerceIn(0f, 1f)), topLeft = Offset(px, y)) }
}

internal fun DrawScope.drawTrailer(c: Cx, x: Float, y: Float, w: Float, h: Float, t0: Float) {
    val t = t0.coerceIn(0f, T_END)
    clipRect(x, y, x + w, y + h) {
        drawRect(INK, Offset(x, y), Size(w, h))
        if (t < T_LOGO) {
            val p = t / T_LOGO
            val r = ease(p * 1.6f) * w * .9f
            drawCircle(Brush.radialGradient(listOf(TEAL.copy(alpha = .85f), TEAL.copy(alpha = 0f)), Offset(x + w / 2, y + h / 2), max(r, 1f)), r, Offset(x + w / 2, y + h / 2))
            word(c, "WANO", x, y + h / 2 - 40f, 66f, 900, Color.White, scale = 1.7f - .7f * ease(p * 1.8f), a = ease(p * 3f), centerW = w)
            if (p > .78f) drawRect(Color.White.copy(alpha = (p - .78f) / .22f * .5f), Offset(x, y), Size(w, h))
        } else if (t < T_OUT) {
            val tt = t - T_LOGO; val k = min(15, (tt / T_CUT).toInt()); val lt = (tt - k * T_CUT) / T_CUT
            val cut = TRAILER_CUTS[k]; val label = cut.word
            val img = c.imgs["asset:${cut.path}"]
            val shake = if (lt < .22f) (1f - lt / .22f) * 5f * (if (k % 2 == 0) 1f else -1f) else 0f   // the camera jolts on the cut
            if (img != null) {
                val iw = img.width.toFloat(); val ih = img.height.toFloat(); val kb = max(w / iw, h / ih)
                if (!cut.full) {
                    val z = 1.02f + .1f * lt
                    val sw = w / (kb * z); val sh = h / (kb * z)
                    val sx = (cut.fx * iw - sw / 2f + (if (k % 2 == 0) 1f else -1f) * (lt - .5f) * (iw - sw) * .25f).coerceIn(0f, iw - sw)
                    val sy = (cut.fy * ih - sh / 2f).coerceIn(0f, ih - sh)
                    withTransform({ translate(shake, 0f) }) { drawImage(img, IntOffset(sx.toInt(), sy.toInt()), IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), h.toInt())) }
                } else {
                    // the dim backdrop is the same picture; the whole picture stands full height on the right
                    val z0 = 1.5f; val bw = w / (kb * z0); val bh = h / (kb * z0)
                    drawImage(img, IntOffset(((iw - bw) / 2f).toInt(), ((cut.fy * ih - bh / 2f).coerceIn(0f, ih - bh)).toInt()), IntSize(bw.toInt(), bh.toInt()), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), h.toInt()))
                    drawRect(INK.copy(alpha = .72f), Offset(x, y), Size(w, h))
                    val pz = 1.07f - .07f * ease(lt * 1.5f); val ph = h * pz; val pw = ph * iw / ih; val px = x + w - pw + (1f - ease(lt * 1.6f)) * 40f
                    drawImage(img, IntOffset.Zero, IntSize(iw.toInt(), ih.toInt()), IntOffset(px.toInt(), (y + (h - ph) / 2f).toInt()), IntSize(pw.toInt(), ph.toInt()))
                    drawRect(Brush.horizontalGradient(listOf(INK.copy(alpha = .95f), Color.Transparent), startX = px - 6f, endX = px + pw * .35f), Offset(px - 6f, y), Size(pw * .35f + 6f, h))
                }
            }
            drawRect(Brush.radialGradient(listOf(Color.Transparent, INK.copy(alpha = .55f)), Offset(x + w / 2, y + h / 2), max(w, h) * .75f), Offset(x, y), Size(w, h))   // vignette
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, INK.copy(alpha = .86f)), startY = y + h * .35f, endY = y + h), Offset(x, y + h * .35f), Size(w, h * .65f))
            if (k % 4 == 0 && lt < .55f) {   // a teal splash wipes across on every fourth cut
                val sx0 = x - w * .5f + ease(lt / .55f) * w * 2f
                drawPath(Path().apply { moveTo(sx0, y); lineTo(sx0 + w * .38f, y); lineTo(sx0 + w * .22f, y + h); lineTo(sx0 - w * .16f, y + h); close() }, TEAL.copy(alpha = .8f * (1f - lt / .55f)))
            }
            if (lt < .16f) drawRect(Color.White.copy(alpha = .42f * (1f - lt / .16f)), Offset(x, y), Size(w, h))
            val slam = ease(lt / .3f)
            word(c, label, x + 20f, if (cut.full) y + h * .36f else y + h - 96f, if (cut.full) 58f else 54f, 900, Color.White, scale = 1.7f - .7f * slam, a = slam)
            drawRect(TEAL, Offset(x + 22f, if (cut.full) y + h * .36f + 72f else y + h - 30f), Size(90f * slam, 5f))
            word(c, "WANO", x, y + h - 32f, 13f, 800, Color.White, a = .75f, centerW = w - 22f)
        } else {
            val p = ease((t - T_OUT) / .5f)
            drawRect(Brush.radialGradient(listOf(TEAL.copy(alpha = .35f * p), Color.Transparent), Offset(x + w / 2, y + h * .45f), w * .75f), Offset(x, y), Size(w, h))
            word(c, "WANO", x, y + h * .34f, 70f, 900, Color.White, scale = .9f + .1f * p, a = p, centerW = w)
            word(c, "Everything near you.", x, y + h * .34f + 92f, 19f, 700, TEAL, a = p, centerW = w)
        }
        drawRect(TEAL, Offset(x, y + h - 3f), Size(w * (t / T_END), 3f))
    }
}
