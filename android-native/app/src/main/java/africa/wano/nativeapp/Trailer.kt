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

/** picture (asset path) and the word that slams over it */
internal val TRAILER_CUTS = listOf(
    "story/s00" to "STREETS", "bb/b01" to "BODA", "story/s05" to "BUS", "bb/b10" to "FOOD",
    "story/s12" to "MEALS", "bb/b15" to "PHARMACY", "story/s17" to "CARE", "bb/b20" to "MONEY",
    "bb/b25" to "SCHOOL", "story/s26" to "CIVIC", "bb/b31" to "FARMING", "story/s33" to "LIVESTOCK",
    "bb/b38" to "PETS", "bb/b42" to "STYLE", "story/s44" to "SPORT", "story/s48" to "RALLY")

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
            val (path, label) = TRAILER_CUTS[k]
            val img = c.imgs["asset:$path"]
            if (img != null) {
                val iw = img.width.toFloat(); val ih = img.height.toFloat(); val kb = max(w / iw, h / ih)
                val z = 1.28f - .24f * ease(lt * 1.3f)
                val sw = w / (kb * z); val sh = h / (kb * z)
                val dir = if (k % 2 == 0) 1f else -1f
                val sx = ((iw - sw) / 2f + dir * (1f - lt) * (iw - sw) * .45f).coerceIn(0f, iw - sw)
                val sy = ((ih - sh) * (.28f + .12f * lt)).coerceIn(0f, ih - sh)
                drawImage(img, IntOffset(sx.toInt(), sy.toInt()), IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), h.toInt()))
            }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, INK.copy(alpha = .86f)), startY = y + h * .3f, endY = y + h), Offset(x, y + h * .3f), Size(w, h * .7f))
            if (k % 4 == 0 && lt < .55f) {   // a teal splash wipes across on every fourth cut
                val sx0 = x - w * .5f + ease(lt / .55f) * w * 2f
                drawPath(Path().apply { moveTo(sx0, y); lineTo(sx0 + w * .38f, y); lineTo(sx0 + w * .22f, y + h); lineTo(sx0 - w * .16f, y + h); close() }, TEAL.copy(alpha = .8f * (1f - lt / .55f)))
            }
            if (lt < .16f) drawRect(Color.White.copy(alpha = .42f * (1f - lt / .16f)), Offset(x, y), Size(w, h))
            val slam = ease(lt / .3f)
            word(c, label, x + 20f, y + h - 92f, 50f, 900, Color.White, scale = 1.55f - .55f * slam, a = slam)
            drawRect(TEAL, Offset(x + 22f, y + h - 30f), Size(80f * slam, 5f))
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
