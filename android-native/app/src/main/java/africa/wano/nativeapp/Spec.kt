package africa.wano.nativeapp

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/** The screen as the web build lays it out, turned into a tree the native renderer draws (see pipeline/native/dom2spec.js). */
class Stop(val p: Float, val c: Color)
class Bg(val kind: Char, val c: Color, val a: Float, val cx: Float, val cy: Float, val r: Float, val st: List<Stop>)
class Shadow(val x: Float, val y: Float, val b: Float, val s: Float, val c: Color, val inset: Boolean)
class Kf(val o: Float, val e: String, val v: FloatArray)   // v = tx, ty, sx, sy, rotation(deg), opacity (NaN when the keyframe leaves it alone)
class Anim(val d: Float, val de: Float, val di: String, val fl: String, val k: List<Kf>, val hasO: Boolean, val bo: Float, val ox: Float, val oy: Float, val pm: FloatArray?, val ci: FloatArray?)
class Shape(val d: String, val m: FloatArray?, val fill: Color?, val stroke: Color?, val sw: Float, val o: Float, val cap: String, val join: String, val evenOdd: Boolean, val an: List<Anim> = emptyList(), val da: FloatArray? = null, val dsp: Float = 0f)
class Svg(val vb: FloatArray, val shapes: List<Shape>, val slice: Boolean = false)

/** WANO's own cab glyph: a car under the WANO location pin. It replaces the stock taxi icon everywhere the Go card shows GoCab. */
const val WANO_CAB_D = "M12 .6a3.2 3.2 0 0 1 3.2 3.2c0 2.2-3.2 4.6-3.2 4.6S8.8 6 8.8 3.8A3.2 3.2 0 0 1 12 .6zm0 2.1a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2zM5.6 11.1c.3-.8 1-1.3 1.8-1.3h9.2c.8 0 1.5.5 1.8 1.3l.6 1.6c1.2.2 2 1.2 2 2.4v3.2a.9.9 0 0 1-.9.9h-1.2a2.6 2.6 0 0 1-5.2 0H9.3a2.6 2.6 0 0 1-5.2 0H2.9a.9.9 0 0 1-.9-.9v-3.2c0-1.2.8-2.2 2-2.4zM8 11.4l-.9 2.1h9.8L16 11.4zM6.7 17.9a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4zm10.6 0a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4z"
/** The stock Material taxi glyph (what every app uses) wherever it appears in a compiled screen: the Go card tab, the Go sheet tile, menus. Matched by its path so no screen needs listing. */
fun isStockCab(sv: Svg?): Boolean = sv?.shapes?.firstOrNull()?.d?.startsWith("m5 11 1.5-4.5h11") == true
fun wanoCab(orig: Svg?): Svg? { val o = orig?.shapes?.firstOrNull() ?: return orig; return Svg(floatArrayOf(0f, 0f, 24f, 24f), listOf(Shape(WANO_CAB_D, null, o.fill ?: o.stroke, null, 0f, o.o, "butt", "miter", true))) }
class Tx(val t: String, val fs: Float, val fw: Int, val c: Color, val ls: Float, val italic: Boolean, val underline: Boolean, val ff: Int = 1)
class Act(val href: String?, val id: String?, val label: String, val sheet: Node? = null)

class Node(
    val id: Int, var x: Float, var y: Float, var w: Float, var h: Float, var o: Float, val fixed: Boolean, val fromBottom: Boolean,
    val r: FloatArray?, val bg: List<Bg>, val bd: Pair<Float, Color>?, val sh: List<Shadow>, val clip: Boolean, val hs: Float?,
    val act: Act?, val svg: Svg?, val img: String?, val bgImg: String?, val cv: String?, val tx: Tx?, var ch: List<Node>, val eid: String?, val an: List<Anim> = emptyList(), val ell: Boolean = false, val rot: Float = 0f, val vs: Float = 0f, val bds: List<Pair<Float, Color>>? = null
)
class Spec(val w: Float, val vh: Float, var h: Float, val bg: Color, val root: Node, val tkY: Float, val tkH: Float, val ac: Color? = null) { var hl: HeroLay? = null }

/** A banner that can breathe: thin when it carries only words, taller when pictures are pushed onto it (the page animates between the two with setExtra). */
class HeroLay(val hero: Node, val sp: Spec, val fit: Float, val tall: Float, private val ovl: List<Pair<Node, Float>>, private val mv: List<Pair<Node, Float>>, private val anc: List<Pair<Node, Float>>, private val baseH: Float) {
    var cur = 0f
    fun setExtra(e: Float) { cur = e; hero.h = fit + e; for ((n, b) in ovl) n.h = b + e; for ((n, y) in mv) n.y = y + e; for ((n, h) in anc) n.h = h + e; sp.h = baseH + e }
}

/** the banner node of a compiled page: the first big rounded card with words in it under the header */
fun findHero(root: Node?): Node? {
    fun hasTx(n: Node): Boolean = n.tx != null || n.ch.any { hasTx(it) }
    fun find(n: Node): Node? = if (n.y in 50f..180f && n.w in 330f..412f && n.h in 110f..420f && n.r != null && n.bg.isNotEmpty() && hasTx(n)) n else n.ch.firstNotNullOfOrNull { find(it) }
    fun content(n: Node): Node? = if (n.eid == "app-content") n else n.ch.firstNotNullOfOrNull { content(it) }
    return root?.let { r -> content(r)?.let { find(it) } }
}

/** Fits the banner to its words (CnB: no empty colour block) and records how to grow it when pictures arrive. */
fun growHero(sp: Spec?, tallBy: Float = 112f): Spec? {
    val root = sp?.root ?: return sp; val hero = findHero(root) ?: return sp
    fun pic(n: Node): Boolean = n.img != null || n.bgImg != null || n.ch.any { pic(it) }
    if (pic(hero)) return sp   // the page was compiled with a picture on it: leave it as the page made it
    fun lowest(n: Node): Float = maxOf(if (n.tx != null) n.y + n.h else 0f, n.ch.maxOfOrNull { lowest(it) } ?: 0f)
    val top = hero.y; val h0 = hero.h; val bottom = top + h0
    val fit = ((lowest(hero) + 24f) - top).coerceIn(112f, h0)
    val d = fit - h0
    fun clampH(n: Node) { n.ch.forEach { c -> if (c.y + c.h > top + fit + 0.5f) c.h = (top + fit - c.y).coerceAtLeast(1f); clampH(c) } }
    val mv = ArrayList<Pair<Node, Float>>(); val anc = ArrayList<Pair<Node, Float>>()
    fun collect(n: Node) { mv.add(n to n.y); n.ch.forEach { collect(it) } }
    fun shiftN(n: Node) { n.y += d; n.ch.forEach { shiftN(it) } }
    fun belowN(n: Node): Boolean {
        if (n === hero) return true
        var idx = -1; for ((i, c) in n.ch.withIndex()) if (belowN(c)) { idx = i; break }
        if (idx < 0) return false
        n.ch.forEachIndexed { i, c -> if (i != idx && c.y >= bottom - 1f && !c.fixed) { shiftN(c); collect(c) } }
        n.h += d; anc.add(n to n.h); return true
    }
    if (d < -2f) { belowN(root); hero.h = fit; clampH(hero) }
    val out = Spec(sp.w, sp.vh, sp.h + (if (d < -2f) d else 0f), sp.bg, sp.root, sp.tkY, sp.tkH, sp.ac)
    val ovl = ArrayList<Pair<Node, Float>>(); fun ov(n: Node) { n.ch.forEach { c -> if (c.h >= hero.h - 3f) ovl.add(c to c.h); ov(c) } }; ov(hero)
    out.hl = HeroLay(hero, out, hero.h, tallBy, ovl, mv, anc, out.h)
    return out
}

/** the page header's title pill must not run under the theme button (it did by 20dp on every compiled category page) */
fun fixHeader(sp: Spec?): Spec? {
    val w0 = sp?.w ?: 412f
    fun walk(n: Node) {
        val bi = n.ch.indexOfFirst { it.eid == "hbThm" }
        if (bi >= 1) {
            val btn = n.ch[bi]; val pill = n.ch[bi - 1]
            fun sx(q: Node, dx: Float) { q.x += dx; q.ch.forEach { sx(it, dx) } }
            val kids = pill.ch.sortedBy { it.x }
            val chev = kids.lastOrNull()?.takeIf { it.w <= 24f && kids.size >= 3 }
            val body = if (chev != null) kids.dropLast(1) else kids
            if (body.isNotEmpty()) {
                // the pill hugs its words and sits dead centre between the two round buttons (no empty tail, no lean to one side)
                val l0 = body.first().x; val pad = (l0 - pill.x).coerceIn(10f, 18f); val r0 = body.maxOf { it.x + it.w }
                val chevX = r0 + 9f; val right = if (chev != null) chevX + chev.w else r0
                val nw = (right - l0) + 2f * pad
                val leftEdge = (n.ch.getOrNull(bi - 2)?.let { it.x + it.w } ?: 58f) + 8f; val avail = btn.x - 8f - leftEdge
                if (nw <= avail) {
                    val nx = w0 / 2f - nw / 2f; val dx = nx + pad - l0
                    body.forEach { sx(it, dx) }; chev?.let { it.x = chevX + dx }
                    pill.x = nx; pill.w = nw
                    return
                }
            }
            if (pill.x + pill.w > btn.x - 6f && pill.w > 120f) {
                val cut = pill.x + pill.w - (btn.x - 8f)
                pill.w -= cut
                pill.ch.lastOrNull()?.let { c -> if (c.w <= 24f) c.x = pill.x + pill.w - c.w - 2f }
            }
            return
        }
        n.ch.forEach { walk(it) }
    }
    sp?.let { walk(it.root) }
    return sp
}

/** One back button everywhere: a round chevron, no word. The compiled pages drew a "Back" pill (and the tool sheets a "‹ Back" one that ran under the status bar). */
fun fixBack(sp: Spec?): Spec? {
    fun isBack(t: String?) = t != null && t.trim().removePrefix("‹").trim().equals("Back", true)
    fun hasBack(n: Node): Boolean = isBack(n.tx?.t) || n.ch.any { hasBack(it) }
    fun shiftX(n: Node, dx: Float) { n.x += dx; n.ch.forEach { shiftX(it, dx) } }
    fun withTx(n: Node, tx: Tx?) = Node(n.id, n.x, n.y, n.w, n.h, n.o, n.fixed, n.fromBottom, n.r, n.bg, n.bd, n.sh, n.clip, n.hs, n.act, n.svg, n.img, n.bgImg, n.cv, tx, n.ch, n.eid, n.an, n.ell, n.rot, n.vs, n.bds)
    fun strip(parent: Node, pill: Node) {
        parent.ch = parent.ch.mapNotNull { k -> val t = k.tx
            if (t != null && isBack(t.t)) { if (t.t.contains("‹")) withTx(k, Tx("‹", t.fs * 1.5f, 700, t.c, 0f, false, false, t.ff)).also { it.x = pill.x; it.w = pill.w } else null } else k }
        parent.ch.forEach { strip(it, pill) }
    }
    fun walk(n: Node, seen: HashSet<Node>) {
        if (!seen.add(n)) return
        val ci = n.ch.indexOfFirst { it.r != null && it.w in 48f..140f && it.h in 28f..64f && hasBack(it) }
        if (ci >= 0) {
            val pill = n.ch[ci]; val w0 = pill.w; val nw = maxOf(44f, pill.h)
            strip(pill, pill)
            // a chevron drawn as a picture sits in the middle of the round button
            fun hasSvg(q: Node): Boolean = q.svg != null || q.ch.any { hasSvg(it) }
            pill.ch.firstOrNull { hasSvg(it) }?.let { sv -> shiftX(sv, pill.x + (nw - sv.w) / 2f - sv.x) }
            pill.w = nw
            // beside it in a header row, the title pill takes the room the word gave up
            if (pill.eid == "backBtn" && ci + 1 < n.ch.size) { val nx = n.ch[ci + 1]; val dx = nw - w0; if (nx.x > pill.x + 4f) { shiftX(nx, dx); nx.w -= dx } }
        }
        n.ch.forEach { walk(it, seen) }
        n.act?.sheet?.let { walk(it, seen) }
    }
    sp?.let { walk(it.root, HashSet()) }
    return sp
}

object Css {
    fun color(s: String?): Color {
        if (s == null) return Color.Transparent
        val t = s.trim()
        if (t == "transparent" || t.isEmpty()) return Color.Transparent
        if (t.startsWith("#")) {
            val h = t.substring(1)
            return when (h.length) {
                3 -> Color(("ff" + h.map { "$it$it" }.joinToString("")).toLong(16) or 0L)
                6 -> Color(("ff$h").toLong(16))
                8 -> { val v = h.toLong(16); Color(((v and 0xFF) shl 24) or (v ushr 8)) }
                else -> Color.Transparent
            }
        }
        val cm = Regex("color\\(srgb\\s+([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s*/\\s*([\\d.]+%?))?\\)").find(t)
        if (cm != null) {
            val g = cm.groupValues; val al = if (g[4].isEmpty()) 1f else if (g[4].endsWith("%")) g[4].dropLast(1).toFloat() / 100f else g[4].toFloat()
            return Color(g[1].toFloat().coerceIn(0f, 1f), g[2].toFloat().coerceIn(0f, 1f), g[3].toFloat().coerceIn(0f, 1f), al.coerceIn(0f, 1f))
        }
        val m = Regex("rgba?\\(([^)]*)\\)").find(t) ?: return Color.Transparent
        val p = m.groupValues[1].split(Regex("[,/\\s]+")).filter { it.isNotEmpty() }.map { if (it.endsWith("%")) it.dropLast(1).toFloat() / 100f else it.toFloat() }
        val a = if (p.size > 3) p[3].coerceIn(0f, 1f) else 1f
        return Color((p[0] / 255f).coerceIn(0f, 1f), (p[1] / 255f).coerceIn(0f, 1f), (p[2] / 255f).coerceIn(0f, 1f), a)
    }
}

object SpecParser {
    private fun f(j: JSONObject, k: String, d: Float = 0f) = if (j.has(k)) j.optDouble(k, d.toDouble()).toFloat() else d
    // CSS blends gradients premultiplied: a transparent stop takes the colour of its neighbour so a fade to "transparent" never greys
    private fun stops(a: JSONArray?): List<Stop> {
        if (a == null) return emptyList()
        val l = (0 until a.length()).map { i -> val s = a.getJSONArray(i); Stop(s.optDouble(0, 0.0).toFloat(), Css.color(s.optString(1))) }.toMutableList()
        for (i in l.indices) if (l[i].c.alpha == 0f) {
            val nb = l.getOrNull(i + 1)?.takeIf { it.c.alpha > 0f } ?: l.getOrNull(i - 1)?.takeIf { it.c.alpha > 0f }
            if (nb != null) l[i] = Stop(l[i].p, nb.c.copy(alpha = 0f))
        }
        return l.sortedBy { it.p }
    }

    private fun fa(a: JSONArray?): FloatArray? = if (a == null) null else FloatArray(a.length()) { a.optDouble(it).toFloat() }
    fun anims(a: JSONArray?): List<Anim> = if (a == null) emptyList() else (0 until a.length()).map { i ->
        val o = a.getJSONObject(i); val ks = o.getJSONArray("k")
        Anim(f(o, "d", 1f), f(o, "de"), o.optString("di", "normal"), o.optString("fl", "none"),
            (0 until ks.length()).map { q -> val k = ks.getJSONObject(q)
                Kf(f(k, "o"), k.optString("e", "linear"), floatArrayOf(f(k, "tx"), f(k, "ty"), f(k, "sx", 1f), f(k, "sy", 1f), f(k, "r"), if (k.has("op")) f(k, "op") else Float.NaN)) },
            o.optBoolean("hasO"), f(o, "bo", 1f), f(o, "ox"), f(o, "oy"), fa(o.optJSONArray("pm")), fa(o.optJSONArray("ci")))
    }

    fun parse(text: String): Spec {
        val j = JSONObject(text)
        return Spec(f(j, "w", 412f), f(j, "vh", 900f), f(j, "h", 900f), Css.color(j.optString("bg")), node(j.getJSONObject("root")), f(j, "tkY", -1f), f(j, "tkH", 0f), if (j.isNull("ac") || !j.has("ac")) null else Css.color(j.optString("ac")).takeIf { it.alpha > 0f })
    }

    fun node(j: JSONObject): Node {
        val bgA = j.optJSONArray("bg")
        val bgs = if (bgA == null) emptyList() else (0 until bgA.length()).map { i ->
            val b = bgA.getJSONObject(i)
            when (b.optString("k")) {
                "c" -> Bg('c', Css.color(b.optString("c")), 0f, 0f, 0f, 0f, emptyList())
                "lin" -> Bg('l', Color.Transparent, f(b, "a", 180f), 0f, 0f, 0f, stops(b.optJSONArray("st")))
                else -> Bg('r', Color.Transparent, 0f, f(b, "cx", .5f), f(b, "cy", .5f), f(b, "r", 100f), stops(b.optJSONArray("st")))
            }
        }
        val rA = j.optJSONArray("r"); val r = if (rA != null) FloatArray(4) { rA.optDouble(it, 0.0).toFloat() } else null
        val bdA = j.optJSONArray("bd"); val bd = if (bdA != null) bdA.optDouble(0).toFloat() to Css.color(bdA.optString(1)) else null
        val shA = j.optJSONArray("sh")
        val sh = if (shA == null) emptyList() else (0 until shA.length()).map { i -> val s = shA.getJSONObject(i); Shadow(f(s, "x"), f(s, "y"), f(s, "b"), f(s, "s"), Css.color(s.optString("c")), s.optInt("i") == 1) }
        val a = j.optJSONObject("a")
        val act = if (a != null) Act(if (a.isNull("h")) null else a.optString("h"), if (a.isNull("id")) null else a.optString("id"), a.optString("tx"), a.optJSONObject("sheet")?.let { node(it) }) else null
        val sj = j.optJSONObject("s")
        val svg = if (sj != null) {
            val vb = sj.getJSONArray("vb"); val shp = sj.getJSONArray("sh")
            Svg(FloatArray(4) { vb.optDouble(it).toFloat() }, (0 until shp.length()).map { i ->
                val s = shp.getJSONObject(i); val m = s.optJSONArray("m")
                val fill = if (s.isNull("f")) null else Css.color(s.optString("f")).let { c -> c.copy(alpha = c.alpha * f(s, "fo", 1f)) }
                val stroke = if (s.isNull("s")) null else Css.color(s.optString("s")).let { c -> c.copy(alpha = c.alpha * f(s, "so", 1f)) }
                Shape(s.getString("d").let { d -> if (d.startsWith("M1.4 16.2V8a2.4 2.4 0 0 1 2.4-2.4h12.3")) "M7.5 3h9A3.5 3.5 0 0 1 20 6.5V16a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 16V6.5A3.5 3.5 0 0 1 7.5 3zM4 12h16M9 6.6h6M8 15h.01M16 15h.01M7 17.5v3M17 17.5v3" else d }, if (m != null) FloatArray(6) { m.optDouble(it).toFloat() } else null, fill, stroke, f(s, "sw"), f(s, "o", 1f), s.optString("cap"), s.optString("join"), s.optInt("eo") == 1, anims(s.optJSONArray("an")), s.optJSONArray("da")?.let { a -> FloatArray(a.length()) { a.optDouble(it).toFloat() }.takeIf { it.size >= 2 } }, s.optDouble("dsp", 0.0).toFloat())
            }, sj.optString("par").contains("slice"))
        } else null
        val t = j.optJSONObject("tx")
        val tx = if (t != null && t.has("t")) Tx(t.getString("t"), f(t, "fs", 14f), t.optInt("fw", 400), Css.color(t.optString("c")), f(t, "ls"), t.optInt("it") == 1, t.optInt("td") == 1, t.optInt("f", 1)) else null
        val cA = j.optJSONArray("ch")
        val ch = if (cA == null) emptyList() else (0 until cA.length()).map { node(cA.getJSONObject(it)) }
        return Node(
            j.optInt("id"), f(j, "x"), f(j, "y"), f(j, "w"), f(j, "h"), f(j, "o", 1f), j.optInt("fx") == 1, j.optInt("fb") == 1 || (j.optInt("fx") == 1 && f(j, "y") + f(j, "h") / 2f > 450f), r, bgs, bd, sh,
            j.optInt("cl") == 1, j.optJSONObject("hs")?.optDouble("cw")?.toFloat(), act, svg, j.optJSONObject("im")?.optString("u"),
            j.optJSONObject("bi")?.optString("u"), j.optString("cv").ifEmpty { null }, tx, ch, j.optString("eid").ifEmpty { null }, anims(j.optJSONArray("an")), j.optInt("ell") == 1, f(j, "rot"), f(j, "vs"),
            j.optJSONArray("bds")?.let { b -> (0 until b.length()).map { i -> val e = b.getJSONArray(i); e.optDouble(0).toFloat() to Css.color(e.optString(1)) } }
        )
    }
}

/** The hub orbit: every folder in its three looks, and each hub's category panel closed and open (see dom2spec.js). */
class Orbit(val n: Int, val nodes: List<Map<String, Node>>, val panels: List<Pair<Node, Node>?>, val tools: Pair<Node, Node>? = null, val hdrC: Node? = null) {
    /** each hub's name as its panel prints it (the spotlight takes the hub's own colour from it) */
    val names: List<String?> = panels.map { p -> p?.first?.let { r -> try { findEName(r) } catch (e: Exception) { null } } }
}
object HubColors { @Volatile var byName: Map<String, Long> = emptyMap() }
private fun findEName(r: Node): String? = findE(r, "obName")?.let { firstTxt(it) }
private fun firstTxt(n: Node): String? = n.tx?.t ?: n.ch.firstNotNullOfOrNull { firstTxt(it) }
private fun firstCol(n: Node): androidx.compose.ui.graphics.Color? = n.tx?.c ?: n.ch.firstNotNullOfOrNull { firstCol(it) }
object OrbitParser {
    fun parse(text: String): Orbit {
        val j = JSONObject(text); val n = j.getInt("N"); val na = j.getJSONArray("nodes"); val pa = j.getJSONArray("panels")
        val nodes = (0 until n).map { i -> val o = na.getJSONObject(i); mapOf("front" to SpecParser.node(o.getJSONObject("front")), "lab" to SpecParser.node(o.getJSONObject("lab")), "plain" to SpecParser.node(o.getJSONObject("plain"))) }
        val panels = (0 until n).map { i -> val o = pa.optJSONObject(i); if (o == null) null else SpecParser.node(o.getJSONObject("closed")) to SpecParser.node(o.getJSONObject("open")) }
        // the web adds an "Open hub" link beside the category count at run time; it is not in the compiled panel, so it is added here and opens the hub's own screen
        panels.forEach { pr -> pr?.let { listOf(it.first, it.second).forEach { root -> addOpenHub(root) } } }
        val to = j.optJSONObject("tools")
        val tools = if (to == null || !to.has("closed") || to.isNull("closed")) null else SpecParser.node(to.getJSONObject("closed")) to SpecParser.node(to.getJSONObject("open"))
        val hc = j.optJSONObject("hdrC")?.let { try { SpecParser.node(it) } catch (e: Exception) { null } }
        return Orbit(n, nodes, panels, tools, hc)
    }
}

private fun findE(n: Node, e: String): Node? = if (n.eid == e) n else n.ch.firstNotNullOfOrNull { findE(it, e) }
private fun addOpenHub(root: Node) {
    try {
        val nameNode = findE(root, "obName") ?: return
        val name = firstTxt(nameNode) ?: return
        val cnt = findE(root, "obCount") ?: return
        val nc = firstCol(nameNode) ?: androidx.compose.ui.graphics.Color.White
        fun rgba(a: Float) = "rgba(${(nc.red * 255).toInt()},${(nc.green * 255).toInt()},${(nc.blue * 255).toInt()},$a)"
        val tc = firstTxt(cnt) ?: ""
        val ob = findE(root, "obOpen"); val x = (ob?.x ?: 352f) - 8f - 70f; val py = (ob?.let { it.y + it.h / 2f } ?: (nameNode.y + 22f)) - 10.5f   // centred on the pointer button, just left of it
        val hid = 900000 + name.hashCode().and(0xffff)
        val label = JSONObject().put("id", hid + 1).put("x", x + 10f).put("y", py + 2.5f).put("w", 52).put("h", 15)
            .put("tx", JSONObject().put("t", "Open hub").put("fs", 11).put("fw", 600).put("c", rgba(1f)).put("ls", 0))
        val j = JSONObject().put("id", hid).put("x", x).put("y", py).put("w", 70).put("h", 21)
            .put("r", JSONArray().put(11).put(11).put(11).put(11))
            .put("bg", JSONArray().put(JSONObject().put("k", "c").put("c", rgba(.14f))))
            .put("bd", JSONArray().put(1).put(rgba(.4f)))
            .put("a", JSONObject().put("h", JSONObject.NULL).put("id", "openhub").put("tx", "hub:" + name))
            .put("ch", JSONArray().put(label))
        (cnt.ch as? MutableList<Node>)?.add(SpecParser.node(j))
    } catch (e: Exception) { }
}


/** The category title pill: the stray progress line (a web timer with nothing to time here) goes, and the pill grows to hold a subtitle that wraps. */
fun fixCap(sp: Spec?): Spec? {
    val root = sp?.root ?: return sp
    fun thin(n: Node) = n.h <= 6.5f && n.w >= 150f && n.tx == null && n.ch.all { it.h <= 6.5f && it.tx == null }
    fun hasBig(n: Node): Boolean = (n.tx != null && n.tx.fs >= 20f) || n.ch.any { hasBig(it) }
    fun hasThin(n: Node): Boolean = n.ch.any { thin(it) || hasThin(it) }
    fun lowest(n: Node): Float = if (n.tx != null) n.y + n.h else n.ch.maxOfOrNull { lowest(it) } ?: 0f
    fun find(n: Node): Node? = if (n.y in 60f..260f && n.w in 330f..400f && n.h in 48f..130f && n.r != null && n.bg.isNotEmpty() && hasBig(n) && hasThin(n)) n else n.ch.firstNotNullOfOrNull { find(it) }
    val pill = find(root) ?: return sp
    fun strip(n: Node) { n.ch = n.ch.filter { !thin(it) }; n.ch.forEach { strip(it) } }
    strip(pill)
    val need = lowest(pill) + 14f - (pill.y + pill.h)
    if (need <= 0f) return sp
    val bottom = pill.y + pill.h
    fun shift(n: Node) { n.y += need; n.ch.forEach { shift(it) } }
    fun below(n: Node): Boolean {
        if (n === pill) return true
        var idx = -1; for ((i, c) in n.ch.withIndex()) if (below(c)) { idx = i; break }
        if (idx < 0) return false
        n.ch.forEachIndexed { i, c -> if (i != idx && c.y >= bottom - 1f && !c.fixed) shift(c) }
        n.h += need; return true
    }
    below(root); pill.h += need
    return Spec(sp.w, sp.vh, sp.h + need, sp.bg, sp.root, sp.tkY, sp.tkH, sp.ac)
}

/** reveal-on-scroll sections were captured half-faded (CnB: "super faint"): a container carrying text that is under 90% opaque is made solid */
fun unfade(sp: Spec?): Spec? {
    fun hasTx(n: Node): Boolean = n.tx != null || n.ch.any { hasTx(it) }
    fun walk(n: Node) { if (n.o <= 0.9f && (n.o > 0.04f || n.an.isNotEmpty()) && n.h > 12f && !n.fixed && hasTx(n)) n.o = 1f; n.ch.forEach { walk(it) }; n.act?.sheet?.let { walk(it) } }
    sp?.root?.let { walk(it) }; return sp
}
