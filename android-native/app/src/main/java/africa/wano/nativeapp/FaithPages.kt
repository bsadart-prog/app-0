package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.animation.Crossfade
import coil.imageLoader
import coil.request.ImageRequest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/* ---------------------------------------------------------------------------------------------------------------------------------
 * Faith, one native page per faith. Islam carries its own prayer times, zakat, fitr and sadaqah inside it. Every other faith gets the
 * live card that suits it (season, Sabbath, week) and the tools its people actually use: services, giving, prayer list, fasting,
 * the rosary. What a person adds is kept on the phone.
 * ------------------------------------------------------------------------------------------------------------------------------ */

private fun faithPrefs(ctx: android.content.Context) = ctx.getSharedPreferences("wano_faith", 0)
private fun faithJson(ctx: android.content.Context, key: String): JSONArray = try { JSONArray(faithPrefs(ctx).getString(key, "[]")) } catch (e: Exception) { JSONArray() }
private val DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private fun toolsOf(key: String): List<String> = when (key) {
    "islam" -> listOf("Prayer times", "Zakat", "Fitr & Ushr", "Sadaqah", "Services")
    "catholic" -> listOf("Services", "Rosary", "Giving", "Prayer list", "Fasting")
    "jehovahs-witnesses" -> listOf("Meetings", "Giving")
    "traditional" -> listOf("Gatherings", "Contributions", "Notes")
    "hindu" -> listOf("Services", "Giving", "Prayer list", "Fasting")
    "bahai" -> listOf("Gatherings", "Giving", "Prayer list", "Fasting")
    "jewish-abayudaya" -> listOf("Services", "Giving", "Prayer list")
    else -> listOf("Services", "Giving", "Prayer list", "Fasting")
}

private fun liveKind(key: String): String? = when (key) {
    "islam" -> "prayer"; "sda" -> "sabbath"; "jewish-abayudaya" -> "sabbath-jew"; "orthodox" -> "season-orth"
    "catholic", "anglican", "lutheran", "methodist", "presbyterian", "baptist", "salvation-army", "pentecostal" -> "season-west"
    else -> null
}

@Composable
internal fun FaithPageScreen(key: String, onBack: () -> Unit, onChat: (String) -> Unit, onHub: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    val d = remember(key) { try { JSONObject(ctx.assets.open("faith.json").bufferedReader().use { it.readText() }).getJSONObject(key) } catch (e: Exception) { null } } ?: return
    BackHandler { onBack() }
    val rgb = remember(key) { d.optString("rgb", "40,86,160").split(",").map { it.trim().toIntOrNull() ?: 90 } }
    val acc = Color(rgb[0], rgb[1], rgb[2]); val deep = Color(rgb[0] / 4, rgb[1] / 4, rgb[2] / 4)
    val tools = remember(key) { toolsOf(key) }; var tab by remember(key) { mutableStateOf(0) }
    // billboard-ready: thin with words only; opens up smoothly when the faith's pictures are pushed onto it (WANO admin, and later the leaders)
    val art = remember(key) { if (key == "islam") HeroArt.load(ctx, "H13-C01") else null }
    val cat = remember(key) { "H13-C%02d".format(FAITH_ORDER.indexOf(key) + 1) }
    var pics by remember(key) { mutableStateOf<List<android.graphics.Bitmap>>(emptyList()) }
    LaunchedEffect(key) { val out = ArrayList<android.graphics.Bitmap>(); for (u in Api.heroPics(cat)) try { val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(u).allowHardware(false).size(1000).build()); (r.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { out.add(it) } } catch (e: Exception) { }; pics = out }
    val heroH by animateDpAsState(if (key == "islam") 350.dp else if (pics.isEmpty() && art == null) 200.dp else 290.dp, tween(520, easing = FastOutSlowInEasing), label = "heroH")
    var pi by remember(key) { mutableStateOf(0) }; LaunchedEffect(pics) { while (pics.size > 1) { delay(5000); pi = (pi + 1) % pics.size } }
    val tr = rememberInfiniteTransition(label = "faith")
    val spin by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "spin")
    val drift by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "drift")
    val glow by tr.animateFloat(0.55f, 1f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxWidth().height(heroH).clip(RoundedCornerShape(0.dp, 0.dp, 34.dp, 34.dp)).background(Brush.linearGradient(listOf(acc, deep)))) {
            if (pics.isNotEmpty()) { Crossfade(pi.coerceIn(0, pics.size - 1), animationSpec = tween(900), label = "pic") { i -> Image(pics[i].asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }; Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .62f))))) }
            Canvas(Modifier.matchParentSize()) {
                val cx = size.width * .80f; val cy = size.height * .42f
                drawCircle(Color.White.copy(alpha = .10f * glow), size.height * .62f, Offset(cx, cy))
                // a slowly turning lattice: two squares and a ring, the geometry every tradition draws in its own way
                for (ring in 1..3) {
                    val r = size.height * (.16f + .11f * ring)
                    val p = Path(); val n = 8
                    for (k in 0..n) { val a = Math.toRadians((spin * (if (ring % 2 == 0) -1 else 1) / ring + k * 360.0 / n)); val x = cx + (r * Math.cos(a)).toFloat(); val y = cy + (r * Math.sin(a)).toFloat(); if (k == 0) p.moveTo(x, y) else p.lineTo(x, y) }
                    drawPath(p, Color.White.copy(alpha = .16f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(Color.White.copy(alpha = .08f), r, Offset(cx, cy), style = Stroke(1.dp.toPx()))
                }
                // motes of light rising
                for (k in 0 until 14) { val ph = (drift + k / 14f) % 1f; val x = size.width * ((k * 37 % 100) / 100f); val y = size.height * (1.05f - ph * 1.15f); drawCircle(Color.White.copy(alpha = (.5f * (1f - ph)).coerceAtLeast(0f)), (1.5f + (k % 3)).dp.toPx(), Offset(x, y)) }
            }
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = .30f)).clickable { onChat("faith-$key") }.padding(horizontal = 14.dp, vertical = 9.dp)) { Text("Join the room", style = t(13, 800, Color.White)) }
            }
            if (art != null && pics.isEmpty()) Image(art, null, Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = if (key == "islam") 128.dp else 10.dp).height(if (key == "islam") 150.dp else 170.dp), contentScale = ContentScale.Fit, alignment = Alignment.BottomEnd)
            if (key == "islam") PrayerStrip(acc, Modifier.align(Alignment.BottomCenter).padding(14.dp, 0.dp, 14.dp, 16.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(22.dp, 0.dp, if (art != null && pics.isEmpty()) 150.dp else 22.dp, if (key == "islam") 140.dp else 20.dp)) {
                Text(d.optString("term").uppercase() + "S · " + d.optString("leader").uppercase(), style = t(10, 800, Color.White.copy(alpha = .8f), 1.4), maxLines = 1)
                Text(d.optString("name"), style = t(if (d.optString("name").length > 18) 23 else 29, 900, Color.White), maxLines = 2)
                Text(d.optString("tag"), style = t(12, 500, Color.White.copy(alpha = .9f)), maxLines = 1)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 14.dp, 16.dp, 140.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            liveKind(key)?.let { k -> if (k != "prayer")
                FaCard(acc) {
                    FaithLive(k, acc, c.text, true)
                    if (k == "prayer") FaithLive("hijri", acc, c.text)
                }
            } ?: FaWeek(acc, key)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tools.forEachIndexed { i, n ->
                    val on = tab == i
                    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Brush.linearGradient(listOf(acc, deep)) else Brush.linearGradient(listOf(c.surface2, c.surface2))).clickable { tab = i }.padding(16.dp, 9.dp)) { Text(n, style = t(14, 700, if (on) Color.White else c.text)) }
                }
            }
            when (tools.getOrNull(tab)) {
                "Prayer times" -> PrayerTab(); "Zakat" -> ZakatTab(); "Fitr & Ushr" -> FitrUshrTab(); "Sadaqah" -> SadaqahTab()
                "Services", "Meetings", "Gatherings" -> FaServices(key, d, acc, deep, tools[tab])
                "Giving", "Contributions" -> FaGiving(key, acc, deep, tools[tab])
                "Prayer list", "Notes" -> FaList(key, tools[tab], acc, deep)
                "Fasting" -> FaFast(key, acc, deep)
                "Rosary" -> FaRosary(acc, deep)
            }
            FaCard(acc) {
                Text("In your area", style = t(16, 900, c.text)); Text("Examples. Live ones appear as ${d.optString("term").lowercase()}s join WANO.", style = t(11, 500, c.muted))
                val inst = d.optJSONArray("inst"); if (inst != null) for (i in 0 until inst.length()) { val p = inst.optJSONArray(i) ?: continue
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(acc.copy(alpha = .2f)), contentAlignment = Alignment.Center) { Text(p.optString(0).take(1), style = t(16, 900, acc)) }
                        Column(Modifier.padding(start = 10.dp)) { Text(p.optString(0), style = t(14, 800, c.text), maxLines = 1); Text(p.optString(1), style = t(12, 500, c.muted), maxLines = 1) } } }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, acc.copy(alpha = .6f), RoundedCornerShape(14.dp)).clickable { onHub() }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Text("Find a ${d.optString("term").lowercase()} near you", style = t(14, 800, acc)) }
            }
            val pr = d.optJSONArray("promises"); if (pr != null && pr.length() > 0) FaCard(acc) {
                Text("How WANO treats this", style = t(16, 900, c.text)); for (i in 0 until pr.length()) Text("•  " + pr.optString(i), style = t(13, 500, c.muted))
            }
        }
    }
}

@Composable private fun FaCard(acc: Color, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(acc.copy(alpha = .12f), c.surface))).border(1.dp, Brush.linearGradient(listOf(acc.copy(alpha = .55f), c.line)), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable private fun FaField(v: String, hint: String, kb: KeyboardType = KeyboardType.Text, onV: (String) -> Unit) {
    val c = LocalWano.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp)) {
        if (v.isEmpty()) Text(hint, style = t(14, 500, c.muted))
        BasicTextField(v, onV, singleLine = true, textStyle = t(14, 600, c.text), cursorBrush = SolidColor(c.text), keyboardOptions = KeyboardOptions(keyboardType = kb), modifier = Modifier.fillMaxWidth())
    }
}

@Composable private fun FaBtn(label: String, acc: Color, deep: Color, mod: Modifier = Modifier, onClick: () -> Unit) {
    Box(mod.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(acc, deep))).clickable { onClick() }.padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) { Text(label, style = t(14, 900, Color.White)) }
}

/** the week as seven dots, today lit: for the faiths with no day-driven calendar card */
@Composable private fun FaWeek(acc: Color, key: String) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30000); now = LocalDateTime.now() } }
    val dow = now.dayOfWeek.value % 7
    val svc = remember(key, now.minute) { faithJson(ctx, "svc_$key") }
    FaCard(acc) {
        Text("This week", style = t(16, 900, c.text))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DAYS.forEachIndexed { i, n ->
                val has = (0 until svc.length()).any { svc.optJSONObject(it)?.optInt("d") == i }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(if (i == dow) acc else c.surface2).border(1.dp, if (has) acc else c.line, CircleShape), contentAlignment = Alignment.Center) { Text(n.take(1), style = t(14, 900, if (i == dow) Color.White else c.text)) }
                    Text(n, style = t(10, 600, c.muted), modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Text("A ringed day has a service you added.", style = t(11, 500, c.muted))
    }
}

/** the person's own service times: the next one counts down */
@Composable private fun FaServices(key: String, d: JSONObject, acc: Color, deep: Color, title: String) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var items by remember(key) { mutableStateOf(faithJson(ctx, "svc_$key")) }
    var label by remember { mutableStateOf("") }; var time by remember { mutableStateOf("") }; var day by remember { mutableStateOf(0) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(20000); now = LocalDateTime.now() } }
    fun save(a: JSONArray) { items = a; faithPrefs(ctx).edit().putString("svc_$key", a.toString()).apply() }
    val list = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
    fun nextIn(o: JSONObject): Long { val hh = o.optString("t").split(":"); val h = hh.getOrNull(0)?.toIntOrNull() ?: 0; val m = hh.getOrNull(1)?.toIntOrNull() ?: 0
        var dt = now.toLocalDate().plusDays(((o.optInt("d") - (now.dayOfWeek.value % 7) + 7) % 7).toLong()).atTime(h, m); if (dt.isBefore(now)) dt = dt.plusDays(7)
        return java.time.Duration.between(now, dt).toMinutes() }
    val next = list.minByOrNull { nextIn(it) }
    FaCard(acc) {
        Text(title, style = t(16, 900, c.text))
        if (next != null) { val m = nextIn(next); Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(acc, deep))).padding(14.dp)) { Column {
            Text("NEXT", style = t(10, 800, Color.White.copy(alpha = .8f), 1.4)); Text(next.optString("l"), style = t(18, 900, Color.White)); Text(DAYS[next.optInt("d")] + " " + next.optString("t") + " · in " + (if (m >= 1440) "${m / 1440} d ${(m % 1440) / 60} h" else if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"), style = t(13, 600, Color.White.copy(alpha = .9f))) } } }
        else Text("Add the times your own place keeps. The next one counts down here.", style = t(13, 500, c.muted))
        list.forEachIndexed { i, o -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(DAYS[o.optInt("d")] + " " + o.optString("t"), style = t(13, 800, acc), modifier = Modifier.width(84.dp)); Text(o.optString("l"), style = t(14, 600, c.text), modifier = Modifier.weight(1f), maxLines = 1)
            Text("✕", style = t(14, 800, c.muted), modifier = Modifier.clickable { val a = JSONArray(); list.forEachIndexed { j, x -> if (j != i) a.put(x) }; save(a) }.padding(8.dp)) } }
        Text("Add a time", style = t(13, 800, c.muted))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { DAYS.forEachIndexed { i, n -> Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (day == i) acc else c.surface2).clickable { day = i }.padding(12.dp, 7.dp)) { Text(n, style = t(12, 800, if (day == i) Color.White else c.text)) } } }
        FaField(label, "Name, e.g. Morning service") { label = it }
        val slots = d.optJSONArray("slots"); if (slots != null) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (i in 0 until slots.length()) { val s = slots.optString(i); Box(Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, c.line, RoundedCornerShape(12.dp)).clickable { time = s }.padding(11.dp, 6.dp)) { Text(s, style = t(12, 700, c.muted)) } } }
        FaField(time, "Time, 24 hour, e.g. 09:00", KeyboardType.Number) { time = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }
        FaBtn("Add", acc, deep, Modifier.fillMaxWidth()) {
            val ok = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(time)
            if (ok) { val a = JSONArray(); list.forEach { a.put(it) }; a.put(JSONObject().put("d", day).put("t", time.padStart(5, '0')).put("l", label.ifBlank { "Service" })); save(a); label = ""; time = "" }
        }
    }
}

/** giving: tithe or offering worked out, and a private record that adds itself up for the month */
@Composable private fun FaGiving(key: String, acc: Color, deep: Color, title: String) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var income by remember { mutableStateOf("") }; var pct by remember { mutableStateOf("10") }; var amt by remember { mutableStateOf("") }; var memo by remember { mutableStateOf("") }
    var log by remember(key) { mutableStateOf(faithJson(ctx, "give_$key")) }
    val inc = income.replace(",", "").toDoubleOrNull() ?: 0.0; val p = pct.toDoubleOrNull() ?: 0.0
    val ym = LocalDate.now().toString().take(7)
    val rows = (0 until log.length()).mapNotNull { log.optJSONObject(it) }
    val month = rows.filter { it.optString("d").startsWith(ym) }.sumOf { it.optDouble("a") }
    fun fmt(v: Double) = "UGX " + java.text.NumberFormat.getIntegerInstance().format(Math.round(v))
    FaCard(acc) {
        Text(title, style = t(16, 900, c.text)); Text("Work it out, then keep a private record. Giving goes straight to your own place.", style = t(12, 500, c.muted))
        FaField(income, "Your income this month (UGX)", KeyboardType.Number) { income = it.filter { ch -> ch.isDigit() || ch == ',' }.take(12) }
        FaField(pct, "Percent to give", KeyboardType.Decimal) { pct = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) }
        if (inc > 0 && p > 0) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(acc.copy(alpha = .16f)).padding(12.dp)) { Text("${pct}% of your income is " + fmt(inc * p / 100), style = t(15, 800, c.text)) }
        Text("Record a gift", style = t(13, 800, c.muted)); FaField(amt, "Amount (UGX)", KeyboardType.Number) { amt = it.filter { ch -> ch.isDigit() }.take(10) }; FaField(memo, "Note, e.g. Tithe, building fund") { memo = it }
        FaBtn("Save to my record", acc, deep, Modifier.fillMaxWidth()) { val v = amt.toDoubleOrNull() ?: 0.0; if (v > 0) { val a = JSONArray(); rows.forEach { a.put(it) }; a.put(JSONObject().put("d", LocalDate.now().toString()).put("a", v).put("n", memo.ifBlank { "Gift" })); log = a; faithPrefs(ctx).edit().putString("give_$key", a.toString()).apply(); amt = ""; memo = "" } }
        if (rows.isNotEmpty()) { Text("This month: " + fmt(month), style = t(15, 900, acc)); rows.takeLast(5).reversed().forEach { Row { Text(it.optString("d").takeLast(5) + "  " + it.optString("n"), style = t(12, 500, c.muted), modifier = Modifier.weight(1f)); Text(fmt(it.optDouble("a")), style = t(12, 700, c.text)) } } }
    }
}

/** a short list the person keeps: prayers, or notes. Tick one when it is answered or done. */
@Composable private fun FaList(key: String, title: String, acc: Color, deep: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var items by remember(key, title) { mutableStateOf(faithJson(ctx, "list_${key}_$title")) }; var cur by remember { mutableStateOf("") }
    val rows = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
    fun save(a: JSONArray) { items = a; faithPrefs(ctx).edit().putString("list_${key}_$title", a.toString()).apply() }
    FaCard(acc) {
        Text(title, style = t(16, 900, c.text)); Text("Private, kept on this phone.", style = t(12, 500, c.muted))
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { FaField(cur, "Add one") { cur = it } }; FaBtn("Add", acc, deep, Modifier.padding(start = 8.dp)) { if (cur.isNotBlank()) { val a = JSONArray(); rows.forEach { a.put(it) }; a.put(JSONObject().put("x", cur.trim()).put("k", false)); save(a); cur = "" } } }
        rows.forEachIndexed { i, o -> val done = o.optBoolean("k"); Row(Modifier.fillMaxWidth().clickable { val a = JSONArray(); rows.forEachIndexed { j, x -> a.put(if (j == i) JSONObject().put("x", x.optString("x")).put("k", !done) else x) }; save(a) }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (done) acc else c.surface2).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) { if (done) Text("✓", style = t(12, 900, Color.White)) }
            Text("  " + o.optString("x"), style = t(14, 600, if (done) c.muted else c.text), modifier = Modifier.weight(1f))
            Text("✕", style = t(13, 800, c.muted), modifier = Modifier.clickable { val a = JSONArray(); rows.forEachIndexed { j, x -> if (j != i) a.put(x) }; save(a) }.padding(8.dp)) } }
    }
}

/** a fast you start and end yourself: hours so far, and a ring toward the goal */
@Composable private fun FaFast(key: String, acc: Color, deep: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var start by remember(key) { mutableStateOf(faithPrefs(ctx).getLong("fast_$key", 0L)) }; var goal by remember { mutableStateOf(12) }; var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val sec = if (start > 0) (now - start) / 1000 else 0L; val frac = (sec / (goal * 3600f)).coerceIn(0f, 1f)
    FaCard(acc) {
        Text("Fasting", style = t(16, 900, c.text))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(150.dp)) { drawCircle(c.line, size.minDimension / 2 - 8.dp.toPx(), style = Stroke(10.dp.toPx())); drawArc(acc, -90f, 360f * frac, false, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round), topLeft = Offset(8.dp.toPx(), 8.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx())) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(if (start > 0) "%d:%02d:%02d".format(sec / 3600, (sec / 60) % 60, sec % 60) else "Not fasting", style = t(if (start > 0) 24 else 16, 900, c.text)); if (start > 0) Text("of $goal hours", style = t(11, 600, c.muted)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(6, 12, 18, 24, 36).forEach { g -> Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (goal == g) acc else c.surface2).clickable { goal = g }.padding(12.dp, 7.dp)) { Text("$g h", style = t(12, 800, if (goal == g) Color.White else c.text)) } } }
        FaBtn(if (start > 0) "End the fast" else "Start the fast", acc, deep, Modifier.fillMaxWidth()) { start = if (start > 0) 0L else System.currentTimeMillis(); faithPrefs(ctx).edit().putLong("fast_$key", start).apply() }
        Text("Fasting is a personal choice. If you are unwell, pregnant or on medicine, ask your doctor first.", style = t(11, 500, c.muted))
    }
}

private val MYST = mapOf(
    "Joyful" to listOf("The Annunciation", "The Visitation", "The Nativity", "The Presentation", "Finding Jesus in the Temple"),
    "Sorrowful" to listOf("The Agony in the Garden", "The Scourging at the Pillar", "The Crowning with Thorns", "The Carrying of the Cross", "The Crucifixion"),
    "Glorious" to listOf("The Resurrection", "The Ascension", "The Descent of the Holy Spirit", "The Assumption of Mary", "The Coronation of Mary"),
    "Luminous" to listOf("The Baptism of Jesus", "The Wedding at Cana", "The Proclamation of the Kingdom", "The Transfiguration", "The Institution of the Eucharist"))

/** the rosary: today's mysteries by the usual weekly pattern, and beads you tap through ten at a time */
@Composable private fun FaRosary(acc: Color, deep: Color) {
    val c = LocalWano.current
    val dow = LocalDate.now().dayOfWeek.value % 7
    val set = when (dow) { 1, 6 -> "Joyful"; 2, 5 -> "Sorrowful"; 4 -> "Luminous"; else -> "Glorious" }
    var dec by remember { mutableStateOf(0) }; var bead by remember { mutableStateOf(0) }
    val my = MYST[set]!!
    FaCard(acc) {
        Text("$set mysteries today", style = t(16, 900, c.text)); Text("By the usual weekly pattern. Your own devotion comes first.", style = t(11, 500, c.muted))
        Text("Decade ${dec + 1}: ${my[dec]}", style = t(15, 800, acc))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { for (i in 0 until 10) Box(Modifier.size(26.dp).clip(CircleShape).background(if (i < bead) acc else c.surface2).border(1.dp, c.line, CircleShape)) }
        FaBtn(if (bead < 10) "Hail Mary  ${bead + 1} of 10" else if (dec < 4) "Next decade" else "Finish", acc, deep, Modifier.fillMaxWidth()) { if (bead < 10) bead++ else { bead = 0; if (dec < 4) dec++ else dec = 0 } }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { my.forEachIndexed { i, _ -> Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i < dec) acc else if (i == dec) acc.copy(alpha = .5f) else c.line)) } }
    }
}
