package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/* The owner's side. "My businesses" lists what the signed-in person has listed; each opens its own cockpit with Today, Listing, Tools and Promote.
   Roles come straight from each category's own deliberation (assets/roles.json); a business picks the role it plays and sees that role's scope.
   Team and Money wait for server routes that do not exist yet, so they are not drawn. */

private fun roleList(ctx: android.content.Context, catKey: String): List<Pair<String, String>> = try {
    val o = JSONObject(ctx.assets.open("roles.json").bufferedReader().use { it.readText() }).optJSONObject(catKey)
    val a = o?.optJSONArray("r") ?: JSONArray()
    (0 until a.length()).map { a.getJSONObject(it).let { r -> r.optString("n") to r.optString("g") } }
} catch (e: Exception) { emptyList() }

/** the category id ("H5-C02") for a listing whose cat may be a slug or an id */
private fun catKeyOf(ctx: android.content.Context, cat: String): String = try {
    if (Regex("^H\\d+-C\\d+$").matches(cat)) cat else {
        var out = cat; val a = JSONArray(ctx.assets.open("hubdef.json").bufferedReader().use { it.readText() })
        for (i in 0 until a.length()) { val gs = a.getJSONObject(i).getJSONArray("groups"); for (g in 0 until gs.length()) { val cs = gs.getJSONObject(g).getJSONArray("cats"); for (k in 0 until cs.length()) { val c = cs.getJSONObject(k); if (c.optString("slug") == cat) out = c.getString("id") } } }
        out }
} catch (e: Exception) { cat }

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalWano.current
    Text(text, style = t(13, 600, if (on) Color(0xFF14201A) else c.text), modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) c.accent else c.surface2).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 8.dp))
}

@Composable
fun MyBusinessesScreen(onBack: () -> Unit, onOpen: (JSONObject) -> Unit) {
    val c = LocalWano.current
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    LaunchedEffect(Unit) {
        if (Auth.token.isNullOrBlank()) { rows = emptyList(); return@LaunchedEffect }
        val (st, tx) = Api.call("GET", "/v1/businesses/mine")
        rows = if (st == 200) try { JSONObject(tx).getJSONArray("businesses").let { a -> (0 until a.length()).map { a.getJSONObject(it) } } } catch (e: Exception) { emptyList() } else emptyList()
    }
    BackHandlerCompat(onBack)
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(c.surface2).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 500, c.text)) }
            Text("My businesses", style = t(24, 700, c.text), modifier = Modifier.padding(start = 12.dp))
        }
        val r = rows
        if (r == null) Text("Loading…", style = t(14, 400, c.muted))
        else if (r.isEmpty()) Text(if (Auth.token.isNullOrBlank()) "Sign in to see the businesses you have listed." else "You have not listed a business yet. Open any category and choose List your business.", style = t(15, 400, c.muted))
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(r) { b ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(18.dp)).clickable { onOpen(b) }.padding(16.dp)) {
                    Text(b.optString("name"), style = t(17, 700, c.text))
                    Text(listOf(b.optString("area"), b.optString("district")).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Add your area" }, style = t(13, 400, c.muted), modifier = Modifier.padding(top = 2.dp))
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(when (b.optString("status")) { "live" -> "Live"; "suspended" -> "On hold"; else -> "In review" }, style = t(12, 600, c.accent))
                        if (b.optBoolean("verified")) Text("Verified", style = t(12, 600, c.teal))
                    }
                }
            }
        }
    }
}

@Composable
private fun BackHandlerCompat(onBack: () -> Unit) { androidx.activity.compose.BackHandler(true) { onBack() } }

@Composable
fun CockpitScreen(b0: JSONObject, onBack: () -> Unit, onPromote: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val sc = rememberCoroutineScope()
    var b by remember { mutableStateOf(b0) }
    var tab by remember { mutableStateOf(0) }
    var pics by remember { mutableStateOf(false) }
    val id = b.optString("id"); val key = remember(id) { catKeyOf(ctx, b.optString("cat")) }
    val roles = remember(key) { roleList(ctx, key) }
    val prefs = remember { ctx.getSharedPreferences("wano", 0) }
    var role by remember { mutableStateOf(prefs.getInt("biz.role.$id", -1)) }
    BackHandlerCompat { if (pics) pics = false else onBack() }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(c.surface2).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 500, c.text)) }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(b.optString("name"), style = t(20, 700, c.text), maxLines = 1)
                    Text(when (b.optString("status")) { "live" -> "Live on WANO"; "suspended" -> "On hold"; else -> "In review" } + (if (b.optBoolean("verified")) " · Verified" else ""), style = t(12, 500, c.muted))
                }
            }
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Today", "Listing", "Tools", "Promote").forEachIndexed { i, n -> Pill(n, tab == i) { tab = i } } }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 150.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (tab) {
                    0 -> {
                        val checks = listOf(
                            Triple("Name", b.optString("name").isNotBlank(), 1), Triple("Area", b.optString("area").isNotBlank() || b.optString("village").isNotBlank(), 1),
                            Triple("Phone number", b.optString("phone").isNotBlank(), 1), Triple("Opening hours", b.optString("hours").isNotBlank(), 1),
                            Triple("What you offer", b.optString("about").isNotBlank(), 1), Triple("Pictures", (b.optJSONArray("hero")?.length() ?: 0) > 0, 1))
                        val done = checks.count { it.second }
                        Text("$done of ${checks.size} things customers look for are filled in", style = t(16, 700, c.text))
                        for ((n, ok, _) in checks) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable { if (!ok) { if (n == "Pictures") pics = true else tab = 1 } }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (ok) "✓" else "○", style = t(16, 700, if (ok) c.teal else c.muted)); Text(n, style = t(15, 500, c.text), modifier = Modifier.padding(start = 12.dp).weight(1f)); if (!ok) Text("Add", style = t(13, 700, c.accent))
                        }
                        if (!b.optBoolean("verified")) Text("Verification is checked by WANO. A verified business shows a badge to customers.", style = t(13, 400, c.muted))
                    }
                    1 -> {
                        var name by remember(b) { mutableStateOf(b.optString("name")) }; var about by remember(b) { mutableStateOf(b.optString("about")) }
                        var area by remember(b) { mutableStateOf(b.optString("area")) }; var hours by remember(b) { mutableStateOf(b.optString("hours")) }; var phone by remember(b) { mutableStateOf(b.optString("phone")) }
                        var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
                        @Composable fun F(label: String, v: String, multi: Boolean = false, set: (String) -> Unit) {
                            Text(label, style = t(12, 600, c.muted))
                            BasicTextField(v, set, textStyle = t(15, 400, c.text), cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(14.dp).then(if (multi) Modifier.heightIn(min = 84.dp) else Modifier))
                        }
                        F("Business name", name) { name = it }; F("Area", area) { area = it }; F("Opening hours", hours) { hours = it }; F("Phone", phone) { phone = it }; F("What you offer", about, true) { about = it }
                        Text("Pictures (${b.optJSONArray("hero")?.length() ?: 0} live)", style = t(14, 700, c.accent), modifier = Modifier.clickable { pics = true }.padding(vertical = 6.dp))
                        Text(if (busy) "Saving…" else "Save changes", style = t(15, 700, Color(0xFF14201A)), modifier = Modifier.clip(RoundedCornerShape(50)).background(c.accent).clickable(enabled = !busy && name.trim().length >= 2) {
                            busy = true; msg = ""
                            sc.launch {
                                val body = JSONObject().put("name", name.trim()).put("area", area.trim()).put("hours", hours.trim()).put("phone", phone.trim()).put("about", about.trim())
                                val (st, tx) = Api.call("PUT", "/v1/businesses/$id", body)
                                if (st == 200) { try { b = JSONObject(tx).also { it.put("status", b.optString("status")) }; msg = "Saved" } catch (e: Exception) { msg = "Saved" } } else msg = "Could not save. Check the details and try again."
                                busy = false }
                        }.padding(horizontal = 28.dp, vertical = 13.dp))
                        if (msg.isNotBlank()) Text(msg, style = t(13, 500, c.muted))
                    }
                    2 -> {
                        if (roles.isEmpty()) Text("No tools for this category yet.", style = t(15, 400, c.muted))
                        else {
                            Text("Which of these are you?", style = t(16, 700, c.text))
                            Text("Each role has its own set of tools in the WANO plan for this category.", style = t(13, 400, c.muted))
                            roles.forEachIndexed { i, (n, g) ->
                                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (role == i) c.accent.copy(alpha = .16f) else c.surface).border(1.dp, if (role == i) c.accent else c.line, RoundedCornerShape(16.dp)).clickable { role = i; prefs.edit().putInt("biz.role.$id", i).apply() }.padding(14.dp)) {
                                    Text(n, style = t(15, 700, c.text)); if (g.isNotBlank()) Text(g, style = t(12, 400, c.muted), modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                    }
                    else -> {
                        Text("Reach more customers", style = t(16, 700, c.text)); Text("Choose who you want to reach and pay per target.", style = t(13, 400, c.muted))
                        Text("Open Promote", style = t(15, 700, Color(0xFF14201A)), modifier = Modifier.clip(RoundedCornerShape(50)).background(c.accent).clickable { onPromote() }.padding(horizontal = 28.dp, vertical = 13.dp))
                    }
                }
            }
        }
        if (pics) Box(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) { HeroManage(id, c.accent) { pics = false; sc.launch { val (st, tx) = Api.call("GET", "/v1/businesses/mine"); if (st == 200) try { val a = JSONObject(tx).getJSONArray("businesses"); for (i in 0 until a.length()) if (a.getJSONObject(i).optString("id") == id) b = a.getJSONObject(i) } catch (e: Exception) { } } } }
    }
}
