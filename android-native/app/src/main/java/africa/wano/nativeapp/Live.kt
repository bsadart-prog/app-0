package africa.wano.nativeapp

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import org.json.JSONObject
import kotlin.math.*

/* ---------------- radar on the first billboard slide: a port of the web canvas (same rings, sweep and drifting dots) ---------------- */
private val T0 = System.nanoTime()
private class Dot(val a: Float, val r: Float, val s: Float, val c: Color, val z: Float)
private val DOTS: List<Dot> = run {
    val rnd = kotlin.random.Random(7); val cols = listOf(0xFF2DD6C1, 0xFF5FE6D4, 0xFF9FF3E6, 0xFF2DD6C1, 0xFF7BE0D2, 0xFF9FF3E6)
    List(30) { i -> Dot(rnd.nextFloat() * 6.283f, .14f + rnd.nextFloat() * .84f, (rnd.nextFloat() * .5f + .15f) * (if (rnd.nextFloat() < .5f) -1f else 1f), Color(cols[i % 6]), rnd.nextFloat()) }
}

internal fun DrawScope.drawRadar(n: Node, ox: Float, a: Float, c: Cx) {
    c.tick.intValue
    val t = ((System.nanoTime() - T0) / 1e9).toFloat()
    val cx = n.x + ox + n.w * .5f; val cy = n.y + n.h * .44f; val R = min(n.w * .56f, n.h * .5f)
    val teal = if (c.light) Color(0xFF0B7D70) else Color(0xFF2DD6C1)
    for (k in 0 until 4) {
        val p = (t * .2f + k / 4f) % 1f
        drawOval(teal.copy(alpha = .55f * (1f - p) * a), Offset(cx - R * p, cy - R * p * .5f), Size(2f * R * p, R * p), style = Stroke(1.4f))
    }
    for (f in listOf(.33f, .66f, 1f)) drawOval((if (c.light) Color(0xFF10201B).copy(alpha = .18f) else Color(0xFFEEF7F4).copy(alpha = .12f)).copy(alpha = (if (c.light) .18f else .12f) * a), Offset(cx - R * f, cy - R * f * .5f), Size(2f * R * f, R * f), style = Stroke(1f))
    val sw = t * .9f
    withTransform({ translate(cx, cy); scale(1f, .5f, Offset.Zero); rotate(Math.toDegrees(sw.toDouble()).toFloat(), Offset.Zero) }) {
        drawCircle(Brush.sweepGradient(0f to teal.copy(alpha = .34f * a), .12f to teal.copy(alpha = 0f), 1f to teal.copy(alpha = 0f), center = Offset.Zero), R, Offset.Zero)
    }
    for (i in 0 until 10) {
        val d = DOTS[i]; val ang = d.a + t * d.s * .25f
        val x = cx + cos(ang) * R * d.r; val y = cy + sin(ang) * R * d.r * .5f
        val near = abs(((ang - sw) % 6.283f + 6.283f) % 6.283f); val gl = if (near < .5f) 1f - near / .5f else 0f
        drawCircle((if (c.light) Color(0xFF0B7D70) else d.c).copy(alpha = (.5f + gl * .5f) * a), 2.4f + d.z * 1.8f + gl * 2.6f, Offset(x, y))
    }
    val pin = Color(0xFFFF7A59)
    drawCircle(pin.copy(alpha = a), 10f, Offset(cx, cy - 16f))
    drawPath(Path().apply { moveTo(cx - 9f, cy - 10f); lineTo(cx, cy + 5f); lineTo(cx + 9f, cy - 10f); close() }, pin, alpha = a)
    drawCircle(Color(0xFF0B1F18).copy(alpha = a), 3.6f, Offset(cx, cy - 16f))
}

/* ---------------- billboard dots: the real page count, the page you are on is the long one ---------------- */
internal fun DrawScope.drawDots(n: Node, c: Cx) {
    val m = max(1, c.pageCount); val cur = ((c.hs[c.trackId] ?: 0f) / c.pageW).roundToInt().coerceIn(0, m - 1)
    val total = 20f + (m - 1) * 12f; var x = n.x + (n.w - total) / 2f
    for (i in 0 until m) {
        val w = if (i == cur) 20f else 6f
        drawRoundRect(Color.White.copy(alpha = if (i == cur) 1f else .35f), Offset(x, n.y), Size(w, 6f), CornerRadius(3f)); x += w + 6f
    }
}

/* ---------------- paid and WANO-own billboards from /v1/ads/feed, as extra pages after the built-in ones ---------------- */
private fun tone(t: String): Pair<Color, Color> = when (t) {
    "coral", "warm" -> Color(0xFF3B1D4F) to Color(0xFFE2683F)
    "gold" -> Color(0xFF3A2A0B) to Color(0xFFD9A441)
    "blue" -> Color(0xFF14264A) to Color(0xFF2DC9B6)
    else -> Color(0xFF0B2B26) to Color(0xFF1E8E7E)
}

internal fun DrawScope.adText(c: Cx, s: String, x: Float, y: Float, w: Float, fs: Float, fw: Int, col: Color, lines: Int): Float {
    val lay = c.tm.measure(AnnotatedString(s), TextStyle(fontFamily = Figtree, fontSize = (fs / c.fontScalePx).sp, fontWeight = FontWeight(fw)), overflow = TextOverflow.Ellipsis, maxLines = lines, constraints = Constraints(maxWidth = max(1, w.toInt())))
    drawText(lay, color = col, topLeft = Offset(x, y)); return lay.size.height.toFloat()
}

internal fun DrawScope.drawAd(s: Slide, x: Float, y: Float, w: Float, h: Float, c: Cx, time: Float = 0f) {
    if (s.headline == TRAILER_TAG) { drawTrailer(c, x, y, w, h, time); return }
    clipRect(x, y, x + w, y + h) {
        val (c1, c2) = tone(s.tone)
        drawRect(Brush.linearGradient(listOf(c1, c2), Offset(x, y), Offset(x + w, y + h)), Offset(x, y), Size(w, h))
        val img = Api.mediaUrl(s.img)?.let { c.imgs[it] }
        if (img != null) {
            val iw = img.width.toFloat(); val ih = img.height.toFloat(); val k = max(w / iw, h / ih); val sw = w / k; val sh = h / k
            drawImage(img, androidx.compose.ui.unit.IntOffset(((iw - sw) / 2).toInt(), ((ih - sh) * .3f).toInt()), androidx.compose.ui.unit.IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)), androidx.compose.ui.unit.IntOffset(x.toInt(), y.toInt()), androidx.compose.ui.unit.IntSize(w.toInt(), h.toInt()))
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC06110D)), startY = y + h * .3f, endY = y + h), Offset(x, y + h * .3f), Size(w, h * .7f))
        var yy = y + h - 190f
        if (s.by.isNotBlank() || !s.house) { adText(c, if (s.house) s.by else "Ad  ·  " + s.by, x + 18f, yy, w - 36f, 12f, 700, Color(0xCCFFFFFF), 1); }
        yy += 20f
        yy += adText(c, s.headline, x + 18f, yy, w - 36f, 28f, 800, Color.White, 2) + 6f
        if (s.line.isNotBlank()) yy += adText(c, s.line, x + 18f, yy, w - 36f, 15f, 500, Color(0xE6FFFFFF), 2) + 10f
        if (s.cta.isNotBlank()) {
            val lay = c.tm.measure(AnnotatedString(s.cta), TextStyle(fontFamily = Figtree, fontSize = (15f / c.fontScalePx).sp, fontWeight = FontWeight(800)), maxLines = 1)
            val bw = lay.size.width + 36f
            drawRoundRect(Color(0xFF2DD6C1), Offset(x + 18f, yy), Size(bw, 40f), CornerRadius(20f))
            drawText(lay, color = Color(0xFF06110D), topLeft = Offset(x + 36f, yy + (40f - lay.size.height) / 2f))
        }
    }
}

/* ---------------- the hub orbit: the web's own maths (twelve folders on one tilted ellipse), drawn from the folders the compiler captured ---------------- */
internal class OrbitGeo(w: Float) {
    val xo = round(min(10f, w * .026f)); val rx = min(172f, w / 2f - xo - 36f); val ry = round(rx * .44f)
    val h = 2f * ry + 66f + 30f; val yoff = h / 2f - 50f - 14f
    val ct = cos(-7.0 * PI / 180).toFloat(); val st = sin(-7.0 * PI / 180).toFloat()
}
internal class Place(val i: Int, val x: Float, val y: Float, val k: Float, val s: Float, val d: Float)

internal fun placeAll(n: Int, ang: Float, g: OrbitGeo): List<Place> {
    val step = 360f / n
    return (0 until n).map { i ->
        val th = ((i * step + ang) % 360f + 360f) % 360f; val r = Math.toRadians(th.toDouble()); val d = cos(r).toFloat()
        val x0 = sin(r).toFloat() * g.rx; val y0 = -(1f - d) * g.ry
        val k = (d + 1f) / 2f
        Place(i, x0 * g.ct - y0 * g.st + g.xo, x0 * g.st + y0 * g.ct + g.yoff, k, .5f + k * .5f + .2f * k.pow(6), d)
    }
}

internal fun frontOf(ang: Float, n: Int): Int = placeAll(n, ang, OrbitGeo(412f)).maxByOrNull { it.d }?.i ?: 0

internal fun glyphOf(n: Node): Node? { var k = 0; var hit: Node? = null; fun w(x: Node) { if (hit != null) return; if (x.svg != null && x.id >= 1000000) { k++; if (k == 2) { hit = x; return } }; x.ch.forEach { w(it) } }; w(n); return hit }

internal fun DrawScope.drawOrbit(o: Orbit, ang: Float, front: Int, g: OrbitGeo, c: Cx) {
    // the spotlight: a soft pool of the front hub's own colour behind it. It slides to the next hub's colour as the ring turns.
    run {
        val ps = placeAll(o.n, ang, g)
        for (p in ps) { val near = (p.d - .88f) / .12f; if (near <= 0f) continue
            val col = o.names.getOrNull(p.i)?.let { HubColors.byName[it] }?.let { Color(it or 0xFF000000L) } ?: continue
            val look = o.nodes[p.i]["front"] ?: continue
            val ctr = Offset(look.x + look.w / 2f + p.x, look.y + look.h / 2f + p.y - 4f); val rad = 140f
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = .50f * near), col.copy(alpha = .24f * near), col.copy(alpha = .08f * near), Color.Transparent), ctr, rad), rad, ctr)
        }
    }
    for (p in placeAll(o.n, ang, g).sortedBy { it.k }) {
        val look = o.nodes[p.i][if (p.i == front) "front" else if (p.k > .84f) "lab" else "plain"] ?: continue
        val cx = look.x + look.w / 2f; val cy = look.y + look.h / 2f
        val gl = if (p.i == front) glyphOf(look) else null
        val im = gl?.let { c.imgs["ico:" + it.id] }
        withTransform({ translate(p.x, p.y); scale(p.s, p.s, Offset(cx, cy)) }) {
            c.icoDefer = im != null; c.bare = true      // no folder card, tab or outline behind the hubs: the picture and its name only
            drawNode(look, 0f, .4f + .6f * p.k, c, false)
            c.icoDefer = false; c.bare = false
            // the hub in front: its picture rises clear of the folder art and swells as it lands, so nothing crosses it
            if (im != null && gl != null) withTransform({ scale(c.pop, c.pop, Offset(gl.x + gl.w / 2f, gl.y + gl.h)) }) { drawIco(gl, im, 0f, 1f, 2.35f, .42f) }
        }
    }
}

/** The folder under a finger (front-most first), or -1. Coordinates are page px with the stage's own y. */
internal fun orbitHit(o: Orbit, ang: Float, g: OrbitGeo, x: Float, y: Float): Int {
    for (p in placeAll(o.n, ang, g).sortedByDescending { it.k }) {
        val look = o.nodes[p.i]["plain"] ?: continue
        val cx = look.x + look.w / 2f + p.x; val cy = look.y + look.h / 2f + p.y
        if (abs(x - cx) <= look.w / 2f * p.s + 6f && abs(y - cy) <= look.h / 2f * p.s + 6f) return p.i
    }
    return -1
}

/* ---------------- hub map: which page each category opens ---------------- */
object HubMap {
    suspend fun load(): Map<String, String> = withContext(Dispatchers.IO) {
        try {
            val t = java.net.URL(Cfg.SITE + "/home/hubmap.js").openStream().bufferedReader().use { it.readText() }
            val a = t.indexOf('{'); val b = t.indexOf(";window", a)
            val j = JSONObject(t.substring(a, if (b > a) b else t.lastIndexOf('}') + 1))
            val m = HashMap<String, String>(); j.keys().forEach { k -> val v = j.opt(k); if (v is String) m[k] = v }; m
        } catch (e: Exception) { emptyMap() }
    }
}

/* ---------------- native search: rolling hint ideas, live businesses by name, area or village ---------------- */
val HINTS = listOf("Pharmacy near me", "Boda mechanics", "Fresh groceries", "Fundi for hire", "Tutoring in Kira", "Salons", "Solar & power", "Go rides")
private val TRY = listOf("Pharmacy", "Salons", "Groceries", "Boda mechanics", "Solar & power", "Handyman", "Tutoring", "Go rides")
private class Hit(val id: String, val name: String, val cat: String, val where: String, val verified: Boolean, val raw: JSONObject)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(hubmap: Map<String, String>, onClose: () -> Unit, onBiz: (Biz) -> Unit, onOpen: (String, String) -> Unit) {
    val c = LocalWano.current
    var q by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Hit>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { try { focus.requestFocus() } catch (e: Exception) { } }
    LaunchedEffect(q) {
        val s = q.trim()
        if (s.length < 2) { hits = emptyList(); busy = false; return@LaunchedEffect }
        busy = true; delay(250)
        val body = Api.get("/v1/businesses/search?q=" + java.net.URLEncoder.encode(s, "UTF-8"), 20_000)
        hits = try {
            val a = JSONObject(body ?: "{}").optJSONArray("businesses")
            if (a == null) emptyList() else (0 until a.length()).map { i -> val o = a.getJSONObject(i); Hit(o.optString("id"), o.optString("name"), o.optString("cat"), listOf(o.optString("village"), o.optString("district")).filter { it.isNotBlank() }.joinToString(", ").ifBlank { o.optString("area") }, o.optBoolean("verified"), o) }
        } catch (e: Exception) { emptyList() }
        busy = false
    }
    fun open(name: String, key: String) {
        val u = hubmap[key] ?: hubmap[name]
        val base = java.net.URI(Cfg.SITE + "/home/")
        onOpen(if (u != null) base.resolve(u).toString() else Cfg.SITE + "/home/", name)
    }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", style = t(30, 600, c.text), modifier = Modifier.clickable { onClose() }.padding(horizontal = 10.dp))
            Box(Modifier.weight(1f).height(46.dp).background(c.surface, androidx.compose.foundation.shape.RoundedCornerShape(23.dp)).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                if (q.isEmpty()) Text("Search shops, fundis, rides", style = t(15, 500, c.muted))
                BasicTextField(q, { q = it }, singleLine = true, textStyle = t(16, 600, c.text), cursorBrush = SolidColor(c.teal), modifier = Modifier.fillMaxWidth().focusRequester(focus))
            }
        }
        if (q.trim().length < 2) {
            Text("Try", style = t(13, 700, c.muted), modifier = Modifier.padding(start = 24.dp, top = 10.dp, bottom = 8.dp))
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TRY.forEach { x -> Text(x, style = t(14, 600, c.text), modifier = Modifier.background(c.surface, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).clickable { q = x }.padding(horizontal = 14.dp, vertical = 10.dp)) }
            }
        } else if (hits.isEmpty()) {
            Text(if (busy) "Looking…" else "No listed business matches yet. Try a category:", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp))
            if (!busy) hubmap.keys.filter { !it.startsWith("hub:") && it.contains(q.trim(), true) }.take(8).forEach { k -> Text(k, style = t(16, 700, c.teal), modifier = Modifier.fillMaxWidth().clickable { open(k, k) }.padding(horizontal = 24.dp, vertical = 12.dp)) }
        } else LazyColumn(Modifier.fillMaxSize()) {
            items(hits) { h ->
                Column(Modifier.fillMaxWidth().clickable { onBiz(parseBiz(h.raw)) }.padding(horizontal = 24.dp, vertical = 12.dp)) {
                    Text(h.name + if (h.verified) "  ✓" else "", style = t(16, 700, c.text))
                    Text(listOf(h.cat.replace('-', ' '), h.where).filter { it.isNotBlank() }.joinToString("  ·  "), style = t(13, 500, c.muted))
                }
            }
        }
    }
    BackHandler { onClose() }
}

/* ---------------- Go card: GoBoda / GoCab tabs, distance slider, route arc and the fare, live from /v1/go/fares ---------------- */
class Tier(val t1: Float, val t2: Float, val base: Float, val perKm: Float)
class Fares(val boda: Tier, val cab: Tier, val roundTo: Float) {
    fun of(mode: Int, km: Float): Float {
        val t = if (mode == 1) cab else boda
        val raw = if (km < 1f) t.t1 else if (km <= 2f) t.t2 else t.base + t.perKm * (km - 2f)
        return Math.floor((raw / roundTo + 0.5f).toDouble()).toFloat() * roundTo
    }
    /** GoBoda's three bikes: 0 boda, 1 GoTuk (three passengers), 2 GoRick (light cargo). The tuk and rick rates are ESTIMATES (boda x1.8 and x2.4) until the admin fare constants are set from real Kampala rates. */
    fun bike(kind: Int, km: Float): Float { val m = floatArrayOf(1f, 1.8f, 2.4f)[kind.coerceIn(0, 2)]; return Math.floor((of(0, km) * m / roundTo + 0.5f).toDouble()).toFloat() * roundTo }
    companion object {
        val DEFAULT = Fares(Tier(1000f, 1500f, 2000f, 500f), Tier(10000f, 12000f, 12000f, 1500f), 100f)
        suspend fun load(): Fares {
            val body = Api.get("/v1/go/fares", 300_000) ?: return DEFAULT
            return try {
                val f = JSONObject(body).getJSONObject("fares")
                fun tier(k: String, d: Tier): Tier { val o = f.optJSONObject(k) ?: return d; return Tier(o.optDouble("t1", d.t1.toDouble()).toFloat(), o.optDouble("t2", d.t2.toDouble()).toFloat(), o.optDouble("base", d.base.toDouble()).toFloat(), o.optDouble("perKm", d.perKm.toDouble()).toFloat()) }
                Fares(tier("boda", DEFAULT.boda), tier("cab", DEFAULT.cab), f.optDouble("roundTo", 100.0).toFloat().coerceAtLeast(1f))
            } catch (e: Exception) { DEFAULT }
        }
    }
}

/** Where the pieces of the Go card sit on the page (taken from the compiled screen). */
internal class GoGeo(val card: Node) {
    val seg = card.ch.getOrNull(1); val chart = card.ch.getOrNull(2); val km = card.ch.getOrNull(3); val range = card.ch.getOrNull(4)
    val tabB = seg?.ch?.getOrNull(0); val tabC = seg?.ch?.getOrNull(1)
    fun find(n: Node, e: String): Node? { if (n.eid == e) return n; for (k in n.ch) find(k, e)?.let { return it }; return null }
    val glyphB = find(card, "frSB")?.svg; val glyphC = wanoCab(find(card, "frSC")?.svg)
    val top = seg?.y ?: card.y; val bottom = (range?.let { it.y + it.h } ?: (card.y + card.h)); val ok = seg != null && chart != null && km != null && range != null && tabB != null && tabC != null
    val colB = Color(0xFFFF7A59); val colC = Color(0xFF2DD6C1)
    fun trackX0() = (range?.x ?: 0f) + 10f; fun trackX1() = (range?.let { it.x + it.w } ?: 0f) - 10f
    fun kmAt(x: Float): Float = (((.5f + ((x - trackX0()) / (trackX1() - trackX0())).coerceIn(0f, 1f) * 24.5f) * 2f).roundToInt() / 2f).coerceIn(.5f, 25f)
}

private val INK = Color(0xFFEEF7F4); private val DIM = Color(0xD1EEF7F4); private val SOLID = Color(0xFF0B1712)

internal fun DrawScope.drawGoCard(g: GoGeo, mode: Int, km: Float, shown: Float, c: Cx, time: Float, info: Boolean = false) {
    c.tick.intValue
    val gc = if (mode == 1) g.colC else g.colB
    val ink = if (c.light) Color(0xFF0B1712) else INK; val dim = if (c.light) Color(0xB30B1712) else DIM   // the card is light in the light theme: its words must be dark there
    val seg = g.seg!!; val ch = g.chart!!; val kr = g.km!!; val rg = g.range!!
    // tabs
    for ((i, tab) in listOf(g.tabB!!, g.tabC!!).withIndex()) {
        val on = i == mode; val col = if (i == 1) g.colC else g.colB
        drawRoundRect(Color(0x12FFFFFF).copy(alpha = 0f), Offset(tab.x, tab.y), Size(tab.w, tab.h), CornerRadius(tab.h / 2f))
        if (on) { drawRoundRect(col.copy(alpha = .15f), Offset(tab.x, tab.y), Size(tab.w, tab.h), CornerRadius(tab.h / 2f)); drawRoundRect(col, Offset(tab.x + .75f, tab.y + .75f), Size(tab.w - 1.5f, tab.h - 1.5f), CornerRadius(tab.h / 2f), style = Stroke(1.5f)) }
        else drawRoundRect(Color(0x00000000), Offset(tab.x, tab.y), Size(tab.w, tab.h), CornerRadius(tab.h / 2f))
        tab.ch.getOrNull(0)?.let { gn -> val pic = GoPics.get(if (i == 0) "goboda" else "gocab")
            if (pic != null) { val lbx = tab.ch.getOrNull(1)?.x ?: Float.MAX_VALUE; val room = 2f * (lbx - 6f - (gn.x + gn.w / 2f)); val k = minOf((gn.w * 1.9f) / pic.width, (gn.h * 1.45f) / pic.height, if (room > 8f) room / pic.width else Float.MAX_VALUE); val dw = pic.width * k; val dh = pic.height * k   // his picture, own aspect, centred where the drawn glyph was
                drawImage(pic, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(pic.width, pic.height), androidx.compose.ui.unit.IntOffset((gn.x + gn.w / 2f - dw / 2f).toInt(), (gn.y + gn.h / 2f - dh / 2f).toInt()), androidx.compose.ui.unit.IntSize(dw.toInt().coerceAtLeast(1), dh.toInt().coerceAtLeast(1)), alpha = if (on) 1f else .7f, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
            } else drawNode(gn, 0f, 1f, c, false) }
        tab.ch.getOrNull(1)?.let { lb -> lb.tx?.let { tx ->
            val lay = c.tm.measure(AnnotatedString(tx.t), TextStyle(fontFamily = Figtree, fontSize = (tx.fs / c.fontScalePx).sp, fontWeight = FontWeight(if (on) 600 else 500)), maxLines = 1)
            drawText(lay, color = if (on) ink else dim, topLeft = Offset(lb.x, lb.y + (lb.h - lay.size.height) / 2f))
        } }
    }
    // route
    val sx = ch.w / 360f
    val t = (km - .5f) / 24.5f; val w = 96f + 208f * t; val h = 40f + 66f * t; val YB = 138f
    val xa = 180f - w / 2f; val xb = 180f + w / 2f; val yc = YB - h
    fun X(v: Float) = ch.x + v * sx
    fun Y(v: Float) = ch.y + v * sx
    val line = Path().apply { moveTo(X(xa), Y(YB)); cubicTo(X(xa + w * .2f), Y(yc), X(xb - w * .2f), Y(yc), X(xb), Y(YB)) }
    drawLine(ink.copy(alpha = .3f), Offset(X(xa), Y(YB)), Offset(X(xb), Y(YB)), 1.2f, androidx.compose.ui.graphics.StrokeCap.Round, androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(.5f, 6f)))
    val area = Path().apply { addPath(line); lineTo(X(xa), Y(YB)); close() }
    drawPath(area, Brush.verticalGradient(listOf(gc.copy(alpha = .2f), gc.copy(alpha = 0f)), startY = ch.y, endY = ch.y + ch.h))
    drawPath(line, gc, style = Stroke(1.5f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    val pm = androidx.compose.ui.graphics.PathMeasure(); pm.setPath(line, false); val len = pm.length
    // a short bright dash runs pickup to drop-off; the little rider follows it
    val fp = (time / 3.2f) % 1f
    val seg2 = Path(); pm.getSegment(len * fp, min(len, len * (fp + .05f)), seg2, true); drawPath(seg2, gc, style = Stroke(2.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    // pickup, drop-off, pulse
    drawCircle(SOLID, 4.6f * sx, Offset(X(xa), Y(YB))); drawCircle(gc, 4.6f * sx, Offset(X(xa), Y(YB)), style = Stroke(2.2f))
    val pp = (time % 2.2f) / 2.2f; drawCircle(gc.copy(alpha = (1f - pp) * .8f), (5f + 9f * pp) * sx, Offset(X(xb), Y(YB)), style = Stroke(1.6f))
    drawCircle(gc, 5.4f * sx, Offset(X(xb), Y(YB)))
    for ((s0, x0) in listOf("Pickup" to xa, "Drop-off" to xb)) {
        val lay = c.tm.measure(AnnotatedString(s0), TextStyle(fontFamily = Figtree, fontSize = (11.5f / c.fontScalePx).sp, fontWeight = FontWeight(500)), maxLines = 1)
        drawText(lay, color = dim, topLeft = Offset(X(x0) - lay.size.width / 2f, Y(158f) - lay.size.height * .8f))
    }
    // rider
    val pos = pm.getPosition(len * ((time / 7f) % 1f))
    drawCircle(SOLID, 14f, pos); drawCircle(gc, 14f, pos, style = Stroke(2f))
    val gl = if (mode == 1) g.glyphC else g.glyphB
    if (gl != null) {
        val vw = gl.vb[2]; val vh = gl.vb[3]; val sc = 18f / max(vw, vh)
        withTransform({ translate(pos.x - 9f, pos.y - 9f); scale(sc, sc, Offset.Zero); translate(-gl.vb[0], -gl.vb[1]) }) {
            for (sh in gl.shapes) { val p = c.paths.getOrPut(sh.d) { try { androidx.compose.ui.graphics.vector.PathParser().parsePathString(sh.d).toPath().also { if (sh.evenOdd) it.fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } } catch (e: Exception) { Path() } }; sh.fill?.let { drawPath(p, gc) } }
        }
    }
    // fare tag above the arc's crown
    val kmTxt = (if (km % 1f == 0f) km.toInt().toString() else "%.1f".format(km)) + " km"
    val small = c.tm.measure(AnnotatedString((if (mode == 1) "GoCab" else "GoBoda") + " · " + kmTxt), TextStyle(fontFamily = Figtree, fontSize = (11.5f / c.fontScalePx).sp, fontWeight = FontWeight(500)), maxLines = 1)
    val big = c.tm.measure(AnnotatedString(java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(shown.toLong())), TextStyle(fontFamily = Figtree, fontSize = (23f / c.fontScalePx).sp, fontWeight = FontWeight(600)), maxLines = 1)
    val ugx = c.tm.measure(AnnotatedString("UGX"), TextStyle(fontFamily = Figtree, fontSize = (12f / c.fontScalePx).sp, fontWeight = FontWeight(500)), maxLines = 1)
    val tw = max(small.size.width.toFloat(), big.size.width + 5f + ugx.size.width) + 28f; val th = 54f
    val tcx = ch.x + ch.w / 2f; val tby = Y(YB - .75f * h - 17f).coerceAtLeast(ch.y + th)
    val tl = Offset(tcx - tw / 2f, tby - th)
    drawRoundRect(gc.copy(alpha = .2f), Offset(tl.x - 3f, tl.y - 3f), Size(tw + 6f, th + 6f), CornerRadius(19f))
    drawRoundRect(SOLID, tl, Size(tw, th), CornerRadius(16f)); drawRoundRect(gc, Offset(tl.x + .75f, tl.y + .75f), Size(tw - 1.5f, th - 1.5f), CornerRadius(16f), style = Stroke(1.5f))
    drawText(small, color = DIM, topLeft = Offset(tcx - small.size.width / 2f, tl.y + 7f))
    val bw = big.size.width + 5f + ugx.size.width
    drawText(big, color = INK, topLeft = Offset(tcx - bw / 2f, tl.y + 22f)); drawText(ugx, color = DIM, topLeft = Offset(tcx - bw / 2f + big.size.width + 5f, tl.y + 22f + (big.size.height - ugx.size.height) - 2f))
    // trip distance row
    val lab = c.tm.measure(AnnotatedString("Trip distance"), TextStyle(fontFamily = Figtree, fontSize = (14f / c.fontScalePx).sp, fontWeight = FontWeight(400)), maxLines = 1)
    drawText(lab, color = dim, topLeft = Offset(kr.x, kr.y + (kr.h - lab.size.height) / 2f))
    val ib = Offset(kr.x + 88f + 10f, kr.y + kr.h / 2f)   // just a bold italic i, no wrapper
    val i2 = c.tm.measure(AnnotatedString("i"), TextStyle(fontFamily = Figtree, fontSize = (17f / c.fontScalePx).sp, fontWeight = FontWeight(800), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), maxLines = 1)
    drawCircle(gc.copy(alpha = if (info) .28f else .12f), 13f, ib); drawCircle(gc.copy(alpha = if (info) 1f else .7f), 13f, ib, style = Stroke(1.5f))
    drawText(i2, color = if (info) ink else dim, topLeft = Offset(ib.x - i2.size.width / 2f, ib.y - i2.size.height / 2f))
    if (info) {
        val nt = c.tm.measure(AnnotatedString("Starting fares, which can differ by area. In a busy hour or heavy rain you may be offered a higher price. You can always say no."), TextStyle(fontFamily = Figtree, fontSize = (13f / c.fontScalePx).sp, color = ink), constraints = androidx.compose.ui.unit.Constraints(maxWidth = (kr.w - 28f).toInt().coerceAtLeast(40)))
        val nh = nt.size.height + 24f; val nyy = kr.y - nh - 10f
        drawRoundRect(SOLID, Offset(kr.x, nyy), Size(kr.w, nh), CornerRadius(14f)); drawRoundRect(gc.copy(alpha = .6f), Offset(kr.x + .75f, nyy + .75f), Size(kr.w - 1.5f, nh - 1.5f), CornerRadius(14f), style = Stroke(1.5f))
        drawText(nt, topLeft = Offset(kr.x + 14f, nyy + 12f))
        val tri = Path().apply { moveTo(ib.x - 7f, nyy + nh); lineTo(ib.x + 7f, nyy + nh); lineTo(ib.x, nyy + nh + 8f); close() }; drawPath(tri, SOLID)
    }
    val kt = c.tm.measure(AnnotatedString(kmTxt), TextStyle(fontFamily = Figtree, fontSize = (15f / c.fontScalePx).sp, fontWeight = FontWeight(600)), maxLines = 1)
    drawText(kt, color = ink, topLeft = Offset(kr.x + kr.w - kt.size.width, kr.y + (kr.h - kt.size.height) / 2f))
    // slider
    val ty = rg.y + rg.h / 2f; val x0 = g.trackX0(); val x1 = g.trackX1(); val fx = x0 + (km - .5f) / 24.5f * (x1 - x0)
    drawLine(ink.copy(alpha = .18f), Offset(x0, ty), Offset(x1, ty), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(gc, Offset(x0, ty), Offset(fx, ty), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
    drawCircle(gc.copy(alpha = .25f), 15f, Offset(fx, ty)); drawCircle(gc, 9f, Offset(fx, ty))
}

/* ---------------- the Go button: spinning neon ring, beacon rings, pulsing glyph (FAB v2 from the Go module) ---------------- */
/** The web's WanoFab: the Go button's glyph takes the colour of what is going on (setFab / flash in the landing's Go button engine). */
internal object FabState {
    var s by androidx.compose.runtime.mutableStateOf("normal"); private set
    var since = 0L; private set
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private val back = Runnable { s = "normal"; since = System.nanoTime() }
    fun set(x: String) { h.removeCallbacks(back); val v = when (x) { "busy", "on" -> "orange"; "error" -> "red"; "" -> "normal"; else -> x }; if (v == "success") flash() else if (v != s) { s = v; since = System.nanoTime() } }
    /** hold ring progress 0..1 (web: --p), set while the finger is down on the button */
    var p by androidx.compose.runtime.mutableStateOf(0f)
    /** true once a hold or swipe fired: the lift that follows must not count as a tap (web: st.f / st.s) */
    @Volatile var fired = false
    fun flash() { h.removeCallbacks(back); s = "success"; since = System.nanoTime(); h.postDelayed(back, 1950) }
}

internal fun DrawScope.drawFab(fab: Node, c: Cx, time: Float) {
    val btn0 = fab.ch.getOrNull(0)
    val hp = FabState.p
    if (btn0 == null || hp <= 0f) { drawFabBody(fab, c, time); return }
    val cx0 = btn0.x + btn0.w / 2f; val cy0 = btn0.y + btn0.h / 2f
    // the press shrinks the button to .93 and a cream arc fills the hold ring (web .fab-ring: inset -8px, ~10% thick, conic cream over a faint track)
    withTransform({ scale(1f - .07f * hp, 1f - .07f * hp, Offset(cx0, cy0)) }) { drawFabBody(fab, c, time) }
    val rr = btn0.w / 2f + 8f; val th = rr * .09f; val rm = rr - th / 2f
    val track = (if (c.light) Color(0x14000000) else Color(0x14FFFFFF))
    drawCircle(track, rm, Offset(cx0, cy0), style = Stroke(th))
    drawArc(Color(0xFFF3E6C8), -90f, 360f * hp, false, Offset(cx0 - rm, cy0 - rm), androidx.compose.ui.geometry.Size(rm * 2f, rm * 2f), style = Stroke(th))
}

/** Passive watcher of the Go button's press (never consumes, so taps and scrolling behave as before): the web's pointerdown / ringTick / 450 ms hold / swipe logic. */
internal fun Modifier.fabHold(onHold: () -> Unit, onSwipe: () -> Unit): Modifier = this.pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        FabState.fired = false
        val t0 = System.nanoTime(); var stop = false; val tol = 10f * density
        try {
            while (!stop) {
                val ev = withTimeoutOrNull(16) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial) }
                val ms = (System.nanoTime() - t0) / 1_000_000f
                if (ev != null) {
                    val ch = ev.changes.firstOrNull() ?: break
                    if (!ch.pressed) break
                    val dx = ch.position.x - down.position.x; val dy = ch.position.y - down.position.y
                    if (abs(dx) >= 36f * density && abs(dx) > abs(dy) * 1.2f) { FabState.fired = true; onSwipe(); stop = true }
                    else if (hypot(dx, dy) > tol) stop = true          // a drag or scroll: no ring, no hold
                }
                if (stop) break
                FabState.p = ((ms - 120f) / 330f).coerceIn(0f, 1f)
                if (ms >= 450f) { FabState.fired = true; onHold(); stop = true }
            }
        } finally { FabState.p = 0f }
        // wait for the lift so a hold never leaks into a tap
        while (true) { val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); if (ev.changes.none { it.pressed }) break }
    }
}

private fun DrawScope.drawFabBody(fab: Node, c: Cx, time: Float) {
    c.tick.intValue
    val btn = fab.ch.getOrNull(0) ?: return; val lab = fab.ch.getOrNull(1)
    val glyph = btn.ch.getOrNull(0)
    val cx = btn.x + btn.w / 2f; val cy = btn.y + btn.h / 2f
    val mint = Color(0xFF8CFFC7)
    c.fabLayer = true
    glyph?.let { c.skip.add(it.id) }
    drawNode(btn, 0f, 1f, c, true)
    // disc is always the dark enamel button (web: radial #101f18 -> #030805), glyph always mint-white, in light theme too
    drawCircle(Brush.radialGradient(0f to Color(0xFF101F18), 1f to Color(0xFF030805), center = Offset(btn.x + btn.w * .35f, btn.y + btn.h * .3f), radius = btn.w * .96f), btn.w / 2f, Offset(cx, cy))
    // echoes start a little off the glyph, cross the disc and fade one echo past the coral ring
    for (k in 0..2) { val p = ((time / 4.2f) + k / 3f) % 1f; val e = Color(0xFF78EBB4).copy(alpha = .16f * (1f - p) * (1f - p)); drawCircle(e, 25f + 29f * p, Offset(cx, cy), style = Stroke(1f)) }
    // neon ring that never stops turning
    withTransform({ rotate((time / 3.6f % 1f) * 360f, Offset(cx, cy)) }) {
        val coral = Color(0xFFFF7A59); val green = Color(0xFF00A651)
        drawCircle(Brush.sweepGradient(0f to coral, .2f to green, .4f to coral, .6f to green, .8f to Color(0xFF2DD6C1), 1f to Color(0xFFF3E6C8), center = Offset(cx, cy)), 37.75f, Offset(cx, cy), style = Stroke(2.5f))
    }
    // glyph breathes: scale 1 -> 1.12 and a soft glow
    if (glyph != null) {
        val fs = FabState.s; val per = when (fs) { "orange" -> 1.1f; "green" -> 1.5f; "red" -> .42f; "success" -> .46f; else -> 2.6f }
        val tint = when (fs) { "orange" -> Color(0xFFFF7A59); "green", "success" -> Color(0xFF4ADE80); "red" -> Color(0xFFFF3B30); else -> Color(0xFFEAFFF5) }
        val el = (System.nanoTime() - FabState.since) / 1e9f
        val pulse = .5f - .5f * cos(2f * PI.toFloat() * (if (fs == "success") el else time) / per)
        // red blinks in hard steps, success flashes four times
        val a = when (fs) { "red" -> if (((el / (per / 2f)).toInt() % 2) == 0) 1f else .35f; "success" -> if (el < 4 * per) .55f + .45f * pulse else 1f; else -> 1f }
        val gx = glyph.x + glyph.w / 2f; val gy = glyph.y + glyph.h / 2f; val sc = if (fs == "normal") 1f + .12f * pulse else 1f + .08f * pulse
        if (fs != "normal") drawCircle(Brush.radialGradient(0f to tint.copy(alpha = .55f * a), 1f to Color.Transparent, center = Offset(gx, gy), radius = glyph.w * .95f), glyph.w * .95f, Offset(gx, gy))
        withTransform({ scale(sc, sc, Offset(gx, gy)) }) { c.skip.remove(glyph.id); c.tint = tint.copy(alpha = a); drawNode(glyph, 0f, 1f, c, true); c.tint = null }
    }
    lab?.let { drawNode(it, 0f, 1f, c, true) }
    c.fabLayer = false
}

/** The web's hold / swipe toasts plus the 12 ms buzz. */
@Composable
internal fun rememberFabHold(): Modifier {
    val ctx = androidx.compose.ui.platform.LocalContext.current; val view = androidx.compose.ui.platform.LocalView.current
    return remember { Modifier.fabHold(
        onHold = { view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); android.widget.Toast.makeText(ctx, "Hold switches cockpit. List your business to get yours.", android.widget.Toast.LENGTH_SHORT).show() },
        onSwipe = { android.widget.Toast.makeText(ctx, "Swipe moves between your pinned screens", android.widget.Toast.LENGTH_SHORT).show() }) }
}


/** his Go mode pictures (assets/goico/<slug>.webp), decoded once */
object GoPics {
    @Volatile var ctx: android.content.Context? = null
    private val m = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()
    fun get(slug: String): androidx.compose.ui.graphics.ImageBitmap? {
        m[slug]?.let { return it }
        val c = ctx ?: return null
        return try { c.assets.open("goico/$slug.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also { m[slug] = it } } catch (e: Exception) { null }
    }
}
