package africa.wano.nativeapp

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class MyBiz(val id: String, val name: String)
private data class MyAd(val id: String, val placement: String, val status: String, val headline: String, val total: Int, val reasons: String)
private val TONES = listOf("mint" to 0xFF2DD6C1, "coral" to 0xFFFF7A59, "gold" to 0xFFF0C860, "sky" to 0xFF5FB0FF, "rose" to 0xFFFF7ACB, "violet" to 0xFF9A8CFF, "sand" to 0xFFD9C7A0)
private val PLACE = listOf("home" to "Main landing", "cat" to "Category page", "biz" to "Your own page", "target" to "Targeted")
private val PERIOD = listOf("week" to "1 week", "month" to "1 month", "quarter" to "3 months")
private val ERR = mapOf("forbidden" to "You are not allowed to advertise for this business.", "no_profile" to "This business has no profile yet.", "rate_limited" to "Too many tries. Wait a little and try again.", "over_limit" to "This is above the single Mobile Money limit. Choose a shorter period.", "bad_phone" to "Enter a valid MTN or Airtel number.", "not_payable" to "This ad cannot be paid for any more.", "bad_cells" to "Pick at least one village.", "bad_targets" to "Pick at least one village.", "bad_video" to "That video link is not valid.", "idempotency_key_required" to "Try again.")
private fun errOf(s: String): String = try { val e = JSONObject(s); ERR[e.optString("error")] ?: e.optString("msg").ifBlank { "Something went wrong (${e.optString("error")})." } } catch (x: Exception) { "Could not reach WANO. Check your connection." }
private fun ugx(n: Int) = "UGX " + java.text.NumberFormat.getIntegerInstance().format(n)

/** The business side of the billboard: choose where and how long, write the ad, see the price, send it for review, pay with Mobile Money. Everything is the live /v1/biz/.../ads API; nothing is simulated. */
@Composable
fun AdvertiseScreen(village: String?, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var signed by remember { mutableStateOf(!Auth.token.isNullOrEmpty()) }
    var loading by remember { mutableStateOf(true) }
    var biz by remember { mutableStateOf<List<MyBiz>>(emptyList()) }
    var sel by remember { mutableIntStateOf(0) }
    var ads by remember { mutableStateOf<List<MyAd>>(emptyList()) }
    var placement by remember { mutableStateOf("home") }
    var nation by remember { mutableStateOf(false) }
    var period by remember { mutableStateOf("week") }
    val picked = remember { mutableStateListOf<String>() }
    var head by remember { mutableStateOf("") }; var line by remember { mutableStateOf("") }; var cta by remember { mutableStateOf("") }
    var tone by remember { mutableStateOf("mint") }
    var quote by remember { mutableStateOf<JSONObject?>(null) }; var qErr by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var payId by remember { mutableStateOf<String?>(null) }; var phone by remember { mutableStateOf("") }

    // villages offered: where the person is, then the nearest ones from the locality data
    val here = village?.let { Api.slug(it) }.orEmpty()
    val choices = remember(village, Locate.near.value) { (listOfNotNull(village) + Locate.near.value.map { it.n }).distinct().take(15).map { it to Api.slug(it) }.filter { it.second.isNotEmpty() } }
    LaunchedEffect(here) { if (picked.isEmpty() && here.isNotEmpty()) picked.add(here) }

    fun loadAds() = scope.launch {
        val id = biz.getOrNull(sel)?.id ?: return@launch
        val (st, tx) = Api.call("GET", "/v1/biz/$id/ads")
        if (st == 200) ads = try { val a = JSONObject(tx).getJSONArray("ads"); (0 until a.length()).map { i -> val o = a.getJSONObject(i); MyAd(o.optString("id"), o.optString("placement"), o.optString("status"), o.optJSONObject("creative")?.optString("headline").orEmpty(), o.optJSONObject("price")?.optInt("total") ?: 0, (o.optJSONObject("mod")?.optJSONArray("reasons")?.let { r -> (0 until r.length()).joinToString(" ") { r.getJSONObject(it).optString("msg") } }).orEmpty()) }.sortedByDescending { it.id } } catch (e: Exception) { ads }
    }
    LaunchedEffect(signed) {
        if (!signed) { loading = false; return@LaunchedEffect }
        loading = true
        val (st, tx) = Api.call("GET", "/v1/businesses/mine")
        if (st == 401) { signed = false; Auth.signOut(ctx) }
        biz = if (st == 200) try { val a = JSONObject(tx).getJSONArray("businesses"); (0 until a.length()).map { MyBiz(a.getJSONObject(it).optString("id"), a.getJSONObject(it).optString("name")) } } catch (e: Exception) { emptyList() } else emptyList()
        loading = false
    }
    LaunchedEffect(biz, sel) { if (biz.isNotEmpty()) loadAds() }

    fun body(): JSONObject {
        val o = JSONObject().put("placement", placement).put("period", period)
        if (placement == "target") o.put("targets", JSONArray(picked.map { JSONObject().put("kind", "cell").put("value", it) }))
        else if (placement != "biz") { o.put("scope", if (nation) "nation" else "local"); if (!nation) o.put("cells", JSONArray(picked.toList())) }
        return o
    }
    val needsVillages = placement == "target" || (placement != "biz" && !nation)
    // the price follows every choice
    LaunchedEffect(biz, sel, placement, nation, period, picked.toList()) {
        val id = biz.getOrNull(sel)?.id ?: return@LaunchedEffect
        if (needsVillages && picked.isEmpty()) { quote = null; qErr = "Pick at least one village."; return@LaunchedEffect }
        delay(250)
        val (st, tx) = Api.call("POST", "/v1/biz/$id/ads/quote", body())
        if (st == 200) { quote = try { JSONObject(tx) } catch (e: Exception) { null }; qErr = "" } else { quote = null; qErr = errOf(tx) }
    }

    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text("Back", style = t(15, 700, c.teal), modifier = Modifier.clickable { onBack() }.padding(vertical = 8.dp, horizontal = 4.dp)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Advertise on WANO", style = t(24, 800, c.text))
            Text("Your ad goes on the billboard people see first. Pay for the days you choose; no cut of your sales.", style = t(13, 500, c.muted), modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
            if (!signed) {
                Text("Sign in to advertise. Your business and your payments stay tied to your account.", style = t(14, 500, c.text))
                Spacer(Modifier.height(14.dp)); Btn("Sign in with Google", c.teal, c.bg, busy) { busy = true; scope.launch { val r = Auth.signIn(ctx as Activity); busy = false; msg = r ?: ""; signed = !Auth.token.isNullOrEmpty() } }
                if (msg.isNotEmpty()) Text(msg, style = t(13, 600, Color(0xFFFF7A59)), modifier = Modifier.padding(top = 10.dp))
            } else if (loading) Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 72.dp) }
            else if (biz.isEmpty()) {
                Text("You have no business on WANO yet.", style = t(16, 700, c.text))
                Text("An ad belongs to a business, so register yours on WANO first. Once it exists on your account it appears here.", style = t(13, 500, c.muted), modifier = Modifier.padding(top = 6.dp))
            } else {
                if (biz.size > 1) { Lbl("Business"); Chips(biz.mapIndexed { i, b -> i.toString() to b.name }, sel.toString()) { sel = it.toInt(); payId = null; key = java.util.UUID.randomUUID().toString() } }
                else Text(biz[0].name, style = t(16, 800, c.teal), modifier = Modifier.padding(bottom = 4.dp))
                Lbl("Where it shows"); Chips(PLACE, placement) { placement = it }
                Text(when (placement) { "home" -> "The carousel on the main landing page."; "cat" -> "The carousel on your category's page."; "biz" -> "The billboard on your own business page."; else -> "Shown only to people in the villages you pick (UGX 1,000 per village per week)." }, style = t(12, 500, c.muted), modifier = Modifier.padding(top = 6.dp))
                if (placement == "home" || placement == "cat") { Lbl("Reach"); Chips(listOf("local" to "Chosen villages", "nation" to "All of Uganda"), if (nation) "nation" else "local") { nation = it == "nation" } }
                if (needsVillages) { Lbl("Villages (up to 20)"); if (choices.isEmpty()) Text("Allow location so WANO can offer your nearest villages.", style = t(12, 500, c.muted)) else Wrap(choices.map { it.second to it.first }, picked) }
                Lbl("How long"); Chips(PERIOD, period) { period = it }
                Lbl("Your ad"); Field(head, "Headline (what people read first)", 70) { head = it }; Spacer(Modifier.height(8.dp)); Field(line, "One line of detail", 140) { line = it }; Spacer(Modifier.height(8.dp)); Field(cta, "Button words, e.g. Order now", 24) { cta = it }
                Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { TONES.forEach { (k, col) -> Box(Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(col)).border(if (tone == k) 3.dp else 0.dp, c.text, androidx.compose.foundation.shape.CircleShape).clickable { tone = k }) } }
                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(14.dp)) {
                    val q = quote?.optJSONObject("quote")
                    if (q == null) Text(qErr.ifEmpty { "Working out the price…" }, style = t(13, 600, c.muted))
                    else {
                        val ls = q.optJSONArray("lines") ?: JSONArray()
                        for (i in 0 until ls.length()) { val l = ls.getJSONObject(i); Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text(l.optString("k") + "  " + l.optString("n"), style = t(12, 500, c.muted), modifier = Modifier.weight(1f)); Text(ugx(l.optInt("amt")), style = t(12, 600, c.text)) } }
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Total", style = t(15, 800, c.text), modifier = Modifier.weight(1f)); Text(ugx(q.optInt("total")), style = t(18, 800, c.teal)) }
                        if (quote?.optBoolean("overLimit") == true) Text("Above the single Mobile Money limit. Choose a shorter period.", style = t(12, 600, Color(0xFFFF7A59)), modifier = Modifier.padding(top = 6.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                val ready = head.trim().length >= 2 && quote?.optJSONObject("quote") != null && quote?.optBoolean("overLimit") != true
                Btn("Send for review", if (ready) c.teal else c.surface2, if (ready) c.bg else c.muted, busy) {
                    if (!ready) { msg = if (head.trim().length < 2) "Write a headline first." else "Fix the price first."; return@Btn }
                    busy = true; msg = ""
                    scope.launch {
                        val id = biz[sel].id
                        val o = body().put("creative", JSONObject().put("headline", head.trim()).put("line", line.trim()).put("cta", cta.trim()).put("tone", tone))
                        val (st, tx) = Api.call("POST", "/v1/biz/$id/ads", o, key)
                        if (st in 200..201) {
                            val a = JSONObject(tx); key = java.util.UUID.randomUUID().toString()
                            when (a.optString("status")) {
                                "awaiting_payment" -> { payId = a.optString("id"); msg = "Approved. Pay with Mobile Money to put it live." }
                                "in_review" -> msg = "Sent. WANO is checking it; you will be told when it is approved and can be paid."
                                else -> msg = "Not accepted: " + (a.optJSONObject("mod")?.optJSONArray("reasons")?.let { r -> (0 until r.length()).joinToString(" ") { r.getJSONObject(it).optString("msg") } } ?: "")
                            }
                            loadAds()
                        } else msg = errOf(tx)
                        busy = false
                    }
                }
                if (payId != null) {
                    Spacer(Modifier.height(14.dp)); Lbl("Mobile Money number"); Field(phone, "07XXXXXXXX", 14) { phone = it.filter { ch -> ch.isDigit() || ch == '+' } }
                    Spacer(Modifier.height(10.dp))
                    Btn("Pay now", c.teal, c.bg, busy) {
                        busy = true; msg = ""
                        scope.launch {
                            val (st, tx) = Api.call("POST", "/v1/ads/$payId/pay", JSONObject().put("phone", phone), java.util.UUID.randomUUID().toString())
                            msg = if (st in 200..201) "Check your phone and approve the payment. Your ad goes live once it is received." else errOf(tx)
                            if (st in 200..201) payId = null
                            busy = false; loadAds()
                        }
                    }
                }
                if (msg.isNotEmpty()) Text(msg, style = t(13, 600, c.text), modifier = Modifier.padding(top = 12.dp))
                if (ads.isNotEmpty()) {
                    Lbl("Your ads")
                    ads.take(12).forEach { a ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).padding(12.dp)) {
                            Row { Text(a.headline.ifBlank { "(video)" }, style = t(14, 700, c.text), modifier = Modifier.weight(1f)); Text(a.status.replace('_', ' '), style = t(12, 700, if (a.status == "active") c.teal else c.muted)) }
                            Text((PLACE.firstOrNull { it.first == a.placement }?.second ?: a.placement) + "  ·  " + ugx(a.total), style = t(12, 500, c.muted), modifier = Modifier.padding(top = 2.dp))
                            if (a.status == "rejected" && a.reasons.isNotBlank()) Text(a.reasons, style = t(12, 500, Color(0xFFFF7A59)), modifier = Modifier.padding(top = 4.dp))
                            if (a.status == "awaiting_payment") Text("Pay now", style = t(13, 700, c.teal), modifier = Modifier.padding(top = 6.dp).clickable { payId = a.id; msg = "Enter your Mobile Money number above." })
                            if (a.status == "awaiting_payment" || a.status == "in_review") Text("Withdraw", style = t(12, 600, c.muted), modifier = Modifier.padding(top = 6.dp).clickable { scope.launch { Api.call("POST", "/v1/ads/${a.id}/withdraw", JSONObject()); loadAds() } })
                        }
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable private fun Lbl(s: String) { val c = LocalWano.current; Text(s.uppercase(), style = t(11, 700, c.muted, 1.0), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)) }

@Composable private fun Btn(label: String, bg: Color, fg: Color, busy: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).clickable(enabled = !busy) { onClick() }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) { Text(if (busy) "Please wait…" else label, style = t(15, 800, fg)) }
}

@Composable private fun Chips(items: List<Pair<String, String>>, sel: String, on: (String) -> Unit) {
    val c = LocalWano.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (k, l) -> Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (k == sel) c.teal else c.surface).clickable { on(k) }.padding(horizontal = 14.dp, vertical = 9.dp)) { Text(l, style = t(13, 700, if (k == sel) c.bg else c.text)) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Wrap(items: List<Pair<String, String>>, picked: androidx.compose.runtime.snapshots.SnapshotStateList<String>) {
    val c = LocalWano.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (k, l) -> val on = k in picked; Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) c.teal else c.surface).clickable { if (on) picked.remove(k) else if (picked.size < 20) picked.add(k) }.padding(horizontal = 14.dp, vertical = 9.dp)) { Text(l, style = t(13, 700, if (on) c.bg else c.text)) } }
    }
}

@Composable private fun Field(v: String, hint: String, max: Int, on: (String) -> Unit) {
    val c = LocalWano.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        if (v.isEmpty()) Text(hint, style = t(14, 500, c.muted))
        BasicTextField(v, { if (it.length <= max) on(it) }, textStyle = t(14, 600, c.text), cursorBrush = SolidColor(c.teal), modifier = Modifier.fillMaxWidth())
    }
}
