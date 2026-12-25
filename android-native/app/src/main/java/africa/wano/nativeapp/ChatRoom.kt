package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* ---------------------------------------------------------------------------------------------------------------------------------
 * Live chatrooms, native. One room is a WebSocket to the room's Durable Object (/v1/chat/ws); a short-lived ticket from /v1/chat/ticket
 * opens it. Frames: hello (history, who am I, how many here), msg, del, here, err. We send {t:"say", text, reply}.
 * Not signed in, or live chat not switched on: a practice room on this phone, said so in plain words, never faked as live.
 * ------------------------------------------------------------------------------------------------------------------------------ */

internal class ChatRm(val slug: String, val title: String, val sub: String, val a: Color, val b: Color)

internal object ChatRooms {
    private val SPORTS = listOf("football" to "Football", "netball" to "Netball", "athletics" to "Athletics", "boxing" to "Boxing", "basketball" to "Basketball", "volleyball" to "Volleyball", "rugby" to "Rugby", "cricket" to "Cricket", "woodball" to "Woodball")
    fun faith(ctx: android.content.Context): List<ChatRm> {
        val f = try { JSONObject(ctx.assets.open("faith.json").bufferedReader().use { it.readText() }) } catch (e: Exception) { null } ?: return emptyList()
        return f.keys().asSequence().map { k -> val o = f.getJSONObject(k); val rgb = o.optString("rgb", "40,86,160").split(",").map { it.trim().toIntOrNull() ?: 90 }
            ChatRm("faith-$k", o.optString("name"), "Members of the " + o.optString("name") + " community", Color(rgb[0], rgb[1], rgb[2]), Color(rgb[0] / 3, rgb[1] / 3, rgb[2] / 3)) }.toList()
    }
    fun sports(): List<ChatRm> = SPORTS.map { (k, n) -> ChatRm("sports-$k", n, "Fans, players and officials", Color(0xFF1F9D55), Color(0xFF0B3A22)) }
    val near = ChatRm("trivia", "Trivia", "One room, three levels: local, regional, national", Color(0xFFFF7A59), Color(0xFF5A1E0B))
    fun find(ctx: android.content.Context, slug: String): ChatRm? = if (slug == near.slug) near else (faith(ctx) + sports()).firstOrNull { it.slug == slug }
    private fun prefs(ctx: android.content.Context) = ctx.getSharedPreferences("wano_chats", 0)
    fun picks(ctx: android.content.Context): Set<String> = prefs(ctx).getStringSet("picks", emptySet()) ?: emptySet()
    fun toggle(ctx: android.content.Context, slug: String) { val s = picks(ctx).toMutableSet(); if (!s.add(slug)) s.remove(slug); prefs(ctx).edit().putStringSet("picks", s).apply() }
}

/** The rooms list, kept short: your own rooms first, the rest tucked behind "Add". No room is made up here: rooms are opened by their moderators. */
@Composable
internal fun ChatsHome(onOpen: (String) -> Unit, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    BackHandler { onBack() }
    val faith = remember { ChatRooms.faith(ctx) }; val sports = remember { ChatRooms.sports() }
    var picks by remember { mutableStateOf(ChatRooms.picks(ctx)) }; var adding by remember { mutableStateOf<String?>(null) }
    @Composable fun row(r: ChatRm, onTap: () -> Unit, tail: String = "›") {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(18.dp)).clickable { onTap() }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(r.a, r.b))), contentAlignment = Alignment.Center) { Text(r.title.take(1), style = t(18, 900, Color.White)) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(r.title, style = t(15, 800, c.text), maxLines = 1); Text(r.sub, style = t(12, 500, c.muted), maxLines = 1) }
            Text(tail, style = t(20, 600, c.muted))
        }
    }
    @Composable fun group(title: String, key: String, all: List<ChatRm>) {
        val mine = all.filter { picks.contains(it.slug) }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = t(13, 800, c.muted, 1.2), modifier = Modifier.weight(1f))
            Text(if (adding == key) "Done" else "Add", style = t(13, 800, c.teal), modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { adding = if (adding == key) null else key }.padding(10.dp, 6.dp))
        }
        if (mine.isEmpty() && adding != key) Text("None yet. Add the ones you want.", style = t(12, 500, c.muted), modifier = Modifier.padding(start = 4.dp))
        mine.forEach { r -> row(r, { onOpen(r.slug) }) }
        if (adding == key) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            all.forEach { r -> val on = picks.contains(r.slug)
                Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) Brush.linearGradient(listOf(r.a, r.b)) else Brush.linearGradient(listOf(c.surface2, c.surface2))).clickable { ChatRooms.toggle(ctx, r.slug); picks = ChatRooms.picks(ctx) }.padding(14.dp, 9.dp)) { Text((if (on) "✓ " else "") + r.title, style = t(13, 700, if (on) Color.White else c.text)) } }
        }
    }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        // a thin banner: it only grows if a billboard is pushed onto it
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 26.dp, 26.dp)).background(Brush.linearGradient(listOf(Color(0xFFD9642F), Color(0xFF5A1E0B))))) {
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                Column(Modifier.padding(start = 12.dp)) { Text("Chats", style = t(22, 900, Color.White)); Text("No room is live yet. Rooms open when their moderators open them.", style = t(11, 500, Color.White.copy(alpha = .88f)), maxLines = 2) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("THE ROOM", style = t(13, 800, c.muted, 1.2), modifier = Modifier.padding(top = 4.dp)); row(ChatRooms.near, { onOpen(ChatRooms.near.slug) })
            group("FAITH", "faith", faith); group("SPORTS", "sports", sports)
            Text("In Faith and Sports rooms others see your first name and the first letter of your second name. In Trivia you choose your real name or an alias.", style = t(11, 500, c.muted), modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/** A room starts with a moderator: the name, level, topic and rules are theirs to set. Until the moderator console is switched on the draft stays on this phone and is not sent. */
@Composable
internal fun RoomStartScreen(onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val pf = remember { ctx.getSharedPreferences("wano_chats", 0) }
    BackHandler { onBack() }
    var name by remember { mutableStateOf(pf.getString("d_name", "") ?: "") }; var topic by remember { mutableStateOf(pf.getString("d_topic", "") ?: "") }; var rules by remember { mutableStateOf(pf.getString("d_rules", "") ?: "") }; var level by remember { mutableStateOf(pf.getString("d_level", "local") ?: "local") }; var saved by remember { mutableStateOf(false) }
    @Composable fun field(v: String, hint: String, lines: Int, on: (String) -> Unit) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp)) {
            if (v.isEmpty()) Text(hint, style = t(14, 500, c.muted))
            BasicTextField(v, { on(it); saved = false }, singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 6, textStyle = t(14, 600, c.text), cursorBrush = SolidColor(c.text), modifier = Modifier.fillMaxWidth())
        }
    }
    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 26.dp, 26.dp)).background(Brush.linearGradient(listOf(Color(0xFFB8801F), Color(0xFF4A3008))))) {
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                Column(Modifier.padding(start = 12.dp)) { Text("Start a room", style = t(22, 900, Color.White)); Text("You set the name, level, topic and rules.", style = t(11, 500, Color.White.copy(alpha = .88f))) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 12.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            field(name, "Room name", 1) { name = it.take(40) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("local" to "Street", "regional" to "District", "national" to "Countrywide").forEach { (k, n) -> Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (level == k) c.teal else c.surface2).clickable { level = k; saved = false }.padding(14.dp, 8.dp)) { Text(n, style = t(13, 800, if (level == k) Color.White else c.text)) } } }
            field(topic, "Topic, in your own words", 1) { topic = it.take(80) }
            field(rules, "Rules members must follow", 4) { rules = it.take(600) }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.teal).clickable { pf.edit().putString("d_name", name).putString("d_topic", topic).putString("d_rules", rules).putString("d_level", level).apply(); saved = true }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) { Text("Save draft", style = t(15, 900, Color.White)) }
            Text(if (saved) "Draft saved on this phone." else "Opening a room needs the moderator console, which is not switched on yet. Nothing is sent to anyone from here.", style = t(12, 600, c.muted))
        }
    }
}

private class Msg(val id: String, val u: String, val n: String, val text: String, val at: Long, val reN: String = "", val reT: String = "")

private fun parseMsg(o: JSONObject): Msg { val re = o.optJSONObject("re"); return Msg(o.optString("id"), o.optString("u"), o.optString("n"), o.optString("text"), o.optLong("at"), re?.optString("n") ?: "", re?.optString("text") ?: "") }
private val CHAT_HTTP: OkHttpClient by lazy { OkHttpClient.Builder().pingInterval(0, java.util.concurrent.TimeUnit.SECONDS).build() }
private fun hm(ms: Long): String = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("Africa/Kampala") }.format(Date(ms))

@Composable
internal fun ChatRoomScreen(slug: String, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val d = LocalDensity.current
    val rm = remember(slug) { ChatRooms.find(ctx, slug) } ?: return
    BackHandler { onBack() }
    val msgs = remember(slug) { mutableStateListOf<Msg>() }
    var tier by remember { mutableStateOf("local") }; var attempt by remember { mutableStateOf(0) }
    var state by remember { mutableStateOf("connecting") }   // connecting | live | practice | signin | gate | pending | blocked
    var note by remember { mutableStateOf("") }; var here by remember { mutableStateOf(0) }; var me by remember { mutableStateOf("") }; var myName by remember { mutableStateOf("You") }
    var input by remember { mutableStateOf("") }; var reply by remember { mutableStateOf<Msg?>(null) }; var picked by remember { mutableStateOf<String?>(null) }
    var nin by remember { mutableStateOf("") }
    var socket by remember { mutableStateOf<WebSocket?>(null) }
    val list = rememberLazyListState()

    fun addLocal(text: String) { msgs.add(Msg("p" + System.nanoTime(), "me", myName, text, System.currentTimeMillis(), reply?.n ?: "", reply?.text?.take(80) ?: "")) }

    LaunchedEffect(slug, tier, attempt) {
        socket?.close(1000, null); socket = null; msgs.clear(); state = "connecting"; note = ""
        if (Auth.token.isNullOrEmpty()) { state = "signin"; return@LaunchedEffect }
        val (cd, b) = Api.call("POST", "/v1/chat/ticket", JSONObject().put("room", slug).put("tier", tier))
        if (cd == 401) { state = "signin"; return@LaunchedEffect }
        if (cd == 0) { state = "practice"; note = "No network. This is a practice room on your phone."; return@LaunchedEffect }
        val j = try { JSONObject(b) } catch (e: Exception) { JSONObject() }
        if (cd !in 200..299) {
            when (j.optString("error")) {
                "membership_required" -> { state = if (j.optString("state") == "pending") "pending" else "gate"; return@LaunchedEffect }
                "banned" -> { state = "blocked"; note = "You cannot join this room."; return@LaunchedEffect }
                "muted" -> { state = "blocked"; note = "You are muted in this room for now."; return@LaunchedEffect }
                else -> { state = "practice"; note = "Live chat is not available right now. This is a practice room on your phone."; return@LaunchedEffect }
            }
        }
        myName = j.optString("n", "You")
        if (!j.optBoolean("on")) { state = "practice"; note = "Live chat is not switched on yet. This is a practice room on your phone."; return@LaunchedEffect }
        val url = Cfg.API.replaceFirst("https", "wss") + "/v1/chat/ws?ch=" + java.net.URLEncoder.encode(j.optString("ch"), "UTF-8") + "&k=" + java.net.URLEncoder.encode(j.optString("k"), "UTF-8")
        val ws = CHAT_HTTP.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text == "pong") return
                val o = try { JSONObject(text) } catch (e: Exception) { return }
                scope.launch(Dispatchers.Main) {
                    when (o.optString("t")) {
                        "hello" -> { me = o.optString("me"); myName = o.optString("n", myName); here = o.optInt("here", 1); msgs.clear(); o.optJSONArray("h")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { msgs.add(parseMsg(it)) } }; state = "live" }
                        "msg" -> { msgs.add(parseMsg(o)); if (msgs.size > 300) msgs.removeAt(0) }
                        "del" -> { val id = o.optString("id"); msgs.removeAll { it.id == id } }
                        "here" -> here = o.optInt("n", here)
                        "err" -> note = when (o.optString("e")) { "slow_down" -> "Slow down a little."; "removed" -> "A moderator removed you from this room."; else -> "Could not send that." }
                    }
                }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { scope.launch(Dispatchers.Main) { if (socket === webSocket) { socket = null; if (code != 4003 && code != 1000) { state = "connecting"; note = "Reconnecting…"; delay(2500); attempt++ } } } }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { scope.launch(Dispatchers.Main) { if (socket === webSocket) { socket = null; state = "connecting"; note = "Reconnecting…"; delay(2500); attempt++ } } }
        })
        socket = ws
        while (true) { delay(25000); try { ws.send("ping") } catch (e: Exception) { } }
    }
    DisposableEffect(slug) { onDispose { socket?.close(1000, null) } }
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }
    LaunchedEffect(note) { if (note.isNotEmpty() && state == "live") { delay(3500); note = "" } }

    fun send() {
        val tx = input.trim(); if (tx.isEmpty()) return
        if (state == "live") { socket?.send(JSONObject().put("t", "say").put("text", tx).apply { reply?.let { put("reply", it.id) } }.toString()) } else if (state == "practice") addLocal(tx)
        input = ""; reply = null
    }

    val imeB = WindowInsets.ime.getBottom(d); val navDp = with(d) { NavGeo.px.toDp() }
    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 28.dp, 28.dp)).background(Brush.linearGradient(listOf(rm.a, rm.b)))) {
            Column(Modifier.statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(rm.title, style = t(20, 900, Color.White), maxLines = 1); Text(when (state) { "live" -> "$here here now"; "practice" -> "Practice room"; "connecting" -> "Connecting…"; else -> rm.sub }, style = t(12, 600, Color.White.copy(alpha = .85f)), maxLines = 1) }
                    if (state == "live") Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF2DD6A1)))
                }
                Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("local" to "Near me", "regional" to "District", "national" to "Countrywide").forEach { (k, n) ->
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (tier == k) Color.White else Color.White.copy(alpha = .18f)).clickable { tier = k }.padding(horizontal = 14.dp, vertical = 7.dp)) { Text(n, style = t(12, 800, if (tier == k) rm.b else Color.White)) }
                    }
                }
            }
        }
        if (note.isNotEmpty()) Box(Modifier.fillMaxWidth().background(c.surface2).padding(10.dp, 8.dp)) { Text(note, style = t(12, 600, c.text)) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                "signin" -> Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sign in to chat", style = t(20, 900, c.text)); Text("Rooms are for real people. Sign in with Google and you are in.", style = t(14, 500, c.muted), modifier = Modifier.padding(vertical = 10.dp))
                    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(rm.a, rm.b))).clickable { scope.launch { val r = Auth.signIn(ctx as android.app.Activity); if (r == null) attempt++ else note = r } }.padding(horizontal = 22.dp, vertical = 13.dp)) { Text("Sign in with Google", style = t(15, 900, Color.White)) }
                    Box(Modifier.padding(top = 10.dp).clickable { state = "practice"; note = "Practice room on your phone. Nothing here is sent to anyone." }.padding(8.dp)) { Text("Look around in a practice room", style = t(13, 700, c.muted)) }
                }
                "gate" -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This room is for verified members", style = t(18, 900, c.text))
                    Text("Enter your National ID number (NIN). A room leader will approve you. WANO keeps only a scrambled copy and the last 4 characters.", style = t(13, 500, c.muted))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(14.dp)) {
                        if (nin.isEmpty()) Text("NIN", style = t(14, 500, c.muted))
                        BasicTextField(nin, { nin = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(14) }, singleLine = true, textStyle = t(15, 700, c.text), cursorBrush = SolidColor(c.text), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(rm.a, rm.b))).clickable { scope.launch {
                        val (cd, b) = Api.call("POST", "/v1/chat/join", JSONObject().put("room", slug).put("nin", nin.trim()))
                        if (cd in 200..299) { val s = try { JSONObject(b).optString("status") } catch (e: Exception) { "" }; if (s == "approved") attempt++ else state = "pending" } else note = if (b.contains("nin_used")) "That NIN is already used by another account." else "Could not send the request. Check the number."
                    } }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) { Text("Ask to join", style = t(15, 900, Color.White)) }
                }
                "pending" -> Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) { Text("Waiting for the room leader", style = t(18, 900, c.text)); Text("Your request is in. Come back once it is approved.", style = t(14, 500, c.muted)) }
                "blocked" -> Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) { Text(note, style = t(16, 800, c.text)) }
                else -> {
                    if (msgs.isEmpty() && state != "connecting") Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Text("No messages yet", style = t(16, 800, c.text)); Text("Say hello. Be kind: everyone here is a real person.", style = t(13, 500, c.muted)) }
                    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(msgs, key = { it.id }) { m ->
                            val mine = (state == "live" && m.u == me) || m.u == "me"
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                                Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(18.dp, 18.dp, if (mine) 4.dp else 18.dp, if (mine) 18.dp else 4.dp))
                                    .background(if (mine) Brush.linearGradient(listOf(rm.a, rm.b)) else Brush.linearGradient(listOf(c.surface, c.surface)))
                                    .clickable { picked = if (picked == m.id) null else m.id }.padding(12.dp, 8.dp)) {
                                    if (!mine) Text(m.n, style = t(11, 800, rm.a), maxLines = 1)
                                    if (m.reN.isNotEmpty()) Box(Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .16f)).padding(6.dp, 3.dp)) { Text(m.reN + ": " + m.reT, style = t(11, 500, if (mine) Color.White.copy(alpha = .85f) else c.muted), maxLines = 2) }
                                    Text(m.text, style = t(14, 500, if (mine) Color.White else c.text))
                                    Text(hm(m.at), style = t(10, 500, if (mine) Color.White.copy(alpha = .7f) else c.muted), modifier = Modifier.align(Alignment.End))
                                }
                                if (picked == m.id) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text("Reply", style = t(12, 800, rm.a), modifier = Modifier.clickable { reply = m; picked = null })
                                    if (!mine && state == "live") Text("Report", style = t(12, 800, Color(0xFFFF5A4D)), modifier = Modifier.clickable { picked = null; scope.launch { val (cd, _) = Api.call("POST", "/v1/chat/report", JSONObject().put("ch", "room.$slug.$tier").put("u", m.u).put("id", m.id).put("text", m.text).put("reason", "reported")); note = if (cd in 200..299) "Reported. A moderator will look." else "Could not send the report." } })
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state == "live" || state == "practice") Column(Modifier.fillMaxWidth().background(c.surface).padding(12.dp, 8.dp, 12.dp, (if (imeB > 0) 8.dp else navDp))) {
            reply?.let { r -> Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text("Replying to ${r.n}", style = t(12, 700, rm.a), modifier = Modifier.weight(1f), maxLines = 1); Text("✕", style = t(14, 800, c.muted), modifier = Modifier.clickable { reply = null }.padding(6.dp)) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(22.dp)).padding(16.dp, 12.dp)) {
                    if (input.isEmpty()) Text("Message as $myName", style = t(14, 500, c.muted))
                    BasicTextField(input, { input = it.take(500) }, textStyle = t(14, 500, c.text), cursorBrush = SolidColor(c.text), maxLines = 4, modifier = Modifier.fillMaxWidth())
                }
                Box(Modifier.padding(start = 8.dp).size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(rm.a, rm.b))).clickable { send() }, contentAlignment = Alignment.Center) { Text("➤", style = t(18, 800, Color.White)) }
            }
        }
    }
}
