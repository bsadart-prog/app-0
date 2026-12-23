package africa.wano.nativeapp

import android.app.DatePickerDialog
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.*

/**
 * The practitioner toolkit engine. A trade's toolkit is DATA (assets/toolkits/<trade>.json, built from that trade's deliberation and from what the deliberation left out),
 * and this screen turns it into working tools: calculators, checklists, logs, document vaults with expiry, job pipelines, a cutting optimiser and reference guides.
 * Everything a person types is kept on the phone (works offline, in the workshop) and nothing is a picture of a web page.
 */
object Toolkits {
    fun load(ctx: Context, id: String): JSONObject? = try { JSONObject(ctx.assets.open("toolkits/$id.json").bufferedReader().use { it.readText() }) } catch (e: Exception) { null }
    /** Landing routes that carry a toolkit: the category page's route id -> toolkit file. */
    val byRoute = mapOf("H1-C04" to "fabrication", "H1-C02" to "construction", "H1-C01" to "realestate", "H1-C03" to "hardware")
    fun forUrl(url: String): String? = byRoute.entries.firstOrNull { Regex("#/" + it.key + "(?![0-9A-Za-z-])").containsMatchIn(url) }?.value
}

private fun sp(ctx: Context) = ctx.getSharedPreferences("wano_tk", Context.MODE_PRIVATE)

/** A tiny arithmetic evaluator for the calculators: numbers, names, + - * / ^, brackets, and sqrt ceil floor round abs min max pi. */
class Expr(private val s: String, private val v: Map<String, Double>) {
    private var i = 0
    fun eval(): Double { val r = sum(); return r }
    private fun ws() { while (i < s.length && s[i] == ' ') i++ }
    private fun sum(): Double { var a = prod(); while (true) { ws(); if (i < s.length && s[i] == '+') { i++; a += prod() } else if (i < s.length && s[i] == '-') { i++; a -= prod() } else return a } }
    private fun prod(): Double { var a = pow(); while (true) { ws(); if (i < s.length && s[i] == '*') { i++; a *= pow() } else if (i < s.length && s[i] == '/') { i++; val b = pow(); a = if (b == 0.0) 0.0 else a / b } else return a } }
    private fun pow(): Double { val a = unary(); ws(); return if (i < s.length && s[i] == '^') { i++; a.pow(pow()) } else a }
    private fun unary(): Double { ws(); if (i < s.length && s[i] == '-') { i++; return -unary() }; return atom() }
    private fun atom(): Double {
        ws()
        if (i < s.length && s[i] == '(') { i++; val a = sum(); ws(); if (i < s.length && s[i] == ')') i++; return a }
        if (i < s.length && (s[i].isDigit() || s[i] == '.')) { val st = i; while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++; return s.substring(st, i).toDoubleOrNull() ?: 0.0 }
        if (i < s.length && (s[i].isLetter() || s[i] == '_')) {
            val st = i; while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++; val name = s.substring(st, i); ws()
            if (i < s.length && s[i] == '(') {
                i++; val args = ArrayList<Double>(); ws()
                if (i < s.length && s[i] != ')') { args.add(sum()); ws(); while (i < s.length && s[i] == ',') { i++; args.add(sum()); ws() } }
                if (i < s.length && s[i] == ')') i++
                val a = args.getOrElse(0) { 0.0 }
                return when (name) { "sqrt" -> sqrt(max(0.0, a)); "ceil" -> ceil(a - 1e-9); "floor" -> floor(a + 1e-9); "round" -> Math.round(a).toDouble(); "abs" -> abs(a)
                    "min" -> args.minOrNull() ?: 0.0; "max" -> args.maxOrNull() ?: 0.0; "tan" -> tan(a); "rad" -> a * PI / 180.0; else -> 0.0 }
            }
            return if (name == "pi") PI else v[name] ?: 0.0
        }
        i++; return 0.0
    }
}

private fun fmtNum(x: Double, dp: Int): String {
    if (x.isNaN() || x.isInfinite()) return "–"
    val nf = NumberFormat.getNumberInstance(Locale.US); nf.maximumFractionDigits = dp; nf.minimumFractionDigits = dp; return nf.format(x)
}

@Composable
fun ToolkitScreen(spec: JSONObject, initRole: Int = -1, initTool: String? = null, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    val id = spec.optString("id"); val accent = remember(spec) { runCatching { Color(android.graphics.Color.parseColor(spec.optString("accent", "#F3C969"))) }.getOrDefault(c.teal) }
    val roles = spec.getJSONArray("roles"); val tools = spec.getJSONObject("tools")
    var role by remember { mutableIntStateOf((if (initRole >= 0) initRole else sp(ctx).getInt("$id:role", 0)).coerceIn(0, roles.length() - 1)) }
    var open by remember { mutableStateOf<String?>(initTool?.takeIf { tools.has(it) }) }
    var q by remember { mutableStateOf("") }
    var favs by remember { mutableStateOf(sp(ctx).getStringSet("$id:fav", emptySet()) ?: emptySet()) }
    BackHandler { if (open != null) open = null else onBack() }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(c.surface2).clickable { if (open != null) open = null else onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 600, c.text)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (open != null) tools.getJSONObject(open!!).optString("n") else spec.optString("title") + " toolkit", style = t(if (open != null) 19 else 21, 800, c.text), maxLines = 2)
                Text(if (open != null) tools.getJSONObject(open!!).optString("s") else spec.optString("tag"), style = t(12, 500, c.muted), maxLines = 2)
            }
        }
        val o = open
        if (o == null) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until roles.length()) { val r = roles.getJSONObject(i)
                    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if (role == i) accent else c.surface2).clickable { role = i; sp(ctx).edit().putInt("$id:role", i).apply() }.padding(16.dp, 9.dp)) { Text(r.optString("name"), style = t(14, 700, if (role == i) Color(0xFF1A1306) else c.text)) } }
            }
            Box(Modifier.padding(16.dp, 0.dp, 16.dp, 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(14.dp, 11.dp)) {
                if (q.isEmpty()) Text("Search tools…", style = t(14, 500, c.muted))
                BasicTextField(q, { q = it }, singleLine = true, textStyle = t(15, 600, c.text), cursorBrush = SolidColor(accent), modifier = Modifier.fillMaxWidth())
            }
            val r = roles.getJSONObject(role); val secs = r.getJSONArray("sections")
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 120.dp)) {
                Text(r.optString("lead"), style = t(14, 500, c.muted), modifier = Modifier.padding(bottom = 12.dp))
                val query = q.trim().lowercase()
                if (query.isEmpty() && favs.isNotEmpty()) {
                    Lbl("Pinned"); favs.filter { tools.has(it) }.forEach { k -> ToolRow(tools.getJSONObject(k), accent, true, { open = k }) { favs = favs.toMutableSet().also { s -> s.remove(k) }; sp(ctx).edit().putStringSet("$id:fav", favs).apply() } }
                }
                for (si in 0 until secs.length()) { val sec = secs.getJSONObject(si); val ids = sec.getJSONArray("ids")
                    val shown = (0 until ids.length()).map { ids.getString(it) }.filter { tools.has(it) && (query.isEmpty() || tools.getJSONObject(it).let { tt -> (tt.optString("n") + " " + tt.optString("s")).lowercase().contains(query) }) }
                    if (shown.isEmpty()) continue
                    Lbl(sec.optString("h"))
                    shown.forEach { k -> ToolRow(tools.getJSONObject(k), accent, favs.contains(k), { open = k }) { favs = favs.toMutableSet().also { s -> if (!s.add(k)) s.remove(k) }; sp(ctx).edit().putStringSet("$id:fav", favs).apply() } }
                }
            }
        } else {
            val tool = tools.getJSONObject(o)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 140.dp).imePadding()) {
                when (tool.optString("t")) {
                    "calc" -> CalcTool(id, o, tool, accent); "check" -> CheckTool(id, o, tool, accent); "log" -> LogTool(id, o, tool, accent)
                    "vault" -> VaultTool(id, o, tool, accent); "pipe" -> PipeTool(id, o, tool, accent); "cut" -> CutTool(id, o, tool, accent); else -> GuideTool(tool, accent)
                }
            }
        }
    }
}

@Composable private fun Lbl(s: String) { val c = LocalWano.current; Text(s.uppercase(), style = t(11, 700, c.muted, 1.0), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) }

private val KIND = mapOf("calc" to "CALC", "check" to "CHECK", "log" to "LOG", "vault" to "VAULT", "pipe" to "JOBS", "cut" to "CUT", "guide" to "GUIDE")

@Composable
private fun ToolRow(tool: JSONObject, accent: Color, fav: Boolean, onOpen: () -> Unit, onFav: () -> Unit) {
    val c = LocalWano.current
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(16.dp)).clickable { onOpen() }.padding(14.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(54.dp).clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = .16f)).padding(vertical = 6.dp), contentAlignment = Alignment.Center) { Text(KIND[tool.optString("t")] ?: "TOOL", style = t(10, 800, accent, .6)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(tool.optString("n"), style = t(15, 700, c.text), maxLines = 2); Text(tool.optString("s"), style = t(12, 500, c.muted), maxLines = 2) }
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).clickable { onFav() }, contentAlignment = Alignment.Center) { Text(if (fav) "★" else "☆", style = t(20, 600, if (fav) accent else c.muted)) }
    }
}

@Composable private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(18.dp)).padding(16.dp), content = content)
}

@Composable private fun Field(label: String, value: String, onChange: (String) -> Unit, unit: String = "", numeric: Boolean = true, accent: Color, hint: String = "0", lines: Int = 1) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(label + if (unit.isNotEmpty()) "  ($unit)" else "", style = t(13, 500, c.muted)); Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(14.dp, 12.dp)) {
            if (value.isEmpty()) Text(hint, style = t(16, 500, c.muted))
            BasicTextField(value, onChange, singleLine = lines == 1, minLines = lines, textStyle = t(16, 600, c.text), cursorBrush = SolidColor(accent), keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text), modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable private fun Choice(label: String, opts: List<String>, sel: Int, accent: Color, onSel: (Int) -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(label, style = t(13, 500, c.muted)); Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opts.forEachIndexed { i, o -> Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (sel == i) accent else c.surface2).clickable { onSel(i) }.padding(14.dp, 9.dp)) { Text(o, style = t(14, 600, if (sel == i) Color(0xFF1A1306) else c.text)) } }
        }
    }
}

@Composable private fun Btn(label: String, accent: Color, filled: Boolean = true, onClick: () -> Unit) {
    val c = LocalWano.current
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (filled) accent else Color.Transparent).border(1.dp, if (filled) accent else c.line, RoundedCornerShape(14.dp)).clickable { onClick() }.padding(18.dp, 11.dp), contentAlignment = Alignment.Center) { Text(label, style = t(14, 700, if (filled) Color(0xFF1A1306) else c.text)) }
}

@Composable private fun Note(s: String) { if (s.isNotBlank()) { val c = LocalWano.current; Text(s, style = t(12, 500, c.muted), modifier = Modifier.padding(bottom = 12.dp)) } }

/* ------------------------------ calculator ------------------------------ */
@Composable
private fun CalcTool(tk: String, id: String, tool: JSONObject, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; val key = "$tk:calc:$id"
    val ins = tool.getJSONArray("in")
    val vals = remember(key) { mutableStateMapOf<String, String>().also { m -> val saved = runCatching { JSONObject(sp(ctx).getString(key, "{}")!!) }.getOrDefault(JSONObject())
        for (i in 0 until ins.length()) { val f = ins.getJSONObject(i); val k = f.getString("k"); if (!m.containsKey(k)) m[k] = saved.optString(k, if (f.has("o")) "0" else f.optString("d", "")) } } }
    fun save() { sp(ctx).edit().putString(key, JSONObject(vals as Map<*, *>).toString()).apply() }
    // an input or output can be tied to one choice of a selector: "if": [selector key, index]
    fun vis(o: JSONObject): Boolean { val a = o.optJSONArray("if") ?: return true; return (vals[a.getString(0)]?.toIntOrNull() ?: 0) == a.getInt(1) }
    val env = HashMap<String, Double>()
    for (i in 0 until ins.length()) { val f = ins.getJSONObject(i); val k = f.getString("k")
        env[k] = if (f.has("o")) { val o = f.getJSONArray("o"); val ix = (vals[k]?.toIntOrNull() ?: 0).coerceIn(0, o.length() - 1); o.getJSONArray(ix).optDouble(1, 0.0) } else vals[k]?.toDoubleOrNull() ?: 0.0 }
    val outs = tool.getJSONArray("out")
    Note(tool.optString("lead"))
    // the answer sits ABOVE the inputs so it is always in view while you type
    Card {
        for (i in 0 until outs.length()) { val o = outs.getJSONObject(i)
            val r = Expr(o.getString("e"), env).eval(); env[o.optString("k", "o$i")] = r
            if (!vis(o)) continue
            val big = o.optBoolean("big", false)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(o.optString("l"), style = t(if (big) 17 else 15, if (big) 700 else 500, c.text), modifier = Modifier.weight(1f))
                Text(fmtNum(r, o.optInt("dp", 0)) + (o.optString("u").let { if (it.isNotEmpty()) " $it" else "" }), style = t(if (big) 22 else 15, if (big) 800 else 600, if (big) accent else c.text))
            }
        }
    }
    Card {
        for (i in 0 until ins.length()) { val f = ins.getJSONObject(i); val k = f.getString("k"); if (!vis(f)) continue
            if (f.has("o")) { val o = f.getJSONArray("o"); Choice(f.optString("l"), (0 until o.length()).map { o.getJSONArray(it).getString(0) }, vals[k]?.toIntOrNull() ?: 0, accent) { vals[k] = it.toString(); save() } }
            else Field(f.optString("l"), vals[k] ?: "", { vals[k] = it.filter { ch -> ch.isDigit() || ch == '.' }; save() }, f.optString("u"), true, accent, f.optString("d", "0")) }
    }
    Note(tool.optString("note"))
    Btn("Reset to starting values", accent, false) { for (i in 0 until ins.length()) { val f = ins.getJSONObject(i); vals[f.getString("k")] = if (f.has("o")) "0" else f.optString("d", "") }; save() }
}

/* ------------------------------ checklist ------------------------------ */
@Composable
private fun CheckTool(tk: String, id: String, tool: JSONObject, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; val key = "$tk:chk:$id"
    val items = tool.getJSONArray("items")
    var done by remember(key) { mutableStateOf(sp(ctx).getStringSet(key, emptySet()) ?: emptySet()) }
    Note(tool.optString("lead"))
    val n = items.length(); val d = (0 until n).count { done.contains(it.toString()) }
    Card { Text("$d of $n done", style = t(16, 700, if (d == n) accent else c.text)) }
    for (i in 0 until n) {
        val on = done.contains(i.toString())
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, if (on) accent.copy(alpha = .6f) else c.line, RoundedCornerShape(14.dp)).clickable { done = done.toMutableSet().also { s -> if (!s.add(i.toString())) s.remove(i.toString()) }; sp(ctx).edit().putStringSet(key, done).apply() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (on) accent else c.surface2), contentAlignment = Alignment.Center) { if (on) Text("✓", style = t(15, 800, Color(0xFF1A1306))) }
            Spacer(Modifier.width(12.dp)); Text(items.getString(i), style = t(15, 500, if (on) c.muted else c.text), modifier = Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(6.dp)); Btn("Start again", accent, false) { done = emptySet(); sp(ctx).edit().putStringSet(key, done).apply() }
    Note("\n" + tool.optString("note"))
}

/* ------------------------------ log (records you add) ------------------------------ */
@Composable
private fun LogTool(tk: String, id: String, tool: JSONObject, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; val key = "$tk:log:$id"
    val fs = tool.getJSONArray("f")
    var rows by remember(key) { mutableStateOf(runCatching { JSONArray(sp(ctx).getString(key, "[]")!!) }.getOrDefault(JSONArray())) }
    val form = remember(key) { mutableStateMapOf<String, String>() }
    var tick by remember { mutableIntStateOf(0) }
    fun persist(a: JSONArray) { rows = a; tick++; sp(ctx).edit().putString(key, a.toString()).apply() }
    Note(tool.optString("lead"))
    Card {
        Text("Add a record", style = t(15, 700, c.text), modifier = Modifier.padding(bottom = 10.dp))
        for (i in 0 until fs.length()) { val f = fs.getJSONObject(i); val k = f.getString("k"); val ty = f.optString("t", "text")
            if (ty == "sel") { val o = f.getJSONArray("o"); val opts = (0 until o.length()).map { o.getString(it) }; Choice(f.optString("l"), opts, form[k]?.toIntOrNull() ?: 0, accent) { form[k] = it.toString() } }
            else if (ty == "date") { val cur = form[k] ?: LocalDate.now().toString(); LaunchedEffect(Unit) { if (form[k] == null) form[k] = cur }
                Column(Modifier.padding(bottom = 10.dp)) { Text(f.optString("l"), style = t(13, 500, c.muted)); Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable { pickDate(ctx, cur) { form[k] = it } }.padding(14.dp, 12.dp)) { Text(cur, style = t(16, 600, c.text)) } } }
            else Field(f.optString("l"), form[k] ?: "", { form[k] = if (ty == "num") it.filter { ch -> ch.isDigit() || ch == '.' } else it }, f.optString("u"), ty == "num", accent, f.optString("h", if (ty == "num") "0" else ""))
        }
        Btn("Save record", accent) {
            val o = JSONObject(); var any = false
            for (i in 0 until fs.length()) { val f = fs.getJSONObject(i); val k = f.getString("k"); val ty = f.optString("t", "text")
                val v = if (ty == "sel") { val oo = f.getJSONArray("o"); oo.getString((form[k]?.toIntOrNull() ?: 0).coerceIn(0, oo.length() - 1)) } else if (ty == "date") (form[k] ?: LocalDate.now().toString()) else (form[k] ?: "")
                if (ty != "sel" && ty != "date" && v.isNotBlank()) any = true; o.put(k, v) }
            if (any) { val a = JSONArray(); a.put(o); for (i in 0 until rows.length()) a.put(rows.get(i)); persist(a); form.clear() }
        }
    }
    val sum = tool.optJSONObject("sum")
    if (sum != null) { var tot = 0.0; for (i in 0 until rows.length()) tot += rows.getJSONObject(i).optString(sum.getString("k")).toDoubleOrNull() ?: 0.0
        Card { Row(verticalAlignment = Alignment.CenterVertically) { Text(sum.optString("l"), style = t(15, 600, c.text), modifier = Modifier.weight(1f)); Text(fmtNum(tot, sum.optInt("dp", 0)) + sum.optString("u").let { if (it.isNotEmpty()) " $it" else "" }, style = t(18, 800, accent)) } } }
    if (rows.length() == 0) Text(tool.optString("empty", "Nothing recorded yet."), style = t(14, 500, c.muted), modifier = Modifier.padding(8.dp))
    for (r in 0 until rows.length()) { val o = rows.getJSONObject(r)
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.optString(fs.getJSONObject(0).getString("k")).ifBlank { "Record" }, style = t(15, 700, c.text), modifier = Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable { val a = JSONArray(); for (j in 0 until rows.length()) if (j != r) a.put(rows.get(j)); persist(a) }.padding(8.dp, 4.dp)) { Text("Remove", style = t(12, 600, c.muted)) }
            }
            for (i in 1 until fs.length()) { val f = fs.getJSONObject(i); val v = o.optString(f.getString("k")); if (v.isNotBlank()) Row(Modifier.padding(top = 3.dp)) { Text(f.optString("l") + ": ", style = t(13, 500, c.muted)); Text(v + f.optString("u").let { if (it.isNotEmpty() && v.isNotBlank()) " $it" else "" }, style = t(13, 600, c.text)) } }
        }
    }
    Note("\n" + tool.optString("note"))
}

private fun pickDate(ctx: Context, cur: String, onPick: (String) -> Unit) {
    val d = runCatching { LocalDate.parse(cur) }.getOrDefault(LocalDate.now())
    DatePickerDialog(ctx, { _, y, m, day -> onPick(LocalDate.of(y, m + 1, day).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
}

/* ------------------------------ vault: documents with an expiry ------------------------------ */
@Composable
private fun VaultTool(tk: String, id: String, tool: JSONObject, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; val key = "$tk:vault:$id"
    val docs = tool.getJSONArray("docs")
    var data by remember(key) { mutableStateOf(runCatching { JSONObject(sp(ctx).getString(key, "{}")!!) }.getOrDefault(JSONObject())) }
    var tick by remember { mutableIntStateOf(0) }
    fun put(name: String, field: String, v: String) { val o = data.optJSONObject(name) ?: JSONObject(); o.put(field, v); data.put(name, o); sp(ctx).edit().putString(key, data.toString()).apply(); tick++ }
    Note(tool.optString("lead"))
    tick.let { }
    var ok = 0; var soon = 0; var gone = 0
    for (i in 0 until docs.length()) { val e = data.optJSONObject(docs.getJSONObject(i).getString("n"))?.optString("exp").orEmpty(); val d = runCatching { LocalDate.parse(e) }.getOrNull() ?: continue
        val left = ChronoUnit.DAYS.between(LocalDate.now(), d); if (left < 0) gone++ else if (left <= 30) soon++ else ok++ }
    Card { Row { Text("$ok in date", style = t(14, 700, accent), modifier = Modifier.weight(1f)); Text("$soon due within 30 days", style = t(14, 700, Color(0xFFFFB84C)), modifier = Modifier.weight(1.4f)); Text("$gone expired", style = t(14, 700, Color(0xFFFF7A6B))) } }
    for (i in 0 until docs.length()) { val dd = docs.getJSONObject(i); val name = dd.getString("n"); val o = data.optJSONObject(name); val exp = o?.optString("exp").orEmpty(); val ref = o?.optString("ref").orEmpty()
        val d = runCatching { LocalDate.parse(exp) }.getOrNull(); val left = d?.let { ChronoUnit.DAYS.between(LocalDate.now(), it) }
        val (chip, col) = when { left == null -> "Not added" to c.muted; left < 0 -> "Expired ${-left} days ago" to Color(0xFFFF7A6B); left <= 30 -> "Due in $left days" to Color(0xFFFFB84C); else -> "In date, $left days left" to accent }
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, if (left != null && left <= 30) col.copy(alpha = .7f) else c.line, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(name, style = t(15, 700, c.text), modifier = Modifier.weight(1f)); Box(Modifier.clip(RoundedCornerShape(10.dp)).background(col.copy(alpha = .16f)).padding(8.dp, 4.dp)) { Text(chip, style = t(11, 700, col)) } }
            if (dd.optString("h").isNotBlank()) Text(dd.optString("h"), style = t(12, 500, c.muted), modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
            Field("Number or reference", ref, { put(name, "ref", it) }, "", false, accent, "e.g. certificate number")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable { pickDate(ctx, exp.ifBlank { LocalDate.now().toString() }) { put(name, "exp", it) } }.padding(14.dp, 10.dp)) { Text(if (exp.isBlank()) "Set expiry date" else "Expires $exp", style = t(14, 600, c.text)) }
                if (exp.isNotBlank()) { Spacer(Modifier.width(10.dp)); Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable { put(name, "exp", "") }.padding(10.dp)) { Text("Clear", style = t(13, 600, c.muted)) } }
            }
        }
    }
    Note(tool.optString("note"))
}

/* ------------------------------ jobs pipeline ------------------------------ */
@Composable
private fun PipeTool(tk: String, id: String, tool: JSONObject, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; val key = "$tk:pipe:$id"
    val st = tool.getJSONArray("stages")
    var jobs by remember(key) { mutableStateOf(runCatching { JSONArray(sp(ctx).getString(key, "[]")!!) }.getOrDefault(JSONArray())) }
    var name by remember { mutableStateOf("") }
    fun persist(a: JSONArray) { jobs = a; sp(ctx).edit().putString(key, a.toString()).apply() }
    Note(tool.optString("lead"))
    Card {
        Field(tool.optString("item", "Job") + " name", name, { name = it }, "", false, accent, tool.optString("hint", "e.g. Front gate, Mukasa"))
        Btn("Add " + tool.optString("item", "job").lowercase(), accent) { if (name.isNotBlank()) { val o = JSONObject().put("n", name.trim()).put("s", 0).put("d", LocalDate.now().toString()); val a = JSONArray(); a.put(o); for (i in 0 until jobs.length()) a.put(jobs.get(i)); persist(a); name = "" } }
    }
    if (jobs.length() == 0) Text("No " + tool.optString("item", "job").lowercase() + "s yet.", style = t(14, 500, c.muted), modifier = Modifier.padding(8.dp))
    for (r in 0 until jobs.length()) { val o = jobs.getJSONObject(r); val s = o.optInt("s").coerceIn(0, st.length() - 1)
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(o.optString("n"), style = t(15, 700, c.text), modifier = Modifier.weight(1f)); Text(o.optString("d"), style = t(11, 500, c.muted)) }
            Row(Modifier.padding(top = 10.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (i in 0 until st.length()) Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= s) accent else c.surface2)) }
            Text(st.getString(s) + "  ·  step ${s + 1} of ${st.length()}", style = t(14, 700, accent))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s > 0) Btn("Back a step", accent, false) { o.put("s", s - 1); persist(jobs) }
                if (s < st.length() - 1) Btn("Move to: " + st.getString(s + 1), accent) { o.put("s", s + 1); persist(jobs) } else Text("Finished", style = t(14, 700, c.muted))
                Spacer(Modifier.weight(1f)); Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable { val a = JSONArray(); for (j in 0 until jobs.length()) if (j != r) a.put(jobs.get(j)); persist(a) }.padding(8.dp)) { Text("Remove", style = t(12, 600, c.muted)) }
            }
        }
    }
    Note(tool.optString("note"))
}

/* ------------------------------ cutting optimiser (bars, tubes, profiles) ------------------------------ */
@Composable
private fun CutTool(tk: String, id: String, tool: JSONObject, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current; val key = "$tk:cut:$id"
    var stock by remember { mutableStateOf(sp(ctx).getString("$key:s", tool.optString("stock", "6000"))!!) }
    var kerf by remember { mutableStateOf(sp(ctx).getString("$key:k", tool.optString("kerf", "3"))!!) }
    var list by remember { mutableStateOf(sp(ctx).getString("$key:l", tool.optString("sample", "1200 x 4\n850 x 6\n2100 x 2"))!!) }
    fun save() { sp(ctx).edit().putString("$key:s", stock).putString("$key:k", kerf).putString("$key:l", list).apply() }
    Note(tool.optString("lead"))
    Card {
        Field("Stock length", stock, { stock = it.filter { ch -> ch.isDigit() || ch == '.' }; save() }, "mm", true, accent, "6000")
        Field("Saw cut (kerf)", kerf, { kerf = it.filter { ch -> ch.isDigit() || ch == '.' }; save() }, "mm per cut", true, accent, "3")
        Field("Pieces: length x how many, one per line", list, { list = it; save() }, "mm", false, accent, "1200 x 4", 5)
    }
    val L = stock.toDoubleOrNull() ?: 0.0; val kf = kerf.toDoubleOrNull() ?: 0.0
    val pieces = ArrayList<Double>(); var bad = 0
    list.lines().forEach { ln -> val m = Regex("""^\s*([0-9.]+)\s*(?:[xX*]\s*([0-9]+))?\s*$""").find(ln)
        if (m == null) { if (ln.isNotBlank()) bad++; return@forEach }
        val len = m.groupValues[1].toDoubleOrNull() ?: return@forEach; val q = m.groupValues[2].toIntOrNull() ?: 1; repeat(q.coerceAtMost(500)) { pieces.add(len) } }
    pieces.sortDescending()
    val tooLong = pieces.filter { it > L }
    val bars = ArrayList<ArrayList<Double>>(); val left = ArrayList<Double>()
    for (p in pieces) { if (p > L) continue; var placed = false
        for (i in bars.indices) { val need = p + (if (bars[i].isEmpty()) 0.0 else kf); if (left[i] >= need) { bars[i].add(p); left[i] -= need; placed = true; break } }
        if (!placed) { bars.add(arrayListOf(p)); left.add(L - p) } }
    val used = bars.sumOf { it.sum() }; val total = bars.size * L; val waste = if (total > 0) (total - used) / total * 100.0 else 0.0
    Card {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text("Bars to buy", style = t(17, 700, c.text), modifier = Modifier.weight(1f)); Text("${bars.size}", style = t(22, 800, accent)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text("Pieces", style = t(15, 500, c.text), modifier = Modifier.weight(1f)); Text("${pieces.size - tooLong.size}", style = t(15, 600, c.text)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text("Waste (offcuts and cuts)", style = t(15, 500, c.text), modifier = Modifier.weight(1f)); Text(fmtNum(waste, 1) + "%", style = t(15, 600, c.text)) }
        if (tooLong.isNotEmpty()) Text("${tooLong.size} piece(s) are longer than the stock bar and were left out.", style = t(13, 600, Color(0xFFFF7A6B)), modifier = Modifier.padding(top = 6.dp))
        if (bad > 0) Text("$bad line(s) could not be read. Write them like 1200 x 4.", style = t(13, 600, Color(0xFFFFB84C)), modifier = Modifier.padding(top = 6.dp))
    }
    bars.forEachIndexed { i, b -> Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text("Bar ${i + 1}: " + b.joinToString(" + ") { fmtNum(it, 0) }, style = t(14, 600, c.text))
        Text("Left over " + fmtNum(max(0.0, left[i]), 0) + " mm", style = t(12, 500, c.muted), modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.surface2)) { b.forEach { p -> Box(Modifier.weight((p / L).toFloat().coerceAtLeast(.01f)).fillMaxHeight().padding(end = 1.dp).background(accent)) }; Box(Modifier.weight((max(0.0, left[i]) / L).toFloat().coerceAtLeast(.001f))) } } }
    Note(tool.optString("note"))
}

/* ------------------------------ guide (reference) ------------------------------ */
@Composable
private fun GuideTool(tool: JSONObject, accent: Color) {
    val c = LocalWano.current
    val bl = tool.optJSONArray("blocks") ?: JSONArray()
    for (i in 0 until bl.length()) { val b = bl.getJSONObject(i)
        Card {
            if (b.optString("h").isNotBlank()) Text(b.optString("h"), style = t(16, 800, c.text), modifier = Modifier.padding(bottom = 8.dp))
            if (b.optString("p").isNotBlank()) Text(b.optString("p"), style = t(14, 500, c.text.copy(alpha = .9f)), modifier = Modifier.padding(bottom = 4.dp))
            b.optJSONArray("bul")?.let { a -> for (j in 0 until a.length()) Row(Modifier.padding(vertical = 3.dp)) { Text("•  ", style = t(14, 700, accent)); Text(a.getString(j), style = t(14, 500, c.text.copy(alpha = .9f)), modifier = Modifier.weight(1f)) } }
            b.optJSONArray("rows")?.let { a -> for (j in 0 until a.length()) { val r = a.getJSONArray(j)
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                    Text(r.getString(0), style = t(13, 700, c.text), modifier = Modifier.weight(1f))
                    for (k in 1 until r.length()) Text(r.getString(k), style = t(13, 500, c.text.copy(alpha = .85f)), modifier = Modifier.weight(if (r.length() > 2) .8f else 1.4f), textAlign = androidx.compose.ui.text.style.TextAlign.End) } } }
        }
    }
    Note(tool.optString("note"))
}
