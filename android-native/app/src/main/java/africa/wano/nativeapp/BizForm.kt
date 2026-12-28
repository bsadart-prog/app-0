package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BField(label: String, value: String, hint: String, kb: KeyboardType = KeyboardType.Text, lines: Int = 1, onChange: (String) -> Unit) {
    val c = LocalWano.current; val br = remember { BringIntoViewRequester() }; val sc = rememberCoroutineScope()
    Text(label, style = t(13, 700, c.muted), modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    Box(Modifier.fillMaxWidth().bringIntoViewRequester(br).onFocusEvent { if (it.isFocused) sc.launch { delay(350); br.bringIntoView() } }.clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(16.dp, 14.dp)) {
        if (value.isEmpty()) Text(hint, style = t(15, 400, c.muted))
        BasicTextField(value, onChange, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(c.text), keyboardOptions = KeyboardOptions(keyboardType = kb), minLines = lines, modifier = Modifier.fillMaxWidth())
    }
}

/** List a business: the owner fills this in and it goes to the server's real POST /v1/businesses. It shows in its category straight away, unverified until WANO checks it. */
@Composable
fun BizFormScreen(hubId: String, hubName: String, catId: String, catName: String, accent: Color, onDone: (Boolean) -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val view = LocalView.current; val scope = rememberCoroutineScope()
    val signed = !Auth.token.isNullOrBlank()
    var name by remember { mutableStateOf("") }; var about by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }
    var area by remember { mutableStateOf(ctx.getSharedPreferences("wano", 0).getString("village", "") ?: "") }
    var busy by remember { mutableStateOf(false) }
    fun toast(m: String) = android.widget.Toast.makeText(ctx, m, android.widget.Toast.LENGTH_LONG).show()
    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        Column(Modifier.fillMaxWidth().background(accent.copy(alpha = .16f)).statusBarsPadding().padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("‹", style = t(32, 600, c.text), modifier = Modifier.clickable { onDone(false) }.padding(horizontal = 12.dp))
                Column { Text("List your business", style = t(22, 800, c.text)); Text("$catName · $hubName", style = t(13, 500, c.muted)) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp, 6.dp, 20.dp, 24.dp)) {
            if (!signed) Text("Sign in from Profile first. Your business is tied to your account so only you can change it.", style = t(14, 600, accent), modifier = Modifier.padding(top = 12.dp))
            BField("Business name", name, "e.g. Kato Fresh Greens") { name = it.take(60) }
            BField("What you do", about, "A few lines customers will read", lines = 3) { about = it.take(600) }
            BField("Phone (customers call this)", phone, "07XX XXX XXX", KeyboardType.Phone) { phone = it.take(20) }
            BField("Village or area", area, "Where customers find you") { area = it.take(60) }
            BField("Opening hours", hours, "e.g. Mon to Sat, 8am to 7pm") { hours = it.take(120) }
            Text("Listed businesses show as unverified until a WANO ambassador checks them. You can add pictures from the business page afterwards.", style = t(12, 500, c.muted), modifier = Modifier.padding(top = 14.dp))
            Text(if (busy) "Listing…" else "List my business", style = t(16, 700, Color(0xFF06110D)), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (signed) accent else c.muted.copy(alpha = .4f)).clickable(enabled = !busy) {
                    if (!signed) { toast("Sign in from Profile first"); return@clickable }
                    if (name.trim().length < 2) { toast("Add the business name"); return@clickable }
                    val p = phone.replace(Regex("[\\s-]"), ""); if (p.isNotEmpty() && !Regex("^(\\+?256|0)7\\d{8}$").matches(p)) { toast("Phone should look like 0772123456"); return@clickable }
                    busy = true; Haptic.tick(ctx, view)
                    scope.launch {
                        val b = JSONObject().put("hub", hubId).put("cat", catId).put("name", name.trim()).put("about", about.trim()).put("area", area.trim()).put("village", area.trim()).put("hours", hours.trim()); if (p.isNotEmpty()) b.put("phone", p)
                        Locate.last(ctx)?.let { b.put("lat", it.latitude).put("lng", it.longitude) }
                        var (st, _) = Api.call("POST", "/v1/businesses", b, "biz-" + System.currentTimeMillis())
                        if (st == 422 || st == 400) { b.remove("lat"); b.remove("lng"); st = Api.call("POST", "/v1/businesses", b, "biz2-" + System.currentTimeMillis()).first }
                        busy = false
                        when { st in 200..299 -> { toast("Listed. It is live now."); onDone(true) }
                            st == 401 -> toast("Sign in from Profile first"); st == 429 -> toast("You can list 5 businesses a day. Try tomorrow.")
                            st == 409 -> toast("You already have 5 businesses listed."); else -> toast("Could not list it. Check the details and try again.") }
                    }
                }.padding(vertical = 16.dp))
        }
    }
    BackHandler { onDone(false) }
}
