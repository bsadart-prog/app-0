package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* ---------------------------------------------------------------------------------------------------------------------------------------------
 * GoBus, native end to end for the passenger: pick two places from WANO's own locality index, pick a day, see the coaches, pick seats on the real
 * seat map, pay by mobile money, hold the ticket. Same backend as the web (the /v1/go/bus routes). Operator and driver cockpits stay on their own screens.
 * ------------------------------------------------------------------------------------------------------------------------------------------- */

private val BUS_HI = Color(0xFF7DD3FC)
private val BUS_MID = Color(0xFF2B8CF0)
private val BUS_DEEP = Color(0xFF0B3A66)
private val BUS_GOLD = Color(0xFFFFC857)
private val EAT: TimeZone = TimeZone.getTimeZone("Africa/Kampala")

private fun busHm(ms: Long): String = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = EAT }.format(Date(ms))
private fun busDay(ms: Long): String = SimpleDateFormat("EEE d MMM", Locale.US).apply { timeZone = EAT }.format(Date(ms))
private fun busIso(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = EAT }.format(Date(ms))
private fun busUgx(n: Long): String = "UGX " + String.format(Locale.US, "%,d", n)
private fun busDur(a: Long, b: Long): String { val m = ((b - a) / 60000L).coerceAtLeast(0); return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }
private fun JSONArray?.busStrs(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }
private fun JSONArray?.busObjs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun busErr(code: Int, body: String): String {
    if (code == 0) return "No network. Check your data and try again."
    if (code == 401) return "Sign in from your profile first, then come back."
    val e = try { JSONObject(body).optString("error") } catch (x: Exception) { "" }
    return when (e) {
        "bad_places" -> "Pick both places from the list."
        "bad_date" -> "Pick a date from today on."
        "seat_taken" -> "Someone just took one of those seats. Pick again."
        "bad_name" -> "Type each passenger's name."
        "bad_phone" -> "Type the mobile money number, like 0772 123 456."
        "bad_seats" -> "Pick between one and six seats."
        "rate_limited" -> "Too many tries. Wait a little."
        "sales_closed" -> "Tickets for this stop have closed."
        "own_bus" -> "This is your own bus."
        "conflict" -> "That changed just now. Try again."
        "off" -> "Bus tickets are paused for now."
        "" -> "Something went wrong. Try again."
        else -> "Could not do that ($e)."
    }
}

@Composable
fun GoBusScreen(onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf("search") }            // search | list | pick | wait | mine | ticket
    var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val here = remember { Locate.last(ctx) }; val gla = here?.latitude ?: 0.3476; val glo = here?.longitude ?: 32.5825
    LaunchedEffect(Unit) { Geo.load(ctx) }

    var fromQ by remember { mutableStateOf("") }; var toQ by remember { mutableStateOf("") }
    var fromE by remember { mutableStateOf<GeoE?>(null) }; var toE by remember { mutableStateOf<GeoE?>(null) }
    var active by remember { mutableStateOf(0) }
    val days = remember { (0..6).map { System.currentTimeMillis() + it * 86_400_000L } }
    var dayIx by remember { mutableStateOf(0) }
    var results by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var trip by remember { mutableStateOf<JSONObject?>(null) }; var segI by remember { mutableStateOf(0) }; var segJ by remember { mutableStateOf(0) }
    var sel by remember { mutableStateOf<List<String>>(emptyList()) }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }; var phone by remember { mutableStateOf("") }
    var feePct by remember { mutableStateOf(2) }; var maxSeats by remember { mutableStateOf(6) }
    var waitId by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf<List<JSONObject>>(emptyList()) }

    LaunchedEffect(step) { if (step != "wait") msg = "" }
    BackHandler {
        when (step) { "list" -> step = "search"; "pick" -> step = "list"; "wait" -> step = "mine"; "mine", "ticket" -> step = "search"; else -> onBack() }
    }
    LaunchedEffect(Unit) { val (cd, b) = Api.call("GET", "/v1/go/bus/cfg"); if (cd == 200) try { val cf = JSONObject(b).getJSONObject("cfg"); feePct = cf.optInt("feePct", 2); maxSeats = cf.optInt("maxSeats", 6) } catch (e: Exception) { } }

    // while the mobile-money prompt is open: ask the server every few seconds whether the seats turned paid
    LaunchedEffect(step, waitId) {
        if (step != "wait" || waitId.isEmpty()) return@LaunchedEffect
        var n = 0
        while (n < 60) {
            delay(3000); n++
            val (cd, b) = Api.call("GET", "/v1/go/bus/trips/$waitId")
            if (cd == 200) { val t = try { JSONObject(b).getJSONObject("trip") } catch (e: Exception) { null }
                if (t != null && t.optJSONArray("mine").busObjs().any { it.optString("st") == "paid" }) { trip = t; step = "ticket"; return@LaunchedEffect } }
        }
        msg = "Still waiting for the payment. If you approved it, open My tickets in a minute."
    }

    suspend fun loadMine() {
        busy = true; msg = ""
        val (cd, b) = Api.call("GET", "/v1/go/bus/mine")
        busy = false
        if (cd == 200) mine = try { JSONObject(b).optJSONArray("trips").busObjs() } catch (e: Exception) { emptyList() } else msg = busErr(cd, b)
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        // ---- hero: the ocean-blue band, a big coach, the title
        val big = step == "search"
        Box(Modifier.fillMaxWidth().height(if (big) 250.dp else 128.dp).clip(RoundedCornerShape(0.dp, 0.dp, 34.dp, 34.dp)).background(Brush.linearGradient(listOf(BUS_MID, BUS_DEEP)))) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 60.dp, y = (-50).dp).size(220.dp).clip(CircleShape).background(BUS_HI.copy(alpha = .16f)))
            Text("GOBUS", style = t(if (big) 76 else 44, 900, Color.White.copy(alpha = .09f)), maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = if (big) 40.dp else 8.dp))
            val art = remember { try { ctx.assets.open("goico/herobus.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } }
            if (art != null) Image(art, null, Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = if (big) 78.dp else 46.dp).width(if (big) 214.dp else 110.dp).height(if (big) 112.dp else 58.dp), contentScale = ContentScale.Fit)
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { if (step == "search") onBack() else step = "search" }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = .30f)).clickable { scope.launch { step = "mine"; loadMine() } }.padding(horizontal = 14.dp, vertical = 9.dp)) { Text("My tickets", style = t(13, 800, Color.White)) }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp, 0.dp, 20.dp, if (big) 18.dp else 14.dp)) {
                if (big) Text("COACHES ACROSS UGANDA", style = t(10, 800, Color.White.copy(alpha = .8f), 1.5))
                Text(when (step) { "search" -> "Where to?"; "list" -> "Pick your coach"; "pick" -> "Pick your seats"; "wait" -> "Approve payment"; "mine" -> "My tickets"; else -> "Your ticket" }, style = t(if (big) 34 else 24, 900, Color.White), maxLines = 1)
                if (big) Text("Choose your seat and ride in comfort.", style = t(13, 500, Color.White.copy(alpha = .9f)))
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 14.dp, 16.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (msg.isNotEmpty()) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFFF5A4D).copy(alpha = .14f)).border(1.dp, Color(0xFFFF5A4D).copy(alpha = .4f), RoundedCornerShape(14.dp)).padding(12.dp)) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(msg, style = t(13, 600, c.text)); if (msg.startsWith("Sign in")) Text("Sign in with Google", style = t(14, 900, BUS_HI), modifier = Modifier.clickable { scope.launch { val r = Auth.signIn(ctx as android.app.Activity); msg = r ?: "" } }.padding(vertical = 4.dp)) } }

            when (step) {
                "search" -> {
                    BusCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                BusPlace("From", fromQ, { fromQ = it; fromE = null }, active == 1, { active = if (it) 1 else if (active == 1) 0 else active }, gla, glo) { e -> fromE = e; fromQ = e.n; active = 0 }
                                BusPlace("To", toQ, { toQ = it; toE = null }, active == 2, { active = if (it) 2 else if (active == 2) 0 else active }, gla, glo) { e -> toE = e; toQ = e.n; active = 0 }
                            }
                            Box(Modifier.size(40.dp).clip(CircleShape).background(Brush.linearGradient(listOf(BUS_MID, BUS_DEEP))).clickable { val q = fromQ; val e = fromE; fromQ = toQ; fromE = toE; toQ = q; toE = e }, contentAlignment = Alignment.Center) { Text("⇅", style = t(17, 800, Color.White)) }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            days.forEachIndexed { k, ms ->
                                val on = k == dayIx
                                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Brush.linearGradient(listOf(BUS_MID, BUS_DEEP)) else Brush.linearGradient(listOf(c.surface2, c.surface2))).clickable { dayIx = k }.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(when (k) { 0 -> "Today"; 1 -> "Tomorrow"; else -> busDay(ms).substringBeforeLast(' ') }, style = t(13, 800, if (on) Color.White else c.text))
                                }
                            }
                        }
                        BusBtn(if (busy) "Looking…" else "Find buses") {
                            val a = fromE; val z = toE
                            if (a == null || z == null) { msg = "Pick both places from the list."; return@BusBtn }
                            if (busy) return@BusBtn
                            busy = true; msg = ""
                            scope.launch {
                                val (cd, b) = Api.call("GET", "/v1/go/bus/search?fromLat=${a.la}&fromLng=${a.lo}&toLat=${z.la}&toLng=${z.lo}&date=${busIso(days[dayIx])}")
                                busy = false
                                if (cd == 200) { results = try { JSONObject(b).optJSONArray("trips").busObjs() } catch (e: Exception) { emptyList() }; step = "list" } else msg = busErr(cd, b)
                            }
                        }
                    }
                    Text("Popular routes", style = t(16, 900, c.text))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BUS_POP.forEachIndexed { k, r ->
                            val g = BUS_GRADS[k % BUS_GRADS.size]
                            Column(Modifier.width(150.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(g)).clickable {
                                fromE = GeoE(r.a.first, r.a.second, r.a.third); fromQ = r.a.first; toE = GeoE(r.b.first, r.b.second, r.b.third); toQ = r.b.first; active = 0
                            }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(r.a.first, style = t(11, 700, Color.White.copy(alpha = .8f))); Text("→ " + r.b.first, style = t(17, 900, Color.White))
                                Text("about ${r.km} km · ${r.hrs}", style = t(11, 600, Color.White.copy(alpha = .85f)))
                            }
                        }
                    }
                    Text("Tap a route to fill it in, then pick a day and find buses.", style = t(11, 500, c.muted))
                    BusCard {
                        Text("How it works", style = t(16, 900, c.text))
                        listOf("1" to "Pick where you go and the day. You see every coach that stops at both places.", "2" to "Choose your seats on the coach's own seat map. Taken seats are greyed out.", "3" to "Approve the mobile money prompt on your phone. Your ticket and boarding code appear here.").forEach { (n, tx) ->
                            Row(verticalAlignment = Alignment.Top) { Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(BUS_MID, BUS_DEEP))), contentAlignment = Alignment.Center) { Text(n, style = t(12, 900, Color.White)) }; Text(tx, style = t(13, 500, c.text), modifier = Modifier.padding(start = 10.dp)) }
                        }
                    }
                    BusCard {
                        Text("Travel well", style = t(16, 900, c.text))
                        listOf("Be at the park 30 minutes before the coach leaves.", "Carry your national ID. Crossing a border? Carry your passport or travel permit too.", "Cancel before it leaves and your fare comes back. The ticket shows how much.", "Keep the boarding code on screen. The conductor checks it as you board.").forEach { Text("•  $it", style = t(13, 500, c.muted)) }
                    }
                }

                "list" -> {
                    BusCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("${fromQ} → ${toQ}", style = t(16, 800, c.text), maxLines = 2); Text(busDay(days[dayIx]) + " · " + results.size + (if (results.size == 1) " coach" else " coaches"), style = t(12, 500, c.muted)) }
                            Text("Change", style = t(13, 800, BUS_MID), modifier = Modifier.clickable { step = "search" }.padding(6.dp))
                        }
                    }
                    if (results.isEmpty()) BusCard { Text("No coaches on this route that day", style = t(15, 800, c.text)); Text("Try another date, or a nearby town the coaches stop at.", style = t(13, 500, c.muted)) }
                    val cos = results.map { it.optString("co") }.filter { it.isNotBlank() }.distinct()
                    val bctx = LocalContext.current
                    var coF by remember { mutableStateOf(try { bctx.getSharedPreferences("wano_bus", 0).getString("favco", "") ?: "" } catch (e: Exception) { "" }) }
                    var sortBy by remember { mutableStateOf("time") }
                    if (coF.isNotEmpty() && coF !in cos) coF = ""
                    if (results.size > 1) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (o in listOf("" to "All companies") + cos.map { it to it }) {
                                val on = coF == o.first
                                Text((if (o.first.isNotEmpty() && o.first == (try { bctx.getSharedPreferences("wano_bus", 0).getString("favco", "") } catch (e: Exception) { "" })) "★ " else "") + o.second, style = t(13, 800, if (on) Color.White else c.text), modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) Brush.linearGradient(listOf(BUS_MID, BUS_DEEP)) else Brush.linearGradient(listOf(c.surface2, c.surface2))).clickable { coF = o.first }.padding(14.dp, 9.dp))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (o in listOf("time" to "Earliest", "price" to "Cheapest", "stars" to "Best rated")) {
                                val on = sortBy == o.first
                                Text(o.second, style = t(12, 700, if (on) BUS_MID else c.muted), modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, if (on) BUS_MID else c.line, RoundedCornerShape(12.dp)).clickable { sortBy = o.first }.padding(11.dp, 6.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            if (coF.isNotEmpty()) Text("☆ My usual", style = t(12, 700, BUS_GOLD), modifier = Modifier.clickable { try { bctx.getSharedPreferences("wano_bus", 0).edit().putString("favco", coF).apply() } catch (e: Exception) { } }.padding(6.dp))
                        }
                    }
                    val shown = results.filter { coF.isEmpty() || it.optString("co") == coF }.let { l -> when (sortBy) { "price" -> l.sortedBy { it.optLong("fare") }; "stars" -> l.sortedByDescending { it.optDouble("stars", 0.0) }; else -> l.sortedBy { it.optLong("dep") } } }
                    shown.forEach { x ->
                        val dep = x.optLong("dep"); val arr = x.optLong("arr"); val left = x.optInt("left"); val stars = x.optDouble("stars", 0.0)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(22.dp)).clickable(enabled = left > 0) {
                            scope.launch {
                                busy = true; msg = ""; segI = x.optInt("i"); segJ = x.optInt("j")
                                val (cd, b) = Api.call("GET", "/v1/go/bus/trips/${x.optString("id")}?i=$segI&j=$segJ")
                                busy = false
                                if (cd == 200) { trip = try { JSONObject(b).getJSONObject("trip") } catch (e: Exception) { null }; sel = emptyList(); names = emptyMap(); if (trip != null) step = "pick" } else msg = busErr(cd, b)
                            }
                        }) {
                            Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(BUS_MID.copy(alpha = .22f), Color.Transparent))).padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(busHm(dep), style = t(26, 900, c.text)); Text("  ──  ", style = t(14, 500, c.muted)); Text(busHm(arr), style = t(26, 900, c.text))
                                    }
                                    Text(busDur(dep, arr) + (if (x.optInt("delay") > 0) " · running ${x.optInt("delay")} min late" else ""), style = t(12, 600, c.muted))
                                }
                                Column(horizontalAlignment = Alignment.End) { Text(busUgx(x.optLong("fare")), style = t(18, 900, BUS_MID)); Text("a seat", style = t(11, 500, c.muted)) }
                            }
                            Column(Modifier.padding(16.dp, 10.dp, 16.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(x.optString("co"), style = t(15, 800, c.text))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    BusChip(x.optString("clsName"), BUS_MID)
                                    if (stars > 0) BusChip("★ " + String.format(Locale.US, "%.1f", stars), BUS_GOLD)
                                    BusChip(if (left > 0) "$left seats left" else "Full", if (left in 1..5) Color(0xFFFF8A3C) else if (left > 0) Color(0xFF2DD6A1) else Color(0xFFFF5A4D))
                                    if (x.optBoolean("border")) BusChip("Crosses a border", Color(0xFFB58CFF))
                                }
                                Text(x.optString("from") + "  →  " + x.optString("to"), style = t(12, 500, c.muted))
                            }
                        }
                    }
                }

                "pick" -> {
                    val tr = trip
                    if (tr == null) { step = "list" } else {
                        val seg = tr.optJSONObject("seg"); val fare = seg?.optLong("fare") ?: 0L
                        val bus = tr.optJSONObject("bus"); val cols = bus?.optJSONArray("cols").busStrs().ifEmpty { listOf("A", "B", "C", "D") }
                        val taken = tr.optJSONArray("taken").busStrs().toSet(); val seats = tr.optJSONArray("seats").busStrs()
                        val rows = seats.groupBy { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }.toSortedMap()
                        BusCard {
                            Text((seg?.optString("from") ?: "") + " → " + (seg?.optString("to") ?: ""), style = t(17, 800, c.text))
                            Text(busHm(seg?.optLong("dep") ?: 0) + " → " + busHm(seg?.optLong("arr") ?: 0) + " · " + tr.optString("co") + " · " + busUgx(fare) + " a seat", style = t(12, 600, c.muted))
                        }
                        BusRouteMap(tr.optJSONObject("route")?.optJSONArray("stops").busObjs(), segI, segJ)
                        BusCard {
                            Text("Pick your seats", style = t(15, 800, c.text)); Text("Up to $maxSeats. The driver sits at the front.", style = t(12, 500, c.muted))
                            Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                                Column(Modifier.clip(RoundedCornerShape(26.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(26.dp)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("FRONT", style = t(10, 800, c.muted, 2.0)); Spacer(Modifier.weight(1f))
                                        Box(Modifier.size(30.dp).clip(CircleShape).border(2.dp, c.muted, CircleShape), contentAlignment = Alignment.Center) { Box(Modifier.size(8.dp).clip(CircleShape).background(c.muted)) }
                                    }
                                    rows.forEach { (r, row) ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            cols.forEachIndexed { k, cl ->
                                                if (k == cols.size / 2 && cols.size > 2) Spacer(Modifier.width(16.dp))
                                                val id = "$r$cl"
                                                if (id !in row) Spacer(Modifier.size(42.dp)) else {
                                                    val tk = id in taken; val on = id in sel
                                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                                        .background(if (on) Brush.linearGradient(listOf(BUS_MID, BUS_DEEP)) else Brush.linearGradient(listOf(if (tk) c.line else c.surface, if (tk) c.line else c.surface)))
                                                        .border(1.dp, if (on) BUS_HI else c.line, RoundedCornerShape(12.dp))
                                                        .clickable(enabled = !tk) { sel = if (on) sel - id else if (sel.size < maxSeats) sel + id else sel }, contentAlignment = Alignment.Center) {
                                                        Text(if (tk) "×" else id, style = t(12, 800, if (on) Color.White else if (tk) c.muted else c.text))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { BusKey("Free", c.surface, c.line); BusKey("Yours", BUS_MID, BUS_HI); BusKey("Taken", c.line, c.line) }
                        }
                        if (sel.isNotEmpty()) {
                            BusCard {
                                Text("Who is travelling", style = t(15, 800, c.text))
                                sel.forEach { s -> BusField(names[s] ?: "", "Name for seat $s", { v -> names = names + (s to v.take(40)) }) }
                                Text("Pay with mobile money", style = t(15, 800, c.text), modifier = Modifier.padding(top = 4.dp))
                                BusField(phone, "Mobile money number, e.g. 0772 123 456", { phone = it }, kb = KeyboardType.Phone)
                            }
                            val sub = fare * sel.size; val fee = Math.round(sub * feePct / 100.0)
                            BusCard {
                                Row { Text("${sel.size} × ${busUgx(fare)}", style = t(14, 500, c.text), modifier = Modifier.weight(1f)); Text(busUgx(sub), style = t(14, 800, c.text)) }
                                Row { Text("Mobile money fee ($feePct%)", style = t(12, 500, c.muted), modifier = Modifier.weight(1f)); Text(busUgx(fee), style = t(12, 600, c.muted)) }
                                Row { Text("Total", style = t(16, 900, c.text), modifier = Modifier.weight(1f)); Text(busUgx(sub + fee), style = t(20, 900, BUS_MID)) }
                                BusBtn(if (busy) "Sending prompt…" else "Pay ${busUgx(sub + fee)}") {
                                    if (busy) return@BusBtn
                                    if (sel.any { (names[it] ?: "").trim().length < 2 }) { msg = "Type each passenger's name."; return@BusBtn }
                                    val ph = phone.replace(" ", ""); if (!Regex("^(?:\\+?256|0)7\\d{8}$").matches(ph)) { msg = "Type the mobile money number, like 0772 123 456."; return@BusBtn }
                                    busy = true; msg = ""
                                    scope.launch {
                                        val body = JSONObject().put("i", segI).put("j", segJ).put("phone", ph).put("seats", JSONArray().also { a -> sel.forEach { s -> a.put(JSONObject().put("seat", s).put("name", (names[s] ?: "").trim())) } })
                                        val (cd, b) = Api.call("POST", "/v1/go/bus/trips/${tr.optString("id")}/book", body, idem = "bus-" + System.nanoTime())
                                        busy = false
                                        if (cd in 200..299) { waitId = tr.optString("id"); step = "wait" } else msg = busErr(cd, b)
                                    }
                                }
                                Text("Cancel before it leaves and get your fare back.", style = t(11, 500, c.muted))
                            }
                        }
                    }
                }

                "wait" -> BusCard {
                    Text("Check your phone", style = t(20, 900, c.text))
                    Text("A mobile money prompt is on its way to $phone. Approve it with your PIN. Your seats are held while you do.", style = t(14, 500, c.muted))
                    Text(if (msg.isEmpty()) "Waiting for the payment…" else "", style = t(13, 800, BUS_MID))
                    BusBtn("Go to My tickets") { scope.launch { step = "mine"; loadMine() } }
                }

                "mine" -> {
                    if (busy) Text("Opening…", style = t(14, 600, c.muted))
                    else if (mine.isEmpty() && msg.isEmpty()) BusCard { Text("No tickets yet", style = t(17, 900, c.text)); Text("When you buy a seat it shows here.", style = t(13, 500, c.muted)); BusBtn("Find a bus") { step = "search" } }
                    mine.forEach { m ->
                        val ro = m.optJSONObject("route"); val seatsS = m.optJSONArray("mine").busObjs().joinToString(", ") { it.optString("seat") }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(20.dp)).clickable { trip = m; waitId = ""; step = "ticket"; scope.launch {
                            val (cd, b) = Api.call("GET", "/v1/go/bus/trips/${m.optString("id")}"); if (cd == 200) try { trip = JSONObject(b).getJSONObject("trip") } catch (e: Exception) { } } }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text((ro?.optString("from") ?: "") + " → " + (ro?.optString("to") ?: ""), style = t(16, 800, c.text), modifier = Modifier.weight(1f)); BusChip(busStatus(m.optString("st")), BUS_MID) }
                            Text(busDay(m.optLong("dep")) + ", " + busHm(m.optLong("dep")) + " · " + m.optString("co"), style = t(12, 600, c.muted))
                            Text("Seat $seatsS", style = t(13, 800, c.text))
                        }
                    }
                }

                else -> {   // ticket
                    val tr = trip
                    if (tr == null) { step = "mine" } else {
                        val ro = tr.optJSONObject("route"); val bus = tr.optJSONObject("bus")
                        val tix = tr.optJSONArray("mine").busObjs()
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(26.dp))) {
                            Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(BUS_MID, BUS_DEEP))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(tr.optString("co").uppercase(), style = t(11, 800, Color.White.copy(alpha = .8f), 1.5))
                                Text((ro?.optString("from") ?: "") + " → " + (ro?.optString("to") ?: ""), style = t(24, 900, Color.White))
                                Text(busDay(tr.optLong("dep")) + " · departs " + busHm(tr.optLong("dep")) + " · " + (bus?.optString("name") ?: "") + (bus?.optString("plate")?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""), style = t(13, 600, Color.White.copy(alpha = .9f)))
                                Text(busStatus(tr.optString("st")), style = t(12, 800, BUS_GOLD))
                            }
                            tix.forEach { k ->
                                Column(Modifier.fillMaxWidth().padding(20.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(BUS_MID.copy(alpha = .18f)), contentAlignment = Alignment.Center) { Text(k.optString("seat"), style = t(18, 900, BUS_MID)) }
                                        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(k.optString("name"), style = t(15, 800, c.text)); Text(busTix(k.optString("st")) + " · " + busUgx(k.optLong("fare")), style = t(12, 600, c.muted)) }
                                    }
                                    val code = k.optString("code")
                                    if (code.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("BOARDING CODE", style = t(10, 800, c.muted, 2.0)); Text(code, style = t(34, 900, c.text, 6.0))
                                    }
                                    if (k.optBoolean("canCancel")) {
                                        val pc = k.optInt("refundPct")
                                        Text(if (busy) "Cancelling…" else "Cancel this seat" + (if (pc > 0) " · get $pc% back" else " · no refund now"), style = t(13, 800, Color(0xFFFF5A4D)), modifier = Modifier.clickable(enabled = !busy) {
                                            busy = true; msg = ""
                                            scope.launch {
                                                val (cd, b) = Api.call("POST", "/v1/go/bus/trips/${tr.optString("id")}/cancel-ticket", JSONObject().put("ticket", k.optString("id")))
                                                if (cd in 200..299) { val (c2, b2) = Api.call("GET", "/v1/go/bus/trips/${tr.optString("id")}"); if (c2 == 200) try { trip = JSONObject(b2).getJSONObject("trip") } catch (e: Exception) { } } else msg = busErr(cd, b)
                                                busy = false
                                            }
                                        }.padding(vertical = 6.dp))
                                    }
                                }
                            }
                        }
                        BusRouteMap(ro?.optJSONArray("stops").busObjs(), 0, (ro?.optJSONArray("stops")?.length() ?: 1) - 1)
                        Text("Show the boarding code to the conductor. It works without data once you have it on screen.", style = t(12, 500, c.muted))
                    }
                }
            }
        }
    }
}

private fun busStatus(s: String) = when (s) { "b_open" -> "Not left yet"; "b_go" -> "On the road"; "b_done" -> "Arrived"; "b_cancel" -> "Cancelled"; else -> s }
private fun busTix(s: String) = when (s) { "held" -> "Waiting for payment"; "paid" -> "Ready to board"; "boarded" -> "Boarded"; "noshow" -> "Did not board"; "cancelled" -> "Cancelled"; "refunded" -> "Refunded"; else -> s }

@Composable
private fun BusCard(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(BUS_MID.copy(alpha = .10f), c.surface))).border(1.dp, Brush.linearGradient(listOf(BUS_HI.copy(alpha = .55f), c.line)), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun BusBtn(label: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(BUS_MID, BUS_DEEP))).clickable { onClick() }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) { Text(label, style = t(16, 900, Color.White)) }
}

@Composable
private fun BusChip(text: String, col: Color) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(col.copy(alpha = .16f)).padding(horizontal = 9.dp, vertical = 4.dp)) { Text(text, style = t(11, 800, col)) }
}

@Composable
private fun BusKey(label: String, fill: Color, edge: Color) {
    val c = LocalWano.current
    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(fill).border(1.dp, edge, RoundedCornerShape(4.dp))); Text("  $label", style = t(11, 600, c.muted)) }
}

@Composable
private fun BusField(v: String, hint: String, onV: (String) -> Unit, kb: KeyboardType = KeyboardType.Text, onFocus: (Boolean) -> Unit = {}) {
    val c = LocalWano.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 13.dp)) {
        if (v.isEmpty()) Text(hint, style = t(15, 500, c.muted))
        BasicTextField(v, onV, singleLine = true, textStyle = t(15, 600, c.text), cursorBrush = SolidColor(BUS_HI), keyboardOptions = KeyboardOptions(keyboardType = kb), modifier = Modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) })
    }
}

/** A place field that searches WANO's own locality index as you type and lists the best matches under itself. */
@Composable
private fun BusPlace(label: String, q: String, onQ: (String) -> Unit, open: Boolean, onFocus: (Boolean) -> Unit, gla: Double, glo: Double, onPick: (GeoE) -> Unit) {
    val c = LocalWano.current
    var sugg by remember { mutableStateOf<List<GeoE>>(emptyList()) }
    LaunchedEffect(q, open) {
        if (!open || q.length < 2) { sugg = emptyList(); return@LaunchedEffect }
        delay(150)
        sugg = withContext(Dispatchers.Default) { Geo.search(q, gla, glo) }
    }
    BusField(q, if (label == "From") "Town or village you leave from" else "Town or village you go to", onQ, onFocus = onFocus)
    if (open && sugg.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp))) {
        sugg.forEach { e ->
            Column(Modifier.fillMaxWidth().clickable { onPick(e) }.padding(14.dp, 10.dp)) {
                Text(e.n, style = t(14, 700, c.text)); if (e.d.isNotEmpty()) Text(e.d, style = t(11, 500, c.muted))
            }
        }
    }
}


private class BusPop(val a: Triple<String, Double, Double>, val b: Triple<String, Double, Double>, val km: Int, val hrs: String)
private val BUS_POP = listOf(
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Mbale", 1.0821, 34.1751), 225, "4 to 5 hrs"),
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Gulu", 2.7746, 32.2990), 340, "5 to 6 hrs"),
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Mbarara", -0.6072, 30.6545), 270, "4 to 5 hrs"),
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Fort Portal", 0.6710, 30.2750), 300, "5 to 6 hrs"),
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Jinja", 0.4244, 33.2042), 85, "1.5 to 2 hrs"),
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Kabale", -1.2490, 29.9899), 420, "7 to 8 hrs"),
    BusPop(Triple("Kampala", 0.3476, 32.5825), Triple("Arua", 3.0303, 30.9107), 480, "8 to 9 hrs"),
)
private val BUS_GRADS = listOf(listOf(Color(0xFF2B8CF0), Color(0xFF0B3A66)), listOf(Color(0xFF7C5CFF), Color(0xFF2B1B7A)), listOf(Color(0xFF14B8A6), Color(0xFF0B4A4F)), listOf(Color(0xFFFF8A3C), Color(0xFF8A2C0B)))

/** a little living scene: sky, sun, two hill layers, a road with moving dashes and a coach driving along it */
@Composable
private fun BusRoadScene() {
    val ctx = LocalContext.current
    val art = remember { try { ctx.assets.open("goico/gobus.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } }
    val tr = rememberInfiniteTransition(label = "scene")
    val drive by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "drive")
    val dash by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "dash")
    val sun by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "sun")
    val bob by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    Canvas(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(26.dp))) {
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF3AA0F5), Color(0xFFBFE6FF), Color(0xFFFFE9C2)), 0f, h * .7f))
        val sx = w * .78f; val sy = h * .30f
        drawCircle(Color(0xFFFFD66B).copy(alpha = .35f), 34.dp.toPx(), Offset(sx, sy)); drawCircle(Color(0xFFFFE08A), 20.dp.toPx(), Offset(sx, sy))
        for (k in 0 until 10) { val a = (k / 10f + sun) * 6.2832f; drawLine(Color(0xFFFFE08A).copy(alpha = .7f), Offset(sx + Math.cos(a.toDouble()).toFloat() * 26.dp.toPx(), sy + Math.sin(a.toDouble()).toFloat() * 26.dp.toPx()), Offset(sx + Math.cos(a.toDouble()).toFloat() * 34.dp.toPx(), sy + Math.sin(a.toDouble()).toFloat() * 34.dp.toPx()), 2.dp.toPx(), StrokeCap.Round) }
        val far = Path().apply { moveTo(0f, h * .66f); cubicTo(w * .18f, h * .40f, w * .34f, h * .72f, w * .52f, h * .54f); cubicTo(w * .70f, h * .38f, w * .86f, h * .66f, w, h * .50f); lineTo(w, h); lineTo(0f, h); close() }
        drawPath(far, Color(0xFF5FA66B).copy(alpha = .75f))
        val near = Path().apply { moveTo(0f, h * .76f); cubicTo(w * .22f, h * .60f, w * .42f, h * .84f, w * .64f, h * .68f); cubicTo(w * .80f, h * .58f, w * .92f, h * .74f, w, h * .66f); lineTo(w, h); lineTo(0f, h); close() }
        drawPath(near, Color(0xFF2F8F57))
        drawRect(Color(0xFF2A3342), Offset(0f, h * .78f), androidx.compose.ui.geometry.Size(w, h * .22f))
        drawRect(Color(0xFFFFC857).copy(alpha = .9f), Offset(0f, h * .78f), androidx.compose.ui.geometry.Size(w, 2.dp.toPx()))
        val seg = 34.dp.toPx(); var x = -seg + dash * seg * 1.0f
        while (x < w) { drawLine(Color.White.copy(alpha = .85f), Offset(x, h * .90f), Offset(x + seg * .5f, h * .90f), 3.dp.toPx(), StrokeCap.Round); x += seg }
        if (art != null) {
            val bw = 120.dp.toPx(); val bh = bw * art.height / art.width; val bx = -bw + (w + bw * 2f) * drive; val by = h * .90f - bh + bob * 2.dp.toPx()
            drawImage(art, srcOffset = androidx.compose.ui.unit.IntOffset.Zero, srcSize = androidx.compose.ui.unit.IntSize(art.width, art.height), dstOffset = androidx.compose.ui.unit.IntOffset(bx.toInt(), by.toInt()), dstSize = androidx.compose.ui.unit.IntSize(bw.toInt(), bh.toInt()))
        }
    }
}

/** the route drawn from the stops' own coordinates, the chosen stretch lit, a bus dot gliding along it */
@Composable
private fun BusRouteMap(stops: List<JSONObject>, i: Int, j: Int) {
    val c = LocalWano.current
    val pts = stops.filter { it.has("lat") && it.has("lng") }
    if (pts.size < 2) return
    val tr = rememberInfiniteTransition(label = "route")
    val p by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "p")
    val pulse by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1400)), label = "pulse")
    BusCard {
        Text("The route", style = t(15, 800, c.text))
        Canvas(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(BUS_DEEP.copy(alpha = .55f), BUS_MID.copy(alpha = .25f))))) {
            val la = pts.map { it.optDouble("lat") }; val lo = pts.map { it.optDouble("lng") }
            val minLa = la.min(); val maxLa = la.max(); val minLo = lo.min(); val maxLo = lo.max()
            val pad = 28.dp.toPx(); val sp = maxOf(maxLo - minLo, (maxLa - minLa) * 1.2, 0.05)
            val sc = minOf((size.width - pad * 2) / sp, (size.height - pad * 2) / (sp / 1.2)).toFloat()
            val ox = (size.width - ((maxLo - minLo) * sc).toFloat()) / 2f; val oy = (size.height - ((maxLa - minLa) * sc * 1.2f).toFloat()) / 2f
            val xy = pts.indices.map { k -> Offset(ox + ((lo[k] - minLo) * sc).toFloat(), size.height - oy - ((la[k] - minLa) * sc * 1.2f).toFloat()) }
            for (g in 1..3) { drawLine(Color.White.copy(alpha = .05f), Offset(size.width * g / 4f, 0f), Offset(size.width * g / 4f, size.height), 1f); drawLine(Color.White.copy(alpha = .05f), Offset(0f, size.height * g / 4f), Offset(size.width, size.height * g / 4f), 1f) }
            val all = Path().apply { moveTo(xy[0].x, xy[0].y); for (k in 1 until xy.size) lineTo(xy[k].x, xy[k].y) }
            drawPath(all, Color.White.copy(alpha = .22f), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))))
            val a = i.coerceIn(0, xy.size - 1); val b = j.coerceIn(a, xy.size - 1)
            val lit = Path().apply { moveTo(xy[a].x, xy[a].y); for (k in a + 1..b) lineTo(xy[k].x, xy[k].y) }
            drawPath(lit, BUS_HI, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
            // the bus dot walks the lit stretch
            val lens = (a until b).map { k -> Math.hypot((xy[k + 1].x - xy[k].x).toDouble(), (xy[k + 1].y - xy[k].y).toDouble()).toFloat() }; val tot = lens.sum().coerceAtLeast(1f)
            var d = p * tot; var k = 0; while (k < lens.size - 1 && d > lens[k]) { d -= lens[k]; k++ }
            if (lens.isNotEmpty()) { val f = (d / lens[k].coerceAtLeast(1f)).coerceIn(0f, 1f); val bp = Offset(xy[a + k].x + (xy[a + k + 1].x - xy[a + k].x) * f, xy[a + k].y + (xy[a + k + 1].y - xy[a + k].y) * f)
                drawCircle(BUS_GOLD.copy(alpha = .35f * (1f - pulse)), (8f + 18f * pulse).dp.toPx(), bp); drawCircle(BUS_GOLD, 6.dp.toPx(), bp); drawCircle(Color.White, 2.5.dp.toPx(), bp) }
            xy.forEachIndexed { k, o -> val on = k in a..b; drawCircle(if (on) Color.White else Color.White.copy(alpha = .4f), (if (k == a || k == b) 7.dp else 4.dp).toPx(), o); if (k == a || k == b) drawCircle(if (k == a) Color(0xFF2DD6A1) else Color(0xFFFF8A3C), 4.dp.toPx(), o) }
        }
        val a = i.coerceIn(0, pts.size - 1); val b = j.coerceIn(a, pts.size - 1)
        pts.forEachIndexed { k, s -> if (k in a..b) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (k == a) Color(0xFF2DD6A1) else if (k == b) Color(0xFFFF8A3C) else BUS_HI))
            Text(s.optString("name"), style = t(13, if (k == a || k == b) 800 else 600, c.text), modifier = Modifier.padding(start = 10.dp).weight(1f))
            if (s.optBoolean("border")) BusChip("Border", Color(0xFFB58CFF))
        } }
    }
}
