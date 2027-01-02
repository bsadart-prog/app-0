package africa.wano.nativeapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** One sample card under a category's banner: its kind (the web builder's helper name) and the arguments that helper was called with. */
class KCard(val k: String, val a: JSONArray) {
    val title: String get() = a.optString(0)
    fun s(i: Int): String = a.optString(i)
    fun n(i: Int): Int = a.optInt(i)
    fun arr(i: Int): JSONArray = a.optJSONArray(i) ?: JSONArray()
}
private fun JSONArray.strs(): List<String> = (0 until length()).map { optString(it) }
private fun JSONArray.rows(): List<List<String>> = (0 until length()).map { i -> val r = optJSONArray(i) ?: JSONArray(); (0 until r.length()).map { r.optString(it) } }

/** Every category's roulette cards, exported from the web builders (pipeline/native/kits_export.py) into assets/kits.json. */
object KitData {
    @Volatile private var all: Map<String, List<KCard>>? = null
    fun forRoute(ctx: android.content.Context, route: String): List<KCard>? {
        if (all == null) all = try {
            val j = JSONObject(ctx.assets.open("kits.json").bufferedReader().use { it.readText() })
            j.keys().asSequence().associateWith { key -> val ar = j.getJSONArray(key); (0 until ar.length()).map { i -> val o = ar.getJSONObject(i); KCard(o.getString("k"), o.getJSONArray("a")) } }
        } catch (e: Exception) { emptyMap() }
        return all!![route]?.takeIf { it.isNotEmpty() }
    }
}

/** The roulette: five cards in a row, the one in the middle the tallest, each step out a fixed step smaller. No blur, no tilt. The middle card has a neon white edge, the rest a full even outline. Drag to move, tap a side card to bring it forward, tap the middle one to open it. */
@Composable
fun KitRoulette(cards: List<KCard>, acc: Color, onOpen: (KCard) -> Unit) {
    val pos = remember(cards) { androidx.compose.animation.core.Animatable((cards.size / 2).toFloat()) }
    val scope = rememberCoroutineScope()
    val kctx = androidx.compose.ui.platform.LocalContext.current; val kview = androidx.compose.ui.platform.LocalView.current
    val mid = Math.round(pos.value).coerceIn(0, (cards.size - 1).coerceAtLeast(0))
    var kSeen by remember { mutableStateOf(false) }
    LaunchedEffect(mid) { if (!kSeen) kSeen = true else Haptic.tick(kctx, kview) }
    val den = androidx.compose.ui.platform.LocalDensity.current
    val stepPx = with(den) { 92.dp.toPx() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f).pointerInput(cards) {
            detectHorizontalDragGestures(
                onDragEnd = { scope.launch { pos.animateTo(Math.round(pos.value).toFloat().coerceIn(0f, (cards.size - 1).toFloat())) } },
                onDragCancel = { scope.launch { pos.animateTo(Math.round(pos.value).toFloat().coerceIn(0f, (cards.size - 1).toFloat())) } }
            ) { ch, dx -> ch.consume(); scope.launch { pos.snapTo((pos.value - dx / stepPx).coerceIn(0f, (cards.size - 1).toFloat())) } }
        }, contentAlignment = Alignment.Center) {
            val order = cards.indices.filter { abs(it - pos.value) < 2.7f }.sortedByDescending { abs(it - pos.value) }
            for (i in order) {
                val o = i - pos.value; val ao = abs(o); val front = (1f - ao).coerceIn(0f, 1f)
                val sc = .78f - .17f * ao.coerceAtMost(1f) - .17f * (ao - 1f).coerceIn(0f, 1f)
                val dist = (if (ao <= 1f) 100f * ao else 100f + 72f * (ao - 1f)) * (if (o < 0) -1f else 1f)
                Box(Modifier.requiredSize(150.dp, 220.dp)
                    .graphicsLayer { scaleX = sc; scaleY = sc; translationX = with(den) { dist.dp.toPx() }; alpha = (1f - .35f * (ao - 1.6f).coerceAtLeast(0f)).coerceIn(0f, 1f) }
                    .drawBehind { if (front > .02f) drawRoundRect(Color.White.copy(alpha = .16f * front), cornerRadius = androidx.compose.ui.geometry.CornerRadius(78f), style = androidx.compose.ui.graphics.drawscope.Stroke(14f)) }
                    .clip(RoundedCornerShape(26.dp))
                    .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { if (i == mid) onOpen(cards[i]) else scope.launch { pos.animateTo(i.toFloat()) } }) {
                    KitFace(cards[i], acc, Modifier.fillMaxSize(), true)
                    Box(Modifier.fillMaxSize().border(if (front > .5f) 1.5.dp else .8.dp, if (front > .5f) Color.White else acc.copy(alpha = .55f), RoundedCornerShape(26.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            for (i in cards.indices) Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(if (i == mid) 22.dp else 6.dp).clip(CircleShape).background(if (i == mid) acc else LocalWano.current.text.copy(alpha = .25f)))
        }
    }
}

@Composable private fun Eyebrow(s: String, acc: Color) = Text(s.uppercase(), style = t(11, 700, acc, 1.6), maxLines = 1)
@Composable private fun Line(l: String, r: String, ink: Color, accR: Boolean = false, acc: Color = ink) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(l, style = t(13, 600, ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        Text(r, style = t(13, 500, if (accR) acc else ink.copy(alpha = .7f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
private fun dotCol(c: String): Color = when (c) { "g" -> Color(0xFF3DDC97); "y" -> Color(0xFFF3C969); "r" -> Color(0xFFFF6B5E); else -> Color(0xFF9AA5A1) }
private fun hex(s: String): Color = try { Color(android.graphics.Color.parseColor(s)) } catch (e: Exception) { Color.Gray }

/** One card face, drawn natively from its data. */
@Composable
fun KitFace(c: KCard, acc: Color, modifier: Modifier = Modifier, premium: Boolean = false) {
    val w = LocalWano.current; val ink = w.text
    val shape = RoundedCornerShape(if (premium) 28.dp else 24.dp)
    Column(modifier.clip(shape).background(Brush.verticalGradient(if (premium) listOf(acc.copy(alpha = .26f).compositeOver(w.surface2), w.surface2, w.surface) else listOf(w.surface2, w.surface))).border(1.dp, if (premium) Brush.verticalGradient(listOf(acc.copy(alpha = .75f), acc.copy(alpha = .12f))) else SolidColor(acc.copy(alpha = .28f)), shape).padding(18.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        val T = c.title
        when (c.k) {
            "fw" -> { Eyebrow(c.s(1), acc); FaithLive(c.s(0), acc, ink); if (c.s(2).isNotBlank()) Text(c.s(2), style = t(10, 500, ink.copy(alpha = .55f)), maxLines = 2) }
            "stamp" -> { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.size(40.dp).clip(CircleShape).border(2.dp, acc, CircleShape), contentAlignment = Alignment.Center) { Text(c.s(2).ifBlank { "✓" }, style = t(20, 800, acc)) }; Column { Text(T, style = t(17, 800, ink)); Text(c.s(1), style = t(12, 500, ink.copy(alpha = .65f))) } } }
            "steps", "rail" -> { Eyebrow(T, acc); val it = c.arr(1).strs(); val on = c.n(2)
                for ((i, x) in it.withIndex()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(16.dp).clip(CircleShape).then(if (i < on) Modifier.background(acc) else Modifier.border(2.dp, acc.copy(alpha = .55f), CircleShape)).then(if (i == on) Modifier.border(3.dp, acc.copy(alpha = .4f), CircleShape) else Modifier))
                    Text(x, style = t(15, if (i == on) 800 else 500, if (i > on) ink.copy(alpha = .5f) else ink)) } }
            "pricetag" -> { Eyebrow(T, acc); Text(c.s(1), style = t(28, 800, ink), maxLines = 1); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2) }
            "badge" -> { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(acc), contentAlignment = Alignment.Center) { Text(c.s(1), style = t(26, 800, Color(0xFF1A1306))) }; Column { Text(T, style = t(17, 800, ink)); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2) } } }
            "ring" -> { Eyebrow(T, acc); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) { Canvas(Modifier.fillMaxSize()) { drawCircle(acc.copy(alpha = .2f), style = Stroke(9f)); drawArc(acc, -90f, 360f * c.n(3) / 100f, false, style = Stroke(9f, cap = StrokeCap.Round)) }; Text(c.s(1), style = t(15, 800, ink)) }
                Text(c.s(2), style = t(13, 500, ink.copy(alpha = .75f)), maxLines = 3) } }
            "seg", "chips" -> { Eyebrow(T, acc); val it = c.arr(1).strs().take(4); var on by remember(c) { mutableIntStateOf(c.n(2)) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for ((i, x) in it.withIndex()) Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (i == on) acc else ink.copy(alpha = .1f)).clickable { on = i }.padding(10.dp, 6.dp)) { Text(x, style = t(13, 700, if (i == on) Color(0xFF1A1306) else ink), maxLines = 1) } }
                if (c.k == "seg") Text(c.s(3), style = t(12, 500, ink.copy(alpha = .6f)), maxLines = 2) }
            "spark" -> { Eyebrow(T, acc); Text(c.s(1), style = t(24, 800, ink), maxLines = 1); val p = c.arr(3); val v = (0 until p.length()).map { p.optDouble(it).toFloat() }
                if (v.size > 1) Canvas(Modifier.fillMaxWidth().height(34.dp)) { val lo = v.min(); val hi = v.max(); val sp = (hi - lo).coerceAtLeast(1f); val path = Path()
                    v.forEachIndexed { i, y -> val px = i * size.width / (v.size - 1); val py = size.height - 4f - (y - lo) / sp * (size.height - 8f); if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
                    drawPath(path, acc, style = Stroke(4f, cap = StrokeCap.Round)) }
                Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 1) }
            "compare" -> { Eyebrow(T, acc); for ((i, r) in c.arr(1).rows().withIndex()) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(r.getOrElse(0) { "" }, style = t(13, 700, if (i == 1) acc else ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.05f))
                Text(r.getOrElse(1) { "" }, style = t(12, 500, ink.copy(alpha = .8f)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text(r.getOrElse(2) { "" }, style = t(11, 500, ink.copy(alpha = .55f)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(.8f), textAlign = TextAlign.End) } }
            "list_" -> { Eyebrow(T, acc); for (r in c.arr(1).rows()) Line(r.getOrElse(0) { "" }, r.getOrElse(1) { "" }, ink); Line("Total", c.s(2), ink, true, acc) }
            "deadline" -> { Eyebrow(T, acc); for (r in c.arr(1).rows()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.clip(RoundedCornerShape(10.dp)).background(acc.copy(alpha = .18f)).padding(8.dp, 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(r.getOrElse(0) { "" }, style = t(15, 800, ink)); Text(r.getOrElse(1) { "" }, style = t(9, 700, acc)) }
                Column(Modifier.weight(1f)) { Text(r.getOrElse(2) { "" }, style = t(13, 600, ink), maxLines = 1); Text(r.getOrElse(3) { "" }, style = t(11, 500, ink.copy(alpha = .6f))) } } }
            "tiersk" -> { Eyebrow(T, acc); var pk by remember(c) { mutableIntStateOf(1) }; for ((i, r) in c.arr(1).rows().withIndex()) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (i == pk) acc.copy(alpha = .14f) else Color.Transparent).clickable { pk = i }.padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(r.getOrElse(0) { "" }, style = t(14, 800, if (i == pk) acc else ink)); Text(r.getOrElse(1) { "" }, style = t(13, 600, ink)); Text(r.getOrElse(2) { "" }, style = t(11, 500, ink.copy(alpha = .55f))) } }
            "calm" -> { Eyebrow(T, acc); val d = c.arr(1).strs(); for (row in d.chunked(7)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (x in row) Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(if (x == "b") acc.copy(alpha = .85f) else ink.copy(alpha = .12f))) }
                Text("Free vs booked", style = t(11, 500, ink.copy(alpha = .55f))) }
            "gauge" -> { Eyebrow(T, acc); Text(c.s(1), style = t(24, 800, ink), maxLines = 1); Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(ink.copy(alpha = .12f))) { Box(Modifier.fillMaxWidth(c.n(4) / 100f).fillMaxHeight().clip(CircleShape).background(acc)) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(c.s(2), style = t(11, 500, ink.copy(alpha = .55f))); Text(c.s(3), style = t(11, 500, ink.copy(alpha = .55f))) }; Text(c.s(5), style = t(12, 500, ink.copy(alpha = .7f)), maxLines = 1) }
            "tiles", "poster" -> { Eyebrow(T, acc); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (x in c.arr(1).strs().take(6)) Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(10.dp)).background(hex(x))) }; Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2) }
            "ticket" -> { Eyebrow(T, acc); Text(c.s(1), style = t(17, 800, ink), maxLines = 2); Box(Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, acc.copy(alpha = .6f), RoundedCornerShape(10.dp)).padding(10.dp, 5.dp)) { Text(c.s(2), style = t(13, 700, acc)) } }
            "punch" -> { Eyebrow(T, acc); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (i in 0 until c.n(2).coerceAtMost(10)) Box(Modifier.size(22.dp).clip(CircleShape).then(if (i < c.n(1)) Modifier.background(acc) else Modifier.border(2.dp, acc.copy(alpha = .5f), CircleShape))) }; Text(c.s(3), style = t(12, 500, ink.copy(alpha = .7f)), maxLines = 2) }
            "dots" -> { Eyebrow(T, acc); val p = c.s(2).split(" "); Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (x in p.take(14)) Box(Modifier.size(12.dp).clip(CircleShape).background(if (x == "p") acc else ink.copy(alpha = .15f))) }; Text(c.s(1), style = t(12, 500, ink.copy(alpha = .7f)), maxLines = 2) }
            "idb" -> { Eyebrow(T, acc); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(ink.copy(alpha = .12f))); Column(Modifier.weight(1f)) { Text(c.s(1), style = t(15, 800, ink), maxLines = 1); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .6f))) }; Text("✓", style = t(20, 800, acc)) } }
            "pulse", "alert", "pill" -> { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Box(Modifier.size(10.dp).clip(CircleShape).background(if (c.k == "alert") Color(0xFFFF6B5E) else acc)); Column(Modifier.weight(1f)) { Text(T, style = t(15, 800, ink), maxLines = 1); Text(c.s(1), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2) }; Text(c.s(2), style = t(11, 700, acc)) } }
            "queue" -> { Eyebrow(T, acc); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("Now serving", style = t(11, 500, ink.copy(alpha = .6f))); Text(c.s(1), style = t(30, 800, ink)) }; Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("Your number", style = t(11, 500, ink.copy(alpha = .6f))); Text(c.s(2), style = t(30, 800, acc)) } }; Text(c.s(3), style = t(12, 500, ink.copy(alpha = .7f))) }
            "tray" -> { Eyebrow(T, acc); for (r in c.arr(1).rows()) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).clip(CircleShape).background(dotCol(r.getOrElse(2) { "" }))); Spacer(Modifier.width(8.dp)); Text(r.getOrElse(0) { "" }, style = t(13, 600, ink), modifier = Modifier.weight(1f), maxLines = 1); Text(r.getOrElse(1) { "" }, style = t(12, 500, ink.copy(alpha = .65f))) } }
            "drain" -> { Eyebrow(T, acc); Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(ink.copy(alpha = .12f))) { Box(Modifier.fillMaxWidth(c.n(2) / 100f).fillMaxHeight().clip(CircleShape).background(acc)) }; Text(c.s(1), style = t(13, 500, ink.copy(alpha = .75f)), maxLines = 2) }
            "thick" -> { Eyebrow(T, acc); Text(c.s(1), style = t(26, 800, ink)); Text("of ${c.s(2)}", style = t(12, 500, ink.copy(alpha = .6f))); Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(ink.copy(alpha = .12f))) { Box(Modifier.fillMaxWidth(c.n(3) / 100f).fillMaxHeight().clip(CircleShape).background(acc)) }; Text(c.s(4), style = t(11, 500, ink.copy(alpha = .6f)), maxLines = 1) }
            "grade" -> { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Text(c.s(1), style = t(44, 800, acc)); Column { Text(T, style = t(15, 800, ink)); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2); Spacer(Modifier.height(4.dp)); Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(ink.copy(alpha = .12f))) { Box(Modifier.fillMaxWidth(c.n(3) / 100f).fillMaxHeight().clip(CircleShape).background(acc)) } } } }
            "odo" -> { Eyebrow(T, acc); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (ch in c.s(1)) Box(Modifier.clip(RoundedCornerShape(6.dp)).background(ink.copy(alpha = .12f)).padding(7.dp, 5.dp)) { Text(ch.toString(), style = t(18, 800, ink)) } }; Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2) }
            "plate" -> { Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF3C969)).padding(14.dp, 6.dp)) { Text(T, style = t(20, 800, Color(0xFF1A1306), 2.0)) }; Text(c.s(1), style = t(15, 700, ink)); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .6f))) }
            "stackbar" -> { Eyebrow(T, acc); Text(c.s(2), style = t(24, 800, ink)); val parts = c.arr(1).rows()
                Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) { for ((i, r) in parts.withIndex()) Box(Modifier.weight((r.getOrElse(1) { "1" }.toFloatOrNull() ?: 1f).coerceAtLeast(1f)).fillMaxHeight().background(acc.copy(alpha = 1f - i * .2f))) }
                Text(parts.joinToString(" · ") { it.getOrElse(0) { "" } + " " + it.getOrElse(1) { "" } + "%" }, style = t(11, 500, ink.copy(alpha = .65f)), maxLines = 2) }
            "flow" -> { Eyebrow(T, acc); for (r in c.arr(1).rows()) Line(r.getOrElse(0) { "" }, r.getOrElse(1) { "" }, ink) }
            "receipt", "ledger", "tline", "rate", "passport" -> { Eyebrow(T, acc); val rows = if (c.k == "passport") c.arr(2).rows() else c.arr(1).rows(); if (c.k == "passport") Text(c.s(1), style = t(16, 800, ink))
                for ((i, r) in rows.withIndex()) Line(r.getOrElse(0) { "" }, if (c.k == "rate") r.drop(1).joinToString(" · ") else r.getOrElse(1) { "" }, ink, c.k == "receipt" && i == rows.lastIndex, acc) }
            "twin" -> { Eyebrow(T, acc); for (i in 1..2) { val x = c.arr(i); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Text(x.optString(0), style = t(12, 600, ink), modifier = Modifier.width(52.dp)); Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(ink.copy(alpha = .12f))) { Box(Modifier.fillMaxWidth(x.optInt(1) / 100f).fillMaxHeight().clip(CircleShape).background(acc)) }; Text(x.optString(2), style = t(12, 700, ink)) } } }
            "helper" -> { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.size(46.dp).clip(CircleShape).background(acc.copy(alpha = .3f))); Column { Eyebrow(T, acc); Text(c.s(1), style = t(16, 800, ink)); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 1) } }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (b in c.arr(3).strs().take(3)) Box(Modifier.clip(RoundedCornerShape(10.dp)).background(ink.copy(alpha = .1f)).padding(7.dp, 3.dp)) { Text(b, style = t(10, 600, ink), maxLines = 1) } } }
            "circle" -> { Eyebrow(T, acc); Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (i in 0 until c.n(1).coerceAtMost(12)) Box(Modifier.size(18.dp).clip(CircleShape).then(if (i < 2) Modifier.background(acc) else if (i == 2) Modifier.background(acc.copy(alpha = .5f)).border(2.dp, acc, CircleShape) else Modifier.border(2.dp, ink.copy(alpha = .25f), CircleShape))) }; Text(c.s(2), style = t(12, 500, ink.copy(alpha = .7f)), maxLines = 2) }
            "photo" -> { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = .12f))); Column(Modifier.weight(1f)) { Text(T, style = t(15, 800, ink)); Text(c.s(1), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2) } }; Text(c.s(2), style = t(11, 700, acc)) }
            "paper" -> { Eyebrow(T, acc); Text(c.s(1), style = t(14, 600, ink), maxLines = 2); Box(Modifier.clip(RoundedCornerShape(14.dp)).background(acc).padding(14.dp, 7.dp)) { Text(c.s(2), style = t(13, 800, Color(0xFF1A1306))) } }
            "jobc" -> { Eyebrow(T, acc); Text(c.s(1), style = t(17, 800, ink), maxLines = 1); Text(c.s(2), style = t(12, 500, ink.copy(alpha = .65f)), maxLines = 2); Text(c.s(3), style = t(11, 700, acc)) }
            else -> { Eyebrow(T, acc); for (i in 1 until c.a.length()) { val v = c.a.opt(i); if (v is String) Text(v, style = t(14, 500, ink.copy(alpha = .8f)), maxLines = 2) } }
        }
    }
}

/** The card opened up, as on the web: a price card shows the figure over a 4/12/26/52-week sample chart; an options card lets you pick; any other card shows itself, larger. */
@Composable
fun KitSheetN(card: KCard, acc: Color, tool: String?, onClose: () -> Unit, onTool: (String) -> Unit, onQuotes: () -> Unit) {
    val c = LocalWano.current; val ink = c.text
    androidx.activity.compose.BackHandler { onClose() }
    val priced = (card.k == "spark" || card.k == "pricetag") && Regex("\\d").containsMatchIn(card.s(1))
    val options = if (card.k == "chips" || card.k == "seg") card.arr(1).strs() else emptyList()
    var pick by remember(card) { mutableIntStateOf(card.n(2)) }
    var range by remember(card) { mutableIntStateOf(0) }
    val none = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(Modifier.fillMaxSize().padding(bottom = with(androidx.compose.ui.platform.LocalDensity.current) { NavGeo.px.toDp() }).background(Color(0x99000000)).clickable(indication = null, interactionSource = none) { onClose() }) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.bg).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { }.padding(20.dp, 18.dp, 20.dp, 132.dp)) {
            Text(card.title.replaceFirstChar { it.uppercase() }, style = t(20, 800, ink))
            Spacer(Modifier.height(10.dp))
            if (priced) {
                val bt = card.s(1)
                val cur = Regex("([\\d,]+(?:\\.\\d+)?)\\s*([kKmM])?").find(bt)?.let { m -> (m.groupValues[1].replace(",", "").toFloatOrNull() ?: 0f) * (when (m.groupValues[2].lowercase()) { "k" -> 1e3f; "m" -> 1e6f; else -> 1f }) } ?: 0f
                val sub = card.s(2); val weeks = intArrayOf(4, 12, 26, 52)
                Text(bt, style = t(30, 800, ink)); if (sub.isNotBlank()) Text(sub, style = t(14, 500, ink.copy(alpha = .65f)))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for ((i, w) in weeks.withIndex()) Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (range == i) acc else c.surface2).clickable { range = i }.padding(12.dp, 7.dp)) { Text("$w weeks", style = t(13, 700, if (range == i) Color(0xFF1A1306) else ink)) } }
                Spacer(Modifier.height(12.dp))
                val ser = remember(cur, sub, range) { kitSeries(cur, sub, weeks[range], card.title + weeks[range]) }
                Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                    val lo = ser.min(); val hi = ser.max(); val sp = maxOf(hi - lo, (lo + hi) / 2f * .08f).coerceAtLeast(1f); val mn = (lo + hi) / 2f - sp / 2f
                    fun pt(i: Int) = Offset(i * size.width / (ser.size - 1), size.height - 12f - ((ser[i] - mn) / sp) * (size.height - 28f))
                    val ln = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1 until ser.size) lineTo(pt(i).x, pt(i).y) }
                    val ar = Path().apply { addPath(ln); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                    drawPath(ar, Brush.verticalGradient(listOf(acc.copy(alpha = .35f), acc.copy(alpha = 0f))))
                    drawPath(ln, acc, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    drawCircle(acc, 9f, pt(ser.size - 1))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Low ${kitMoney(bt, ser.min())}", style = t(12, 600, ink.copy(alpha = .6f))); Text("High ${kitMoney(bt, ser.max())}", style = t(12, 600, ink.copy(alpha = .6f))) }
            } else if (options.size >= 2) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for ((i, p) in options.withIndex()) Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (pick == i) acc else c.surface2).clickable { pick = i }.padding(16.dp, 10.dp)) { Text(p, style = t(15, 700, if (pick == i) Color(0xFF1A1306) else ink)) } }
                Spacer(Modifier.height(10.dp)); Text("${card.title}: ${options.getOrElse(pick) { "" }}", style = t(14, 500, ink.copy(alpha = .7f)))
            } else KitFace(card, acc, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            if (tool != null) { Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface2).clickable { onTool(tool) }.padding(16.dp), contentAlignment = Alignment.Center) { Text("Open the tool for this", style = t(16, 700, ink)) }; Spacer(Modifier.height(10.dp)) }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(acc).clickable { onQuotes() }.padding(16.dp), contentAlignment = Alignment.Center) { Text(if (options.size >= 2) "Ask nearby: ${options.getOrElse(pick) { "" }}" else "Get quotes from nearby", style = t(16, 800, Color(0xFF1A1306))) }
            Spacer(Modifier.height(8.dp))
            Text("Figures update as more people join.", style = t(12, 500, ink.copy(alpha = .6f)), modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}
