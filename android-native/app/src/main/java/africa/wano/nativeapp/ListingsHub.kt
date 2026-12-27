package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/* Barter, MealShare, Free Stuff and Classifieds, native. They all run on the server's real /v1/listings:
 * browse is public, posting and replying need sign-in. Nothing here is a sample. */
private class LVocab(val offer: String, val request: String, val offerHint: String, val priceOn: Boolean, val pic: Int?, val intro: String)
private val LV = mapOf(
    "H17" to LVocab("I have", "I want", "What are you offering to swap?", false, 10, "Swap what you have for what you need. Agree the value between you, then meet somewhere safe."),
    "H18" to LVocab("Give food", "Need food", "What food can you share?", false, 12, "Share a meal or ask for one. Neighbours helping neighbours."),
    "H20" to LVocab("Give away", "Looking for", "What are you giving away?", false, null, "Pass on what you no longer need to someone who does."),
    "H22" to LVocab("Selling", "Wanted", "What are you selling?", true, 13, "Buy and sell close to home."),
)
fun nativeListingHub(hubId: String) = LV.containsKey(hubId)

private class Lst(val id: String, val kind: String, val title: String, val body: String, val area: String, val price: Long?, val t: Long)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LField(value: String, hint: String, kb: KeyboardType = KeyboardType.Text, lines: Int = 1, onChange: (String) -> Unit) {
    val c = LocalWano.current; val br = remember { BringIntoViewRequester() }; val sc = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth().bringIntoViewRequester(br).onFocusEvent { if (it.isFocused) sc.launch { delay(350); br.bringIntoView() } }.clip(RoundedCornerShape(16.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(16.dp)).padding(16.dp, 14.dp)) {
        if (value.isEmpty()) Text(hint, style = t(15, 400, c.muted))
        BasicTextField(value, onChange, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(c.text), keyboardOptions = KeyboardOptions(keyboardType = kb), minLines = lines, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun ListingsHub(hub: Hub, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val view = LocalView.current; val scope = rememberCoroutineScope()
    val v = LV[hub.id] ?: return
    val accent = Color(hub.color or 0xFF000000L)
    var tab by remember { mutableIntStateOf(0) }; var filter by remember { mutableStateOf("") }   // "", offer, request
    var list by remember { mutableStateOf<List<Lst>?>(null) }; var failed by remember { mutableStateOf(false) }; var tick by remember { mutableIntStateOf(0) }
    val signed = !Auth.token.isNullOrBlank()
    LaunchedEffect(tick) { list = null; failed = false
        val b = Api.get("/v1/listings?hub=${hub.id}", 0)
        if (b == null) failed = true else list = try { val a = JSONObject(b).getJSONArray("listings"); (0 until a.length()).map { val o = a.getJSONObject(it); Lst(o.getString("id"), o.optString("kind"), o.optString("title"), o.optString("body"), o.optString("area"), if (o.isNull("price")) null else o.optLong("price"), o.optLong("t")) } } catch (e: Exception) { failed = true; null } }
    fun toast(m: String) = android.widget.Toast.makeText(ctx, m, android.widget.Toast.LENGTH_SHORT).show()
    // post form
    var pKind by remember { mutableStateOf("offer") }; var pTitle by remember { mutableStateOf("") }; var pBody by remember { mutableStateOf("") }
    var pArea by remember { mutableStateOf(ctx.getSharedPreferences("wano", 0).getString("village", "") ?: "") }; var pPrice by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    // reply
    var replyTo by remember { mutableStateOf<String?>(null) }; var rNote by remember { mutableStateOf("") }; var rContact by remember { mutableStateOf("") }
    val pic = remember(hub.id) { v.pic?.let { i -> try { ctx.assets.open("story/s%02d.webp".format(i)).use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 150.dp)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(14.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = .22f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(26, 700, c.text)) }
                    Row(Modifier.clip(RoundedCornerShape(26.dp)).background(accent.copy(alpha = .18f)).border(1.dp, accent.copy(alpha = .45f), RoundedCornerShape(26.dp)).padding(18.dp, 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("WANO", style = t(16, 700, c.text)); Box(Modifier.width(1.dp).height(18.dp).background(accent)); Text(hub.short, style = t(16, 700, accent))
                    }
                    Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = .22f)).clickable { Haptic.tick(ctx, view); ThemePref.set(ctx, !c.dark) }, contentAlignment = Alignment.Center) { Text(if (c.dark) "☀" else "☾", style = t(20, 700, c.text)) }
                }
            }
            item {
                Box(Modifier.padding(16.dp, 4.dp).fillMaxWidth().height(190.dp).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .95f), accent.copy(alpha = .35f), c.surface2)))) {
                    if (pic != null) Image(pic, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -.35f))
                    else Text(hub.short.take(1), style = t(130, 800, Color.White.copy(alpha = .16f)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .78f)))))
                    Column(Modifier.align(Alignment.BottomStart).padding(20.dp, 0.dp, 20.dp, 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(hub.name, style = t(26, 800, Color.White)); Text(v.intro, style = t(13, 400, Color.White.copy(alpha = .9f)), maxLines = 2)
                    }
                }
            }
            item {
                Row(Modifier.padding(16.dp, 14.dp, 16.dp, 6.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).padding(4.dp)) {
                    listOf("Browse", "Post").forEachIndexed { i, label ->
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if (tab == i) accent else Color.Transparent).clickable { Haptic.tick(ctx, view); tab = i }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Text(label, style = t(15, 700, if (tab == i) Color(0xFF1A0D08) else c.text)) }
                    }
                }
            }
            if (tab == 0) {
                item {
                    Row(Modifier.padding(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to "All", "offer" to v.offer, "request" to v.request).forEach { (k, l) ->
                            Text(l, style = t(13, 600, if (filter == k) Color(0xFF1A0D08) else c.text), modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (filter == k) accent else c.surface).border(1.dp, if (filter == k) accent else c.line, RoundedCornerShape(16.dp)).clickable { filter = k }.padding(14.dp, 8.dp))
                        }
                        Text("Refresh", style = t(13, 600, accent), modifier = Modifier.padding(start = 4.dp).clickable { tick++ }.padding(8.dp))
                    }
                }
                val l = list
                when {
                    l == null && !failed -> item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 64.dp) } }
                    l == null -> item { Text("No connection. Tap Refresh to try again.", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp)) }
                    else -> {
                        val shown = l.filter { filter.isEmpty() || it.kind == filter }
                        if (shown.isEmpty()) item { Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("Nothing here yet.", style = t(18, 800, c.text)); Text("Be the first: open Post and add yours.", style = t(14, 400, c.muted)) } }
                        items(shown, key = { it.id }) { x ->
                            Column(Modifier.padding(16.dp, 5.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (x.kind == "offer") v.offer else v.request, style = t(11, 700, accent), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .16f)).padding(9.dp, 3.dp))
                                    if (x.area.isNotBlank()) Text(x.area, style = t(12, 500, c.muted))
                                }
                                Text(x.title, style = t(17, 700, c.text))
                                if (x.body.isNotBlank()) Text(x.body, style = t(14, 400, c.text.copy(alpha = .85f)))
                                if (x.price != null) Text("UGX " + java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(x.price), style = t(15, 700, accent))
                                if (replyTo == x.id) {
                                    LField(rNote, "Your message", lines = 2) { rNote = it }
                                    LField(rContact, "Your phone number", KeyboardType.Phone) { rContact = it }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(if (busy) "Sending…" else "Send", style = t(14, 700, Color(0xFF1A0D08)), modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(accent).clickable(enabled = !busy) {
                                            if (rNote.isBlank() && rContact.isBlank()) { toast("Add a message or your number"); return@clickable }
                                            busy = true; scope.launch { val (st, _) = Api.call("POST", "/v1/listings/${x.id}/interest", JSONObject().put("note", rNote.trim()).put("contact", rContact.trim()), "int-" + x.id + "-" + System.currentTimeMillis()); busy = false
                                                if (st in 200..299) { toast("Sent. They will contact you."); replyTo = null; rNote = ""; rContact = "" } else if (st == 409) toast("You can't reply to this one") else if (st == 401) toast("Sign in from Profile first") else toast("Could not send. Try again.") } }.padding(20.dp, 11.dp))
                                        Text("Cancel", style = t(14, 600, c.muted), modifier = Modifier.clickable { replyTo = null }.padding(12.dp))
                                    }
                                } else Text("I'm interested", style = t(14, 700, accent), modifier = Modifier.clickable { Haptic.tick(ctx, view); if (signed) { replyTo = x.id } else toast("Sign in from Profile to reply") }.padding(vertical = 6.dp))
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(Modifier.padding(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!signed) Text("Sign in from Profile to post.", style = t(14, 600, accent))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("offer" to v.offer, "request" to v.request).forEach { (k, l) -> Text(l, style = t(14, 600, if (pKind == k) Color(0xFF1A0D08) else c.text), modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (pKind == k) accent else c.surface).border(1.dp, if (pKind == k) accent else c.line, RoundedCornerShape(16.dp)).clickable { pKind = k }.padding(18.dp, 10.dp)) }
                        }
                        LField(pTitle, if (pKind == "offer") v.offerHint else "What are you looking for?") { pTitle = it.take(80) }
                        LField(pBody, "Details (optional)", lines = 3) { pBody = it.take(500) }
                        LField(pArea, "Where? (village or area)") { pArea = it.take(60) }
                        if (v.priceOn) LField(pPrice, "Price in UGX (optional)", KeyboardType.Number) { pPrice = it.filter { ch -> ch.isDigit() }.take(9) }
                        Text(if (busy) "Posting…" else "Post", style = t(16, 700, Color(0xFF1A0D08)), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (signed) accent else c.muted.copy(alpha = .4f)).clickable(enabled = !busy) {
                            if (!signed) { toast("Sign in from Profile to post"); return@clickable }
                            if (pTitle.trim().length < 3) { toast("Add a title of at least 3 letters"); return@clickable }
                            busy = true; Haptic.tick(ctx, view)
                            scope.launch { val body = JSONObject().put("hub", hub.id).put("cat", "${hub.id}-C01").put("kind", pKind).put("title", pTitle.trim()).put("body", pBody.trim()).put("area", pArea.trim()); if (v.priceOn && pPrice.isNotBlank()) body.put("price", pPrice.toLong())
                                val (st, _) = Api.call("POST", "/v1/listings", body, "lst-" + System.currentTimeMillis()); busy = false
                                if (st in 200..299) { toast("Posted"); pTitle = ""; pBody = ""; pPrice = ""; tab = 0; tick++ } else if (st == 429) toast("Too many posts. Try again later.") else if (st == 401) toast("Sign in from Profile first") else toast("Could not post. Try again.") } }.padding(vertical = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
    BackHandler { onBack() }
}
