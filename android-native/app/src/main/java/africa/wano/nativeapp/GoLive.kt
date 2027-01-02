package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.*

/* ---------------------------------------------------------------------------------------------------------------------------------------------
 * The Go screen's own logic, ported line for line from the web (pipeline/wire/vibe/go_home.js): the fares, the greeting, the live rider count, and
 * the To/From fields that search WANO's own locality index (home/geo/names.json: districts, villages, parishes, sub-counties) plus the backend's
 * named places (/v1/geo/places). The look is not redrawn: it is the compiled web screen, and this file only edits the compiled tree.
 * ------------------------------------------------------------------------------------------------------------------------------------------- */

internal class GeoE(val n: String, val la: Double, val lo: Double, val d: String = "", val k: Int = 0, val t: String = "", val dist: Boolean = false, val ap: Boolean = false, val pl: Boolean = false, val lab: String = "") {
    val nn = Geo.nz(n); val dn by lazy { Geo.nz(d) }
    var s = 9; var dk = 0.0
}

internal object Geo {
    @Volatile var idx: List<GeoE>? = null
    private var loading = false
    private val FALL = listOf(Triple("Kampala", 0.3476, 32.5825), Triple("Gayaza", 0.1583, 32.506), Triple("Entebbe", 0.0512, 32.4637), Triple("Mukono", 0.3533, 32.7553), Triple("Ntinda", 0.3536, 32.6125), Triple("Wandegeya", 0.3345, 32.5714))
    private val acc = Regex("[\\u0300-\\u036f]"); private val pun = Regex("[\\u2019'`.,]"); private val sp = Regex("\\s+")
    fun nz(t: String?): String {
        val x = t ?: return ""
        var plain = true; for (ch in x) if (ch.code > 127 || ch in 'A'..'Z' || ch == '\'' || ch == '.' || ch == ',' || ch == '`' || ch == '\u2019') { plain = false; break }
        val base = if (plain) x else java.text.Normalizer.normalize(x.lowercase(), java.text.Normalizer.Form.NFD)
        val sb = StringBuilder(base.length); var sp = true
        for (ch in base) { if (ch.code in 0x300..0x36f || ch == '\'' || ch == '.' || ch == ',' || ch == '`' || ch == '\u2019') continue
            if (ch.isWhitespace()) { if (!sp) { sb.append(' '); sp = true } } else { sb.append(ch.lowercaseChar()); sp = false } }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') sb.setLength(sb.length - 1)
        return sb.toString()
    }
    fun hav(a: Double, b: Double, c: Double, d: Double): Double { val p = PI / 180; val x = (c - a) * p; val y = (d - b) * p; val h = sin(x / 2) * sin(x / 2) + cos(a * p) * cos(c * p) * sin(y / 2) * sin(y / 2); return 2 * 6371 * asin(sqrt(h)) }
    fun road(a: Double, b: Double, c: Double, d: Double) = hav(a, b, c, d) * 1.35
    private fun dn(t0: String): String { var t = t0; if (t.length > 3 && t == t.uppercase()) t = Regex("(^|[\\s-])([a-z])").replace(t.lowercase()) { it.groupValues[1] + it.groupValues[2].uppercase() }
        return Regex("\\b(Ii|Iii|Iv|Vi)\\b").replace(t) { it.value.uppercase() } }

    /** names.json from the site, kept on the phone after the first download so the next opening needs no network. */
    suspend fun load(ctx: android.content.Context) {
        if (idx != null || loading) return
        loading = true
        withContext(Dispatchers.IO) {
            val f = java.io.File(ctx.filesDir, "geo-names.json")
            fun fetch(): Boolean = try {
                val c = java.net.URL("${Cfg.SITE}/home/geo/names.json").openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 40000; c.setRequestProperty("user-agent", Cfg.UA)
                if (c.responseCode == 200) { val tmp = java.io.File(f.path + ".tmp"); c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o, 64 * 1024) } }; tmp.renameTo(f) } else false
            } catch (e: Exception) { false }
            // the copy on the phone opens at once; the network only refreshes it for next time (or fills it the very first time)
            val had = f.exists() && f.length() > 1000
            if (!had) fetch()
            var out: ArrayList<GeoE>? = try { if (f.exists()) parse(f) else null } catch (e: Exception) { null }
            val usedFall = out == null || out.isEmpty()
            if (out == null || out.isEmpty()) { out = ArrayList(); FALL.forEach { out.add(GeoE(it.first, it.second, it.third, d = if (it.first == "Kampala") "" else "Kampala")) } }
            idx = out
            android.util.Log.i("WANO", "geo names=" + out.size + " fallback=" + usedFall)
            loading = false
            if (had) fetch()
            else if (usedFall) { for (k in 1..6) { kotlinx.coroutines.delay(4000L * k); if (fetch()) { try { idx = parse(f) } catch (e: Exception) { }; break } } }   // a first download that failed is retried, not given up on for the whole session
        }
        loading = false
    }

    /** Streams the file once instead of building a whole JSON tree: far less memory and time on a phone. */
    private fun parse(f: java.io.File): ArrayList<GeoE> {
        val out = ArrayList<GeoE>(80000)
        android.util.JsonReader(java.io.InputStreamReader(java.io.BufferedInputStream(f.inputStream(), 64 * 1024), Charsets.UTF_8)).use { r ->
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "d" -> { r.beginArray()
                        while (r.hasNext()) { r.beginArray()
                            val dnm = dn(r.nextString()); val la = r.nextDouble(); val lo = r.nextDouble(); out.add(GeoE(dnm, la, lo, dist = true))
                            if (r.hasNext() && r.peek() == android.util.JsonToken.BEGIN_ARRAY) { r.beginArray()
                                while (r.hasNext()) { r.beginArray(); val vn = dn(r.nextString()); val vla = r.nextDouble(); val vlo = r.nextDouble()
                                    val ap = if (r.hasNext() && r.peek() == android.util.JsonToken.NUMBER) r.nextInt() != 0 else false
                                    while (r.hasNext()) r.skipValue(); r.endArray(); out.add(GeoE(vn, vla, vlo, d = dnm, ap = ap)) }
                                r.endArray() }
                            while (r.hasNext()) r.skipValue(); r.endArray() }
                        r.endArray() }
                    "p" -> { r.beginArray()
                        while (r.hasNext()) { r.beginArray()
                            val nm = dn(r.nextString()); val k = r.nextInt(); val dd = if (r.peek() == android.util.JsonToken.STRING) dn(r.nextString()) else { r.skipValue(); "" }
                            val la = r.nextDouble(); val lo = r.nextDouble()
                            val t = if (r.hasNext() && r.peek() == android.util.JsonToken.STRING) r.nextString().let { if (it == "null") "" else it } else { if (r.hasNext()) r.skipValue(); "" }
                            while (r.hasNext()) r.skipValue(); r.endArray(); out.add(GeoE(nm, la, lo, d = dd, k = k, t = t)) }
                        r.endArray() }
                    else -> r.skipValue()
                }
            }
            r.endObject()
        }
        return out
    }

    private fun edl(a: String, b: String, mx: Int): Int {
        val la = a.length; val lb = b.length; if (abs(la - lb) > mx) return mx + 1
        var p = IntArray(lb + 1) { it }
        for (i in 1..la) { val c = IntArray(lb + 1); c[0] = i; var best = i
            for (j in 1..lb) { val v = min(min(p[j] + 1, c[j - 1] + 1), p[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); c[j] = v; if (v < best) best = v }
            if (best > mx) return mx + 1; p = c }
        return p[lb]
    }

    @Synchronized fun search(q0: String, gla: Double, glo: Double): List<GeoE> {
        val q = nz(q0); val ix = idx; if (ix == null || q.length < 2) return emptyList()
        val out = ArrayList<GeoE>(); val tk = q.split(" ")
        for (e in ix) {
            val n = e.nn; val k = n.indexOf(q); var s = 9
            if (k >= 0) s = if (n == q) 0 else if (k == 0) 1 else if (n.indexOf(" $q") > -1) 2 else 3
            else if (tk.size > 1) { val h = n + " " + e.dn; var ok = true; for (t in tk) if (h.indexOf(t) < 0) { ok = false; break }; if (ok && n.indexOf(tk[0]) >= 0) s = 3 }
            if (s == 9) continue; if (s == 3 && out.size > 400) continue
            e.s = s; e.dk = hav(gla, glo, e.la, e.lo); out.add(e)
        }
        if (out.size < 5 && q.length >= 4) { val mx = if (q.length >= 8) 2 else 1
            for (e in ix) { val n2 = e.nn; if (n2.isEmpty() || n2[0] != q[0] || abs(n2.length - q.length) > mx) continue
                val dd = edl(q, if (n2.length > q.length + 1) n2.substring(0, q.length + 1) else n2, mx); if (dd <= mx) { e.s = 4 + dd; e.dk = hav(gla, glo, e.la, e.lo); out.add(e) } } }
        out.sortWith(Comparator { a, b ->
            val c1 = (if (a.s <= 2) 0 else a.s) - (if (b.s <= 2) 0 else b.s); if (c1 != 0) return@Comparator c1
            val c2 = (if (a.dk < 40) 0 else 1) - (if (b.dk < 40) 0 else 1); if (c2 != 0) return@Comparator c2
            val c3 = a.s - b.s; if (c3 != 0) return@Comparator c3
            val c4 = (if (a.dist) 0 else if (a.k != 0 || a.t.isNotEmpty()) 1 else 2) - (if (b.dist) 0 else if (b.k != 0 || b.t.isNotEmpty()) 1 else 2); if (c4 != 0) return@Comparator c4
            val c5 = (if (a.ap) 1 else 0) - (if (b.ap) 1 else 0); if (c5 != 0) return@Comparator c5
            a.dk.compareTo(b.dk) })
        val seen = HashSet<String>(); val r = ArrayList<GeoE>()
        for (e in out) { if (r.size >= 80) break; val key = e.n.lowercase() + "|" + e.d + "|" + e.k + "|" + (e.la * 500).roundToInt() + "|" + (e.lo * 500).roundToInt(); if (seen.add(key)) r.add(e) }
        return mix(r, 8)
    }

    /** 0 district, 1 parish, 2 sub-county or town council, 3 village, 4 named place */
    fun typ(e: GeoE): Int = if (e.pl) 4 else if (e.dist) 0 else if (e.k == 2) 2 else if (e.k == 1) 1 else 3
    /** The list is already ranked by wording and nearness. Keep that order, but never let one kind crowd out the rest: the best match of each kind that has one gets a seat first, the remaining seats go in rank order. */
    fun mix(ranked: List<GeoE>, n: Int): List<GeoE> {
        if (ranked.size <= n) return ranked
        val pick = LinkedHashSet<GeoE>(); val seenT = HashSet<Int>()
        for (e in ranked) { if (pick.size >= 5) break; if ((e.s <= 3 || e.pl) && seenT.add(typ(e))) pick.add(e) }
        for (e in ranked) { if (pick.size >= n) break; pick.add(e) }
        return ranked.filter { it in pick }
    }

    /** the second line is only where it is (the district); what KIND of result it is shows as a small coloured dot, never as words like Village or Place */
    fun kind(e: GeoE): String = if (e.dist) "" else e.d
    fun dotOf(e: GeoE): Long = if (e.pl) 0xFFF27D6B else if (e.dist) 0xFFE0A93B else if (e.k == 0) 0xFF2FB59A else 0xFF8A94A0

    /** The backend's own named places (landmarks, stages, buildings). */
    /** null = the server could not be reached or took too long (never the same as "no such place"); a list, possibly empty, is the server's real answer. The place search scans the server's latitude bands and can take several seconds, so it gets a long read window. */
    suspend fun server(q: String, la: Double, lo: Double): List<GeoE>? {
        val body = Api.get("/v1/geo/places?q=" + java.net.URLEncoder.encode(q.trim(), "UTF-8") + "&lat=$la&lng=$lo", 30_000, 25_000) ?: return null
        return try { val a = JSONObject(body).optJSONArray("places") ?: return emptyList(); (0 until a.length()).map { val p = a.getJSONObject(it); GeoE(p.optString("name"), p.optDouble("lat"), p.optDouble("lng"), d = p.optString("area", ""), pl = true, lab = p.optString("label", "")) } } catch (e: Exception) { emptyList() }
    }

    private fun title(t: String) = Regex("(^|\\s)([a-z])").replace(t) { it.groupValues[1] + it.groupValues[2].uppercase() }
    /** "shell kawempe": the place is not known yet but its area is, so offer the name at the area (approximate). The web's areaGuess. */
    fun areaGuess(q: String, la: Double, lo: Double): GeoE? {
        val tk = nz(q).split(' '); if (tk.size < 2) return null
        val raw = q.trim().split(Regex("\\s+"))
        for (c in tk.size - 1 downTo 1) {
            val ar = tk.drop(c).joinToString(" "); val pre = raw.take(c).joinToString(" ")
            val h = search(ar, la, lo).firstOrNull { nz(it.n) == ar }
            if (h != null && pre.length >= 2) return GeoE(title(pre), h.la, h.lo, d = h.n + (if (h.d.isNotEmpty()) ", " + h.d else ""), pl = true, lab = "Place", ap = true)
        }
        return null
    }
    /** Named places of the server within 6 km of the guessed area (web srvNear): same indexed endpoint, same cache headers. */
    suspend fun near(g: GeoE, areaName: String, la: Double, lo: Double): List<GeoE> {
        val body = Api.get("/v1/geo/places?q=" + java.net.URLEncoder.encode(g.n, "UTF-8") + "&lat=${g.la}&lng=${g.lo}", 30_000, 25_000) ?: return emptyList()
        return try { val a = JSONObject(body).optJSONArray("places") ?: return emptyList()
            (0 until a.length()).map { a.getJSONObject(it) }.filter { !it.has("km") || it.isNull("km") || it.optDouble("km") <= 6 }.take(5).map { p ->
                GeoE(p.optString("name"), p.optDouble("lat"), p.optDouble("lng"), d = (if (!p.isNull("km") && p.has("km")) p.optString("km") + " km from " else "near ") + areaName.substringBefore(","), pl = true, lab = p.optString("label", "")) }
        } catch (e: Exception) { emptyList() }
    }

    private val sentMiss = HashSet<String>()
    /** Silent note of a wording the map did not know, once per wording: the same POST the web sends so the place gets added. */
    suspend fun miss(q: String, la: Double, lo: Double, area: String) {
        val k = nz(q); if (k.length < 4 || !sentMiss.add(k)) return
        withContext(Dispatchers.IO) { try {
            val c = java.net.URL(Cfg.API + "/v1/geo/miss").openConnection() as java.net.HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 4000; c.readTimeout = 4000; c.setRequestProperty("content-type", "application/json"); c.setRequestProperty("user-agent", Cfg.UA)
            c.outputStream.use { it.write(JSONObject().put("q", q.trim().take(60)).put("lat", la).put("lng", lo).put("area", area).toString().toByteArray()) }; c.responseCode
        } catch (e: Exception) { } }
    }
}

/** Everything the Go screen keeps while it is open. */
internal class GoLive(val greetName: String?) {
    var mode by mutableIntStateOf(0)            // 0 GoBoda, 1 GoCab, 2 GoHitch
    var km by mutableFloatStateOf(7f)
    var switcher by mutableStateOf(false)
    var mapSvg: Svg? = null                     // the little map with its animations; the page keeps only the still parts, the screen draws the moving ones on top
    var barX by mutableFloatStateOf(0f)         // the 'More ways to move' row, swiped sideways
    var cls by mutableIntStateOf(0)             // Pearl, Rwenzori, Nile
    var hv by mutableIntStateOf(0)              // Hitch: 0 motobike, 1 car
    var bk by mutableIntStateOf(0)              // GoBoda: 0 boda, 1 GoTuk, 2 GoRick
    var dialP by mutableFloatStateOf(0f)        // the vehicle dial's position (fractional while it turns)
    var topTick by mutableIntStateOf(0)
    companion object { @Volatile var wantMode = -1; const val DIAL_X = 66f; val EMG_URLS = listOf("gotow", "gomed", "goassistroad", "gofire", "gobus", "goboda", "gocab", "gohitch", "goerrands", "gorelay", "gorunners", "goheavy", "gofreight", "gocharter").map { "asset:goico/$it" }; val DIAL_URLS = listOf("cabpearl", "cabrwenzori", "cabexecutive", "hitchbike", "hitchcar", "goboda", "gotuk", "gorick").map { "asset:goico/$it" } }
    fun dialSel(): Int = if (mode == 1) cls else if (mode == 0) bk else hv
    fun dialN(): Int = if (mode == 1 || mode == 0) 3 else 2
    fun dialStep(by: Int) { val n = dialN(); val v = ((dialSel() + by) % n + n) % n; if (mode == 1) cls = v else if (mode == 0) bk = v else hv = v }
    var fares by mutableStateOf(Fares.DEFAULT)
    var riders by mutableIntStateOf(6)
    var fromTxt by mutableStateOf("My location"); var toTxt by mutableStateOf("")
    var focus by mutableIntStateOf(0)           // 1 From, 2 To
    var sug by mutableStateOf<List<GeoE>>(emptyList())
    var dlNote by mutableStateOf<String?>(null)
    var gpsName by mutableStateOf("My location"); var gpsLa = 0.3476; var gpsLo = 32.5825
    var hereName = "My location"; var hereLa = 0.3476; var hereLo = 32.5825; var hereManual = false
    var resume: org.json.JSONObject? = null
    var dest by mutableStateOf<GeoE?>(null)
    var placeholder by mutableStateOf("Type a village, stage or place")
    var mapOpen by mutableStateOf(false)
    var wantTo by mutableIntStateOf(0)
    val url: String get() = Cfg.SITE + "/go/Go/go-sheet.html?m=" + listOf("boda", "cab", "hitch")[mode]

    fun distKm(): Float = dest?.let { Geo.road(hereLa, hereLo, it.la, it.lo).toFloat() } ?: 0f
    fun fit() { val d = distKm(); if (d > .4f) km = (Math.round(d * 2f) / 2f).coerceIn(.5f, 25f) }
    fun pickTo(e: GeoE) { dest = e; toTxt = e.n; sug = emptyList(); dlNote = null; focus = 0; fit(); mapOpen = true }
    fun pickFrom(e: GeoE?) { if (e == null) { hereName = gpsName; hereLa = gpsLa; hereLo = gpsLo; hereManual = false; fromTxt = gpsName } else { hereName = e.n; hereLa = e.la; hereLo = e.lo; hereManual = true; fromTxt = e.n }; sug = emptyList(); dlNote = null; focus = 0; if (dest != null) fit() }
    fun setHere(name: String, la: Double, lo: Double) { gpsName = name; gpsLa = la; gpsLo = lo; if (!hereManual) { hereName = name; hereLa = la; hereLo = lo; fromTxt = name } }

    fun kmTxt() = if (km % 1f != 0f) "%.1f".format(km) + " km" else km.toInt().toString() + " km"
    private fun rnd(x: Float, s: Float) = Math.floor((x / s + .5f).toDouble()).toFloat() * s
    private fun fmt(n: Float) = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(n.toLong())
    fun fare(): String = fareAt(km, 0)
    /** the same fare the web's fareFor gives for a trip of d km (the map sheet uses the true distance, not the slider's half-km step) */
    fun fareAt(d: Float, tip: Int): String {
        val f = fares
        if (mode == 2) { val b = f.of(if (hv == 1) 1 else 0, d); return fmt(rnd(b * .4f, 100f)) + "–" + fmt(rnd(b * .6f, 100f)) }
        val m = floatArrayOf(1f, 1.5f, 1.75f)
        return fmt(rnd(if (mode == 0) f.bike(bk, d) else f.of(1, d) * m[cls], 100f) + tip)
    }
    fun mc(): Long = mcOf()
    fun note(): String {
        val CLN = listOf("Pearl", "Rwenzori", "Executive"); val CLD = listOf("sedan, 4 seats", "suv, 5 seats, rough roads", "7-seater, up to 7 riders")
        return when (mode) { 0 -> listOf("GoBoda", "GoTuk (up to 3 riders)", "GoRick (light cargo)")[bk.coerceIn(0, 2)] + ", ${kmTxt().removeSuffix(" km")} km. Priced by distance, not guesswork."
            1 -> "GoCab ${CLN[cls]} (${CLD[cls]}), ${kmTxt().removeSuffix(" km")} km. Priced by distance, not guesswork."
            else -> "Hitch ${if (hv == 0) "motobike" else "car"} seat, ${kmTxt().removeSuffix(" km")} km. An estimate that moves with fuel and demand." }
    }
    fun greeting(): String { val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY); return (if (h < 12) "Good morning" else if (h < 17) "Good afternoon" else "Good evening") + (greetName?.let { ", $it" } ?: "") }

    /* ---- tree surgery: the compiled web screen, edited in place ---- */
    var dlH by mutableFloatStateOf(0f)

    private fun Node.cp(x: Float = this.x, y: Float = this.y, h: Float = this.h, w: Float = this.w, bg: List<Bg> = this.bg, bd: Pair<Float, Color>? = this.bd, tx: Tx? = this.tx, ch: List<Node> = this.ch, svg: Svg? = this.svg, r: FloatArray? = this.r, img: String? = this.img, eid: String? = this.eid, act: Act? = this.act) =
        Node(id, x, y, w, h, o, fixed, fromBottom, r, bg, bd, sh, clip, hs, act, svg, img, bgImg, cv, tx, ch, eid, an, ell, rot)
    private fun shiftY(n: Node, dy: Float): Node = n.cp(y = n.y + dy, ch = n.ch.map { shiftY(it, dy) })
    private fun shiftX(n: Node, dx: Float): Node = n.cp(x = n.x + dx, ch = n.ch.map { shiftX(it, dx) })
    private fun reflow(n: Node, at: Float, dy: Float): Node = if (n.fixed) n else if (n.y >= at) shiftY(n, dy) else if (n.y + n.h > at) n.cp(h = n.h + dy, ch = n.ch.map { reflow(it, at, dy) }) else n
    private fun hasPicNear(n: Node, t: Node): Boolean = (n.img?.startsWith("asset:goico/") == true && Math.abs(n.y + n.h / 2f - (t.y + t.h / 2f)) < 24f && n.x + n.w > t.x - 80f && n.x < t.x) || n.ch.any { hasPicNear(it, t) }
    private fun firstTx(n: Node): Node? = if (n.tx != null) n else n.ch.firstNotNullOfOrNull { firstTx(it) }
    private fun txNodes(n: Node, out: MutableList<Node>) { if (n.tx != null) out.add(n); n.ch.forEach { txNodes(it, out) } }

    private fun allTx(n: Node): String { val l = ArrayList<Node>(); txNodes(n, l); return l.joinToString("|") { it.tx!!.t }.lowercase() }
    private fun isEmgGrid(n: Node): Boolean { val s = allTx(n); return n.act == null && s.contains("gomed") && s.contains("gotow") && s.contains("goassist") && s.contains("gofire") && n.ch.none { val z = allTx(it); z.contains("gomed") && z.contains("gotow") && z.contains("goassist") && z.contains("gofire") } && n.w > 200f }
    private fun findChipRow(n: Node): Node? { if (n.ch.size == 3 && n.ch.map { allTx(it) } == listOf("tow", "roadside help", "medical")) return n; for (c in n.ch) findChipRow(c)?.let { return it }; return null }
    private fun swapNode(n: Node, id: Int, r: Node): Node = if (n.id == id) r else n.cp(ch = n.ch.map { swapNode(it, id, r) })
    /** four icon buttons in ONE glass strip (tow, ambulance, roadside assist, fire): the same family as the GoBoda/GoCab/GoHitch strip */
    private fun emgBuild(n: Node, th0: Float, ref: Tx?): Node {
        val ink = firstTx(n)?.tx?.c ?: Color.White
        val fs = (ref?.fs ?: 15f).coerceAtMost(15f); val fw = ref?.fw ?: 500; val fls = ref?.ls ?: 0f
        val names = listOf("GoTow", "GoMed", "GoAssist", "GoFire"); val arts = listOf("gotow", "gomed", "goassistroad", "gofire")
        val hrefs = listOf("../GoEmergency/GE-005-x.html", "../GoEmergency/GE-076-x.html", "../GoEmergency/GE-016-x.html", "../GoEmergency/GE-003-x.html?m=fire")
        val titleH = 30f; val th = th0 + titleH
        val pad = 8f; val tw = (n.w - pad * 2) / 4f
        val tints = listOf(Color(0xFFFFB020), Color(0xFFFF4D5E), Color(0xFFFF8A3D), Color(0xFFFF3B30))
        val items = (0..3).map { k ->
            val x0 = n.x + pad + k * tw; val a = Act(hrefs[k], null, names[k]); val tc = tints[k]
            val glow = Node(930200 + k, x0 + (tw - 62f) / 2f, n.y + titleH + 7f, 62f, 62f, 1f, false, false, floatArrayOf(31f, 31f, 31f, 31f), listOf(Bg('c', Color(0xFF3A2321), 1f, 0f, 0f, 0f, emptyList())), Pair(1f, tc.copy(alpha = .55f)), emptyList(), false, null, a, null, null, null, null, null, emptyList(), null)
            val pic = imgNode(930000 + k * 3, x0 + (tw - 48f) / 2f, n.y + titleH + 14f, 48f, 48f, 1f, "asset:goico/" + arts[k]).cp(act = a)
            val est = names[k].length * fs * .56f   // label centred under its own vehicle
            val lab = txtNode(930001 + k * 3, x0 + (tw - est) / 2f, n.y + titleH + 72f, est + 6f, 18f, Tx(names[k], fs, fw, ink, fls, false, false)).cp(act = a)
            Node(930002 + k * 3, x0 + 2f, n.y + titleH, tw - 4f, th0 - 6f, 1f, false, false, floatArrayOf(22f, 22f, 22f, 22f), listOf(Bg('c', Color(0xFF3A2321), 1f, 0f, 0f, 0f, emptyList())), Pair(1f, tc.copy(alpha = .38f)), emptyList(), false, null, a, null, null, null, null, null, listOf(glow, pic, lab), null)
        }
        val ttl = txtNode(930120, n.x + 18f, n.y + 8f, n.w - 36f, 20f, Tx("GoEmergency", fs + 1f, fw, ink, fls, false, false))
        return Node(930100, n.x, n.y, n.w, th, 1f, false, false, floatArrayOf(34f, 34f, 34f, 34f), listOf(Bg('c', Color(0xFF2B1B19), 1f, 0f, 0f, 0f, emptyList())), Pair(1.2f, Color(0xFF8A4036)), emptyList(), false, null, null, null, null, null, null, null, emptyList(), "goEmg")   // the frame only: the four vehicles are drawn natively over it (GoEmStrip)
    }
    private fun findEmg(n: Node): Node? { if (n.ch.size == 3 && n.ch.map { allTx(it) } == listOf("tow", "roadside help", "medical")) return n; if (isEmgGrid(n)) return n; for (c in n.ch) findEmg(c)?.let { return it }; return null }
    private fun findEmgCard(n: Node): Node? { for (c in n.ch) findEmgCard(c)?.let { return it }; return if (n.act != null && allTx(n).contains("breakdown, accident or medical")) n else null }
    private fun dropId(n: Node, id: Int): Node = n.cp(ch = n.ch.filter { it.id != id }.map { dropId(it, id) })
    private fun ctxToday(n: Node): Node {
        val cp = ctxCopy() ?: return n
        val lines = ArrayList<Node>(); txNodes(n, lines)
        if (lines.size < 3) return n
        val ttl = cp.title; val sub = cp.sub
        val subL = lines.subList(1, lines.size - 1)                      // the wrapped sentence under the title; the last line is the button
        val want = HashMap<Node, String>(); want[lines[0]] = ttl; want[lines.last()] = cp.cta
        var rest = sub
        for ((i, ln) in subL.withIndex()) {
            val cap = (ln.tx?.t?.length ?: 30) + 3
            if (i == subL.size - 1 || rest.length <= cap) { want[ln] = rest; rest = ""; continue }
            val cut = rest.lastIndexOf(' ', cap).let { if (it <= 0) cap else it }
            want[ln] = rest.substring(0, cut); rest = rest.substring(cut).trim()
        }
        var iconDone = false
        fun walk(m: Node): Node {
            if (m.tx != null) { val w = want[m]; return if (w != null) setTx(m, w) else m }
            if (!iconDone && m.svg != null && m.w <= 80f) { iconDone = true; return imgNode(m.id, m.x - 2f, m.y - 2f, m.w + 4f, m.h + 4f, 1f, "asset:goico/" + cp.art) }
            return m.cp(ch = m.ch.map { walk(it) })
        }
        return walk(n)
    }
    private fun setTx(n: Node, text: String): Node = if (n.tx != null) n.cp(tx = Tx(text, n.tx.fs, n.tx.fw, n.tx.c, n.tx.ls, n.tx.italic, n.tx.underline)) else n.cp(ch = n.ch.map { setTx(it, text) }.let { l -> l })
    private fun recolor(n: Node, ref: Node?): Node {
        if (ref == null) return n
        val tx = if (n.tx != null && ref.tx != null) Tx(n.tx.t, n.tx.fs, n.tx.fw, ref.tx.c, n.tx.ls, n.tx.italic, n.tx.underline) else n.tx
        return n.cp(bg = ref.bg, bd = ref.bd, tx = tx, svg = if (n.svg != null && ref.svg != null) ref.svg else n.svg, ch = n.ch.mapIndexed { i, c -> recolor(c, ref.ch.getOrNull(i)) })
    }
    private fun rect(id: Int, x: Float, y: Float, w: Float, h: Float, c: Color) = Node(id, x, y, w, h, 1f, false, false, floatArrayOf(h / 2, h / 2, h / 2, h / 2), listOf(Bg('c', c, 1f, 0f, 0f, 0f, emptyList())), null, emptyList(), false, null, null, null, null, null, null, null, emptyList(), null)

    private fun width(tm: TextMeasurer, t: Tx, s: String, px: Float): Float = tm.measure(androidx.compose.ui.text.AnnotatedString(s), TextStyle(fontFamily = Figtree, fontSize = (t.fs / px).sp, fontWeight = FontWeight(t.fw.coerceIn(100, 900)), letterSpacing = (t.ls / px).sp), softWrap = false, maxLines = 1).size.width.toFloat()

    private fun imgNode(id: Int, x: Float, y: Float, w: Float, h: Float, a: Float, u: String) = Node(id, x, y, w, h, a, false, false, null, emptyList(), null, emptyList(), false, null, null, null, u, null, null, null, emptyList(), null)
    private fun txtNode(id: Int, x: Float, y: Float, w: Float, h: Float, t: Tx) = Node(id, x, y, w, h, 1f, false, false, null, emptyList(), null, emptyList(), false, null, null, null, null, null, null, t, emptyList(), null)
    /** One vehicle at a time on a dial: the chosen one big and centred, its neighbours small and faded either side. */
    private fun dialNode(g: Node, tm: TextMeasurer, px: Float, light: Boolean): Node {
        val cab = mode == 1
        val boda = mode == 0
        val slugs = if (cab) listOf("cabpearl", "cabrwenzori", "cabexecutive") else if (boda) listOf("goboda", "gotuk", "gorick") else listOf("hitchbike", "hitchcar")
        val names = if (cab) listOf("Pearl", "Rwenzori", "Executive") else if (boda) listOf("Boda", "GoTuk · up to 3", "GoRick · cargo") else listOf("On a motobike", "In a car")
        val asp = floatArrayOf(512f / 405f, 640f / 596f, 640f / 371f)
        val n = slugs.size; val pos = dialP; val mcol = Color(mcOf()); val ink = if (light) Color(0xFF1B2420) else Color(0xFFF2F7F4)
        val boxH = g.h + DIAL_X; val imgH = 74f; val cx = g.x + g.w / 2f
        val kids = ArrayList<Node>(); var id = 920000
        for (i in 0 until n) {
            val rel = i - pos; val ar = Math.abs(rel); if (ar > 1.3f) continue
            val sc = 1f - .42f * minOf(ar, 1f); val al = (1f - .72f * minOf(ar, 1f)).coerceIn(0f, 1f)
            val ar0 = if (cab) 2.6f else if (boda) asp[i] else if (i == 0) 1.06f else 1.65f; val w = minOf(56f * ar0, 128f) * sc; val h = w / ar0
            kids.add(imgNode(id++, cx + rel * 118f - w / 2f, g.y + 4f + (imgH - h) / 2f + 3f, w, h, al, "asset:goico/" + slugs[i]))
        }
        val nm = names[dialSel().coerceIn(0, n - 1)]; val tx = Tx(nm, 15f, 700, ink, 0f, false, false)
        kids.add(txtNode(id++, cx - width(tm, tx, nm, px) / 2f, g.y + imgH + 8f, width(tm, tx, nm, px) + 2f, 20f, tx))
        for (i in 0 until n) kids.add(rect(id++, cx + (i - (n - 1) / 2f) * 12f - 3f, g.y + imgH + 34f, 6f, 6f, if (i == dialSel()) mcol else ink.copy(alpha = .25f)))
        val chev = Tx("‹", 26f, 600, mcol, 0f, false, false); val chev2 = Tx("›", 26f, 600, mcol, 0f, false, false)
        kids.add(txtNode(id++, g.x + 6f, g.y + 18f, 18f, 30f, chev)); kids.add(txtNode(id++, g.x + g.w - 22f, g.y + 18f, 18f, 30f, chev2))
        return g.cp(h = boxH, bg = emptyList(), bd = null, ch = kids)
    }

    /** The vehicle row for the open tab. GoBoda borrows whichever of the two compiled rows is there, so its three bikes get the same dial. */
    fun rowFor(root: Node): Node? = when (mode) { 1 -> findEid(root, "ghCls"); 2 -> findEid(root, "ghHv"); else -> (findEid(root, "ghCls")?.takeIf { it.h > 0f } ?: findEid(root, "ghHv")) }
    var mapRect: FloatArray? = null
    private fun mapNode(root: Node): Node? { val fy = findEid(root, "ghFrom")?.y ?: findEid(root, "ghTo")?.y ?: return null; var o: Node? = null
        fun w(n: Node) { if (o == null && n.svg != null && n.w in 300f..380f && n.h in 60f..120f && n.y < fy && n.y + n.h > fy - 34f) o = n; n.ch.forEach { w(it) } }; w(root); return o }
    fun view(sp: Spec, tm: TextMeasurer, px: Float, light: Boolean): Spec {
        var root = sp.root; val sp0 = root
        mapNode(root)?.let { m -> mapRect = floatArrayOf(m.x, m.y, m.w, m.h); root = dropId(root, m.id) }
        val to = findEid(root, "ghTo")
        var extra = 0f
        if (to != null && dlH > 0f) { extra = dlH + 7f; root = reflow(root, to.y + to.h, extra) }
        var emgDelta = 0f
        findEmg(root)?.let { r0 ->
            val card = findEmgCard(root)   // the red row card above the strip is redundant: the strip itself carries the GoEmergency name
            if (card != null && card.y < r0.y) { val dy = -(r0.y - card.y); root = reflow(root, r0.y - .5f, dy); emgDelta += dy; root = dropId(root, card.id) }
            val r1 = findEmg(root) ?: r0
            val ref = run { val l = mutableListOf<Node>(); txNodes(root, l); l.firstOrNull { it.tx?.t == "GoBoda" }?.tx }; val nr = emgBuild(r1, 92f, ref); root = reflow(root, r1.y + r1.h, nr.h - r1.h); emgDelta += nr.h - r1.h; root = swapNode(root, r1.id, nr)
        }
        var row0 = rowFor(root)?.takeIf { it.h > 0f }
        if (row0 != null) root = reflow(root, row0.y + row0.h, DIAL_X)
        else if (mode == 0) { // the compiled page holds no vehicle row for GoBoda: the three bikes get one made here, under the tabs
            txAt(root, "GoBoda")?.let { t -> val y = t.y + t.h / 2f + 28f
                val g = imgNode(919999, 34f, y, 344f, 50f, 1f, "").cp(img = null, eid = "ghCls")
                root = reflow(root, y - 4f, 50f + DIAL_X); root = root.cp(ch = root.ch + g); row0 = g }
        }
        // each tab's own picture, where the compiled page left the space empty
        for ((i, nm) in listOf("GoBoda", "GoCab", "GoHitch").withIndex()) txAt(root, nm)?.let { t ->
            if (!hasPicNear(root, t)) root = root.cp(ch = root.ch + imgNode(919990 + i, t.x - 50f, t.y + t.h / 2f - 15f, 44f, 30f, if (i == mode) 1f else .75f, "asset:goico/" + listOf("goboda", "gocab", "gohitch")[i]))
        }
        txAt(root, "GoBoda")?.let { t ->   // the three compiled tab pills are replaced by ONE native wrapper (same GlidePill as the map screen); a marker node holds its place
            val cy = t.y + t.h / 2f
            root = stripBand(root, cy - 27f, cy + 27f)
            root = root.cp(ch = root.ch + imgNode(919998, 34f, cy - 23f, 344f, 46f, 1f, "").cp(img = null, eid = "ghTabs"))
        }
        root = dropEid(root, "ghLive")   // "6 riders near you" was a random number, not data: removed until a real count exists
        val trackCol = Color(0xFF3B3B3B)
        val tmplOn = HashMap<String, Node>(); val tmplOff = HashMap<String, Node>()
        for (e in listOf("ghCls", "ghHv")) findEid(root, e)?.let { g -> g.ch.getOrNull(0)?.let { tmplOn[e] = it }; g.ch.getOrNull(1)?.let { tmplOff[e] = it } }
        fun mod(n: Node): Node {
            var k = n
            if (n.tx?.t == "Nile") return setTx(n, "Executive")
            n.svg?.let { sv -> if (sv.vb.size >= 4 && sv.vb[2] == 360f && sv.vb[3] == 96f && sv.shapes.any { it.an.isNotEmpty() || it.dsp != 0f }) { mapSvg = sv; return n.cp(svg = Svg(sv.vb, sv.shapes.filter { it.an.isEmpty() && it.dsp == 0f }, sv.slice)) } }
            when (n.eid) {
                "ghHi" -> return setTx(n, greeting())
                "ghRiders" -> return setTx(n, (if (mode == 1) max(2, riders - 2) else riders).toString())
                "ghKm" -> return setTx(n, kmTxt())
                "ghNote" -> {
                    val lines = ArrayList<Node>(); txNodes(n, lines); val t0 = lines.firstOrNull()?.tx ?: return n
                    val words = note().split(" "); val out = ArrayList<String>(); var cur = ""
                    for (w in words) { val tryS = if (cur.isEmpty()) w else "$cur $w"; if (cur.isNotEmpty() && width(tm, t0, tryS, px) > n.w + 1f) { out.add(cur); cur = w } else cur = tryS }
                    if (cur.isNotEmpty()) out.add(cur)
                    var i = 0
                    fun rep(m: Node): Node = if (m.tx != null) { val s = out.getOrElse(i++) { "" }; m.cp(tx = Tx(s, m.tx.fs, m.tx.fw, m.tx.c, m.tx.ls, m.tx.italic, m.tx.underline)) } else m.cp(ch = m.ch.map { rep(it) })
                    return rep(n)
                }
            }
            if (n.eid == "ghCtx") return ctxToday(n)
            if (n.eid == "ghBar") return n.cp(ch = n.ch.map { shiftX(it, -barX) })
            if (n.ch.any { it.eid == "ghAmt" }) {
                val a = n.ch.first { it.eid == "ghAmt" }; val at = firstTx(a)?.tx; val txt = fare()
                val dx = if (at != null) width(tm, at, txt, px) - width(tm, at, at.t, px) else 0f
                var past = false
                return n.cp(ch = n.ch.map { c -> if (c === a) { past = true; setTx(c, txt).cp(w = c.w + dx) } else if (past) shiftX(c, dx) else c })
            }
            if (n.eid == "ghCls" || n.eid == "ghHv") {
                if (n.eid != row0?.eid || n.h <= 0f) return n
                return dialNode(n, tm, px, light)
            }
            // the distance slider: the web's native range input (8 px dark track, coral fill, round coral thumb), drawn at the value
            if (n.w in 343f..345f && n.h in 20f..32f && n.bg.isNotEmpty() && n.ch.isEmpty() && n.y > (findEid(root, "ghKm")?.y ?: 1e9f)) {
                val mc = Color(sp.let { mcOf() }); val cy = n.y + n.h / 2f; val x0 = n.x + 7.5f; val x1 = n.x + n.w - 7.5f; val fx = x0 + (km - .5f) / 24.5f * (x1 - x0)
                return n.cp(bg = emptyList(), ch = listOf(rect(910001, n.x, cy - 4f, n.w, 8f, trackCol), rect(910002, n.x, cy - 4f, fx - n.x, 8f, mc), rect(910003, fx - 7.5f, cy - 7.5f, 15f, 15f, mc)))
            }
            return n.cp(ch = n.ch.map { mod(it) })
        }
        val r2 = mod(root)
        return Spec(sp.w, sp.vh, sp.h + extra + emgDelta + 110f, sp.bg, r2, sp.tkY, sp.tkH, sp.ac)
    }
    fun barMax(sp: Spec): Float { val b = findEid(sp.root, "ghBar") ?: return 0f; val end = b.ch.maxOfOrNull { it.x + it.w } ?: return 0f; return (end - (b.x + b.w)).coerceAtLeast(0f) }
    fun mcOf(): Long = when (mode) { 0 -> 0xFFFF7A59; 1 -> 0xFFFFB84C; else -> 0xFF2DD6C1 }


    fun kmAtX(r: FloatArray, x: Float): Float { val x0 = r[0] + 7.5f; val x1 = r[0] + r[2] - 7.5f; return (Math.round((.5f + ((x - x0) / (x1 - x0)).coerceIn(0f, 1f) * 24.5f) * 2f) / 2f).coerceIn(.5f, 25f) }
    private fun stripBand(n: Node, y0: Float, y1: Float): Node =
        if (n.y >= y1 || n.y + n.h <= y0) n else n.cp(ch = n.ch.filter { !(it.y >= y0 && it.y + it.h <= y1 && it.x >= 26f && it.x + it.w <= 388f) }.map { stripBand(it, y0, y1) })
    private fun dropEid(n: Node, e: String): Node = if (n.ch.none { findEid(it, e) != null }) n else n.cp(ch = n.ch.filter { it.eid != e }.map { dropEid(it, e) })
    private fun txAt(n: Node, t: String): Node? = if (n.tx?.t == t) n else n.ch.firstNotNullOfOrNull { txAt(it, t) }
    /** A tap on the compiled screen, in page units. True when it was one of the Go screen's own controls. */
    fun tap(sp: Spec, x: Float, y: Float): Boolean {
        val r = sp.root
        rowFor(r)?.let { g -> if (y >= g.y - 4f && y <= g.y + g.h + 4f && x >= g.x && x <= g.x + g.w) { dialStep(if (x < g.x + g.w * .4f) -1 else if (x > g.x + g.w * .6f) 1 else 1); return true } }
        sliderRect(sp)?.let { sr -> if (y >= sr[1] - 10f && y <= sr[1] + sr[3] + 10f && x >= 30f && x <= 382f) { km = kmAtX(sr, x); return true } }
        findEid(r, "ghGo")?.let { g -> if (x >= g.x && x <= g.x + g.w && y >= g.y && y <= g.y + g.h) { if (dest != null) mapOpen = true else wantTo++; return true } }
        for (nm in listOf("Home", "Work", "+ Save a place")) { val t = txAt(r, nm) ?: continue
            if (x >= t.x - 13f && x <= t.x + t.w + 13f && y >= t.y - 8f && y <= t.y + t.h + 8f) { placeholder = if (nm == "+ Save a place") "Type a village, stage or place" else "Search for your ${nm.lowercase()} place"; wantTo++; return true } }
        return false
    }

    /* ---- the slider, in page units ---- */
    fun sliderRect(sp: Spec): FloatArray? {
        val ky = findEid(sp.root, "ghKm")?.y ?: return null
        var out: FloatArray? = null
        fun walk(n: Node) { if (out == null && n.w in 343f..345f && n.h in 20f..32f && n.y > ky && n.y < ky + 60f && n.ch.size == 3) out = floatArrayOf(n.x, n.y, n.w, n.h); n.ch.forEach { walk(it) } }
        walk(sp.root); return out
    }
}

/** Typing, results and taps for the Go screen, laid over the compiled screen in page units. */
@Composable
internal fun GoFields(live: GoLive, sp: Spec, s: Float, dark: Boolean, onMap: () -> Unit) {
    val d = LocalDensity.current; val ctx = androidx.compose.ui.platform.LocalContext.current; val c = LocalWano.current
    val from = findEid(sp.root, "ghFrom"); val to = findEid(sp.root, "ghTo") ?: return
    val fReq = remember { FocusRequester() }; val tReq = remember { FocusRequester() }; val fman = androidx.compose.ui.platform.LocalFocusManager.current
    androidx.activity.compose.BackHandler(enabled = live.focus != 0) { fman.clearFocus(); live.focus = 0 }
    val ink = if (dark) Color(0xFFEEF7F4) else Color(0xFF1B1812); val faint = c.muted
    fun px(v: Float) = with(d) { (v * s).toDp() }
    fun sz(v: Float) = with(d) { (v * s).toSp() }
    // places load once, the first time a field is touched
    LaunchedEffect(live.focus) { if (live.focus != 0) Geo.load(ctx) }
    // search as the person types: the local index at once, the server's named places after a short pause, a silent note when neither knows the wording
    val q = if (live.focus == 2) live.toTxt else if (live.focus == 1) live.fromTxt else ""
    val withMine = live.focus == 1 && (!live.hereManual || q == live.hereName) && (q.isEmpty() || q == live.hereName || q == live.gpsName)
    var srv by remember { mutableStateOf<Pair<String, List<GeoE>>?>(null) }
    var nearR by remember { mutableStateOf<Pair<String, List<GeoE>>?>(null) }
    LaunchedEffect(q, live.focus, Geo.idx, srv, nearR) {
        if (live.focus == 0) { live.sug = emptyList(); live.dlNote = null; return@LaunchedEffect }
        val qq = q.trim()
        if (Geo.idx == null) { live.sug = emptyList(); live.dlNote = "Loading places"; return@LaunchedEffect }
        var r = if (qq.length < 2 || (withMine && (qq == live.gpsName))) emptyList() else { if (srv == null) delay(90); withContext(Dispatchers.Default) { Geo.search(qq, live.gpsLa, live.gpsLo) } }
        val sv = srv?.takeIf { it.first == Geo.nz(qq) }?.second
        if (sv != null && sv.isNotEmpty()) r = Geo.mix(sv.take(3) + sv.drop(3) + r.filter { e -> sv.none { x -> Geo.nz(x.n) == Geo.nz(e.n) && abs(x.la - e.la) < .002 } }, 8)
        // "shell kawempe": the name is unknown but its area is
        val g = if (qq.length >= 3 && (sv == null || sv.isEmpty()) && r.none { it.s in 0..2 }) withContext(Dispatchers.Default) { Geo.areaGuess(qq, live.gpsLa, live.gpsLo) } else null
        val gk = g?.let { Geo.nz(it.n) + "|" + it.la.toString().take(7) + "," + it.lo.toString().take(7) }
        val nr = if (gk != null) nearR?.takeIf { it.first == gk }?.second else null
        if (g != null && nr != null && nr.isNotEmpty()) r = (nr + r).take(8)
        else if (g != null) r = (r + g).sortedBy { if (it.pl && it.ap) 1 else 0 }.take(8)
        live.sug = r; live.dlNote = null
        if (g != null && gk != null && nearR?.first != gk) { delay(260); nearR = gk to Geo.near(g, g.d, live.gpsLa, live.gpsLo); return@LaunchedEffect }
        if (qq.length >= 2 && sv == null) {   // server search from 3 letters; the on-phone village search starts at 2
            delay(if (qq.length == 2) 220L else 140L)   // a 3-letter query only goes out if the person stops there (typing on cancels it), so every 3-letter place stays reachable at low cost; one server search only after typing pauses: each uncached search scans a latitude strip of the places table, so a query per keystroke burned the daily D1 read allowance
            val got = Geo.server(qq, live.gpsLa, live.gpsLo) ?: run { delay(1200); Geo.server(qq, live.gpsLa, live.gpsLo) }
            if (got == null) { if (r.isEmpty()) live.dlNote = "Could not reach the map. Check your connection and keep typing."; return@LaunchedEffect }   // a failed call is not "not in our map": nothing is cached and no miss is logged
            srv = Geo.nz(qq) to got; return@LaunchedEffect
        } else if (qq.length >= 4 && sv != null && sv.isEmpty() && (r.isEmpty() || (g != null && (nr == null || nr.isEmpty())))) {
            delay(1500); Geo.miss(qq, live.gpsLa, live.gpsLo, "")
        }
        if (r.isEmpty() && qq.length >= 3 && sv == null) live.dlNote = "Looking"
        if (r.isEmpty() && qq.length >= 3 && sv != null && sv.isEmpty()) live.dlNote = "Not in our map yet. We noted “${qq.replace(Regex("[<>&]"), "")}” so it gets added. For now, pick the nearest parish or town."
    }
    // the dropdown is part of the page flow, so the page grows by its height (the web does the same)
    val rows = live.sug.size + if (withMine) 1 else 0
    val noteOn = live.dlNote != null && rows == 0
    LaunchedEffect(rows, noteOn, live.focus) { live.dlH = if (live.focus == 0) 0f else if (rows > 0) rows * 55f else if (noteOn) (if (live.dlNote!!.startsWith("Not")) 74f else 41f) else 0f }
    val ps = if (dark) 255 else 20; val dlBg = Color(if (dark) 0xFF211C17 else 0xFFF6F1E8)
    val sep = if (dark) Color(0x0FFFFFFF) else Color(0x0F14100A)
    // the ride-type tabs: one wrapper, one gliding highlight, exactly the map screen's
    findEid(sp.root, "ghTabs")?.let { tb ->
        val ink2 = if (dark) Color(0xFFEEF7F4) else Color(0xFF1B1812); val mcol = Color(live.mcOf())
        Box(Modifier.offset { IntOffset((tb.x * s).roundToInt(), (tb.y * s).roundToInt()) }.width(px(tb.w))) {
            GlidePill(3, live.mode, mcol, (if (dark) Color.White else Color.Black).copy(alpha = .07f), height = px(tb.h), onSel = { live.mode = it }) { i, on ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RideGlyph(i, if (on) Color(0xFF1A0D08) else ink2.copy(alpha = .65f))
                    Text(listOf("GoBoda", "GoCab", "GoHitch")[i], style = t(14, if (on) 700 else 500, if (on) Color(0xFF1A0D08) else ink2.copy(alpha = .65f)), maxLines = 1)
                }
            }
        }
    }
    // the little map on the landing, alive
    val mr = live.mapRect
    if (mr != null) LiveMiniMap(Modifier.offset { IntOffset((mr[0] * s).roundToInt(), (mr[1] * s).roundToInt()) }.size(px(mr[2]), px(mr[3])), Color(live.mcOf()), dark, live.riders, live.dest != null)
    // From input
    if (from != null) Box(Modifier.offset { IntOffset((93f * s).roundToInt(), ((from.y + (from.h - 20f) / 2f) * s).roundToInt()) }.size(px(219f), px(20f)), contentAlignment = Alignment.CenterStart) {
        BasicTextField(live.fromTxt, { live.fromTxt = it }, singleLine = true, textStyle = TextStyle(fontFamily = Figtree, fontSize = sz(15f), fontWeight = FontWeight.SemiBold, color = ink),
            cursorBrush = SolidColor(c.teal), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search, autoCorrect = false),
            keyboardActions = KeyboardActions(onSearch = { live.sug.firstOrNull()?.let { live.pickFrom(it) } }),
            modifier = Modifier.fillMaxWidth().focusRequester(fReq).onFocusChanged { if (it.isFocused) { live.focus = 1; live.fromTxt = "" } else if (live.focus == 1) { live.focus = 0; live.fromTxt = live.hereName } })
    }
    // To input
    Box(Modifier.offset { IntOffset((93f * s).roundToInt(), ((to.y + (to.h - 20f) / 2f) * s).roundToInt()) }.size(px(270f), px(20f)).graphicsLayer { alpha = if (live.focus == 1 && (rows > 0 || noteOn)) 0f else 1f }, contentAlignment = Alignment.CenterStart) {
        if (live.toTxt.isEmpty()) Text(live.placeholder, style = TextStyle(fontFamily = Figtree, fontSize = sz(16.5f), fontWeight = FontWeight.Medium, color = faint), maxLines = 1)
        BasicTextField(live.toTxt, { live.toTxt = it; live.dest = null }, singleLine = true, textStyle = TextStyle(fontFamily = Figtree, fontSize = sz(16.5f), fontWeight = FontWeight.Bold, color = ink),
            cursorBrush = SolidColor(c.teal), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Go, autoCorrect = false),
            keyboardActions = KeyboardActions(onGo = { live.sug.firstOrNull()?.let { live.pickTo(it) } }),
            modifier = Modifier.fillMaxWidth().focusRequester(tReq).onFocusChanged { if (it.isFocused) live.focus = 2 else if (live.focus == 2) live.focus = 0 })
    }
    // taps on the field boxes focus them, and the "Home / Work" chips focus To the way the web's do
    Box(Modifier.offset { IntOffset((to.x * s).roundToInt(), (to.y * s).roundToInt()) }.size(px(to.w), px(to.h)).clickable(remember { MutableInteractionSource() }, null) { tReq.requestFocus() })
    if (from != null) Box(Modifier.offset { IntOffset((from.x * s).roundToInt(), (from.y * s).roundToInt()) }.size(px(from.w - 60f), px(from.h)).clickable(remember { MutableInteractionSource() }, null) { fReq.requestFocus() })
    // the dropdown under the field being typed in
    val anchor = if (live.focus == 1 && from != null) from else to
    if (live.focus != 0 && (rows > 0 || noteOn)) {
        Column(Modifier.offset { IntOffset((34f * s).roundToInt(), ((anchor.y + anchor.h + 6f) * s).roundToInt()) }.width(px(344f)).shadow(8.dp, RoundedCornerShape(px(16f))).clip(RoundedCornerShape(px(16f))).background(dlBg).border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = .14f), RoundedCornerShape(px(16f)))) {
            var idx = 0
            if (withMine) { Row(Modifier.fillMaxWidth().height(px(55f)).clickable { live.pickFrom(null) }.padding(horizontal = px(14f)), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("My location", style = TextStyle(fontFamily = Figtree, fontSize = sz(14.5f), fontWeight = FontWeight.SemiBold, color = ink)); Text(live.gpsName, style = TextStyle(fontFamily = Figtree, fontSize = sz(11.5f), color = faint)) }
                Text("GPS", style = TextStyle(fontFamily = Figtree, fontSize = sz(12f), fontWeight = FontWeight.Medium, color = faint)) }; idx++ }
            live.sug.forEach { e ->
                if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(sep))
                val km = Geo.road(live.gpsLa, live.gpsLo, e.la, e.lo)
                Row(Modifier.fillMaxWidth().height(px(55f)).clickable { if (live.focus == 1) live.pickFrom(e) else live.pickTo(e) }.padding(horizontal = px(14f)), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.padding(end = px(10f)).size(px(8f)).clip(CircleShape).background(Color(Geo.dotOf(e)))); Column(Modifier.weight(1f)) { Text(e.n, style = TextStyle(fontFamily = Figtree, fontSize = sz(14.5f), fontWeight = FontWeight.SemiBold, color = ink), maxLines = 1); if (Geo.kind(e).isNotEmpty()) Text(Geo.kind(e), style = TextStyle(fontFamily = Figtree, fontSize = sz(11.5f), color = faint), maxLines = 1) }
                    Text((if (e.ap || e.k != 0 || e.dist) "~" else "") + (if (km < 10) "%.1f".format(km) else Math.round(km).toString()) + " km", style = TextStyle(fontFamily = Figtree, fontSize = sz(12f), fontWeight = FontWeight.Medium, color = faint), maxLines = 1) }
                idx++ }
            if (rows == 0 && noteOn) { if (live.dlNote == "Loading places" || live.dlNote == "Looking") Box(Modifier.fillMaxWidth().padding(px(8f)), contentAlignment = Alignment.Center) { WanoLoader(size = 28.dp) } else Text(live.dlNote!!, style = TextStyle(fontFamily = Figtree, fontSize = sz(12.5f), color = faint), modifier = Modifier.padding(px(14f))) }
            Box(Modifier.fillMaxWidth().height(px(44f)).clickable { fman.clearFocus(); live.focus = 0 }, contentAlignment = Alignment.Center) { Text("Close", style = TextStyle(fontFamily = Figtree, fontSize = sz(13f), fontWeight = FontWeight.SemiBold, color = faint)) }
        }
    }
    LaunchedEffect(live.wantTo) { if (live.wantTo > 0) try { tReq.requestFocus() } catch (e: Exception) { } }
    // the distance slider's drag lives in PageScreen (keyed on the page, not on the spec that changes with every km step)
    LaunchedEffect(live.mapOpen) { if (live.mapOpen) { onMap(); live.mapOpen = false } }
    LaunchedEffect(live.focus) { }
    // the home / work chips and the Go button reach here through taps handled by the page; see PageScreen
}

/** The Go screen: the web's own Go screen (compiled), opened from the Go button, with the web's logic running on it. */
@Composable
internal fun GoPage(visible: Boolean, village: String?, onOpen: (String, String) -> Unit, onClose: () -> Unit) {
    val p by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, androidx.compose.animation.core.tween(if (visible) 170 else 130), label = "go")
    if (!visible && p <= 0.001f) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val name = Auth.user?.optString("name")?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    val live = remember { GoLive(name) }
    LaunchedEffect(Unit) { Geo.load(ctx) }
    LaunchedEffect(visible) { if (visible && GoLive.wantMode >= 0) { live.mode = GoLive.wantMode; GoLive.wantMode = -1; live.topTick++ } }
    LaunchedEffect(Unit) { live.fares = Fares.load() }
    LaunchedEffect(village) { if (village != null) { val l = Locate.last(ctx); val la = l?.latitude ?: 0.3476; val lo = l?.longitude ?: 32.5825; live.setHere(village, la, lo)
        // the label is the named place the person is standing at (a shop, a stage, a building) when one is within 250 m; the pickup point itself is always the exact fix
        if (l != null) withContext(Dispatchers.IO) { try { val body = Api.get("/v1/geo/places?lat=$la&lng=$lo", 30_000, 25_000)
            if (body != null) { val a = JSONObject(body).optJSONArray("places"); var best: JSONObject? = null; var bk = 9.0
                if (a != null) for (i in 0 until a.length()) { val o = a.getJSONObject(i); val k = if (o.has("km") && !o.isNull("km")) o.optDouble("km") else Geo.hav(la, lo, o.optDouble("lat"), o.optDouble("lng")); if (k < bk) { bk = k; best = o } }
                val nm = best?.optString("name").orEmpty(); if (best != null && bk <= .25 && nm.isNotBlank()) withContext(Dispatchers.Main) { live.setHere(nm, la, lo) } } } catch (e: Exception) { } } } }
    val dk = LocalWano.current.dark
    LaunchedEffect(dk) { for (m in listOf("boda", "cab", "hitch")) Pages.load(Cfg.SITE + "/go/Go/go-sheet.html?m=$m", dk) }
    var showMap by remember { mutableStateOf(false) }
    // a ride still running from before the app was closed: open straight back into it (the web's resume())
    LaunchedEffect(Unit) {
        if (Auth.token.isNullOrBlank()) return@LaunchedEffect
        val (code, js) = Auth.api("GET", "/v1/go/active"); val t = js?.optJSONObject("trip") ?: return@LaunchedEffect
        if (code !in 200..299 || t.optString("role") != "rider") return@LaunchedEffect
        val to = t.optJSONObject("to") ?: return@LaunchedEffect; val fr = t.optJSONObject("from")
        live.mode = if (t.optString("mode") == "cab") 1 else 0
        live.dest = GeoE(to.optString("label"), to.optDouble("lat"), to.optDouble("lng"), d = "")
        if (fr != null) { live.hereLa = fr.optDouble("lat"); live.hereLo = fr.optDouble("lng") }
        live.resume = t; showMap = true
    }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1f - p) * size.height; alpha = .2f + .8f * p }) {
        PageScreen(live.url, "Go", { u, l -> if (u.contains("001-pickup")) { live.mode = if (u.contains("tab=cab")) 1 else 0; live.topTick++ } else onOpen(u, l) }, live, onMap = { showMap = true }, onBack = onClose)
        ModSheet(live, onOpen)
        if (showMap) MapSheet(live, dk, onOpen) { showMap = false }
    }
}



/** The context card is compiled once, so it froze on "Home for Christmas?". The holiday wording is chosen here by today's date in Kampala instead. */
internal class CtxCard(val title: String, val sub: String, val cta: String, val art: String)
/** the context card walks through every Go module through the day; after the holidays it leads with the coaches */
internal fun ctxCopy(): CtxCard? {
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Kampala")); val md = (cal.get(java.util.Calendar.MONTH) + 1) * 100 + cal.get(java.util.Calendar.DAY_OF_MONTH)
    val all = listOf(
        CtxCard(if (md >= 1227 || md <= 104) "Back after the holidays?" else "Travelling upcountry?", "Coaches fill both ways. Pick your seat now.", "Pick a seat", "gobus"),
        CtxCard("Running late?", "A boda is minutes away. Fare by distance.", "Ride now", "goboda"),
        CtxCard("Going out tonight?", "A cab to your door, fare shown first.", "Book a cab", "gocab"),
        CtxCard("Heading the same way?", "Share a ride below hail fare.", "Find a hitch", "gohitch"),
        CtxCard("Too busy to shop?", "Send someone with your list.", "Send an errand", "goerrands"),
        CtxCard("A parcel to send?", "Tracked from hand to hand.", "Send a parcel", "gorelay"),
        CtxCard("Need a hand today?", "Abayiribi ready near you.", "Book runners", "gorunners"),
        CtxCard("Big load to move?", "Operators bid for your job.", "Get bids", "goheavy"),
        CtxCard("A group to carry?", "Hire a coaster for the day.", "Hire one", "gocharter"))
    return all[((System.currentTimeMillis() / 90_000L) % all.size).toInt()]
}
