package africa.wano.nativeapp

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/* The Your-area card (web: the Reach section): a street map that zooms out as the slider widens, five levels, the names each level covers, and the same colours. */
internal const val REACH_H = 440f
internal const val REACH_W = 380f
private val R_TITLE = listOf("My Neighbourhood", "My Parish", "My Sub-county", "My District", "All of Uganda")
private val R_STOP = listOf("Neighbourhood", "Parish", "Sub-county", "District", "Uganda")
private val R_SUM = listOf("Your village", "5 villages", "5 parishes", "5 town councils", "All of Uganda")
private val R_LC = listOf(Color(0xFF2DD6C1), Color(0xFF8FA6FF), Color(0xFFC8A8FF), Color(0xFFFFA94D), Color(0xFFFF7A59))
private val R_TRANS = listOf(listOf("Kirinya", "Kimwanyi", "Kito", "Kyaliwajjala", "Mulawa"), listOf("Kira", "Bukerere", "Namugongo", "Bweyogerere", "Kasangati"), listOf("Nansana", "Entebbe", "Ssabagabo", "Busukuma", "Mukono"), listOf("Kampala", "Mukono", "Mpigi", "Luwero", "Jinja"))
private val R_COVER_TOP = listOf("Gulu", "Mbarara", "Arua", "Mbale", "Kabale")
private val R_SC = floatArrayOf(1f, .62f, .4f, .24f, .13f)
private val R_RR = floatArrayOf(44f, 66f, 88f, 108f)
private const val MAP_TOP = 58f
private const val MAP_H = 190f

internal class ReachMap {
    val road = Path(); val maj = Path(); val blk = Path(); val park = Path(); val vd = Path(); val water = Path()
    init {
        var seed = 7L
        fun rnd(): Float { seed = (seed * 16807L) % 2147483647L; return seed / 2147483647f }
        val cx = 180f; val cy = 100f; val s = 46f; val w = 1650f
        fun parkCell(a: Int, b: Int) = (a == -3 && (b == -1 || b == 0)) || (a == 2 && (b == 2 || b == 3)) || (a == -1 && b == -4) || (a == 5 && b == -3) || (a == -5 && b == 3)
        water.moveTo(-1700f, cy + 372f); water.cubicTo(-900f, cy + 300f, -300f, cy + 430f, 300f, cy + 360f); water.cubicTo(650f, cy + 320f, 1000f, cy + 290f, 1750f, cy + 390f)
        for (i in -34..34) {
            val x = cx + i * s
            if (((i - 3) % 6 + 6) % 6 == 0) { maj.moveTo(x, cy - w); maj.lineTo(x, cy + w) } else if (rnd() > .16f) { road.moveTo(x, cy - w); road.lineTo(x, cy + w) }
            val y = cy + i * s
            if (((i - 2) % 6 + 6) % 6 == 0) { maj.moveTo(cx - w, y); maj.lineTo(cx + w, y) } else if (rnd() > .16f) { road.moveTo(cx - w, y); road.lineTo(cx + w, y) }
        }
        maj.moveTo(cx - 1500f, cy - 520f); maj.lineTo(cx + 1500f, cy + 640f); maj.moveTo(cx - 1400f, cy + 700f); maj.lineTo(cx + 1500f, cy - 480f)
        for (i in -20..20) for (j in -20..20) {
            val x0 = cx + i * s + 5f; val y0 = cy + j * s + 5f; val near = kotlin.math.abs(i) <= 7 && kotlin.math.abs(j) <= 7
            if (parkCell(i, j)) { park.addRect(androidx.compose.ui.geometry.Rect(x0 - 2f, y0 - 2f, x0 - 2f + s - 6f, y0 - 2f + s - 6f)); continue }
            if (near) { for (q in 0 until 4) { if (rnd() < .14f) continue; val bw = 10f + rnd() * 9f; val bh = 10f + rnd() * 9f; val bx = x0 + (q % 2) * 18f + rnd() * 3f; val by = y0 + (q shr 1) * 18f + rnd() * 3f; blk.addRect(androidx.compose.ui.geometry.Rect(bx, by, bx + bw, by + bh)) } }
            else if (rnd() < .8f) { val bw = 28f + rnd() * 8f; val bh = 28f + rnd() * 8f; blk.addRect(androidx.compose.ui.geometry.Rect(x0, y0, x0 + 30f, y0 + bh)) }
        }
        for (v in 0 until 260) { val vx = -1300f + rnd() * 2960f; val vy = -760f + rnd() * 1720f; vd.addOval(androidx.compose.ui.geometry.Rect(vx - 3.4f, vy - 3.4f, vx + 3.4f, vy + 3.4f)) }
    }
}

private val R_D3 = listOf("Kampala", "Wakiso", "Mukono", "Mpigi", "Luwero", "Jinja")
/** The four named levels, built the way the web builds them from the nearest villages: villages, parishes, sub-counties, then the district and its neighbours. A level with under two real names keeps its sample. */
private fun levelsOf(near: List<Locate.Pl>, village: String): List<List<String>> {
    fun pick(f: (Locate.Pl) -> String, skip: String): List<String> { val seen = HashSet<String>(); val out = ArrayList<String>(); for (x in near) { val n = f(x); if (n.isNotEmpty() && out.size < 5 && n != skip && seen.add(n)) out.add(n) }; return out }
    val l0 = pick({ it.n }, village).takeIf { it.size >= 2 } ?: R_TRANS[0]
    val l1 = pick({ it.p }, "").takeIf { it.size >= 2 } ?: R_TRANS[1]
    val l2 = pick({ it.s }, "").takeIf { it.size >= 2 } ?: R_TRANS[2]
    val d = near.firstOrNull { it.d.isNotEmpty() }?.d
    val l3 = if (d != null) (listOf(d) + R_D3.filter { it != d }).take(5) else R_TRANS[3]
    return listOf(l0, l1, l2, l3)
}
private fun reachNames(level: Int, lv: List<List<String>>): List<String> = if (level in 0..3) lv[level] else R_COVER_TOP
private fun coverOf(i: Int, lv: List<List<String>>, village: String): List<String> = when (i) { 0 -> listOf(village.ifBlank { "Your village" }); 1 -> lv[0]; 2 -> lv[1]; 3 -> lv[2]; else -> R_COVER_TOP }

private fun DrawScope.rtext(c: Cx, s: String, x: Float, y: Float, fs: Float, fw: Int, col: Color, spacing: Float = 0f, center: Boolean = false, right: Boolean = false): Float {
    val lay = c.tm.measure(AnnotatedString(s), TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = wt(fw), letterSpacing = (spacing / c.fontScalePx).sp), maxLines = 1)
    val w = lay.size.width.toFloat()
    drawText(lay, color = col, topLeft = Offset(if (center) x - w / 2f else if (right) x - w else x, y)); return w
}

/** Geometry shared by the drawing and the touch code. All in card pixels (origin = card top-left). */
internal object ReachGeo {
    const val SX0 = 36f; const val SX1 = 344f; const val SY = 310f
    fun vAt(x: Float): Float = (((x - SX0) / (SX1 - SX0)).coerceIn(0f, 1f)) * 4f
    fun stopAt(x: Float): Int = (((x - 10f) / 72f).toInt()).coerceIn(0, 4)
    fun onSlider(x: Float, y: Float) = x >= SX0 - 20f && x <= SX1 + 20f && y >= SY - 24f && y <= SY + 24f
    fun onStops(x: Float, y: Float) = y >= 332f && y <= 380f && x >= 10f && x <= 370f
    fun onFold(x: Float, y: Float) = x >= REACH_W - 64f && y <= 60f
}

internal fun DrawScope.drawReach(c: Cx, map: ReachMap, v: Float, a: Float, time: Float, village: String, near: List<Locate.Pl>, light: Boolean, open: Float) {
    val lvs = levelsOf(near, village)
    val ink = if (light) Color(0xFF10201B) else Color(0xFFEEF7F4); val faint = ink.copy(alpha = .55f)
    val card = if (light) Color(0xFFFFFFFF) else Color(0xFF0E1B16); val line = ink.copy(alpha = .12f)
    val lv = min(4, v.toInt().coerceAtLeast(0)); val i0 = min(3, floor(v).toInt().coerceAtLeast(0)); val f = v - i0; val nearI = Math.round(v).coerceIn(0, 4)
    val lc = R_LC[nearI]
    val hh = REACH_H * open
    clipRect(0f, 0f, REACH_W, hh) {
        drawRoundRect(card, Offset.Zero, Size(REACH_W, REACH_H), CornerRadius(26f))
        drawRoundRect(line, Offset.Zero, Size(REACH_W, REACH_H), CornerRadius(26f), style = Stroke(1f))
        rtext(c, "YOUR AREA", 18f, 16f, 11.5f, 500, faint, 2f)
        rtext(c, R_TITLE[nearI].uppercase(), 18f, 33f, 15f, 600, ink, 1.2f)
        // fold arrow (web: the card's own fold button)
        val fx = REACH_W - 34f; val fy = 30f
        drawCircle(ink.copy(alpha = .08f), 15f, Offset(fx, fy)); drawCircle(line, 15f, Offset(fx, fy), style = Stroke(1f))
        val ch = Path().apply { moveTo(fx - 5.5f, fy + 2.5f); lineTo(fx, fy - 3f); lineTo(fx + 5.5f, fy + 2.5f) }; drawPath(ch, ink, style = Stroke(2f, cap = StrokeCap.Round))
        // map
        clipRect(0f, MAP_TOP, REACH_W, MAP_TOP + MAP_H) {
            val s0 = R_SC[i0]; val s1 = R_SC[min(4, i0 + 1)]; val sc = s0 * (s1 / s0).pow(f); val k = REACH_W / 360f
            val mx = REACH_W / 2f; val my = MAP_TOP + MAP_H / 2f
            withTransform({ translate(mx, my); scale(k * sc, k * sc, Offset.Zero); translate(-180f, -100f) }) {
                val u = 1f / (k * sc)
                withTransform({ rotate(-14f, Offset(180f, 100f)) }) {
                    drawPath(map.water, Color(0xFF8FB8FF).copy(alpha = .34f), style = Stroke(30f, cap = StrokeCap.Round))
                    drawOval(Color(0xFF8FB8FF).copy(alpha = .30f), Offset(740f - 110f, -230f - 62f), Size(220f, 124f))
                    drawPath(map.park, Color(0xFF7BD88F).copy(alpha = .24f)); drawPath(map.blk, Color(0xFF2DD6C1).copy(alpha = if (light) .18f else .13f))
                    drawPath(map.road, faint.copy(alpha = .30f), style = Stroke(1f * u.coerceAtMost(1.6f)))
                    drawPath(map.maj, faint.copy(alpha = .62f), style = Stroke(2.6f * u))
                }
                val vo = ((v - 2.6f) / 1.2f).coerceIn(0f, 1f); if (vo > 0f) drawPath(map.vd, Color(0xFF2DD6C1).copy(alpha = vo * .8f))
                // names in every direction: each level is a ring around you; rings open one after another as the slider widens
                for (l in 0..3) {
                    val o = ((v - l - .05f) * 1.6f).coerceIn(0f, 1f); val alpha = if (v > l + .05f && v < l + 2.05f) o * (if (v > l + 1.2f) max(.35f, 1f - (v - l - 1.2f) * .8f) else 1f) else 0f
                    if (alpha <= .01f) continue
                    val col = R_LC[l + 1]; val rr = R_RR[l]
                    drawOval(col.copy(alpha = .3f * alpha), Offset(180f - rr, 100f - rr * .82f), Size(rr * 2f, rr * 1.64f), style = Stroke(1f * u, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f * u, 4f * u))))
                    val nm = lvs[l]; val n = max(1, nm.size)
                    nm.forEachIndexed { kk, name ->
                        val an = (kk.toFloat() / n) * 2f * PI.toFloat() + l * .62f - 1.2f; val x = 180f + cos(an) * rr; val y = 100f + sin(an) * rr * .82f
                        drawCircle(col.copy(alpha = alpha), 2.6f * u, Offset(x, y))
                        val left = cos(an) < -.25f; val right = cos(an) > .25f
                        withTransform({ translate(x, y); scale(u, u, Offset.Zero) }) { rtext(c, name, if (left) -6f else if (right) 6f else 0f, if (left || right) -6f else if (sin(an) > 0f) 3f else -14f, 9.5f, 500, ink.copy(alpha = alpha), 0f, center = !left && !right, right = left) }
                    }
                }
            }
            // you: the ring that breathes and the coral pin
            val pulse = 1f + .1f * (.5f - .5f * cos(time * 2f * PI.toFloat() / 2.6f)); val pr = 52f * (REACH_W / 360f)
            drawCircle(lc.copy(alpha = .10f), pr * pulse, Offset(REACH_W / 2f, my)); drawCircle(lc, pr * pulse, Offset(REACH_W / 2f, my), style = Stroke(1.6f)); drawCircle(lc.copy(alpha = .22f), pr * pulse * 1.06f, Offset(REACH_W / 2f, my), style = Stroke(5f))
            val px = REACH_W / 2f; val py = my - 4f
            val pin = Path().apply { moveTo(px, py + 12f); cubicTo(px - 10f, py + 2f, px - 11f, py - 4f, px - 11f, py - 8f); arcTo(androidx.compose.ui.geometry.Rect(px - 11f, py - 19f, px + 11f, py + 3f), 180f, 180f, false); cubicTo(px + 11f, py - 4f, px + 10f, py + 2f, px, py + 12f); close() }
            drawPath(pin, Color(0xFFFF7A59)); drawCircle(Color(0xFF0B1F18), 3.8f, Offset(px, py - 8f))
            // landmarks near you, they shrink away as the view widens
            val lo = (1.6f - v).coerceIn(0f, 1f)
            if (lo > 0f) listOf(Triple(Color(0xFFFF7A59), -96f, -52f), Triple(Color(0xFFC8A8FF), 96f, -46f), Triple(Color(0xFF7BD88F), -60f, 48f), Triple(Color(0xFFFF9EC4), 70f, 58f), Triple(Color(0xFFF3C969), -128f, 6f), Triple(Color(0xFF2DD6C1), 132f, 10f), Triple(Color(0xFF8FB8FF), 8f, -72f), Triple(Color(0xFFF3C969), -20f, 70f), Triple(Color(0xFF8FB8FF), 50f, -18f)).forEachIndexed { q, m ->
                val lx = REACH_W / 2f + m.second * (REACH_W / 360f); val ly = my + m.third * (REACH_W / 360f); val bob = 2f * sin(time * 1.6f + q)
                drawCircle(m.first.copy(alpha = .16f * lo), 16f, Offset(lx, ly + bob)); drawCircle(card.copy(alpha = lo), 10.5f, Offset(lx, ly + bob)); drawCircle(m.first.copy(alpha = lo), 10.5f, Offset(lx, ly + bob), style = Stroke(1.4f)); drawCircle(m.first.copy(alpha = lo), 3.2f, Offset(lx, ly + bob))
            }
        }
        // includes
        rtext(c, "INCLUDES", 18f, 262f, 11.5f, 500, faint, 2f)
        drawCircle(Color(0xFFFF7A59), 4f, Offset(104f, 271f))
        rtext(c, (if (nearI == 0) village.ifBlank { R_SUM[0] } else R_SUM[nearI]).uppercase(), 114f, 261f, 16f, 600, lc, 1f)
        // slider
        drawLine(ink.copy(alpha = .18f), Offset(ReachGeo.SX0, ReachGeo.SY), Offset(ReachGeo.SX1, ReachGeo.SY), 4f, StrokeCap.Round)
        val tx = ReachGeo.SX0 + v / 4f * (ReachGeo.SX1 - ReachGeo.SX0)
        drawLine(lc, Offset(ReachGeo.SX0, ReachGeo.SY), Offset(tx, ReachGeo.SY), 4f, StrokeCap.Round)
        drawCircle(lc.copy(alpha = .25f), 15f, Offset(tx, ReachGeo.SY)); drawCircle(lc, 9f, Offset(tx, ReachGeo.SY))
        // stops
        for (i in 0..4) {
            val cxs = 10f + 72f * (i + .5f); val on = i == nearI; val col = if (on) R_LC[nearI] else faint
            drawStopGlyph(i, cxs, 346f, col)
            rtext(c, R_STOP[i].uppercase(), cxs, 360f, 10.5f, 500, col, .6f, center = true)
        }
        // what each level covers
        if (nearI > 0) {
            var x = 18f; var y = 388f
            for (k in 0 until nearI) { val w = rtext(c, R_STOP[k], x + 8f, y + 3f, 10f, 500, R_LC[k]); drawRoundRect(R_LC[k].copy(alpha = .4f), Offset(x, y), Size(w + 16f, 20f), CornerRadius(10f), style = Stroke(1f)); x += w + 22f }
            x = 18f; y += 28f
            val names = coverOf(nearI, lvs, village) + (if (nearI < 4) listOf("+ more") else emptyList())
            val fs = if (names.size > 5) 10f else 11f
            for (nm in names) {
                val lay = c.tm.measure(AnnotatedString(nm), TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = wt(500)), maxLines = 1)
                val w = lay.size.width + 18f; if (x + w > REACH_W - 18f) { x = 18f; y += 24f }
                if (y + 20f > REACH_H) break
                drawRoundRect(R_LC[nearI].copy(alpha = .35f), Offset(x, y), Size(w, 20f), CornerRadius(10f), style = Stroke(1f)); drawText(lay, color = if (nm == "+ more") faint else ink, topLeft = Offset(x + 9f, y + (20f - lay.size.height) / 2f)); x += w + 6f
            }
        }
    }
}

private fun DrawScope.drawStopGlyph(i: Int, x: Float, y: Float, col: Color) {
    val st = Stroke(1.7f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    when (i) {
        0 -> { val p = Path().apply { moveTo(x, y + 8f); cubicTo(x - 7f, y + 1f, x - 8f, y - 3f, x - 8f, y - 5f); arcTo(androidx.compose.ui.geometry.Rect(x - 8f, y - 13f, x + 8f, y + 3f), 180f, 180f, false); cubicTo(x + 8f, y - 3f, x + 7f, y + 1f, x, y + 8f); close() }; drawPath(p, col, style = st); drawCircle(col, 2.4f, Offset(x, y - 5f)) }
        1 -> { drawLine(col, Offset(x - 6f, y - 9f), Offset(x - 6f, y + 9f), 1.7f, StrokeCap.Round); val p = Path().apply { moveTo(x - 6f, y - 9f); lineTo(x + 8f, y - 5f); lineTo(x - 6f, y); }; drawPath(p, col, style = st) }
        2 -> { drawRoundRect(col, Offset(x - 7f, y - 8f), Size(14f, 17f), CornerRadius(1.5f), style = st); for (r in 0..1) for (q in 0..1) drawCircle(col, 1.1f, Offset(x - 3f + q * 6f, y - 3f + r * 6f)) }
        3 -> { val p = Path().apply { moveTo(x - 4f, y + 9f); lineTo(x - 2f, y - 4f); lineTo(x - 5f, y - 4f); lineTo(x, y - 10f); lineTo(x + 5f, y - 4f); lineTo(x + 2f, y - 4f); lineTo(x + 4f, y + 9f); close() }; drawPath(p, col, style = st) }
        else -> { drawCircle(col, 8.5f, Offset(x, y), style = st); drawLine(col, Offset(x - 8.5f, y), Offset(x + 8.5f, y), 1.4f); drawOval(col, Offset(x - 4f, y - 8.5f), Size(8f, 17f), style = Stroke(1.4f)) }
    }
}
