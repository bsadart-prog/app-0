package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Native Sports (H14): the ten sports with the same working tools as the web module. Everything is kept on this phone, as on the web. */
object SportsData {
    val ORDER = listOf("football", "netball", "athletics", "boxing", "basketball", "volleyball", "rugby", "cricket", "aquatics", "woodball")
    private var cache: JSONObject? = null
    fun all(c: android.content.Context): JSONObject = cache ?: try { JSONObject(c.assets.open("sports.json").use { it.readBytes().toString(Charsets.UTF_8) }).also { cache = it } } catch (e: Throwable) { JSONObject() }
    private fun sp(c: android.content.Context) = c.getSharedPreferences("wano-sp", android.content.Context.MODE_PRIVATE)
    fun arr(c: android.content.Context, k: String): JSONArray = try { JSONArray(sp(c).getString(k, null) ?: "[]") } catch (e: Exception) { JSONArray() }
    fun put(c: android.content.Context, k: String, a: JSONArray) { sp(c).edit().putString(k, a.toString()).apply() }
    fun obj(c: android.content.Context, k: String): JSONObject = try { JSONObject(sp(c).getString(k, null) ?: "{}") } catch (e: Exception) { JSONObject() }
    fun putO(c: android.content.Context, k: String, o: JSONObject) { sp(c).edit().putString(k, o.toString()).apply() }
}

private class SpRow(val n: String, var p: Int = 0, var w: Int = 0, var d: Int = 0, var l: Int = 0, var f: Int = 0, var a: Int = 0, var pts: Int = 0)

private fun JSONArray.sStrs(): List<String> = (0 until length()).map { optString(it) }
private fun JSONArray.sObjs(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

private fun spResults(ctx: android.content.Context, slug: String, d: JSONObject): JSONArray {
    val own = SportsData.arr(ctx, "res-$slug"); if (own.length() > 0 || SportsData.obj(ctx, "res-init").optBoolean(slug)) return own
    val seed = d.optJSONArray("seed") ?: JSONArray(); val teams = d.getJSONArray("teams"); val pairs = listOf(0 to 1, 2 to 3, 0 to 2, 1 to 3, 0 to 3, 1 to 2); val out = JSONArray()
    for (i in 0 until seed.length()) { val p = pairs[i]; if (p.first >= teams.length() || p.second >= teams.length()) continue; val s = seed.getJSONArray(i)
        out.put(JSONObject().put("h", teams.getJSONObject(p.first).getString("n")).put("a", teams.getJSONObject(p.second).getString("n")).put("hg", s.getInt(0)).put("ag", s.getInt(1)).put("ok", true)) }
    return out
}
private fun spPoints(ctx: android.content.Context, slug: String, d: JSONObject): List<Int> { val o = SportsData.arr(ctx, "pts-$slug"); return if (o.length() == 3) (0 until 3).map { o.getInt(it) } else d.getJSONArray("pts").let { (0 until 3).map { i -> it.getInt(i) } } }

private fun spTable(ctx: android.content.Context, slug: String, d: JSONObject): List<SpRow> {
    val pts = spPoints(ctx, slug, d); val rows = LinkedHashMap<String, SpRow>()
    d.getJSONArray("teams").sObjs().forEach { rows[it.getString("n")] = SpRow(it.getString("n")) }
    spResults(ctx, slug, d).sObjs().forEach { m ->
        if (!m.optBoolean("ok")) return@forEach
        val h = rows.getOrPut(m.getString("h")) { SpRow(m.getString("h")) }; val a = rows.getOrPut(m.getString("a")) { SpRow(m.getString("a")) }; val hg = m.getInt("hg"); val ag = m.getInt("ag")
        h.p++; a.p++; h.f += hg; h.a += ag; a.f += ag; a.a += hg
        if (hg > ag) { h.w++; a.l++; h.pts += pts[0]; a.pts += pts[2] } else if (hg < ag) { a.w++; h.l++; a.pts += pts[0]; h.pts += pts[2] } else { h.d++; a.d++; h.pts += pts[1]; a.pts += pts[1] }
    }
    return rows.values.sortedWith(compareByDescending<SpRow> { it.pts }.thenByDescending { it.f - it.a }.thenByDescending { it.f }.thenBy { it.n })
}

private fun spRR(names: List<String>, dbl: Boolean): List<List<Pair<String, String>>> {
    val t = names.toMutableList<String?>(); if (t.size % 2 == 1) t.add(null); val n = t.size; var rounds = ArrayList<List<Pair<String, String>>>()
    for (r in 0 until n - 1) {
        val m = ArrayList<Pair<String, String>>()
        for (i in 0 until n / 2) { val a = t[i]; val b = t[n - 1 - i]; if (a != null && b != null) m.add(if (r % 2 == 1) b to a else a to b) }
        rounds.add(m); t.add(1, t.removeAt(t.size - 1))
    }
    if (dbl) rounds = ArrayList(rounds + rounds.map { rd -> rd.map { it.second to it.first } })
    return rounds
}
private fun spKo(names: List<String>): List<List<Pair<String, String>>> {
    var n = 1; while (n < names.size) n *= 2; val byes = n - names.size; val rounds = ArrayList<List<Pair<String, String>>>()
    val first = ArrayList<Pair<String, String>>(); names.take(byes).forEach { first.add(it to "Bye") }; val rest = names.drop(byes); var i = 0
    while (i + 1 < rest.size) { first.add(rest[i] to rest[i + 1]); i += 2 }
    rounds.add(first); var c = n / 2
    while (c > 1) { c /= 2; rounds.add((0 until c).map { k -> "Winner of match ${2 * k + 1}" to "Winner of match ${2 * k + 2}" }) }
    return rounds
}

private fun spUgx(x: Double) = "UGX " + java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(Math.round(x))

@Composable
private fun SpField(label: String, value: String, num: Boolean = false, onChange: (String) -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = t(12, 600, c.muted))
        androidx.compose.foundation.text.BasicTextField(value, onChange, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = if (num) KeyboardType.Number else KeyboardType.Text),
            textStyle = t(15, 500, c.text), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.text),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(12.dp, 11.dp))
    }
}
@Composable
private fun SpPick(label: String, opts: List<String>, value: String, onChange: (String) -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = t(12, 600, c.muted))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            opts.forEach { o -> Text(o, style = t(13, if (o == value) 700 else 500, if (o == value) c.bg else c.text), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (o == value) c.text else c.surface2).clickable { onChange(o) }.padding(11.dp, 8.dp)) }
        }
    }
}
@Composable
private fun SpBtn(label: String, col: Color, filled: Boolean = true, onClick: () -> Unit) {
    val c = LocalWano.current
    Text(label, style = t(15, 700, if (filled) c.bg else col), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (filled) Brush.horizontalGradient(listOf(col, col.copy(alpha = .78f))) else Brush.horizontalGradient(listOf(col.copy(alpha = .10f), col.copy(alpha = .04f)))).border(1.dp, col.copy(alpha = if (filled) 0f else .6f), RoundedCornerShape(16.dp)).clickable { onClick() }.padding(14.dp))
}
private val LocalSpAcc = compositionLocalOf { Color(0xFFFF7A59) }
@Composable
private fun SpCard(content: @Composable ColumnScope.() -> Unit) { val c = LocalWano.current; val a = LocalSpAcc.current; Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(a.copy(alpha = .13f), c.surface, c.surface))).border(1.dp, a.copy(alpha = .28f), RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
@Composable
private fun SpHead(s: String) { val a = LocalSpAcc.current; Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(4.dp, 18.dp).clip(RoundedCornerShape(2.dp)).background(a)); Spacer(Modifier.width(8.dp)); Text(s, style = t(18, 800, LocalWano.current.text)) } }
@Composable
private fun SpLine(a: String, b: String) { val c = LocalWano.current; Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Text(a, style = t(14, 500, c.text), modifier = Modifier.weight(1f)); Text(b, style = t(14, 700, c.text)) } }
private fun spShare(ctx: android.content.Context, text: String) { try { ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), "Share").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { } }

@Composable
private fun SpTableView(rows: List<SpRow>, acc: Color, mine: Set<String>) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(acc.copy(alpha = .14f), c.surface))).border(1.dp, acc.copy(alpha = .28f), RoundedCornerShape(20.dp)).padding(12.dp, 10.dp)) {
        Row { Text("#", style = t(11, 700, c.muted), modifier = Modifier.width(22.dp)); Text("Team", style = t(11, 700, c.muted), modifier = Modifier.weight(1f)); for (h in listOf("P", "W", "D", "L", "GD")) Text(h, style = t(11, 700, c.muted), modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center); Text("Pts", style = t(11, 800, acc), modifier = Modifier.width(32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        rows.forEachIndexed { i, r -> Row(Modifier.padding(vertical = 5.dp).then(if (r.n in mine) Modifier.background(acc.copy(alpha = .12f)) else Modifier)) {
            Box(Modifier.width(22.dp)) { Text("${i + 1}", style = t(13, if (i < 3) 800 else 600, if (i == 0) acc else c.text)) }; Text(r.n, style = t(13, if (i == 0) 800 else 600, c.text), maxLines = 1, modifier = Modifier.weight(1f))
            for (v in listOf(r.p, r.w, r.d, r.l, r.f - r.a)) Text("$v", style = t(13, 500, c.text), modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("${r.pts}", style = t(13, 800, acc), modifier = Modifier.width(32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
    }
}

@Composable
fun SportsScreen(slug0: String, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    val all = remember { SportsData.all(ctx) }; var slug by remember { mutableStateOf(slug0) }
    val d = all.optJSONObject(slug) ?: return
    val rgb = d.getString("rgb").split(",").map { it.trim().toInt() }; val acc = Color(rgb[0], rgb[1], rgb[2])
    var tool by remember { mutableStateOf<String?>(null) }; var rev by remember { mutableStateOf(0) }
    val league = d.getString("mode") == "league"
    val myTeams = remember(rev) { SportsData.arr(ctx, "my").sObjs().filter { it.optString("slug") == slug } }
    BackHandler { if (tool != null) tool = null else onBack() }
    val icon = remember(slug) { try { val hd = Quattro.load(ctx)["H14"]; val nm = d.getString("name"); hd?.cats?.firstOrNull { it.name == nm }?.icon?.let { ic -> ctx.assets.open("ico/$ic.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } } catch (e: Throwable) { null } }
    CompositionLocalProvider(LocalSpAcc provides acc) {
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxWidth().height(if (tool == null) 270.dp else 176.dp).clip(RoundedCornerShape(0.dp, 0.dp, 34.dp, 34.dp)).background(Brush.verticalGradient(listOf(acc.copy(alpha = .75f), acc.copy(alpha = .28f), c.bg)))) {
            if (tool == null) Text(d.getString("name").uppercase(), style = t(74, 900, Color.White.copy(alpha = .10f)), maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 10.dp))
            if (icon != null) Image(icon, null, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp, top = if (tool == null) 30.dp else 60.dp).size(if (tool == null) 170.dp else 80.dp), contentScale = ContentScale.Fit)
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { if (tool != null) tool = null else onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 600, Color.White)) }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp, 0.dp, 120.dp, 22.dp)) {
                Text(d.getString("fed"), style = t(11, 700, Color.White.copy(alpha = .85f)))
                Text(if (tool == null) d.getString("name") else toolTitle(tool!!), style = t(if (tool == null) 34 else 24, 900, Color.White), maxLines = 1)
                if (tool == null) Text(d.getString("tag"), style = t(13, 500, Color.White.copy(alpha = .85f)), maxLines = 2)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val tl = tool
            if (tl == null) {
                // sport switcher
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { SportsData.ORDER.forEach { k -> val nm = all.getJSONObject(k).getString("name"); Text(nm, style = t(13, if (k == slug) 700 else 500, if (k == slug) c.bg else c.text), modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (k == slug) acc else c.surface2).clickable { slug = k }.padding(13.dp, 8.dp)) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.weight(1f)) { SpBtn("Create a team", acc) { tool = "create" } }; Box(Modifier.weight(1f)) { SpBtn("Find a team", acc, false) { tool = "find" } } }
                if (league) { SpHead("Local league"); SpTableView(spTable(ctx, slug, d), acc, myTeams.map { it.optString("n") }.toSet()); SpBtn("Record a result", acc, false) { tool = "scores" } }
                else { SpHead(if (slug == "boxing") "Fight cards" else "Meets and bests"); SpCard { Text("Plan your own and keep them on this phone.", style = t(13, 500, c.muted)); if (slug == "boxing") SpBtn("Fight card", acc) { tool = "bouts" }; SpBtn("Personal bests", acc, slug != "boxing") { tool = "pb" } } }
                SpHead(d.getString("side") + "s near you")
                val near = d.getJSONArray("teams").sObjs().sortedBy { it.optDouble("km") }
                (myTeams.map { Triple(it.optString("n"), it.optString("v"), "Yours · " + it.optString("st")) } + near.map { Triple(it.getString("n"), it.optString("v"), "%.1f km".format(it.optDouble("km"))) }).forEach { (n, v, km) -> SpCard { SpLine(n, km); Text(v, style = t(12, 500, c.muted)) } }
                SpHead("Governing body"); SpCard { Text(d.getString("fed"), style = t(16, 700, c.text)); Text("One federation governs " + d.getString("name").lowercase() + " in Uganda. " + d.optString("nat") + " · " + d.optString("natl") + ".", style = t(13, 500, c.muted)); Text("Linking your " + d.getString("side").lowercase() + " to the federation is optional. It works fully on its own.", style = t(11, 500, c.muted)) }
                SpHead("Play"); SpCard { SpBtn("Fixture maker", acc) { tool = "fixtures" }; SpBtn("Prize splitter", acc, false) { tool = "prize" } }
                SpHead("Run your " + d.getString("side").lowercase())
                val roles = listOf("Team manager" to listOf("roster" to "Roster", "avail" to "Availability", "fixtures" to "Fixtures", "equip" to "Equipment", "msg" to "Message the team"), "Coach" to listOf("train" to "Training plan", "select" to "Selection", "roster" to "Roster"),
                    "Captain" to listOf("avail" to "Availability", "scores" to "Confirm results", "msg" to "Message the team"), "Tournament organiser" to listOf("fixtures" to "Fixture maker", "prize" to "Prize splitter", "scores" to "Results and table"),
                    "Referee" to listOf("report" to "Match report", "scores" to "Record a result"), "Team owner" to listOf("finance" to "Income and expenses", "equip" to "Kit and equipment", "roster" to "Roster"))
                roles.filter { league || it.first in listOf("Team manager", "Coach", "Tournament organiser", "Team owner") }.forEach { (role, tools) ->
                    var open by remember(slug, role) { mutableStateOf(false) }
                    SpCard { Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) { Text(role, style = t(15, 700, c.text), modifier = Modifier.weight(1f)); Text(if (open) "−" else "+", style = t(20, 600, acc)) }
                        if (open) tools.filter { league || it.first !in listOf("avail", "select", "scores") }.forEach { (k, nm) -> SpBtn(nm, acc, false) { tool = k } } }
                }
                SpCard { Text("Players under 18 stay private to their team. Report any concern about a child through the safeguarding link in any team.", style = t(11, 500, c.muted)) }
                SpCard { Text("Not built yet: chat rooms, other teams' real rosters, National and World layers, venue booking.", style = t(11, 600, c.muted)) }
            } else when (tl) {
                "fixtures" -> FixturesTool(d, acc)
                "scores" -> ScoresTool(slug, d, acc) { rev++ }
                "prize" -> PrizeTool(acc)
                "create" -> CreateTeam(slug, all, acc) { rev++; tool = null }
                "find" -> FindTeam(slug, d, acc)
                "avail", "select" -> AvailTool(slug, d, myTeams.firstOrNull(), tl == "select", acc) { tool = "roster" }
                else -> ListTool(tl, slug, d, myTeams.firstOrNull(), acc) { tool = "create" }
            }
        }
    }
    }
}

private fun toolTitle(k: String) = mapOf("fixtures" to "Fixture maker", "scores" to "Scores and table", "prize" to "Prize splitter", "create" to "Create a team", "find" to "Find a team", "avail" to "Availability", "select" to "Selection", "roster" to "Roster", "equip" to "Equipment", "train" to "Training plan", "finance" to "Income and expenses", "report" to "Match report", "msg" to "Message the team", "pb" to "Personal bests", "bouts" to "Fight card")[k] ?: k

@Composable
private fun FixturesTool(d: JSONObject, acc: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var teams by remember { mutableStateOf(d.getJSONArray("teams").sObjs().take(6).joinToString(", ") { it.getString("n") }) }
    var fmt by remember { mutableStateOf("League, once") }; var gap by remember { mutableStateOf("7") }; var venue by remember { mutableStateOf("") }
    val sat = remember { var dt = LocalDate.now(); val add = ((6 - dt.dayOfWeek.value % 7 + 7) % 7).let { if (it == 0) 7 else it }; dt.plusDays(add.toLong()) }
    var first by remember { mutableStateOf(sat.toString()) }
    SpCard { SpField("Teams (separate with commas)", teams) { teams = it }; SpPick("Format", listOf("League, once", "League, home and away", "Knockout"), fmt) { fmt = it }; SpField("First match day (YYYY-MM-DD)", first) { first = it }; SpField("Days between rounds", gap, true) { gap = it }; SpField("Venue", venue) { venue = it } }
    val names = teams.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (names.size < 2) { Text("Add at least two teams.", style = t(13, 500, c.muted)); return }
    val rounds = if (fmt == "Knockout") spKo(names) else spRR(names, fmt.contains("away")); val g = (gap.toIntOrNull() ?: 7).coerceAtLeast(1)
    val d0 = try { LocalDate.parse(first.trim()) } catch (e: Exception) { sat }
    val txt = ArrayList<String>(); var total = 0
    SpCard { Text("${rounds.sumOf { it.size }} matches in ${rounds.size} rounds for ${names.size} teams", style = t(15, 800, c.text)) }
    rounds.forEachIndexed { i, rd ->
        val lab = if (fmt == "Knockout") when (rounds.size - i) { 1 -> "Final"; 2 -> "Semi-finals"; 3 -> "Quarter-finals"; else -> "Round ${i + 1}" } else "Round ${i + 1}"
        val ds = d0.plusDays((i * g).toLong()).toString(); txt.add("$lab · $ds" + if (venue.isNotBlank()) " · $venue" else ""); total += rd.size
        SpCard { Text(lab + " · " + ds + if (venue.isNotBlank()) " · $venue" else "", style = t(13, 700, acc)); rd.forEach { p -> txt.add("  ${p.first} v ${p.second}"); SpLine(p.first, "v " + p.second) } }
    }
    SpBtn("Share the fixtures", acc) { spShare(ctx, d.getString("name") + " fixtures\n" + txt.joinToString("\n")) }
}

@Composable
private fun ScoresTool(slug: String, d: JSONObject, acc: Color, changed: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; var tick by remember { mutableStateOf(0) }; var msg by remember { mutableStateOf("") }
    val tn = d.getJSONArray("teams").sObjs().map { it.getString("n") }
    var h by remember { mutableStateOf(tn[0]) }; var a by remember { mutableStateOf(tn.getOrElse(1) { tn[0] }) }; var hg by remember { mutableStateOf("") }; var ag by remember { mutableStateOf("") }
    val nodraw = slug == "basketball" || slug == "volleyball"
    val res = remember(tick) { spResults(ctx, slug, d) }; val pts = remember(tick) { spPoints(ctx, slug, d) }
    SpCard { Text("Record a result", style = t(15, 800, c.text)); SpPick("Home", tn, h) { h = it }; SpPick("Away", tn, a) { a = it }; SpField("Home score", hg, true) { hg = it }; SpField("Away score", ag, true) { ag = it }
        if (msg.isNotBlank()) Text(msg, style = t(12, 600, acc))
        SpBtn("Save result", acc) {
            val x = hg.toIntOrNull(); val y = ag.toIntOrNull()
            if (h == a) msg = "Choose two different teams" else if (x == null || y == null) msg = "Enter both scores" else if (nodraw && x == y) msg = "A draw is not possible in " + d.getString("name").lowercase()
            else { val r = spResults(ctx, slug, d); r.put(JSONObject().put("h", h).put("a", a).put("hg", x).put("ag", y).put("ok", false)); SportsData.put(ctx, "res-$slug", r); SportsData.putO(ctx, "res-init", SportsData.obj(ctx, "res-init").put(slug, true)); hg = ""; ag = ""; msg = "Saved. Waiting for the other captain or the referee to confirm."; tick++; changed() }
        } }
    SpHead("League table"); SpTableView(spTable(ctx, slug, d), acc, emptySet())
    SpHead("Results")
    res.sObjs().withIndex().toList().reversed().forEach { (i, m) -> SpCard { SpLine(m.getString("h"), "${m.getInt("hg")} - ${m.getInt("ag")}"); Text(m.getString("a"), style = t(14, 500, c.text))
        if (!m.optBoolean("ok")) SpBtn("Confirm this result", acc, false) { val r = spResults(ctx, slug, d); r.getJSONObject(i).put("ok", true); SportsData.put(ctx, "res-$slug", r); SportsData.putO(ctx, "res-init", SportsData.obj(ctx, "res-init").put(slug, true)); tick++; changed() } else Text("Confirmed", style = t(11, 600, c.muted)) } }
    SpHead("Points rule"); SpCard {
        var w by remember(tick) { mutableStateOf(pts[0].toString()) }; var dr by remember(tick) { mutableStateOf(pts[1].toString()) }; var l by remember(tick) { mutableStateOf(pts[2].toString()) }
        SpField("Win", w, true) { w = it }; SpField("Draw", dr, true) { dr = it }; SpField("Loss", l, true) { l = it }
        SpBtn("Save points rule", acc, false) { SportsData.put(ctx, "pts-$slug", JSONArray(listOf(w.toIntOrNull() ?: 0, dr.toIntOrNull() ?: 0, l.toIntOrNull() ?: 0))); tick++; changed() } }
    SpBtn("Share the table", acc) { spShare(ctx, d.getString("name") + " table\n" + spTable(ctx, slug, d).withIndex().joinToString("\n") { (i, r) -> "${i + 1}. ${r.n}  P${r.p}  ${r.pts} pts" }) }
}

@Composable
private fun PrizeTool(acc: Color) {
    val c = LocalWano.current
    val pre = linkedMapOf("Top three: 50, 30, 20" to listOf(50, 30, 20), "Top three: 60, 30, 10" to listOf(60, 30, 10), "Top four: 40, 25, 20, 15" to listOf(40, 25, 20, 15), "Winner takes all" to listOf(100))
    var n by remember { mutableStateOf("16") }; var f by remember { mutableStateOf("50000") }; var sp by remember { mutableStateOf("0") }; var co by remember { mutableStateOf("200000") }; var split by remember { mutableStateOf(pre.keys.first()) }
    SpCard { SpField("Teams", n, true) { n = it }; SpField("Entry fee (UGX)", f, true) { f = it }; SpField("Sponsor money (UGX)", sp, true) { sp = it }; SpField("Costs (UGX)", co, true) { co = it }; SpPick("Split", pre.keys.toList(), split) { split = it } }
    val nn = n.toDoubleOrNull() ?: 0.0; val ff = f.toDoubleOrNull() ?: 0.0; val ss = sp.toDoubleOrNull() ?: 0.0; val cc = co.toDoubleOrNull() ?: 0.0; val gross = nn * ff + ss; val pool = maxOf(0.0, gross - cc)
    SpCard { Text("Prize pool", style = t(12, 600, c.muted)); Text(spUgx(pool), style = t(28, 800, acc)); Text("${nn.toInt()} teams x ${spUgx(ff)}" + (if (ss > 0) " + sponsors ${spUgx(ss)}" else "") + " - costs ${spUgx(cc)}", style = t(12, 500, c.muted)) }
    val ord = listOf("Winner", "Second", "Third", "Fourth")
    pre[split]!!.forEachIndexed { i, p -> SpCard { SpLine("${ord[i]} · $p%", spUgx(pool * p / 100)) } }
    if (gross < cc) Text("Costs are higher than money coming in.", style = t(12, 600, c.muted))
}

@Composable
private fun CreateTeam(slug0: String, all: JSONObject, acc: Color, done: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var n by remember { mutableStateOf("") }; var s by remember { mutableStateOf(slug0) }; var v by remember { mutableStateOf("") }; var g by remember { mutableStateOf("") }; var col by remember { mutableStateOf("Green") }; var msg by remember { mutableStateOf("") }
    Text("Anyone can register a local team. It shows as awaiting confirmation until your LC1 chairperson, league or federation confirms it. Donations open once it is confirmed.", style = t(12, 500, c.muted))
    SpCard { SpField("Team name", n) { n = it }; SpPick("Sport", SportsData.ORDER.map { all.getJSONObject(it).getString("name") }, all.getJSONObject(s).getString("name")) { nm -> s = SportsData.ORDER.first { all.getJSONObject(it).getString("name") == nm } }
        SpField("Village or area", v) { v = it }; SpField("Home ground", g) { g = it }; SpPick("Colour", listOf("Green", "Red", "Gold", "Blue", "Orange", "Black", "White", "Purple"), col) { col = it }
        if (msg.isNotBlank()) Text(msg, style = t(12, 600, acc))
        SpBtn("Create the team", acc) { if (n.isBlank()) msg = "Give the team a name" else { val m = SportsData.arr(ctx, "my"); m.put(JSONObject().put("id", "my" + System.currentTimeMillis()).put("n", n.trim()).put("slug", s).put("v", v.trim()).put("g", g.trim()).put("col", col).put("st", "Awaiting confirmation")); SportsData.put(ctx, "my", m); done() } } }
}

@Composable
private fun FindTeam(slug: String, d: JSONObject, acc: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; var tick by remember { mutableStateOf(0) }
    val sent = remember(tick) { SportsData.arr(ctx, "joins").sStrs().toSet() }
    Text("Example teams until clubs register on WANO. A request goes to the team's manager.", style = t(12, 500, c.muted))
    d.getJSONArray("teams").sObjs().sortedBy { it.optDouble("km") }.forEach { tm -> val key = slug + "|" + tm.getString("n")
        SpCard { SpLine(tm.getString("n"), "%.1f km".format(tm.optDouble("km"))); Text(tm.optString("v"), style = t(12, 500, c.muted)); SpBtn(if (key in sent) "Request sent" else "Ask to join", acc, key !in sent) { if (key !in sent) { val a = SportsData.arr(ctx, "joins"); a.put(key); SportsData.put(ctx, "joins", a); tick++ } } } }
}

private class SpLT(val title: String, val fields: List<Triple<String, String, String>>, val solo: Boolean = false, val send: Boolean = false)
private val LTS = mapOf(
    "roster" to SpLT("Roster", listOf(Triple("n", "Player name", ""), Triple("pos", "Position", "pos"), Triple("no", "Shirt number", "num"))),
    "equip" to SpLT("Equipment", listOf(Triple("n", "Item", ""), Triple("q", "Quantity", "num"), Triple("c", "Condition", "sel:Good,Fair,Needs repair"))),
    "train" to SpLT("Training plan", listOf(Triple("n", "Focus of the session", ""), Triple("d", "Day", "sel:Monday,Tuesday,Wednesday,Thursday,Friday,Saturday,Sunday"), Triple("tm", "Time", ""), Triple("g", "Ground", ""))),
    "finance" to SpLT("Income and expenses", listOf(Triple("n", "Item", ""), Triple("k", "Type", "sel:Income,Expense"), Triple("a", "Amount (UGX)", "num"))),
    "report" to SpLT("Match report", listOf(Triple("n", "Match", ""), Triple("y", "Yellow cards", "num"), Triple("r", "Red cards", "num"), Triple("x", "Notes", ""))),
    "msg" to SpLT("Message the team", listOf(Triple("n", "Message", "")), send = true),
    "pb" to SpLT("Personal bests", listOf(Triple("n", "Event", ""), Triple("v", "Time or distance", ""), Triple("dt", "Date", "")), solo = true),
    "bouts" to SpLT("Fight card", listOf(Triple("n", "Boxer A", ""), Triple("b", "Boxer B", ""), Triple("w", "Weight class", "sel:Light,Welter,Middle,Heavy"), Triple("rd", "Rounds", "num")), solo = true))

private fun lineOf(k: String, r: JSONObject): String = when (k) {
    "roster" -> (if (r.optString("no").isNotBlank()) "#" + r.optString("no") + " · " else "") + r.optString("pos")
    "equip" -> r.optString("q") + " · " + r.optString("c"); "train" -> r.optString("d") + " " + r.optString("tm") + " · " + r.optString("g")
    "finance" -> (if (r.optString("k") == "Expense") "-" else "+") + spUgx(r.optString("a").toDoubleOrNull() ?: 0.0)
    "report" -> (r.optString("y").ifBlank { "0" }) + " yellow · " + (r.optString("r").ifBlank { "0" }) + " red" + (if (r.optString("x").isNotBlank()) " · " + r.optString("x") else "")
    "msg" -> "Sent to the team"; "pb" -> r.optString("v") + (if (r.optString("dt").isNotBlank()) " · " + r.optString("dt") else "")
    else -> "v " + r.optString("b") + " · " + r.optString("w") + " · " + r.optString("rd").ifBlank { "3" } + " rounds"
}

@Composable
private fun ListTool(k: String, slug: String, d: JSONObject, team: JSONObject?, acc: Color, makeTeam: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val cfg = LTS[k] ?: return
    if (!cfg.solo && team == null) { SpCard { Text("Create your team first", style = t(16, 800, c.text)); Text("This tool belongs to your team. It takes a minute to set one up.", style = t(13, 500, c.muted)); SpBtn("Create a team", acc) { makeTeam() } }; return }
    val key = "lt-$k-" + if (cfg.solo) slug else team!!.optString("id"); var tick by remember { mutableStateOf(0) }; var msg by remember { mutableStateOf("") }
    val items = remember(tick) { SportsData.arr(ctx, key).sObjs() }; val vals = remember { mutableStateMapOf<String, String>() }
    if (k == "finance") { val bal = items.sumOf { (if (it.optString("k") == "Expense") -1 else 1) * (it.optString("a").toDoubleOrNull() ?: 0.0) }; SpCard { Text("Balance", style = t(12, 600, c.muted)); Text(spUgx(bal), style = t(26, 800, acc)) } }
    SpCard { cfg.fields.forEach { (id, label, type) ->
        if (type == "pos") SpPick(label, d.getJSONArray("pos").sStrs(), vals[id] ?: d.getJSONArray("pos").getString(0)) { vals[id] = it }
        else if (type.startsWith("sel:")) { val o = type.removePrefix("sel:").split(","); SpPick(label, o, vals[id] ?: o[0]) { vals[id] = it } }
        else SpField(label, vals[id] ?: "", type == "num") { vals[id] = it } }
        if (msg.isNotBlank()) Text(msg, style = t(12, 600, acc))
        SpBtn(if (cfg.send) "Send" else "Add", acc) {
            val r = JSONObject(); cfg.fields.forEach { (id, _, type) -> r.put(id, vals[id] ?: if (type == "pos") d.getJSONArray("pos").getString(0) else if (type.startsWith("sel:")) type.removePrefix("sel:").split(",")[0] else "") }
            if (r.optString("n").isBlank()) msg = "Fill in the first box" else { val a = SportsData.arr(ctx, key); a.put(r); SportsData.put(ctx, key, a); vals.clear(); msg = if (cfg.send) "Saved for the team." else ""; tick++ }
        }
        if (k == "roster") Text("Players under 18 are shown to the team only. A parent or guardian approves anything public.", style = t(11, 500, c.muted)) }
    items.withIndex().toList().reversed().forEach { (i, r) -> SpCard { Text(r.optString("n"), style = t(15, 700, c.text)); Text(lineOf(k, r), style = t(13, 500, c.muted)); Text("Remove", style = t(12, 700, acc), modifier = Modifier.clickable { val a = SportsData.arr(ctx, key); val b = JSONArray(); for (j in 0 until a.length()) if (j != i) b.put(a.get(j)); SportsData.put(ctx, key, b); tick++ }) } }
    if (k == "roster" && items.isNotEmpty()) SpBtn("Share the squad", acc, false) { spShare(ctx, (team?.optString("n") ?: d.getString("name")) + " squad\n" + items.joinToString("\n") { (if (it.optString("no").isNotBlank()) "#" + it.optString("no") + " " else "") + it.optString("n") + " (" + it.optString("pos") + ")" }) }
}

@Composable
private fun AvailTool(slug: String, d: JSONObject, team: JSONObject?, select: Boolean, acc: Color, toRoster: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    if (team == null) { SpCard { Text("Create your team first", style = t(16, 800, c.text)); SpBtn("Open roster", acc) { toRoster() } }; return }
    val ro = remember { SportsData.arr(ctx, "lt-roster-" + team.optString("id")).sObjs() }; var av by remember { mutableStateOf(SportsData.obj(ctx, "av-" + team.optString("id"))) }
    if (ro.isEmpty()) { SpCard { Text("Add players first", style = t(16, 800, c.text)); Text("Your roster is empty.", style = t(13, 500, c.muted)); SpBtn("Open roster", acc) { toRoster() } }; return }
    val need = d.optInt("squad"); val sel = ro.count { av.optBoolean("s" + it.optString("n")) }; val avail = ro.count { !av.has(it.optString("n")) || av.optBoolean(it.optString("n")) }
    SpCard { Text(if (select) "Selected" else "Available for the next match", style = t(12, 600, c.muted)); Text(if (select) "$sel" + (if (need > 0) " of $need" else "") else "$avail of ${ro.size}", style = t(28, 800, acc)) }
    ro.forEach { r -> val nm = r.optString("n"); val on = if (select) av.optBoolean("s$nm") else (!av.has(nm) || av.optBoolean(nm))
        SpCard { Row(Modifier.fillMaxWidth().clickable {
            if (select) { if (!on && need > 0 && sel >= need) return@clickable; av = JSONObject(av.toString()).put("s$nm", !on) } else av = JSONObject(av.toString()).put(nm, !on)
            SportsData.putO(ctx, "av-" + team.optString("id"), av) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(nm, style = t(15, 700, c.text)); Text(r.optString("pos"), style = t(12, 500, c.muted)) }
            Text(if (on) (if (select) "In" else "Available") else (if (select) "Out" else "Not available"), style = t(13, 700, if (on) acc else c.muted)) } } }
    if (select) SpBtn("Share the line-up", acc) { spShare(ctx, team.optString("n") + " line-up\n" + ro.filter { av.optBoolean("s" + it.optString("n")) }.joinToString("\n") { it.optString("n") + " (" + it.optString("pos") + ")" }) }
}
