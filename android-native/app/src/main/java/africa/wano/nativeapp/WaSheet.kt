package africa.wano.nativeapp

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

/** A tap on a data-a button of a compiled web screen: verb + the business (or category) the page is about. */
class WaReq(val verb: String, val name: String, val cat: String)

internal fun waParse(a: Act): WaReq? {
    val id = a.id ?: return null; if (!id.startsWith("a:")) return null
    val p = id.substring(2).split("|"); return WaReq(p[0], p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
}

private val SLOTS = listOf("9:00", "11:00", "14:00", "16:00", "18:00")
private fun days(): List<String> {
    val n = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"); val c = java.util.Calendar.getInstance()
    return (0 until 5).map { i -> val x = java.util.Calendar.getInstance().apply { timeInMillis = c.timeInMillis + i * 86_400_000L }; if (i == 0) "Today" else if (i == 1) "Tomorrow" else n[x.get(java.util.Calendar.DAY_OF_WEEK) - 1] + " " + x.get(java.util.Calendar.DAY_OF_MONTH) }
}
private fun prefs(c: Context) = c.getSharedPreferences("wano", Context.MODE_PRIVATE)
private fun pushList(c: Context, key: String, o: JSONObject, keep: Int) {
    val l = try { JSONArray(prefs(c).getString(key, "[]")) } catch (e: Exception) { JSONArray() }; l.put(o)
    val out = JSONArray(); for (i in maxOf(0, l.length() - keep) until l.length()) out.put(l.get(i)); prefs(c).edit().putString(key, out.toString()).apply()
}

/** The web's WanoActions sheets (call, message, book, reserve, order, quote, report, my requests, save), built natively. Same words, same flow; like the web they are previews that keep their notes on the phone. */
@Composable
internal fun WaSheet(r: WaReq, onClose: () -> Unit, onGo: (String, String) -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    DisposableEffect(Unit) { SheetUp.n.intValue++; onDispose { SheetUp.n.intValue-- } }
    var step by remember(r) { mutableStateOf(0) }       // 0 = form, 1 = done
    var doneH by remember(r) { mutableStateOf("") }; var doneS by remember(r) { mutableStateOf("") }
    var calling by remember(r) { mutableStateOf<String?>(null) }
    var text by remember(r) { mutableStateOf("") }
    val sel = remember(r) { mutableStateMapOf<Int, Int>() }
    var qty by remember(r) { mutableStateOf(2) }
    var flagGo by remember(r) { mutableStateOf(false) }; var truth by remember(r) { mutableStateOf(false) }
    val b = r.name.ifBlank { r.cat.ifBlank { "this business" } }
    val v = r.verb

    // save toggles on the spot and goes away, as on the web
    if (v == "fav") {
        LaunchedEffect(r) { val k = "wa.fav." + r.name; val on = !prefs(ctx).getBoolean(k, false); prefs(ctx).edit().putBoolean(k, on).apply(); android.widget.Toast.makeText(ctx, if (on) "Saved" else "Removed from saved", android.widget.Toast.LENGTH_SHORT).show(); onClose() }
        return
    }
    if (v == "dir") { LaunchedEffect(r) { onGo("/go/Go/go-sheet.html?bn=" + java.net.URLEncoder.encode(r.name, "UTF-8"), "Go"); onClose() }; return }
    if (v == "explore" || v == "similar") { LaunchedEffect(r) { android.widget.Toast.makeText(ctx, if (v == "similar") "No similar items yet" else "Opening", android.widget.Toast.LENGTH_SHORT).show(); onClose() }; return }

    @Composable fun Chips(opts: List<String>, g: Int) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opts.forEachIndexed { i, o -> val on = (sel[g] ?: 0) == i
                Text(o, style = t(14, 700, if (on) Color.White else c.text), modifier = Modifier.background(if (on) c.teal else c.surface2, RoundedCornerShape(50)).clickable { sel[g] = i }.padding(horizontal = 16.dp, vertical = 10.dp)) }
        }
    }
    @Composable fun Lab(s: String) = Text(s, style = t(12, 700, c.muted), modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
    @Composable fun Go(label: String, on: Boolean = true, f: () -> Unit) = Text(label, style = t(16, 800, Color.White), modifier = Modifier.padding(top = 18.dp).fillMaxWidth().background(if (on) c.teal else c.teal.copy(alpha = .35f), RoundedCornerShape(16.dp)).clickable(enabled = on) { f() }.padding(vertical = 15.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    @Composable fun Field(ph: String, rows: Int = 3) {
        Box(Modifier.fillMaxWidth().background(c.surface2, RoundedCornerShape(14.dp)).padding(14.dp)) {
            if (text.isEmpty()) Text(ph, style = t(15, 500, c.muted))
            BasicTextField(text, { text = it }, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(c.teal), minLines = rows, modifier = Modifier.fillMaxWidth())
        }
    }
    fun finish(h: String, s: String) { doneH = h; doneS = s; step = 1 }

    Box(Modifier.fillMaxSize().padding(bottom = with(androidx.compose.ui.platform.LocalDensity.current) { NavGeo.px.toDp() }).background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { onClose() } }) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 640.dp).background(c.surface, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).pointerInput(Unit) { detectTapGestures { } }.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
            val title = when (v) { "call" -> "Call $b"; "msg" -> "Message $b"; "flag" -> "Report $b"; "book" -> "Book $b"; "reserve" -> "Reserve at $b"; "order", "buy" -> "Order from $b"; "rfq" -> "Get quotes: " + r.cat.ifBlank { b }; "quote" -> "Request a quote from $b"; "myrfq" -> "My requests"; else -> b }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (step == 1) "" else title, style = t(19, 800, c.text), modifier = Modifier.weight(1f))
                Text("×", style = t(26, 500, c.muted), modifier = Modifier.clickable { onClose() }.padding(horizontal = 8.dp))
            }
            if (step == 1) {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CheckDraw(c.teal, 64.dp, Modifier.padding(bottom = 12.dp))
                    Text(doneH, style = t(20, 800, c.text)); Text(doneS, style = t(14, 500, c.muted), modifier = Modifier.padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                Go("Done") { onClose() }
            } else when (v) {
                "call" -> {
                    if (calling == null) {
                        Text("Your number stays private.", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (k in listOf("Voice call" to "voice", "Video call" to "video")) Text(k.first, style = t(15, 700, c.text), modifier = Modifier.weight(1f).background(c.surface2, RoundedCornerShape(16.dp)).clickable { calling = k.second }.padding(vertical = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text((if (calling == "video") "Video calling " else "Calling ") + b, style = t(18, 800, c.text))
                            Text("Preview. Live calls connect once both sides have accounts.", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                        Go("End") { onClose() }
                    }
                }
                "msg" -> {
                    Text("Your message is kept in Chats.", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                    Field("Hello, I would like to...")
                    Go("Send", text.isNotBlank()) {
                        pushList(ctx, "wa.threads", JSONObject().put("n", b).put("x", text.trim()).put("t", System.currentTimeMillis()), 60)
                        finish("Saved in Chats", "This is a sample business, so replies start once it joins WANO. Your message waits for it in Chats.")
                    }
                }
                "book" -> {
                    Lab("Day"); Chips(days(), 0); Lab("Time"); Chips(SLOTS, 1)
                    Go("Request booking") {
                        val d = days()[sel[0] ?: 0]; val tm = SLOTS[sel[1] ?: 1]
                        pushList(ctx, "wa.log", JSONObject().put("a", "book").put("n", b).put("x", "$d $tm").put("t", System.currentTimeMillis()), 80)
                        finish("Booking requested", "$d at $tm. They confirm in Activity.")
                    }
                }
                "reserve" -> {
                    Lab("Day"); Chips(days(), 0); Lab("Time"); Chips(SLOTS, 1)
                    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("How many people", style = t(15, 700, c.text)); Text("Spots held for you", style = t(12, 500, c.muted)) }
                        Text("−", style = t(22, 700, c.text), modifier = Modifier.clickable { qty = maxOf(1, qty - 1) }.padding(horizontal = 16.dp, vertical = 4.dp))
                        Text("$qty", style = t(17, 800, c.text))
                        Text("+", style = t(22, 700, c.text), modifier = Modifier.clickable { qty = minOf(20, qty + 1) }.padding(horizontal = 16.dp, vertical = 4.dp))
                    }
                    Go("Reserve") {
                        val d = days()[sel[0] ?: 0]; val tm = SLOTS[sel[1] ?: 1]
                        pushList(ctx, "wa.log", JSONObject().put("a", "reserve").put("n", b).put("x", "$d $tm x$qty").put("t", System.currentTimeMillis()), 80)
                        finish("Reserved", "$d at $tm for $qty " + (if (qty > 1) "people" else "person") + ". They confirm in Activity.")
                    }
                }
                "order", "buy" -> {
                    Lab("Anything they should know?"); Field("Say what you want, how many, and where")
                    Lab("Payment"); Chips(listOf("Mobile money", "Cash on collection"), 0)
                    Go("Place order", text.isNotBlank()) {
                        pushList(ctx, "wa.log", JSONObject().put("a", "order").put("n", b).put("x", text.trim()).put("t", System.currentTimeMillis()), 80)
                        finish("Order placed", "Follow it in Activity.")
                    }
                }
                "quote", "rfq" -> {
                    val open = v == "rfq"; val cat = r.cat.ifBlank { b }
                    Text(if (open) "Post what you need once. Up to 5 $cat businesses nearby are alerted at once. Replies come in minutes, and the request stays open for 2 hours." else "Describe the job. They reply with a price.", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                    Field("What do you need done?")
                    Lab("How"); Chips(listOf("Visit the site first", "Quote from description"), 0)
                    if (open) { Lab("How far"); Chips(listOf("My village", "Within 5 km", "Within 10 km"), 1) }
                    Go(if (open) "Post request" else "Request a quote", text.trim().length >= 8) {
                        val how = listOf("Visit the site first", "Quote from description")[sel[0] ?: 0]
                        pushList(ctx, "wa.rfq", JSONObject().put("id", System.currentTimeMillis()).put("c", cat).put("n", text.trim()).put("h", how).put("to", if (open) "Up to 5 nearby" else b).put("t", System.currentTimeMillis()), 30)
                        finish(if (open) "Request posted" else "Quote requested", if (open) "Up to 5 nearby businesses are alerted now. Quotes land here in minutes, and the request stays open for 2 hours. If nobody replies, we widen the search for you. Preview: replies start once businesses are live in your area." else "They reply with a price, usually within minutes. $how.")
                    }
                }
                "myrfq" -> {
                    var list by remember { mutableStateOf(try { JSONArray(prefs(ctx).getString("wa.rfq", "[]")) } catch (e: Exception) { JSONArray() }) }
                    if (list.length() == 0) Text("No requests yet. Post one from a category page.", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 8.dp))
                    else {
                        for (i in list.length() - 1 downTo 0) { val o = list.getJSONObject(i)
                            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { val n = o.optString("n"); Text(if (n.length > 70) n.take(70) + "..." else n, style = t(15, 700, c.text)); Text(o.optString("c") + " · " + o.optString("to") + " · open for quotes", style = t(12, 500, c.muted)) }
                                Text("×", style = t(24, 500, c.muted), modifier = Modifier.clickable { val out = JSONArray(); for (j in 0 until list.length()) if (j != i) out.put(list.get(j)); prefs(ctx).edit().putString("wa.rfq", out.toString()).apply(); list = out }.padding(10.dp))
                            } }
                        Text("Requests stay open for 2 hours. Tap × to cancel one.", style = t(13, 500, c.muted), modifier = Modifier.padding(top = 14.dp))
                    }
                }
                "flag" -> {
                    if (!flagGo) {
                        Text("Report this business?", style = t(17, 800, c.accent), modifier = Modifier.padding(top = 8.dp))
                        Text("Reports are read by people. Only report a real problem: false reports can affect your account.", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 6.dp))
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("No, cancel", style = t(15, 800, c.text), modifier = Modifier.weight(1f).padding(top = 18.dp).background(c.surface2, RoundedCornerShape(16.dp)).clickable { onClose() }.padding(vertical = 15.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Text("Yes, continue", style = t(15, 800, Color.White), modifier = Modifier.weight(1f).padding(top = 18.dp).background(c.teal, RoundedCornerShape(16.dp)).clickable { flagGo = true }.padding(vertical = 15.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    } else {
                        val R = listOf("Fake or scam", "Wrong information", "Unsafe or illegal", "Abusive behaviour", "Closed or moved", "Something else")
                        Lab("Reason"); Chips(R, 0); Lab("What happened?"); Field("Give the details. At least a sentence.")
                        Row(Modifier.padding(top = 12.dp).clickable { truth = !truth }, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (truth) "☑" else "☐", style = t(20, 700, c.teal)); Text("  I confirm this report is truthful", style = t(14, 600, c.text))
                        }
                        Go("Submit report", text.trim().length >= 15 && truth) {
                            pushList(ctx, "wa.reports", JSONObject().put("n", b).put("c", r.cat).put("r", R[sel[0] ?: 0]).put("x", text.trim()).put("t", System.currentTimeMillis()), 40)
                            finish("Report received", "Thank you. Our team reviews every report. Preview: it is saved on this device until accounts are connected.")
                        }
                    }
                }
                else -> { Text("This opens in the next build", style = t(14, 500, c.muted), modifier = Modifier.padding(top = 10.dp)); Go("Done") { onClose() } }
            }
        }
    }
}


/** The web's expertise picker (hb-ex): hub-wide roles, several allowed, remembered on the phone. */
class XReq(val kind: String, val hub: String, val cat: String, val roles: String)
internal fun xParse(a: Act): XReq? {
    val id = a.id ?: return null; if (!id.startsWith("x:")) return null
    val p = id.substring(2).split("|"); return XReq(p[0], p.getOrElse(1) { "" }, p.getOrElse(2) { "" }, a.label)
}
internal fun xSel(ctx: Context, hub: String): Set<String> = (prefs(ctx).getString("wano.hub.sel.$hub", "") ?: "").split(",").filter { it.isNotBlank() }.toSet()

@Composable
internal fun ExpertSheet(r: XReq, onClose: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    val cats = remember(r) { try { val a = JSONArray(r.roles); (0 until a.length()).map { a.getJSONArray(it) } } catch (e: Exception) { emptyList() } }
    DisposableEffect(Unit) { SheetUp.n.intValue++; onDispose { SheetUp.n.intValue-- } }
    var sel by remember(r) { mutableStateOf(xSel(ctx, r.hub)) }
    var q by remember(r) { mutableStateOf("") }
    val open = remember(r) { mutableStateMapOf<String, Boolean>().also { it[r.cat] = true } }
    Box(Modifier.fillMaxSize().padding(bottom = with(androidx.compose.ui.platform.LocalDensity.current) { NavGeo.px.toDp() }).background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { onClose() } }) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 680.dp).background(c.surface, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).pointerInput(Unit) { detectTapGestures { } }.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Select your expertise", style = t(19, 800, c.text), modifier = Modifier.weight(1f))
                Text("×", style = t(26, 500, c.muted), modifier = Modifier.clickable { onClose() }.padding(horizontal = 8.dp))
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().background(c.surface2, RoundedCornerShape(14.dp)).padding(14.dp)) {
                if (q.isEmpty()) Text("Search expertise", style = t(15, 500, c.muted))
                BasicTextField(q, { q = it }, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(c.teal), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                val order = cats.sortedByDescending { it.getString(0) == r.cat }
                for (cg in order) {
                    val cid = cg.getString(0); val roles = cg.getJSONArray(2)
                    val rs = (0 until roles.length()).map { roles.getJSONArray(it) }.filter { q.isBlank() || it.getString(1).contains(q.trim(), true) }
                    if (rs.isEmpty()) continue
                    val chosen = rs.count { sel.contains(it.getString(0)) }; val isOpen = q.isNotBlank() || open[cid] == true
                    Row(Modifier.padding(top = 14.dp).fillMaxWidth().clickable { open[cid] = !(open[cid] ?: false) }, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (cid == r.cat) cg.getString(1) else "Also: " + cg.getString(1), style = t(15, 800, c.text), modifier = Modifier.weight(1f))
                        Text(if (chosen > 0) "$chosen chosen" else "${rs.size}", style = t(13, 600, c.muted)); Text(if (isOpen) "  ⌃" else "  ⌄", style = t(14, 700, c.muted))
                    }
                    if (isOpen) for (rr in rs) {
                        val id = rr.getString(0); val on = sel.contains(id)
                        Row(Modifier.padding(top = 6.dp).fillMaxWidth().background(if (on) c.teal.copy(alpha = .14f) else c.surface2, RoundedCornerShape(14.dp)).clickable { sel = if (on) sel - id else sel + id }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (on) "☑" else "☐", style = t(20, 700, c.teal)); Column(Modifier.padding(start = 12.dp)) { Text(rr.getString(1), style = t(15, 700, c.text)); Text("${rr.get(2)} tools", style = t(12, 500, c.muted)) }
                        }
                    }
                }
            }
            Text("Done", style = t(16, 800, Color.White), modifier = Modifier.padding(top = 16.dp).fillMaxWidth().background(c.teal, RoundedCornerShape(16.dp)).clickable { prefs(ctx).edit().putString("wano.hub.sel." + r.hub, sel.joinToString(",")).apply(); onClose() }.padding(vertical = 15.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
