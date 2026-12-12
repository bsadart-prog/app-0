package africa.wano.nativeapp

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The live ticker, drawn natively the way the web runs it (home-preview.html "live ticker"): one capsule with the kind's icon, its title word
 * (hugging the icon, in the kind's colour), the message beside it that fades in and, when longer than its window, drifts gently to its end,
 * and the blinking LIVE dot. Items come from /v1/ticker, so what admin posts is what plays. Layout follows the measured words, never a fixed slot.
 */
private val KIND = mapOf(
    "Community" to ("people" to 0xFF2DD6C1), "Sports" to ("ball" to 0xFFFF7A59), "News" to ("mega" to 0xFFC8A8FF), "Auction" to ("gavel" to 0xFFF3C969),
    "Alert" to ("warn" to 0xFFFF9A3C), "Market" to ("basket" to 0xFF7BD88F), "Civic" to ("bank" to 0xFF8FB8FF), "Go" to ("moped" to 0xFFFF7A59),
    "Free" to ("box" to 0xFFFF9EC4), "Faith" to ("church2" to 0xFFF3E6C8), "Announcement" to ("mega" to 0xFFFFD27A)
)
private val paths = HashMap<String, Path?>()
private fun gpath(k: String) = paths.getOrPut(k) { TK_GLYPH[k]?.let { d -> try { PathParser().parsePathString(d).toPath() } catch (e: Exception) { null } } }
private val wcache = HashMap<String, Float>()

private fun ease(t: Float) = if (t < .5f) 2f * t * t else 1f - (-2f * t + 2f).let { it * it } / 2f

internal fun DrawScope.drawTicker(n: Node, c: Cx, items: List<TickerItem>, msg: Tx, dark: Boolean, pinned: Boolean, showPill: Boolean = true) {
    val h = n.h; val cy = n.y + h / 2f; val r = h / 2f
    // capsule: the node's own look in flow, nearly opaque once it floats over the page
    val bg0 = n.bg.firstOrNull { it.kind == 'c' }?.c
    drawRoundRect(if (pinned) (if (dark) Color(0xF209120F) else Color(0xF2F6F3EA)) else (bg0 ?: Color.Transparent), Offset(n.x, n.y), Size(n.w, h), CornerRadius(r))
    n.bd?.let { (w, col) -> if (w > 0f) drawRoundRect(col, Offset(n.x + w / 2, n.y + w / 2), Size(n.w - w, h - w), CornerRadius(r - w / 2), style = Stroke(w)) }

    fun style(fs: Float, fw: Int, ls: Float) = TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = FontWeight(fw), letterSpacing = (ls / c.fontScalePx).sp)
    fun meas(t: String, fs: Float, fw: Int, ls: Float) = c.tm.measure(androidx.compose.ui.text.AnnotatedString(t), style(fs, fw, ls), softWrap = false, maxLines = 1, overflow = TextOverflow.Visible)
    if (items.isEmpty()) return
    fun kindOf(k: String) = KIND[k] ?: KIND["Announcement"]!!

    // geometry: icon 32 (7 from the left), 8, the title word, 8, the message window, 8, the live pill
    val pillW = 25f; val pillH = 19f; val pillX = n.x + n.w - 14f - pillW
    val tagX = n.x + 7f + 32f + 8f
    val maxTag = items.maxOf { meas(it.kind.uppercase(), 11f, 500, .88f).size.width.toFloat() }   // the window is sized for the longest word so it never jumps between items

    // which item is playing, and how far into it
    data class P(val ov: Float, val dur: Float, val per: Float)
    fun plan(it: TickerItem, vw: Float): P { val w = wcache.getOrPut(it.text + "|" + msg.fs + "|" + msg.fw) { meas(it.text, msg.fs, msg.fw, 0f).size.width.toFloat() }; val ov = max(0f, w - vw + 4f); val dur = max(3.8f, 2.2f + ov / 30f); return P(ov, dur, (if (ov > 6f) dur + .45f else 3.6f) + .9f) }
    fun tagW(it: TickerItem) = meas(it.kind.uppercase(), 11f, 500, .88f).size.width.toFloat()
    // the window starts right after the current word (it hugs its glyph), so measure per item: first pass with the longest as the safe window, then place
    val total = items.sumOf { plan(it, pillX - 8f - (tagX + maxTag + 8f)).per.toDouble() }.toFloat()
    var t = (c.time % total).let { if (it < 0) it + total else it }
    var idx = 0
    for (i in items.indices) { val p = plan(items[i], pillX - 8f - (tagX + maxTag + 8f)).per; if (t < p) { idx = i; break }; t -= p; idx = i }
    val it = items[idx]; val (gk, col0) = kindOf(it.kind); val col = Color(col0)
    val tw = tagW(it)
    val vx = tagX + tw + 10f; val vw = pillX - 8f - vx
    val p = plan(it, vw)
    val fade = ease(min(1f, t / .45f))
    val dx = if (p.ov > 6f) -p.ov * ease(((t - .45f) / p.dur).coerceIn(0f, 1f)) else 0f

    // icon disc
    val ic = Offset(n.x + 7f + 16f, cy)
    drawCircle(col.copy(alpha = .16f * fade), 16f, ic); drawCircle(col.copy(alpha = .40f * fade), 15.5f, ic, style = Stroke(1f))
    gpath(gk)?.let { gp -> withTransform({ translate(ic.x - 9f, ic.y - 9f); scale(.75f, .75f, Offset.Zero) }) { drawPath(gp, col.copy(alpha = fade)) } }
    // title word
    val tl = meas(it.kind.uppercase(), 11f, 500, .88f)
    drawText(tl, color = col.copy(alpha = fade), topLeft = Offset(tagX, cy - tl.size.height / 2f))
    // message: fades in, drifts if longer, soft edges
    val ml = meas(it.text, msg.fs, msg.fw, 0f)
    drawIntoCanvas { cv ->
        val rect = Rect(vx, n.y, vx + vw, n.y + h)
        cv.saveLayer(rect, Paint())
        drawText(ml, color = msg.c.copy(alpha = msg.c.alpha * fade), topLeft = Offset(vx + dx, cy - ml.size.height / 2f))
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, (if (dx < 0f) 10f / vw else .001f) to Color.Black, (1f - 18f / vw) to Color.Black, 1f to Color.Transparent, startX = vx, endX = vx + vw), Offset(vx, n.y), Size(vw, h), blendMode = BlendMode.DstIn)
        cv.restore()
    }
    // live pill with the blinking dot (the floating ticker shows its close button in this spot instead, so the two never overlap)
    if (!showPill) return
    val coral = Color(0xFFFF7A59)
    drawRoundRect(coral.copy(alpha = .12f), Offset(pillX, cy - pillH / 2f), Size(pillW, pillH), CornerRadius(pillH / 2f))
    drawRoundRect(coral.copy(alpha = .4f), Offset(pillX + .5f, cy - pillH / 2f + .5f), Size(pillW - 1f, pillH - 1f), CornerRadius(pillH / 2f), style = Stroke(1f))
    val bl = .45f + .55f * ((sin(c.time * (2f * Math.PI.toFloat() / 1.4f)) + 1f) / 2f)
    drawCircle(coral.copy(alpha = bl), 3.5f, Offset(pillX + pillW / 2f, cy))
}
