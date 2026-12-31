@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.composed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The web's GoNavigation map (go_home.js: mk / paintSheet / act / enter, go_home.css .gn-*, ml.js).
 * Real map: MapLibre drawing the same PMTiles on R2 with the same palette and layers as ml.js; the route comes from the OSRM-compatible
 * service named in tiles.json, or a street-like shape until it answers. The sheet walks choose > search > match > ride > pay > rate exactly as the web's demo path does.
 */
private enum class Sh { Choose, Search, Match, Ride, Pay, Rate }

private class Who(val n: String, val i: String, val veh: String, val plate: String, val pin: String?)

private const val RIDE_MAX_KM = 40f
private val RIDE_MSG = mapOf("offline" to "No connection. Your request was not sent.", "too_far" to "Rides run up to 40 km. Pick a drop-off closer than that, or choose a bus or a charter for a longer trip.", "too_close" to "That is too close to ride. Pick a drop-off further away.", "rate_limited" to "Too many requests. Wait a few minutes and try again.", "bad_places" to "We could not read the pickup or drop-off. Pick them again.", "phone_needed" to "Add your phone number in your account first, so your rider can reach you.")

/** the web's km(): straight line times 1.35 for the roads */
private fun hv(a: Double, b: Double, c: Double, d: Double): Double { val r = Math.PI / 180; val x = (c - a) * r; val y = (d - b) * r; val h = Math.sin(x / 2) * Math.sin(x / 2) + Math.cos(a * r) * Math.cos(c * r) * Math.sin(y / 2) * Math.sin(y / 2); return 12742 * Math.asin(Math.sqrt(h)) * 1.35 }

private class Tiles(val url: String, val route: String?)

private object MapCfg {
    private var cached: Tiles? = null
    suspend fun load(): Tiles {
        cached?.let { return it }
        val t = withContext(Dispatchers.IO) {
            try {
                val c = java.net.URL(Cfg.SITE + "/go/assets/vibe/tiles.json").openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 6000; c.readTimeout = 8000; c.setRequestProperty("user-agent", Cfg.UA)
                if (c.responseCode == 200) { val j = JSONObject(c.inputStream.bufferedReader().readText()); Tiles(j.optString("url").ifBlank { DEFAULT }, j.optString("route").ifBlank { null }) } else Tiles(DEFAULT, null)
            } catch (e: Exception) { Tiles(DEFAULT, null) }
        }
        cached = t; return t
    }
    const val DEFAULT = "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/uganda.pmtiles"
}

/** ml.js style(): same palette per theme, same layers; plus the route, pins and vehicle sources this screen drives. */
private fun styleJson(tiles: String, dark: Boolean, mc: String): String {
    val P = if (dark) mapOf("bg" to "#0e1a15", "land" to "#17281f", "park" to "#1b3a29", "water" to "#143a52", "rd" to "#3a5246", "rm" to "#4c6c5c", "rh" to "#7c8f58", "bd" to "#21352b", "tx" to "#d6e4dc", "hl" to "#0e1a15")
            else mapOf("bg" to "#F1ECE1", "land" to "#E6DFCE", "park" to "#D5E3C8", "water" to "#B9D6E6", "rd" to "#FFFFFF", "rm" to "#FFFFFF", "rh" to "#F6D9A8", "bd" to "#E2DACA", "tx" to "#3a4a42", "hl" to "#F1ECE1")
    val K = """["coalesce",["get","kind"],["get","pmap:kind"]]"""
    fun z(vararg v: Number) = v.joinToString(",")
    return """{
"version":8,
"glyphs":"${Cfg.SITE}/go/assets/vibe/ml/fonts/{fontstack}/{range}.pbf",
"sources":{
 "p":{"type":"vector","url":"pmtiles://$tiles"},
 "rt":{"type":"geojson","data":{"type":"FeatureCollection","features":[]}},
 "pins":{"type":"geojson","data":{"type":"FeatureCollection","features":[]}},
 "veh":{"type":"geojson","data":{"type":"FeatureCollection","features":[]}},
 "bc":{"type":"geojson","data":{"type":"FeatureCollection","features":[]}}
},
"layers":[
 {"id":"bg","type":"background","paint":{"background-color":"${P["bg"]}"}},
 {"id":"earth","type":"fill","source":"p","source-layer":"earth","paint":{"fill-color":"${P["land"]}"}},
 {"id":"park","type":"fill","source":"p","source-layer":"landuse","filter":["in",$K,["literal",["park","forest","nature_reserve","wood","grass","farmland","golf_course","cemetery"]]],"paint":{"fill-color":"${P["park"]}"}},
 {"id":"water","type":"fill","source":"p","source-layer":"water","paint":{"fill-color":"${P["water"]}"}},
 {"id":"bld","type":"fill","source":"p","source-layer":"buildings","minzoom":14,"paint":{"fill-color":"${P["bd"]}"}},
 {"id":"r-minor","type":"line","source":"p","source-layer":"roads","filter":["in",$K,["literal",["minor_road","other","path"]]],"minzoom":13,"paint":{"line-color":"${P["rd"]}","line-width":["interpolate",["linear"],["zoom"],13,0.5,16,4],"line-opacity":["interpolate",["linear"],["zoom"],13,0.35,15,0.9]}},
 {"id":"r-med","type":"line","source":"p","source-layer":"roads","filter":["==",$K,"medium_road"],"minzoom":11,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"${P["rm"]}","line-width":["interpolate",["linear"],["zoom"],11,0.5,16,6],"line-opacity":["interpolate",["linear"],["zoom"],11,0.3,13,0.9]}},
 {"id":"r-maj","type":"line","source":"p","source-layer":"roads","filter":["==",$K,"major_road"],"minzoom":8,"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"${P["rm"]}","line-width":["interpolate",["linear"],["zoom"],8,0.5,12,1.6,16,8],"line-opacity":["interpolate",["linear"],["zoom"],8,0.25,11,0.85]}},
 {"id":"r-hwy","type":"line","source":"p","source-layer":"roads","filter":["==",$K,"highway"],"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"${P["rh"]}","line-width":["interpolate",["linear"],["zoom"],5,0.9,10,2,16,9]}},
 {"id":"pl","type":"symbol","source":"p","source-layer":"places","filter":["in",$K,["literal",["locality","neighbourhood","macrohood","region"]]],"layout":{"text-field":["get","name"],"text-font":["Noto Sans Regular"],"text-size":["interpolate",["linear"],["zoom"],8,11,15,14],"text-max-width":8},"paint":{"text-color":"${P["tx"]}","text-halo-color":"${P["hl"]}","text-halo-width":1.4}},
 {"id":"r-lb","type":"symbol","source":"p","source-layer":"roads","minzoom":13.5,"filter":["has","name"],"layout":{"symbol-placement":"line","text-field":["get","name"],"text-font":["Noto Sans Regular"],"text-size":["interpolate",["linear"],["zoom"],13.5,9,17,12],"text-max-angle":35,"symbol-spacing":280},"paint":{"text-color":"${P["tx"]}","text-halo-color":"${P["hl"]}","text-halo-width":1.6}},
 {"id":"rt-glow","type":"line","source":"rt","layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"$mc","line-width":["interpolate",["linear"],["zoom"],8,6,14,9,17,12],"line-opacity":0.5,"line-blur":5}},
 {"id":"rt-case","type":"line","source":"rt","layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"#000000","line-width":["interpolate",["linear"],["zoom"],8,3,14,5,17,7],"line-opacity":0.3}},
 {"id":"rt","type":"line","source":"rt","layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"$mc","line-width":["interpolate",["linear"],["zoom"],8,1.6,14,2.8,17,4]}},
 {"id":"pin-pulse","type":"circle","source":"pins","paint":{"circle-radius":16,"circle-color":["case",["==",["get","k"],"to"],"#F4FFFA","#FF8A75"],"circle-opacity":0.28}},
 {"id":"pin","type":"symbol","source":"pins","layout":{"icon-image":["case",["==",["get","k"],"to"],"pin-to","pin-from"],"icon-anchor":"bottom","icon-allow-overlap":true,"icon-ignore-placement":true,"icon-size":0.62}},
 {"id":"pin-n","type":"symbol","source":"pins","layout":{"text-field":["get","n"],"text-font":["Noto Sans Regular"],"text-size":12,"text-anchor":"top","text-offset":[0,1],"text-optional":true,"text-max-width":8},"paint":{"text-color":"${P["tx"]}","text-halo-color":"${P["hl"]}","text-halo-width":1.5}},
 {"id":"bc-halo","type":"circle","source":"bc","filter":["has","r"],"paint":{"circle-radius":["get","r"],"circle-color":"$mc","circle-opacity":["*",["get","o"],0.22],"circle-stroke-color":"$mc","circle-stroke-width":1.6,"circle-stroke-opacity":["get","o"]}},
 {"id":"bc-dot","type":"circle","source":"bc","filter":["!",["has","r"]],"paint":{"circle-radius":4.5,"circle-color":"#ffffff","circle-stroke-color":"$mc","circle-stroke-width":2.5}},
 {"id":"veh","type":"circle","source":"veh","paint":{"circle-radius":13,"circle-color":"$mc","circle-stroke-color":"#ffffff","circle-stroke-width":2}}
]}"""
}

private fun feat(coords: List<DoubleArray>, props: String = "{}"): String =
    """{"type":"Feature","properties":$props,"geometry":{"type":"LineString","coordinates":[${coords.joinToString(",") { "[${it[0]},${it[1]}]" }}]}}"""
private fun pt(lo: Double, la: Double, props: String) = """{"type":"Feature","properties":$props,"geometry":{"type":"Point","coordinates":[$lo,$la]}}"""
private fun fc(vararg f: String) = """{"type":"FeatureCollection","features":[${f.joinToString(",")}]}"""

/** ml.js synth(): a street-like route, used at once and replaced when the road service answers. */
private fun synth(a: DoubleArray, b: DoubleArray): List<DoubleArray> {
    // while the road service answers: a smooth, gently winding path (never a straight line or a right-angle), so the wait still looks like a road
    val dx = b[0] - a[0]; val dy = b[1] - a[1]; val len = Math.hypot(dx, dy).takeIf { it > 0 } ?: return listOf(a, b)
    val nx = -dy / len; val ny = dx / len; val seed = Math.abs((a[0] * 1000 + b[1] * 777).toInt()) % 97 / 97.0
    return (0..48).map { k -> val t = k / 48.0
        val off = len * (.07 * Math.sin(Math.PI * t) + .035 * Math.sin(2 * Math.PI * (t * 1.7 + seed)) * Math.sin(Math.PI * t))
        doubleArrayOf(a[0] + dx * t + nx * off, a[1] + dy * t + ny * off) }
}

private suspend fun roadRoute(base: String?, a: DoubleArray, b: DoubleArray): List<DoubleArray>? {
    // tiles.json names the web's own router; until one is named the public OSM router (free) gives the same real-road line
    val root = base ?: "https://router.project-osrm.org"
    return withContext(Dispatchers.IO) {
        try {
            val u = root.trimEnd('/') + "/route/v1/driving/${a[0]},${a[1]};${b[0]},${b[1]}?overview=full&geometries=geojson"
            val c = java.net.URL(u).openConnection() as java.net.HttpURLConnection; c.connectTimeout = 6000; c.readTimeout = 9000
            if (c.responseCode != 200) return@withContext null
            val g = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("routes").getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates")
            (0 until g.length()).map { val p = g.getJSONArray(it); doubleArrayOf(p.getDouble(0), p.getDouble(1)) }.takeIf { it.size > 1 }
        } catch (e: Exception) { null }
    }
}

private fun along(r: List<DoubleArray>, p: Float): DoubleArray {
    if (r.size < 2) return r.firstOrNull() ?: doubleArrayOf(0.0, 0.0)
    val seg = DoubleArray(r.size - 1) { Math.hypot(r[it + 1][0] - r[it][0], r[it + 1][1] - r[it][1]) }; val tot = seg.sum().takeIf { it > 0 } ?: return r[0]
    var want = tot * p.coerceIn(0f, 1f)
    for (i in seg.indices) { if (want <= seg[i] || i == seg.lastIndex) { val f = if (seg[i] == 0.0) 0.0 else (want / seg[i]).coerceIn(0.0, 1.0); return doubleArrayOf(r[i][0] + (r[i + 1][0] - r[i][0]) * f, r[i][1] + (r[i + 1][1] - r[i][1]) * f) }; want -= seg[i] }
    return r.last()
}

/** the clip that grows from the hero's little map window to the whole screen: the web's clip-path FLIP, 620 ms. */
private class Reveal(val p: () -> Float, val l: Float, val t: Float, val r: Float, val b: Float) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val q = p(); val rad = 20f * density.density * (1f - q) + 0f
        return Outline.Rounded(RoundRect(l * (1f - q), t * (1f - q), size.width - (size.width - r) * (1f - q), size.height - (size.height - b) * (1f - q), CornerRadius(rad)))
    }
}

@Composable
internal fun MapSheet(live: GoLive, dark: Boolean, onOpen: (String, String) -> Unit, onClose: () -> Unit) {
    val d = LocalDensity.current; val ctx = LocalContext.current
    val view0 = androidx.compose.ui.platform.LocalView.current
    val to = live.dest ?: run { onClose(); return }
    val mcL = live.mc(); val mc = Color(mcL)
    val mcHex = "#%06X".format(0xFFFFFF and mcL.toInt())
    val dist = live.distKm().coerceAtLeast(.1f)
    val eta = max(3, Math.round(dist * 3.4f))
    var st by remember { mutableStateOf(Sh.Choose) }
    var low by remember { mutableStateOf(false) }
    var tip by remember { mutableIntStateOf(0) }; var tipOpen by remember { mutableStateOf(false) }; var tm by remember { mutableStateOf(false) }
    var pm by remember { mutableIntStateOf(0) }; var rate by remember { mutableIntStateOf(4) }
    var prog by remember { mutableFloatStateOf(0f) }
    var lastTrip by remember { mutableStateOf<String?>(null) }
    var lastSt by remember { mutableStateOf("") }; var total by remember { mutableFloatStateOf(0f) }
    var err by remember { mutableStateOf<String?>(null) }
    // a message about an earlier drop-off or ride type must not outlive it
    LaunchedEffect(to.la, to.lo, live.mode) { err = null }
    var who by remember { mutableStateOf(Who("Your rider", "R", "", "", null)) }
    var etaMin by remember { mutableIntStateOf(4) }
    var atPickup by remember { mutableStateOf(false) }
    var tripId by remember { mutableStateOf<String?>(null) }
    var tripMode by remember { mutableStateOf("boda") }
    var browse by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf(synth(doubleArrayOf(live.hereLo, live.hereLa), doubleArrayOf(to.lo, to.la))) }
    val scope = rememberCoroutineScope()
    BackHandler { onClose() }

    // ---- reveal, as the web's clip-path from the hero's map window ----
    val rev = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rev.animateTo(1f, tween(620, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))) }
    val sbPx = with(d) { WindowInsets.statusBars.getTop(d).toFloat() }
    val sheetIn = rev.value
    val shape = remember { Reveal({ rev.value }, with(d) { 34.dp.toPx() }, with(d) { (sbPx + 150.dp.toPx()) }, with(d) { 378.dp.toPx() }, with(d) { (sbPx + 282.dp.toPx()) }) }

    // ---- the Go button takes the colour of what is happening, as the web's WanoFab does ----
    LaunchedEffect(st) { when (st) { Sh.Search, Sh.Match -> FabState.set("orange"); Sh.Ride -> FabState.set("green"); Sh.Pay -> FabState.set("orange"); Sh.Rate -> FabState.flash(); else -> FabState.set("normal") } }
    DisposableEffect(Unit) { onDispose { if (FabState.s != "success") FabState.set("normal") } }

    /** one reply from the trip engine (goboda_live.js apply): the same state mapping, the same events. */
    fun apply(t: JSONObject) {
        val was = lastSt; lastSt = t.optString("st"); tripId = t.optString("id"); tripMode = t.optString("mode", tripMode)
        val d0 = t.optJSONObject("driver"); val nm = d0?.optString("name").orEmpty().ifBlank { "Your rider" }
        who = Who(nm, nm.take(1).uppercase(), (if (tripMode == "cab") d0?.optString("model").orEmpty().ifBlank { "Cab" } else (d0?.optString("model").orEmpty().let { if (it.isBlank()) "Boda" else "$it boda" })), d0?.optString("plate").orEmpty(), t.optString("pin").ifBlank { null })
        val dp = t.optJSONObject("dpos"); val fr = t.optJSONObject("from"); val tt = t.optJSONObject("to")
        when (lastSt) {
            "requested" -> { if (was == "accepted" || was == "arrived") { st = Sh.Search; atPickup = false } }
            "accepted", "arrived" -> {
                if (st == Sh.Search || st == Sh.Choose) st = Sh.Match
                if (dp != null && fr != null) etaMin = max(1, Math.round(hv(dp.optDouble("lat"), dp.optDouble("lng"), fr.optDouble("lat"), fr.optDouble("lng")) * 3.4).toInt())
                atPickup = lastSt == "arrived"
            }
            "started" -> { if (st != Sh.Ride) { st = Sh.Ride; prog = 0f }
                if (dp != null && tt != null) { val left = hv(dp.optDouble("lat"), dp.optDouble("lng"), tt.optDouble("lat"), tt.optDouble("lng")).toFloat(); total = if (total > 0f) total else max(left, max(t.optDouble("km", left.toDouble()).toFloat(), .1f)); prog = (1f - left / total).coerceIn(0f, .98f) } }
            "completed" -> { prog = 1f; lastTrip = t.optString("id"); st = Sh.Pay }
            "cancelled" -> { tripId = null; err = "This trip was cancelled."; st = Sh.Choose }
            "expired" -> { tripId = null; err = "No rider took your request. Try again, or pick a nearby stage."; st = Sh.Choose }
        }
    }
    fun confirm() {
        err = null
        if (live.mode != 2 && dist > RIDE_MAX_KM) { err = RIDE_MSG["too_far"]; return }
        if (live.mode == 2) { browse = true; return }
        if (Auth.token.isNullOrBlank()) { err = "Sign in first, then tap Confirm ride again."; return }
        val mode = if (live.mode == 1) "cab" else "boda"; tripMode = mode; total = 0f; lastSt = ""
        st = Sh.Search; atPickup = false
        scope.launch {
            val body = JSONObject().put("cls", listOf("std", "suv", "van7")[live.cls]).put("tip", tip)
                .put("from", JSONObject().put("lat", live.hereLa).put("lng", live.hereLo).put("label", live.hereName))
                .put("to", JSONObject().put("lat", to.la).put("lng", to.lo).put("label", to.n))
            val (code, js) = Auth.api("POST", "/v1/go/$mode/trips", body)
            val trip = js?.optJSONObject("trip")
            if (code == 201 && trip != null) { lastSt = if (trip.optString("st") == "requested") "requested" else ""; apply(trip); return@launch }
            if (code == 409 && trip != null) { apply(trip); return@launch }
            val e = js?.optString("error").orEmpty()
            err = RIDE_MSG[e] ?: (if (code == 0) RIDE_MSG["offline"] else "We could not send your request. Try again.")
            st = Sh.Choose
        }
    }
    fun cancel() { val id = tripId; tripId = null; st = Sh.Choose; lastSt = ""; if (id != null) scope.launch { Auth.api("POST", "/v1/go/$tripMode/trips/$id/cancel", JSONObject()) } }
    // poll the trip every 4 s while it is alive (the web's tick), only while the screen is up
    LaunchedEffect(tripId) {
        val id = tripId ?: return@LaunchedEffect
        var go = true
        while (go) {
            delay(4000)
            val (code, js) = Auth.api("GET", "/v1/go/$tripMode/trips/$id")
            if (code == 404 || code == 401) { tripId = null; err = "We lost track of this trip. Check your account."; st = Sh.Choose; go = false }
            else js?.optJSONObject("trip")?.let { apply(it); if (it.optString("st") == "completed") go = false }
        }
    }
    // coming back to a ride in progress after the app was closed
    LaunchedEffect(Unit) {
        live.resume?.let { t -> live.resume = null; apply(t) }
    }
    LaunchedEffect(st) { if (st == Sh.Ride) { /* the progress comes from the driver's position */ } }

    // ---- the map ----
    val here = doubleArrayOf(live.hereLo, live.hereLa); val dest = doubleArrayOf(to.lo, to.la)
    var tiles by remember { mutableStateOf<Tiles?>(null) }
    LaunchedEffect(Unit) { val t = MapCfg.load(); tiles = t; roadRoute(t.route, here, dest)?.let { route = it } }
    val mv = remember { MapLibre.getInstance(ctx); try { org.maplibre.android.offline.OfflineManager.getInstance(ctx).setMaximumAmbientCacheSize(300_000_000L, null) } catch (e: Throwable) {}; MapView(ctx) }   // tiles seen once are kept (300 MB), so a known area opens at once
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var styled by remember { mutableStateOf(false) }
    var styleGen by remember { mutableIntStateOf(0) }   // every rebuilt style starts with empty sources: the route, pins and beacon are drawn again
    DisposableEffect(mv) { mv.onCreate(null); mv.onStart(); mv.onResume(); onDispose { mv.onPause(); mv.onStop(); mv.onDestroy() } }
    var failTick by remember { mutableIntStateOf(0) }
    DisposableEffect(mv) { val l = MapView.OnDidFailLoadingMapListener { _ -> failTick++ }; mv.addOnDidFailLoadingMapListener(l); onDispose { mv.removeOnDidFailLoadingMapListener(l) } }
    LaunchedEffect(tiles, dark, mcL, failTick) {
        val tl = tiles ?: return@LaunchedEffect
        if (failTick > 0) { if (failTick > 6) return@LaunchedEffect; kotlinx.coroutines.delay(3000L * failTick) }   // a failed tile or style fetch is retried, slower each time
        mv.getMapAsync { m ->
            map = m; m.uiSettings.isLogoEnabled = false; m.uiSettings.isAttributionEnabled = false; m.uiSettings.isRotateGesturesEnabled = false; m.uiSettings.isTiltGesturesEnabled = false
            m.setStyle(Style.Builder().fromJson(styleJson(tl.url, dark, mcHex))) { styled = true; styleGen++ }
        }
    }
    val sheetPx = with(d) { (if (st == Sh.Choose) 420.dp else 250.dp).toPx() }
    LaunchedEffect(styled, styleGen, route, sheetPx) {
        val m = map ?: return@LaunchedEffect; if (!styled) return@LaunchedEffect
        m.getStyle { s ->
            if (s.getImage("pin-from") == null) { s.addImage("pin-from", wanoPinBitmap(0xFFFF7A66.toInt())); s.addImage("pin-to", wanoPinBitmap(if (dark) 0xFFF4FFFA.toInt() else 0xFF1A1306.toInt())) }
            s.getSourceAs<GeoJsonSource>("rt")?.setGeoJson(fc(feat(route)))
            try {   // the base map already prints these place names; our pins print them too, so the basemap copy is dropped (no double "Nakasajja")
                val nm = listOf(live.hereName, to.n).filter { it.isNotBlank() }.joinToString(",") { JSONObject.quote(it) }
                s.getLayerAs<org.maplibre.android.style.layers.SymbolLayer>("pl")?.setFilter(org.maplibre.android.style.expressions.Expression.raw("""["all",["in",["coalesce",["get","kind"],["get","pmap:kind"]],["literal",["locality","neighbourhood","macrohood","region"]]],["!",["in",["get","name"],["literal",[$nm]]]]]"""))
            } catch (e: Throwable) { }
            s.getSourceAs<GeoJsonSource>("pins")?.setGeoJson(fc(pt(here[0], here[1], """{"k":"from","n":${JSONObject.quote(live.hereName)}}"""), pt(dest[0], dest[1], """{"k":"to","n":${JSONObject.quote(to.n)}}""")))
        }
        val b = LatLngBounds.Builder(); route.forEach { b.include(LatLng(it[1], it[0])) }
        try { m.easeCamera(CameraUpdateFactory.newLatLngBounds(b.build(), with(d) { 44.dp.toPx().toInt() }, with(d) { (sbPx + 90.dp.toPx()).toInt() }, with(d) { 44.dp.toPx().toInt() }, sheetPx.toInt() + with(d) { 24.dp.toPx().toInt() }), 650) } catch (e: Exception) { }
    }
    // the beacon: a bright dot runs pickup to drop-off along the glowing route, a soft ring pulsing out of it
    LaunchedEffect(styled, styleGen, route, st) {
        val m = map ?: return@LaunchedEffect; if (!styled || st == Sh.Ride) { m?.getStyle { s -> s.getSourceAs<GeoJsonSource>("bc")?.setGeoJson(fc()) }; return@LaunchedEffect }
        val t0 = System.nanoTime()
        while (true) {
            // a steady walking pace (18 s end to end, eased at both ends) with three transponder waves leaving the dot one after another
            val t = (System.nanoTime() - t0) / 1e9f; val raw = (t / 18f) % 1f; val ph = raw * raw * (3f - 2f * raw) * .5f + raw * .5f
            val p = along(route, ph)
            val waves = (0..2).map { i -> val w = ((t / 2.4f) + i / 3f) % 1f; pt(p[0], p[1], """{"r":${6 + 30 * w},"o":${"%.2f".format(.7f * (1f - w) * (1f - w))}}""") }
            m.getStyle { s -> s.getSourceAs<GeoJsonSource>("bc")?.setGeoJson(fc(*waves.toTypedArray(), pt(p[0], p[1], "{}"))) }
            delay(50)
        }
    }
    LaunchedEffect(prog, st, styled, styleGen) {
        val m = map ?: return@LaunchedEffect; if (!styled) return@LaunchedEffect
        m.getStyle { s -> s.getSourceAs<GeoJsonSource>("veh")?.setGeoJson(if (st == Sh.Ride || st == Sh.Match) { val p = along(route, if (st == Sh.Ride) prog else 0f); fc(pt(p[0], p[1], "{}")) } else fc()) }
    }

    val ink = if (dark) Color(0xFFF2F7F4) else Color(0xFF1B2420)
    val ov = if (dark) Color.White else Color(0xFF14100A)
    val mapBg = if (dark) Color(0xFF0B1511) else Color(0xFFF1ECE1)
    Box(Modifier.fillMaxSize().graphicsLayer { clip = true; this.shape = shape }.background(mapBg).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }) {
        AndroidView(factory = { mv }, modifier = Modifier.fillMaxSize())
        // the map softens toward the bottom, starting a little above the sheet
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (st == Sh.Choose) 420.dp else 310.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, mapBg.copy(alpha = .85f)))))

        // keeps the phone's clock and icons on a clean, solid-to-clear band: map labels never run through them
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(with(d) { sbPx.toDp() } + 64.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to mapBg, .5f to mapBg.copy(alpha = .9f), 1f to Color.Transparent)))
        // ---- the slim capsule: where from, where to, and the close x ----
        Row(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp).graphicsLayer { alpha = ((sheetIn - .5f) * 2f).coerceIn(0f, 1f) }
            .widthIn(max = 376.dp).height(38.dp).clip(CircleShape)
            .background(if (dark) Color(0xF2101814) else Color(0xF5FFFFFF)).border(1.dp, if (dark) Color(0x42FFFFFF) else Color(0x383C2D14), CircleShape)   // frosted on the web (blur 20 + saturate): a phone map cannot blur what is under it, so the glass is made solid enough that map labels never compete with the text
            .padding(start = 8.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            WanoPin(24.dp, Color(0xFFF27D6B))
            // the pickup stays put; only a destination too long for its window scrolls
            Text(live.hereName, style = t(13, 700, if (dark) Color(0xFFFF8A75) else Color(0xFFD2452F)), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Text("to", style = t(13, 400, (if (dark) Color.White else Color(0xFF1A1306)).copy(alpha = .6f)), maxLines = 1)
            Box(Modifier.weight(1.3f, fill = false).clipToBounds()) { Text(to.n, style = t(13, 700, if (dark) Color(0xFFF4FFFA) else Color(0xFF1A1306)), maxLines = 1, softWrap = false, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 36.dp)) }
            Box(Modifier.size(28.dp).clip(CircleShape).background(if (dark) Color(0x33FFFFFF) else Color(0x1F1A1306)).clickable { onClose() }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(13.dp).drawBehind { val c = if (dark) Color.White else Color(0xFF1A1306); val w = 2.dp.toPx(); drawLine(c, Offset(0f, 0f), Offset(size.width, size.height), w, androidx.compose.ui.graphics.StrokeCap.Round); drawLine(c, Offset(size.width, 0f), Offset(0f, size.height), w, androidx.compose.ui.graphics.StrokeCap.Round) })
            }
        }

        // ---- the sheet ----
        val slide by animateSheet(low)
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { translationY = (1f - ((sheetIn - .45f) / .55f).coerceIn(0f, 1f)) * size.height + slide * size.height * .62f }
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to (if (dark) Color(0xE60E1612) else Color(0xF0FFFCF6)), .8f to (if (dark) Color(0xE60E1612) else Color(0xF0FFFCF6)), 1f to (if (dark) Color(0x000E1612) else Color(0x00FFFCF6))))   // the bottom fades out right behind the nav, so the map keeps its view
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp + 118.dp)) {
            Box(Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { low = !low }.padding(top = 4.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(38.dp).height(4.dp).clip(RoundedCornerShape(9.dp)).background(ink.copy(alpha = .25f)))
            }
            if (err != null) Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x29FF7864)).padding(horizontal = 12.dp, vertical = 10.dp)) { Text(err!!, style = t(14, 400, ink)) }
            if (st == Sh.Choose) {
                GlidePill(3, live.mode, mc, ov.copy(alpha = .07f), onSel = { live.mode = it }) { i, on ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RideGlyph(i, if (on) Color(0xFF1A0D08) else ink.copy(alpha = .65f))
                        Text(listOf("GoBoda", "GoCab", "GoHitch")[i], style = t(14, if (on) 700 else 500, if (on) Color(0xFF1A0D08) else ink.copy(alpha = .65f)))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            when (st) {
                Sh.Choose -> {
                    val m = live.mode
                    if (m == 0) {
                        VehicleDial(listOf("goboda", "gotuk", "gorick"), listOf("GoBoda", "GoTuk", "GoRick"), live.bk, mc, ink, listOf(1.26f, 1.07f, 1.73f)) { live.bk = it }
                        Text(listOf("motorbike, 1 rider", "three-wheeler, up to 3 riders", "three-wheel cargo, light loads")[live.bk.coerceIn(0, 2)], style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    if (m == 2) VehicleDial(listOf("hitchbike", "hitchcar"), listOf("On a motobike", "In a car"), live.hv, mc, ink, listOf(1.06f, 1.65f)) { live.hv = it }
                    if (m == 1) {
                        val CLN = listOf("Pearl", "Rwenzori", "Executive"); val CLD = listOf("sedan, 4 seats", "suv, 5 seats, rough roads", "7-seater, up to 7 riders")
                        VehicleDial(listOf("cabpearl", "cabrwenzori", "cabexecutive"), CLN, live.cls, mc, ink, listOf(2.6f, 2.6f, 2.6f)) { live.cls = it }
                        Text(CLD[live.cls], style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) { val parts = live.fareAt(dist, if (m == 2) 0 else tip).split("–").map { p -> p.filter { it.isDigit() }.toIntOrNull() ?: 0 }   // a hitch fare is a range "low–high": each end counts on its own, never glued into one number
                                parts.forEachIndexed { i, v -> if (i > 0) Text("–", style = t(28, 600, ink)); Odometer(v, if (parts.size > 1) 24 else 28, 600, ink) }; Text(" UGX", style = t(12, 400, ink.copy(alpha = .65f)), modifier = Modifier.padding(bottom = 4.dp)) }
                            Text("Estimated · " + (if (dist < 10) "%.1f".format(dist) else Math.round(dist).toString()) + " km · " + eta + " min" + (if (tip > 0 && m != 2) " · tip included" else ""), style = t(12, 400, ink.copy(alpha = .65f)))
                        }
                        if (m != 2) { val tipTap = remember { MutableInteractionSource() }
                            Box(Modifier.clip(CircleShape).border(1.dp, if (tip > 0 || tipOpen) mc.copy(alpha = .9f) else ov.copy(alpha = .25f), CircleShape).background(if (tip > 0) mc.copy(alpha = .20f) else Color.Transparent).clickable(interactionSource = tipTap, indication = null) { Haptic.tick(ctx, view0); tipOpen = !tipOpen }.padding(horizontal = 11.dp, vertical = 9.dp)) {
                                Text(if (tip > 0) "+" + java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(tip) else "+ Tip", style = t(13, 600, if (tip > 0) mc else ink), modifier = Modifier.graphicsLayer { val k = if (tip > 0) 1.06f else 1f; scaleX = k; scaleY = k })
                            } }
                        HoldButton(if (m == 2) "Hold to book a seat" else "Hold to confirm", "Keep holding…", mc, Color(0xFF1A0D08)) { confirm() }
                    }
                    if (m == 2) Text("Hitch seats are priced 40 to 60% under the hail fare and are not affected by Peak.", style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(top = 12.dp))
                    else {
                        Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
                            Row(Modifier.align(Alignment.CenterStart).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tm = !tm }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SquashSwitch(tm, mc, ov.copy(alpha = .2f)) { tm = !tm }
                                Text("Track Me", style = t(13, 400, ink))
                            }
                            run {
                            PeakPill(Modifier.align(Alignment.CenterEnd)) { onOpen(Cfg.SITE + "/go/Go/PK-01-peak-offer.html" + (if (m == 1) "?mode=cab" else ""), "Peak Mode") }
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(tipOpen) {
                            Row(Modifier.padding(top = 6.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0, 500, 1000, 2000).forEach { v -> Chip(if (v == 0) "None" else "+" + java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(v), tip == v, mc, ink, ov, Modifier.weight(1f), 99.dp) { tip = v; tipOpen = false } } }
                        }
                    }
                }
                Sh.Search -> Column(Modifier.padding(vertical = 6.dp)) {
                    val tr = rememberInfiniteTransition(label = "dots")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                        for (i in 0..2) { val y by tr.animateFloat(0f, -6f, infiniteRepeatable(tween(500, delayMillis = i * 150), RepeatMode.Reverse), label = "d$i"); Box(Modifier.size(9.dp).graphicsLayer { translationY = y * density; alpha = 1f + y / 6f * .6f }.clip(CircleShape).background(mc)) }
                    }
                    val who = if (live.mode == 0) "rider" else "driver"
                    Text("Finding your $who", style = t(17, 500, ink))
                    Text(("Verified " + (if (live.mode == 0) "riders" else "drivers") + " near " + live.hereName), style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(top = 3.dp))
                    if (live.mode != 2) PeakPill(Modifier.padding(top = 8.dp)) { onOpen(Cfg.SITE + "/go/Go/PK-01-peak-offer.html" + (if (live.mode == 1) "?mode=cab" else ""), "Peak Mode") }
                    Ghost("Cancel", mc, ink) { cancel() }
                }
                Sh.Match -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(mc.copy(alpha = .2f)), contentAlignment = Alignment.Center) { Text(who.i, style = t(16, 600, mc)) }
                        Column(Modifier.weight(1f)) { Text(who.n, style = t(16, 500, ink)); Text(listOf(who.veh, who.plate).filter { it.isNotBlank() }.joinToString(" · "), style = t(12, 400, ink.copy(alpha = .7f))) }
                        Text("$etaMin min", style = t(16, 600, mc))
                    }
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(who.n + (if (atPickup) " is here" else " is on the way"), style = t(17, 500, ink))
                        Text(if (who.pin != null) "Give your rider this code to start: " + who.pin else "You will see the trip start here when " + (if (live.mode == 1) "your driver" else "your rider") + " begins it.", style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(top = 3.dp))
                    }
                    Ghost("Cancel", mc, ink) { cancel() }
                }
                Sh.Ride -> Column(Modifier.padding(vertical = 6.dp)) {
                    Text("On the way to " + to.n, style = t(17, 500, ink))
                    Text(Math.max(0, Math.ceil((eta * (1f - prog)).toDouble()).toInt()).toString() + " min left", style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(top = 3.dp))
                    Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(9.dp)).background(ov.copy(alpha = .1f))) { Box(Modifier.fillMaxWidth(prog).fillMaxHeight().background(mc)) }
                }
                Sh.Pay -> Column {
                    Column(Modifier.padding(vertical = 6.dp)) { Text("You have arrived", style = t(17, 500, ink)); Text("Pay " + who.n + " in cash", style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(top = 3.dp)) }
                    Row(verticalAlignment = Alignment.Bottom) { Text(live.fareAt(dist, if (live.mode == 2) 0 else tip), style = t(28, 600, ink)); Text(" UGX", style = t(12, 400, ink.copy(alpha = .65f)), modifier = Modifier.padding(bottom = 4.dp)) }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Mobile money", "Cash").forEachIndexed { i, n -> Pill(n, pm == i, mc, ink, ov) { pm = i } } }
                    Box(Modifier.padding(top = 10.dp).fillMaxWidth().clip(CircleShape).background(mc).clickable { st = Sh.Rate }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) { Text("I have paid", style = t(15, 600, Color(0xFF1A0D08))) }
                }
                Sh.Rate -> Column {
                    Column(Modifier.padding(vertical = 6.dp)) { Text("Paid. Thank you.", style = t(17, 500, ink)); Text("How was " + who.n + "?", style = t(12, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(top = 3.dp)) }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Worse", "Bad", "Okay", "Good", "Great").forEachIndexed { i, n -> Pill(n, rate == i, mc, ink, ov) { rate = i } } }
                    Box(Modifier.padding(top = 10.dp).fillMaxWidth().clip(CircleShape).background(mc).clickable { val id = tripId; if (id != null || lastTrip != null) scope.launch { Auth.api("POST", "/v1/go/$tripMode/trips/${id ?: lastTrip}/rate", JSONObject().put("stars", rate + 1)) }; onClose() }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) { Text("Done", style = t(15, 600, Color(0xFF1A0D08))) }
                }
            }
        }
        if (browse) HitchList(live, to, dark, mc) { browse = false }
    }
}

@Composable private fun animateSheet(low: Boolean) = androidx.compose.animation.core.animateFloatAsState(if (low) 1f else 0f, tween(550, easing = CubicBezierEasing(.2f, .9f, .3f, 1f)), label = "low")

@Composable
private fun Chip(label: String, on: Boolean, mc: Color, ink: Color, ov: Color, mod: Modifier, r: androidx.compose.ui.unit.Dp, tap: () -> Unit) {
    val sh = RoundedCornerShape(r)
    Box(mod.clip(sh).border(1.dp, if (on) mc.copy(alpha = if (r > 20.dp) 1f else .6f) else ov.copy(alpha = .14f), sh).background(if (on) mc.copy(alpha = .2f) else Color.Transparent).clickable { tap() }.padding(vertical = if (r > 20.dp) 8.dp else 10.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, style = t(14, 400, if (on) mc else ink), maxLines = 1)
    }
}

@Composable
private fun Pill(label: String, on: Boolean, mc: Color, ink: Color, ov: Color, tap: () -> Unit) {
    Box(Modifier.clip(CircleShape).background(if (on) mc.copy(alpha = .25f) else ov.copy(alpha = .08f)).clickable { tap() }.padding(horizontal = 14.dp, vertical = 10.dp)) { Text(label, style = t(14, 500, if (on) mc else ink)) }
}

@Composable
private fun Ghost(label: String, mc: Color, ink: Color, tap: () -> Unit) {
    Box(Modifier.padding(top = 10.dp).clip(CircleShape).background(mc.copy(alpha = .14f)).clickable { tap() }.padding(horizontal = 18.dp, vertical = 13.dp)) { Text(label, style = t(14, 500, ink)) }
}


/** GoHitch: not a hail. A list of rides drivers posted ahead (hitch_live.js): book a seat, pay the driver in cash, rate afterwards. */
@Composable
private fun HitchList(live: GoLive, to: GeoE, dark: Boolean, mc: Color, onClose: () -> Unit) {
    val ink = if (dark) Color(0xFFF2F7F4) else Color(0xFF1B2420)
    val scope = rememberCoroutineScope()
    var rides by remember { mutableStateOf<List<JSONObject>?>(null) }
    var mine by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var err by remember { mutableStateOf("") }
    var busyId by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val MSG = mapOf("gone" to "That ride just filled up or left. Pick another.", "not_enough_seats" to "Not enough seats left.", "already_booked" to "You already have a seat on this ride.", "phone_needed" to "Add your phone number in your account first, so the driver can reach you.")
    fun arr(j: JSONArray?): List<JSONObject> = if (j == null) emptyList() else (0 until j.length()).map { j.getJSONObject(it) }
    LaunchedEffect(tick) {
        if (Auth.token.isNullOrBlank()) { err = "Sign in first to see rides leaving near you."; rides = emptyList(); return@LaunchedEffect }
        val q = "lat=${live.hereLa}&lng=${live.hereLo}&toLat=${to.la}&toLng=${to.lo}"
        val r1 = Auth.api("GET", "/v1/go/hitch/rides?$q"); val r2 = Auth.api("GET", "/v1/go/hitch/mine")
        if (r1.first !in 200..299) { err = MSG[r1.second?.optString("error")] ?: "We could not load rides. Try again."; rides = emptyList(); return@LaunchedEffect }
        val m = if (r2.first in 200..299) arr(r2.second?.optJSONArray("rides")).filter { it.optString("role") == "rider" || it.has("mine") } else emptyList()
        val have = m.map { it.optString("id") }.toSet()
        mine = m; rides = arr(r1.second?.optJSONArray("rides")).filter { it.optString("id") !in have }
    }
    fun whenOf(ms: Long): String {
        val d = java.util.Calendar.getInstance().apply { timeInMillis = ms }; val n = java.util.Calendar.getInstance()
        val tm = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(ms))
        val days = Math.round((java.util.GregorianCalendar(d.get(1), d.get(2), d.get(5)).timeInMillis - java.util.GregorianCalendar(n.get(1), n.get(2), n.get(5)).timeInMillis) / 86400000.0).toInt()
        return (if (days == 0) "Today" else if (days == 1) "Tomorrow" else java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.US).format(java.util.Date(ms))) + ", " + tm
    }
    fun ugx(n: Long) = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(n)
    val card = if (dark) Color(0x1FFFFFFF) else Color(0x14000000)
    Box(Modifier.fillMaxSize().background(Color(0x73000000)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }, contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(if (dark) Color(0xFF14201B) else Color(0xFFFFFCF6))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }.verticalScrollCompat().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Text("Rides leaving near you", style = t(20, 500, ink), modifier = Modifier.padding(top = 6.dp))
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0x33808080)).clickable { onClose() }, contentAlignment = Alignment.Center) { Text("✕", style = t(14, 500, ink)) }
            }
            Text(to.n + " · drivers post these ahead of time. Book a seat and pay cash when you board.", style = t(14, 400, ink.copy(alpha = .7f)), modifier = Modifier.padding(bottom = 10.dp, top = 2.dp))
            if (err.isNotBlank()) Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x29FF7864)).padding(12.dp, 10.dp)) { Text(err, style = t(14, 400, ink)) }
            if (rides == null) Text("Looking…", style = t(14, 400, ink.copy(alpha = .7f)))
            mine.filter { !(it.optString("st") == "completed" && it.optJSONObject("mine")?.optBoolean("rated") == true) }.forEach { r ->
                val ms = r.optJSONObject("mine"); val dr = r.optJSONObject("driver"); val fr = r.optJSONObject("from"); val tt = r.optJSONObject("to"); val id = r.optString("id")
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp)).background(card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (r.optString("st") == "completed") {
                        Text("How was your ride?", style = t(16, 500, ink)); Text(dr?.optString("name").orEmpty() + " · " + fr?.optString("label") + " to " + tt?.optString("label"), style = t(13, 400, ink.copy(alpha = .7f)))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) { for (n in 1..5) Pill("$n★", false, mc, ink, ink) { scope.launch { Auth.api("POST", "/v1/go/hitch/rides/$id/rate", JSONObject().put("stars", n)); tick++ } } }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Your seat" + (if ((ms?.optInt("seats") ?: 1) > 1) "s" else "") + " (" + ms?.optInt("seats") + ")", style = t(16, 500, ink)); Text("UGX " + ugx(ms?.optLong("total") ?: 0L), style = t(16, 500, mc)) }
                        Text(whenOf(r.optLong("dep")) + " · " + fr?.optString("label") + " to " + tt?.optString("label"), style = t(13, 400, ink.copy(alpha = .7f)))
                        Text(dr?.optString("name").orEmpty() + (dr?.optString("model").orEmpty().let { if (it.isBlank()) "" else ", $it" }) + " · " + dr?.optString("plate").orEmpty(), style = t(13, 400, ink.copy(alpha = .7f)))
                        Text("Pay the driver in cash when you board.", style = t(13, 400, ink.copy(alpha = .7f)))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            val c = LocalContext.current
                            Pill("Call driver", false, mc, ink, ink) { try { c.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + dr?.optString("phone").orEmpty()))) } catch (e: Exception) { } }
                            Pill("Give up seat", false, mc, ink, ink) { scope.launch { Auth.api("POST", "/v1/go/hitch/rides/$id/unbook", JSONObject()); tick++ } }
                        }
                    }
                }
            }
            val rs = rides
            if (rs != null && rs.isEmpty() && err.isBlank()) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card).padding(14.dp)) { Text("No rides leave near you for this trip yet. Check again later, or hail a GoBoda or GoCab.", style = t(14, 400, ink.copy(alpha = .7f))) }
            rs?.forEach { r ->
                val dr = r.optJSONObject("driver"); val fr = r.optJSONObject("from"); val tt = r.optJSONObject("to"); val id = r.optString("id"); val left = r.optInt("left")
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp)).background(card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(whenOf(r.optLong("dep")), style = t(16, 500, ink)); Text("UGX " + ugx(r.optLong("price")) + " a seat", style = t(16, 500, mc)) }
                    Text((fr?.optString("label").orEmpty().ifBlank { "Pickup" }) + " to " + (tt?.optString("label").orEmpty().ifBlank { "Drop-off" }) + " · " + r.optString("away") + " km from you", style = t(13, 400, ink.copy(alpha = .7f)))
                    Text(dr?.optString("name").orEmpty() + (dr?.optString("model").orEmpty().let { if (it.isBlank()) "" else ", $it" }) + " · " + left + " seat" + (if (left > 1) "s" else "") + " left", style = t(13, 400, ink.copy(alpha = .7f)))
                    Box(Modifier.padding(top = 6.dp).clip(CircleShape).background(Color(0xFFFFB347)).clickable(enabled = busyId == null) {
                        busyId = id; err = ""
                        scope.launch { val r1 = Auth.api("POST", "/v1/go/hitch/rides/$id/book", JSONObject().put("seats", 1)); busyId = null; if (r1.first !in 200..299) err = MSG[r1.second?.optString("error")] ?: "We could not book that seat. Try again."; tick++ }
                    }.padding(horizontal = 18.dp, vertical = 13.dp)) { Text("Book a seat", style = t(15, 500, Color(0xFF2A1A00))) }
                }
            }
        }
    }
}

private fun Modifier.verticalScrollCompat(): Modifier = composed { this.verticalScroll(rememberScrollState()) }


@Composable
private fun PeakPill(mod: Modifier, tap: () -> Unit) {
    var on by remember { mutableStateOf(false) }   // the switch is the Peak Mode choice; the words open the offer page. (The fare engine is wired in the logic pass.)
    val amber = Color(0xFFFF9A3C)
    Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("⚡ Peak Mode", style = t(13, 500, if (on) amber else Color.Gray), modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tap() })
        SquashSwitch(on, amber, Color.Gray.copy(alpha = .3f)) { on = !on }
    }
}

/** ride-type glyphs: GoBoda (motorbike), GoCab (car), GoHitch (two riders sharing a seat) — interim vector marks until his picture icons arrive */
@Composable
internal fun RideGlyph(i: Int, col: Color) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val slug = listOf("goboda", "gocab", "gohitch").getOrNull(i)
    val bm = remember(slug) { if (slug == null) null else try { ctx.assets.open("goico/$slug.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } }
    if (bm != null) {   // his picture icon, its own aspect kept
        val ar = bm.width.toFloat() / bm.height; val bw = minOf(Math.sqrt(900.0 * ar).toFloat(), 28f * ar); val bh = bw / ar
        Box(Modifier.size(44.dp, 28.dp), contentAlignment = Alignment.Center) { androidx.compose.foundation.Image(bm, null, Modifier.size(bw.dp, bh.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit, filterQuality = androidx.compose.ui.graphics.FilterQuality.High) }
        return
    }
    androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
        val w = size.width; val sw = w * .09f; val st = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        when (i) {
            0 -> { drawCircle(col, w * .17f, Offset(w * .2f, w * .7f), style = st); drawCircle(col, w * .17f, Offset(w * .8f, w * .7f), style = st)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * .2f, w * .7f); lineTo(w * .45f, w * .42f); lineTo(w * .7f, w * .42f); lineTo(w * .8f, w * .7f); moveTo(w * .45f, w * .42f); lineTo(w * .38f, w * .3f); lineTo(w * .55f, w * .3f) }, col, style = st) }
            1 -> { drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * .08f, w * .68f); lineTo(w * .12f, w * .5f); lineTo(w * .28f, w * .3f); lineTo(w * .72f, w * .3f); lineTo(w * .88f, w * .5f); lineTo(w * .92f, w * .68f); close() }, col, style = st)
                drawCircle(col, w * .09f, Offset(w * .28f, w * .72f)); drawCircle(col, w * .09f, Offset(w * .72f, w * .72f)) }
            else -> { drawCircle(col, w * .13f, Offset(w * .32f, w * .3f), style = st); drawCircle(col, w * .13f, Offset(w * .68f, w * .3f), style = st)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * .12f, w * .82f); quadraticBezierTo(w * .32f, w * .45f, w * .5f, w * .82f); moveTo(w * .5f, w * .82f); quadraticBezierTo(w * .68f, w * .45f, w * .88f, w * .82f) }, col, style = st) }
        }
    }
}


/** WANO's favicon pin (outline pin, dot) as a map image: the tip sits on the bottom edge so it points at the place. */
private fun wanoPinBitmap(color: Int): android.graphics.Bitmap {
    val k = 1.5f; val bmp = android.graphics.Bitmap.createBitmap(90, 99, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp); c.translate(-20f * k, -12f * k); c.scale(k, k)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = android.graphics.Paint.Style.STROKE; strokeWidth = 7f; strokeJoin = android.graphics.Paint.Join.ROUND }
    val path = android.graphics.Path().apply { moveTo(50f, 75f); lineTo(66.77f, 55.24f); arcTo(android.graphics.RectF(28f, 19f, 72f, 63f), 40.3f, -260.6f, false); close() }
    c.drawPath(path, p); p.style = android.graphics.Paint.Style.FILL; c.drawCircle(50f, 41f, 6.5f, p)
    return bmp
}
