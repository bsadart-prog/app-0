package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** What a compiled business sheet says, read back out of it so a real native sheet and a real business page can be built from it. */
internal class BizInfo(
    val photos: List<Node>, val badges: List<String>, val name: String, val tagline: String, val meta: String, val about: String,
    val facts: List<Pair<String, String>>, val acts: Map<String, Act>, val similar: List<Node>, val cat: String
)

private fun walkAll(n: Node, f: (Node) -> Unit) { f(n); n.ch.forEach { walkAll(it, f) } }
private fun firstText(n: Node): String? = n.tx?.t ?: n.ch.firstNotNullOfOrNull { firstText(it) }
private fun allText(n: Node): List<String> { val o = ArrayList<String>(); walkAll(n) { m -> m.tx?.t?.let { o.add(it) } }; return o }

/** A sheet is a business card when it carries the web's Explore button. */
internal fun isBizSheet(sn: Node): Boolean { var f = false; walkAll(sn) { if (it.act?.id?.startsWith("a:explore") == true) f = true }; return f }

internal fun bizInfo(sn: Node): BizInfo? {
    var hs: Node? = null; walkAll(sn) { if (hs == null && it.hs != null && it.ch.size >= 2 && it.w in 200f..500f) hs = it }
    val ph = hs ?: return null
    val acts = LinkedHashMap<String, Act>(); val inAct = HashSet<Int>()
    walkAll(sn) { n -> val a = n.act; if (a != null) { val id = a.id; if (id != null && id.startsWith("a:")) acts[id.substring(2).substringBefore("|")] = a
        if (id != null || a.label.isNotBlank()) walkAll(n) { inAct.add(it.id) } } }
    // the "more like this" cards: tappable boxes with no id and no sheet, below the actions
    val sim = ArrayList<Node>()
    walkAll(sn) { n -> val a = n.act; if (a != null && a.id == null && a.href == null && a.sheet == null && a.label.length > 6 && n.w in 90f..200f && n.h in 100f..260f && n.y > ph.y + ph.h) sim.add(n) }
    val simIds = HashSet<Int>(); sim.forEach { s -> walkAll(s) { simIds.add(it.id) } }
    val phIds = HashSet<Int>(); walkAll(ph) { phIds.add(it.id) }
    data class T(val n: Node, val t: String)
    val ts = ArrayList<T>(); walkAll(sn) { n -> val t = n.tx?.t; if (t != null && t.isNotBlank()) ts.add(T(n, t)) }
    val badges = ts.filter { it.n.id !in phIds && it.n.y >= ph.y && it.n.y <= ph.y + ph.h && it.t != "×" && !it.t.matches(Regex("\\d+/\\d+")) }.sortedBy { it.n.x }.map { it.t }
    val body = ts.filter { it.n.id !in phIds && it.n.id !in inAct && it.n.id !in simIds && it.n.y > ph.y + ph.h - 1f && it.t != "MORE LIKE THIS" }.sortedWith(compareBy({ it.n.y }, { it.n.x }))
    val big = body.firstOrNull { it.n.tx!!.fs >= 17f } ?: return null
    val after = body.filter { it.n.y > big.n.y }
    val tagline = after.firstOrNull()?.t ?: ""; val meta = after.getOrNull(1)?.t ?: ""
    // rows with a label on the left and a value on the right are the facts; the lines before them are the about text
    val rows = body.filter { it.n.y > big.n.y }.groupBy { Math.round(it.n.y / 4f) }.values.map { g -> g.sortedBy { it.n.x } }
    val facts = ArrayList<Pair<String, String>>(); val about = StringBuilder()
    for (g in rows) { if (g.size >= 2 && g.first().n.x < 60f && g.last().n.x > 150f) facts.add(g.first().t to g.last().t) else if (g.size == 1 && g.first().t != tagline && g.first().t != meta) { if (about.isNotEmpty()) about.append(' '); about.append(g.first().t) } }
    val cat = acts.values.firstOrNull()?.id?.split("|")?.getOrNull(2) ?: ""
    return BizInfo(ph.ch, badges, big.t, tagline, meta, about.toString().trim(), facts, acts, sim, cat)
}

/** Swipeable photos: follows the finger, snaps to a photo, a tap asks to open (or close) the full-screen view. */
@Composable
private fun PhotoPager(photos: List<Node>, cx: Cx, idx: Int, onIdx: (Int) -> Unit, height: androidx.compose.ui.unit.Dp, radius: androidx.compose.ui.unit.Dp, onTap: () -> Unit) {
    var off by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var wPx by remember { mutableFloatStateOf(1f) }
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(radius))
        .pointerInput(photos.size, idx) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val target = when { off < -wPx * .18f && idx < photos.size - 1 -> 1; off > wPx * .18f && idx > 0 -> -1; else -> 0 }
                    val from = off + target * wPx; if (target != 0) onIdx(idx + target)
                    scope.launch { Animatable(from).animateTo(0f, tween(220)) { off = value } }
                },
                onDragCancel = { scope.launch { Animatable(off).animateTo(0f, tween(180)) { off = value } } },
                onHorizontalDrag = { ch, dx -> ch.consume(); off += dx })
        }
        .pointerInput(Unit) { detectTapGestures { onTap() } }) {
        Canvas(Modifier.fillMaxSize()) {
            wPx = size.width
            for (i in photos.indices) {
                val x = (i - idx) * size.width + off
                if (x <= -size.width || x >= size.width) continue
                val p = photos[i]; val k = maxOf(size.width / p.w, size.height / p.h)
                clipRect(x, 0f, x + size.width, size.height) {
                    withTransform({ translate(x + (size.width - p.w * k) / 2f, (size.height - p.h * k) / 2f); scale(k, k, Offset.Zero); translate(-p.x, -p.y) }) { drawNode(p, 0f, 1f, cx, true) }
                }
            }
            val n = photos.size; val r = 3.5.dp.toPx(); val gap = 10.dp.toPx(); val x0 = size.width / 2f - (n - 1) * gap / 2f
            for (i in 0 until n) drawCircle(Color.White.copy(alpha = if (i == idx) .95f else .45f), if (i == idx) r * 1.25f else r, Offset(x0 + i * gap, size.height - 12.dp.toPx()))
        }
    }
}

/**
 * The business card and the business page, native. Tapping empty space inside never closes it; the cross and the scrim do.
 * The photos swipe and grow to full screen; "more like this" scrolls; the sheet grows upward from just above the bottom bar (never over it).
 */
@Composable
internal fun BizSheet(info: BizInfo, cx: Cx, origin: Offset, page: Boolean, onPage: (Boolean) -> Unit, onClose: () -> Unit, onAct: (Act) -> Unit, onSimilar: (String) -> Unit) {
    val c = LocalWano.current; val d = LocalDensity.current; val dn = d.density
    var idx by remember(info) { mutableIntStateOf(0) }
    var full by remember(info) { mutableStateOf(false) }
    BackHandler { if (full) full = false else if (page) onPage(false) else onClose() }
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val motion = Fx.motion()
    val enter = remember(info) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(info) { if (motion) enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .82f, stiffness = 380f)) }
    val photoH by animateDpAsState(if (full) screenH * .72f else if (page) 340.dp else 280.dp, tween(280), label = "ph")
    val rad by animateDpAsState(if (full) 0.dp else 20.dp, tween(280), label = "rad")
    Box(Modifier.fillMaxSize().padding(bottom = with(d) { NavGeo.px.toDp() }).background(Color(0x99000000).copy(alpha = .6f * enter.value.coerceIn(0f, 1f))).pointerInput(Unit) { detectTapGestures { if (full) full = false else onClose() } }) {
        Column(Modifier.align(Alignment.BottomCenter).graphicsLayer { val k = .55f + .45f * enter.value; scaleX = k; scaleY = k; alpha = enter.value.coerceIn(0f, 1f); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(origin.x, origin.y) }.fillMaxWidth().then(if (page || full) Modifier.fillMaxHeight(.94f) else Modifier.heightIn(max = screenH * .86f))
            .background(c.surface, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).pointerInput(Unit) { detectTapGestures { } }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page || full) Text("‹  Back", style = t(15, 700, c.teal), modifier = Modifier.clickable { if (full) full = false else onPage(false) }.padding(top = 6.dp, bottom = 6.dp, end = 12.dp))
                Spacer(Modifier.weight(1f))
                info.acts["flag"]?.let { a -> Text("Report", style = t(12, 600, c.muted), modifier = Modifier.clickable { onAct(a) }.padding(8.dp)) }
                Text("×", style = t(26, 500, c.muted), modifier = Modifier.clip(CircleShape).clickable { onClose() }.padding(horizontal = 12.dp))
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Box(Modifier.padding(horizontal = if (full) 0.dp else 12.dp)) {
                    PhotoPager(info.photos, cx, idx, { idx = it }, photoH, rad) { full = !full }
                    if (!full && info.badges.isNotEmpty()) Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        info.badges.take(3).forEach { b -> Text(b, style = t(11, 700, Color.White), modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 4.dp)) } }
                    Text("${idx + 1}/${info.photos.size}", style = t(11, 700, Color.White), modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).background(Color(0x99000000), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 4.dp))
                }
                if (!full) Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(info.name, style = t(22, 800, c.text), modifier = Modifier.padding(top = 14.dp))
                    if (info.tagline.isNotBlank()) Text(info.tagline, style = t(14, 500, c.muted), modifier = Modifier.padding(top = 3.dp))
                    if (info.meta.isNotBlank()) Text(info.meta, style = t(12, 600, c.muted), modifier = Modifier.padding(top = 3.dp))
                    fun act(verb: String, a: Act) = onAct(a)
                    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        info.acts["explore"]?.takeIf { !page }?.let { a -> Text("Explore", style = t(15, 800, Color.White), modifier = Modifier.weight(1f).background(c.teal, RoundedCornerShape(14.dp)).clickable { onPage(true) }.padding(vertical = 13.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                        info.acts["order"]?.let { a -> Text("Order", style = t(15, 800, if (page) Color.White else c.teal), modifier = Modifier.weight(1f).background(if (page) c.teal else c.teal.copy(alpha = .14f), RoundedCornerShape(14.dp)).clickable { act("order", a) }.padding(vertical = 13.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                    }
                    Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("call" to "Call", "msg" to "Message", "fav" to "Save", "dir" to "Directions").forEach { (k, lab) -> info.acts[k]?.let { a ->
                            Text(lab, style = t(13, 700, c.text), modifier = Modifier.weight(1f).background(c.surface2, RoundedCornerShape(12.dp)).clickable { act(k, a) }.padding(vertical = 11.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
                    }
                    if (info.about.isNotBlank()) Text(info.about, style = t(14, 400, c.text), modifier = Modifier.padding(top = 16.dp))
                    info.facts.forEach { (k, v) -> Row(Modifier.padding(top = 10.dp).fillMaxWidth()) { Text(k, style = t(13, 500, c.muted), modifier = Modifier.weight(1f)); Text(v, style = t(13, 700, c.text)) } }
                    if (info.similar.isNotEmpty()) {
                        Text("MORE LIKE THIS", style = t(11, 800, c.muted, 1.0), modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            info.similar.forEach { s ->
                                Canvas(Modifier.size(s.w.dp, s.h.dp).clip(RoundedCornerShape(14.dp)).clickable { onSimilar(firstNameOf(s)) }) {
                                    withTransform({ scale(dn, dn, Offset.Zero); translate(-s.x, -s.y) }) { drawNode(s, 0f, 1f, cx, true) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** the card's own name: its tap label is "name" + "line", so the text that the label starts with */
internal fun firstNameOf(n: Node): String { val l = n.act?.label.orEmpty(); return allText(n).firstOrNull { it.length > 2 && l.startsWith(it) } ?: allText(n).firstOrNull().orEmpty() }

/** the sheet behind a business card elsewhere on the screen (for "more like this") */
internal fun sheetByName(n: Node, name: String): Node? { val sh = n.act?.sheet; if (sh != null && isBizSheet(sh) && bizInfo(sh)?.name == name) return sh; return n.ch.firstNotNullOfOrNull { sheetByName(it, name) } }
