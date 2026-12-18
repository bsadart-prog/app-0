package africa.wano.nativeapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Things the header Menu, the search-bar tools and the update check open. Same words and groups as the web menu. */
private class MI(val t: String, val s: String, val r: String)
private const val GO = "../go/Go/"
private val MENU: List<Triple<String, Long, List<MI>>> = listOf(
    Triple("Around you", 0xFF2DD6C1, listOf(MI("Businesses near you", "Everyone nearby, by type", "@bf"), MI("Your area", "Widen your reach and see who covers you", "@area"), MI("Hub Stacks", "Every kind of business, in six hubs", "@hub"), MI("Quattro", "Faith, sports, state of affairs, news", "@qt"), MI("Favorites", "Businesses you saved", "#fav"))),
    Triple("Go", 0xFFFF7A59, listOf(MI("All Go services", "Every way to move, in one place", GO + "go-sheet.html"), MI("GoBoda", "A rider at your stage", GO + "go-sheet.html?m=boda"), MI("GoCab", "A car at your door", GO + "go-sheet.html?m=cab"), MI("GoHitch", "Seats on a road already going", GO + "go-sheet.html?m=hitch"), MI("GoBus", "Coaches across Uganda", GO + "089-search-routes.html"), MI("GoErrands", "A runner shops for you", GO + "029-list-shopping-input.html"), MI("GoRunners", "Abayiribi on your block", GO + "050-browse-runners-nearby.html"), MI("GoRelay", "Parcels, end to end", "../go/GoRelay/GC-001-landing.html"), MI("GoHeavy", "Pickups and vans", GO + "077-post-job.html"), MI("GoFreight", "Long haul, watched live", GO + "106-post-cargo.html"), MI("GoCharter", "A coaster for the day", GO + "120-browse-charters.html"), MI("GoWater", "Ferries to the islands", GO + "134-ferry-browse.html"), MI("GoMaterials", "Sand to steel, delivered", GO + "062-category-browse.html"), MI("Track Me", "Let people watch you arrive", GO + "146-trackme-setup.html"), MI("GoEmergency", "Tow, roadside fix, ambulance", "../go/GoEmergency/GE-003-goemergency-home.html"))),
    Triple("Your business", 0xFFC8A8FF, listOf(MI("List your business", "Be seen in your village. Rent only, no cut of your sales", "*List your business|Pick your type, add your place and photos, and your business gets its own cockpit. Rent only; WANO takes no cut of your sales."), MI("My cockpit", "Orders, jobs, staff and money in one place", GO + "016-operator-dashboard.html"), MI("Promote", "Be seen first in your hub", "*Promote|Promoted tiles appear first in the businesses feed and on the featured row. Pricing is set in your cockpit."), MI("WANO Target", "Reach the people you want, by place", "*WANO Target|Choose who you want to reach and where. Set up from Promote in your cockpit."))),
    Triple("Money and activity", 0xFFF3C969, listOf(MI("Activity", "Orders, bookings, replies", "#notes"), MI("Payments", "Mobile money and cash, receipts", "*Payments|Pay by mobile money or cash. Every payment keeps a receipt you can show."), MI("QR", "Show your QR to be found or to pay", "#qr"))),
    Triple("You", 0xFF8FB7FF, listOf(MI("Profile and settings", "Language, theme, notifications", "#profile"), MI("Language", "English, Luganda, Kiswahili", "#profile"), MI("Help and support", "Ask a person, read a guide", "*Help and support|Ask us anything about WANO. A person answers, in English or Luganda."), MI("About WANO", "Hyperlocal, rent only, no commission", "*About WANO|WANO is a place: your village, its businesses and the roads between them.")))
)
private val SHORT = setOf("Businesses near you", "Hub Stacks", "All Go services", "GoBoda", "GoCab", "GoEmergency", "List your business", "My cockpit", "Activity", "Profile and settings", "Help and support")

/** The header Menu: slides in from the left over a dim, shows the short list first, finds everything when you type. onRoute(route, title) gets the web route string. */
@Composable
fun MenuDrawer(village: String?, onClose: () -> Unit, onPerf: () -> Unit = {}, onRoute: (String, String) -> Unit) {
    val c = LocalWano.current
    var q by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) { shown = true }
    val p by animateFloatAsState(if (shown) 1f else 0f, tween(260), label = "menu")
    BackHandler { onClose() }
    val none = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f * p)).clickable(interactionSource = none, indication = null) { onClose() }) {
        Column(Modifier.fillMaxHeight().fillMaxWidth(.86f).graphicsLayer { translationX = -(1f - p) * size.width }.background(c.bg).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }.statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("Menu", style = t(22, 800, c.text))
                Text(village ?: "Your village", style = t(13, 500, c.muted))
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                    if (q.isEmpty()) Text("Search everything", style = t(15, 500, c.muted))
                    BasicTextField(q, { q = it }, singleLine = true, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(c.teal), modifier = Modifier.fillMaxWidth())
                }
            }
            val ql = q.trim().lowercase()
            val groups = MENU.map { g -> Triple(g.first, g.second, g.third.filter { if (ql.isEmpty()) it.t in SHORT else (it.t + " " + it.s).lowercase().contains(ql) }) }.filter { it.third.isNotEmpty() }
            LazyColumn(Modifier.fillMaxSize()) {
                if (ql == "speed") item(key = "perf") { Text("Run the 10-second speed check", style = t(15, 800, c.teal), modifier = Modifier.fillMaxWidth().clickable { onClose(); onPerf() }.padding(20.dp)) }
                if (groups.isEmpty()) item { Text("Nothing matches. Try another word.", style = t(14, 500, c.muted), modifier = Modifier.padding(20.dp)) }
                groups.forEach { g ->
                    item(key = "h" + g.first) { Text(g.first.uppercase(), style = t(12, 700, c.muted, 1.4), modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp)) }
                    items(g.third, key = { g.first + it.t }) { m ->
                        Row(Modifier.fillMaxWidth().clickable { if (m.r.startsWith("*")) info = m.r.drop(1).substringBefore("|") to m.r.substringAfter("|") else onRoute(m.r, m.t) }.padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(g.second).copy(alpha = .18f)), contentAlignment = Alignment.Center) { Text(m.t.take(1), style = t(16, 800, Color(g.second))) }
                            Column(Modifier.padding(start = 14.dp)) { Text(m.t, style = t(15, 700, c.text)); Text(m.s, style = t(12, 500, c.muted)) }
                        }
                    }
                }
            }
        }
    }
    info?.let { (ti, tx) -> AlertDialog(onDismissRequest = { info = null }, confirmButton = { TextButton({ info = null }) { Text("OK") } }, title = { Text(ti) }, text = { Text(tx) }) }
}

/** The person's WANO code. Same behaviour as the web sheet: a fresh code every 60 seconds, drawn on the phone (no outside QR service), never carries an amount. */
@Composable
fun QrScreen(onBack: () -> Unit) {
    val c = LocalWano.current
    var mode by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(60) }
    var payload by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val modes = listOf(Triple("Pay", "Pay at the till", "Show this at the shop's checkout. The shop scans it, then you approve the amount on your phone."), Triple("Collect an order", "Collect an order", "Show this at the shop when an order you placed is collected, by you or by your runner. The shop scans it and hands the goods over."))
    LaunchedEffect(mode) {
        while (true) {
            val key = if (mode == 0) "pay" else "pickup"
            // the code is minted and signed by the server for the signed-in person; it expires in 60 s and works once
            val (st, txt) = Api.call("POST", "/v1/qr/token", org.json.JSONObject().put("mode", key))
            val got = if (st == 200) try { org.json.JSONObject(txt).optString("payload") } catch (e: Exception) { "" } else ""
            err = if (got.isNotEmpty()) "" else if (st == 401 || Auth.token.isNullOrEmpty()) "Sign in to get your code." else "Could not reach WANO. Check your connection."
            payload = got
            if (got.isEmpty()) { left = 0; delay(5000); continue }
            left = 55; while (left > 0) { delay(1000); left-- }
        }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Back", style = t(15, 700, c.teal), modifier = Modifier.clickable { onBack() }.padding(vertical = 8.dp, horizontal = 4.dp)); Spacer(Modifier.weight(1f)) }
        Text("Your WANO code", style = t(22, 800, c.text), modifier = Modifier.padding(top = 4.dp))
        Text("One code covers everything waiting on you here: payments at a till and orders being collected.", style = t(13, 500, c.muted), modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).padding(4.dp)) {
            modes.forEachIndexed { i, m -> Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (mode == i) c.teal else Color.Transparent).clickable { mode = i }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text(m.first, style = t(14, 700, if (mode == i) Color(0xFF06110D) else c.text)) } }
        }
        Spacer(Modifier.height(20.dp))
        val qr = remember(payload) { if (payload.isEmpty()) null else try { QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0)) } catch (e: Exception) { null } }
        Box(Modifier.size(260.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(18.dp)) {
            if (qr != null) Canvas(Modifier.fillMaxSize()) {
                val n = qr.width; val cs = size.width / n
                for (y in 0 until n) for (x in 0 until n) if (qr.get(x, y)) drawRect(Color(0xFF0B1F18), Offset(x * cs, y * cs), Size(cs + .6f, cs + .6f))
            }
        }
        Text(if (err.isNotEmpty()) err else if (payload.isEmpty()) "Getting your code…" else "New code in ${left}s", style = t(13, 600, if (err.isNotEmpty()) Color(0xFFFF7A59) else c.muted), modifier = Modifier.padding(top = 14.dp))
        Text(modes[mode].second, style = t(17, 800, c.text), modifier = Modifier.padding(top = 18.dp))
        Text(modes[mode].third, style = t(13, 500, c.muted), modifier = Modifier.padding(top = 6.dp))
    }
}

/** Notifications: what the server holds for the signed-in person (GET /v1/notes). */
@Composable
fun NotesScreen(onBack: () -> Unit) {
    val c = LocalWano.current
    var rows by remember { mutableStateOf<List<Triple<String, String, Long>>?>(null) }
    var needSignIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val tok = Auth.token
        if (tok.isNullOrBlank()) { needSignIn = true; rows = emptyList(); return@LaunchedEffect }
        rows = withContext(Dispatchers.IO) {
            try {
                val cn = URL(Cfg.API + "/v1/notes").openConnection() as HttpURLConnection
                cn.connectTimeout = 5000; cn.readTimeout = 6000; cn.setRequestProperty("authorization", "Bearer $tok"); cn.setRequestProperty("accept", "application/json")
                if (cn.responseCode in 200..299) { val a = JSONObject(cn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("notes"); (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it).let { o -> Triple(o.optString("title"), o.optString("text"), o.optLong("t")) } } } else emptyList()
            } catch (e: Exception) { emptyList() }
        }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
        Text("Back", style = t(15, 700, c.teal), modifier = Modifier.clickable { onBack() }.padding(vertical = 14.dp))
        Text("Notifications", style = t(22, 800, c.text))
        Spacer(Modifier.height(12.dp))
        val r = rows
        when {
            r == null -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 60.dp) }
            needSignIn -> Text("Sign in from Profile to see what is waiting for you.", style = t(14, 500, c.muted))
            r.isEmpty() -> Text("Nothing yet. Orders, bookings and replies land here.", style = t(14, 500, c.muted))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(r) { n -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(16.dp)).padding(14.dp)) { Text(n.first, style = t(15, 700, c.text)); if (n.second.isNotBlank()) Text(n.second, style = t(13, 500, c.muted), modifier = Modifier.padding(top = 4.dp)) } }
            }
        }
    }
}

/** In-app update: the build publishes wano-native.json next to the APK; when its versionCode is newer than this install, offer it. */
object Update {
    const val JSON = "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/wano-native.json"
    const val APK = "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/wano-native.apk"
    suspend fun newer(ctx: Context): String? = withContext(Dispatchers.IO) {
        try {
            val cn = URL(JSON + "?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection; cn.connectTimeout = 5000; cn.readTimeout = 5000
            val j = JSONObject(cn.inputStream.bufferedReader().use { it.readText() })
            @Suppress("DEPRECATION") val mine = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
            if (j.optLong("versionCode") > mine) j.optString("versionName") else null
        } catch (e: Exception) { null }
    }
    fun open(ctx: Context) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APK)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { } }
}

@Composable
fun UpdateDialog(version: String, onLater: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(onDismissRequest = onLater, title = { Text("Update available") }, text = { Text("WANO $version is ready. It downloads, then Android asks you to install it over this one. Your sign-in and favorites stay.") },
        confirmButton = { TextButton({ Update.open(ctx); onLater() }) { Text("Update") } }, dismissButton = { TextButton(onLater) { Text("Later") } })
}

/** Asks the landing to scroll to a section (the menu's "@" routes). */
object NavBus { val scroll = androidx.compose.runtime.mutableStateOf<String?>(null) }
