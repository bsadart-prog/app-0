package africa.wano.nativeapp

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** what this kind of business lives on: Order, Book or Shop */
internal fun bizVerb(text: String): String { val k = text.lowercase(); return when {
    Regex("restaurant|cafe|caf\u00e9|kitchen|bakery|pizza|grill|eatery|juice|food|catering|meal").containsMatchIn(k) -> "order"
    Regex("salon|barber|clinic|doctor|dental|mechanic|garage|repair|hotel|lodge|spa|gym|school|lawyer|studio|guest|hire|rental").containsMatchIn(k) -> "book"
    else -> "buy" } }
internal fun bizVerbLabel(v: String) = when (v) { "order" -> "Order"; "book" -> "Book"; else -> "Shop" }

/** a thin border with a bright spot that keeps travelling round it */
@Composable
internal fun Modifier.glimmer(radius: androidx.compose.ui.unit.Dp, base: Color): Modifier {
    val a = androidx.compose.animation.core.rememberInfiniteTransition(label = "gl").animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2800, easing = androidx.compose.animation.core.LinearEasing)), label = "gla")
    return this.drawWithContent {
        drawContent()
        val r = radius.toPx(); val sw = 2.2.dp.toPx()
        val ring = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, androidx.compose.ui.geometry.CornerRadius(r)))
            addRoundRect(androidx.compose.ui.geometry.RoundRect(sw, sw, size.width - sw, size.height - sw, androidx.compose.ui.geometry.CornerRadius(maxOf(r - sw, 0f))))
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd }
        drawPath(ring, base.copy(alpha = .55f))
        clipPath(ring) {
            rotate(a.value, androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)) {
                val big = maxOf(size.width, size.height) * 1.6f; val c0 = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                drawRect(Brush.sweepGradient(listOf(Color.Transparent, Color.Transparent, Color.White.copy(alpha = .95f), Color.Transparent, Color.Transparent), c0), androidx.compose.ui.geometry.Offset(c0.x - big, c0.y - big), androidx.compose.ui.geometry.Size(big * 2f, big * 2f))
            }
        }
    }
}

/* A business's own page, native: a premium picture hero, the actions, the tour, what it does and where it is.
 * Not on this page because the server holds no such data yet: a product list and video (business records carry
 * name, about, hours, services, logo, pictures, hero and phone only). Nothing is faked in their place. */
@Composable
fun BizScreen(seed: Biz, accent: Color, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val view = LocalView.current
    var b by remember { mutableStateOf(seed) }
    var saved by remember { mutableStateOf(Favs.has(ctx, seed.id)) }
    LaunchedEffect(seed.id) { Api.get("/v1/businesses/${seed.id}", 30_000)?.let { try { b = parseBiz(JSONObject(it)) } catch (e: Exception) { } } }
    var mine by remember { mutableStateOf(false) }; var managing by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf(-1) }
    var wa by remember { mutableStateOf<WaReq?>(null) }; var msgPick by remember { mutableStateOf(false) }; var callPick by remember { mutableStateOf(false) }
    val lz = androidx.compose.foundation.lazy.rememberLazyListState(); val scope = rememberCoroutineScope()
    LaunchedEffect(seed.id) { if (Auth.token?.isNotEmpty() == true) { val (st, tx) = Api.call("GET", "/v1/businesses/mine"); if (st == 200) mine = try { val a = JSONObject(tx).getJSONArray("businesses"); (0 until a.length()).any { a.getJSONObject(it).optString("id") == seed.id } } catch (e: Exception) { false } } }
    if (managing) { HeroManage(seed.id, accent) { managing = false }; BackHandler { managing = false }; return }
    fun toast(m: String) = android.widget.Toast.makeText(ctx, m, android.widget.Toast.LENGTH_SHORT).show()
    fun go(i: Intent) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { toast("Nothing on this phone can do that") } }
    val heroUrls = try { JSONObject(b.raw).optJSONArray("hero")?.let { a -> (0 until a.length()).mapNotNull { Api.mediaUrl(a.optString(it)) } } } catch (e: Exception) { null } ?: emptyList()
    val pics = b.media.mapNotNull { Api.mediaUrl(it) }
    val top = if (heroUrls.isNotEmpty()) heroUrls else pics.take(5)   // until WANO approves hero pictures, the business's own pictures lead the page
    val digits = b.phone.filter { it.isDigit() }.let { if (it.startsWith("0")) "256" + it.drop(1) else it }
    val share = "${b.name}${if (b.where.isNotBlank()) ", " + b.where else ""} on WANO"

    val kind = (b.name + " " + b.about + " " + b.services.joinToString(" ")).lowercase()
    val heroVerb = bizVerb(kind); val heroLabel = bizVerbLabel(heroVerb)
    if (viewer >= 0) PicViewer(pics, viewer) { viewer = -1 }
    wa?.let { r -> WaSheet(r, { wa = null }, { _, _ -> wa = null }) }
    if (callPick) Dialog(onDismissRequest = { callPick = false }) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Call ${b.name}", style = t(18, 800, c.text), modifier = Modifier.weight(1f)); VistaClose({ callPick = false }) }
            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).background(accent).clickable { callPick = false; go(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + b.phone))) }, contentAlignment = Alignment.Center) { Text("Phone call", style = t(16, 800, Color.White)) }
            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).background(Color(0xFF25D366)).clickable { callPick = false; go(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))) }, contentAlignment = Alignment.Center) { Text("On WhatsApp", style = t(16, 800, Color.White)) }
        }
    }
    if (msgPick) Dialog(onDismissRequest = { msgPick = false }) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Message ${b.name}", style = t(18, 800, c.text), modifier = Modifier.weight(1f)); VistaClose({ msgPick = false }) }
            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).background(accent).clickable { msgPick = false; wa = WaReq("msg", b.name, b.cat) }, contentAlignment = Alignment.Center) { Text("In WANO", style = t(16, 800, Color.White)) }
            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).border(1.5.dp, accent, RoundedCornerShape(27.dp)).clickable { msgPick = false; if (digits.isNotBlank()) go(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=" + Uri.encode("Hello ${b.name}, I found you on WANO.")))) else toast("This business has not listed a WhatsApp number") }, contentAlignment = Alignment.Center) { Text("On WhatsApp", style = t(16, 800, accent)) }
        }
    }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(Modifier.fillMaxSize(), state = lz, contentPadding = PaddingValues(bottom = 140.dp)) {
            item { BizHeroPremium(b, top, accent, saved, onBack, { saved = Favs.toggle(ctx, b); Haptic.tick(ctx, view) }) }
            if (mine) item { Text("Manage pictures", style = t(13, 700, accent), modifier = Modifier.padding(20.dp, 12.dp, 20.dp, 0.dp).clickable { managing = true }) }
            item {
                Column(Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // the two big buttons: Explore, and the one this kind of business lives on (Shop, Order or Book)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(27.dp)).glimmer(27.dp, accent).clickable { Haptic.tick(ctx, view); scope.launch { lz.animateScrollBy(if (pics.isNotEmpty()) 700f else 420f) } }, contentAlignment = Alignment.Center) { Text("Explore", style = t(16, 800, accent)) }
                        Box(Modifier.weight(1.4f).height(54.dp).clip(RoundedCornerShape(27.dp)).background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = .78f)))).clickable { Haptic.tick(ctx, view); wa = WaReq(heroVerb, b.name, b.cat) }, contentAlignment = Alignment.Center) { Text(heroLabel, style = t(17, 800, Color.White)) }
                    }
                    // the essentials, always visible, always doing something
                    @Composable fun Tool(glyphs: List<String>, label: String, click: () -> Unit) {
                        var gi by remember { mutableIntStateOf(0) }
                        if (glyphs.size > 1) LaunchedEffect(glyphs) { while (true) { delay(1700); gi = (gi + 1) % glyphs.size } }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(18.dp)).clickable { Haptic.tick(ctx, view); click() }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background((if (glyphs[gi] == "wa") Color(0xFF25D366) else accent).copy(alpha = if (glyphs[gi] == "wa") .95f else .18f)).border(1.dp, (if (glyphs[gi] == "wa") Color(0xFF25D366) else accent).copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) {
                                Crossfade(gi, animationSpec = tween(450), label = "tg") { k -> Text(if (glyphs[k] == "wa") "\u260E" else glyphs[k], style = t(18, 700, if (glyphs[k] == "wa") Color.White else accent)) }
                            }
                            Text(if (glyphs.size > 1 && glyphs[gi] == "wa") "WhatsApp" else label, style = t(12, 700, c.text), maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tool(if (b.phone.isNotBlank()) listOf("\u260E", "wa") else listOf("\u260E"), "Call") { if (b.phone.isNotBlank()) callPick = true else wa = WaReq("call", b.name, b.cat) }
                        Tool(listOf("\u2709", "wa"), "Message") { msgPick = true }
                        Tool(listOf("\u27A4"), "Take me there") { if (b.lat != null && b.lng != null) go(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${b.lat},${b.lng}?q=${b.lat},${b.lng}(" + Uri.encode(b.name) + ")"))) else go(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(b.name + " " + b.where)))) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tool(listOf(if (saved) "\u2665" else "\u2661"), if (saved) "Saved" else "Save") { saved = Favs.toggle(ctx, b) }
                        Tool(listOf("\u2197"), "Share") { go(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, share), null)) }
                        Tool(listOf("\u2691"), "Report") { wa = WaReq("flag", b.name, b.cat) }
                    }
                }
            }
            val socials = remember(b.raw) { try { val so = JSONObject(b.raw).optJSONObject("socials"); listOf("instagram" to "Instagram", "facebook" to "Facebook", "tiktok" to "TikTok", "website" to "Website").mapNotNull { (k2, nm) -> so?.optString(k2, "")?.trim()?.takeIf { it.isNotEmpty() }?.let { v -> nm to socialUrl(k2, v) } } } catch (e: Exception) { emptyList() } }
            if (socials.isNotEmpty()) {
                item { Text("Find them on", style = t(16, 700, c.text), modifier = Modifier.padding(20.dp, 18.dp, 20.dp, 8.dp)) }
                item { LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(socials) { (nm, u) -> Text(nm, style = t(13, 700, c.text), modifier = Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, accent.copy(alpha = .6f), RoundedCornerShape(18.dp)).clickable { go(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }.padding(16.dp, 10.dp)) } } }
            }
            if (pics.isNotEmpty()) {
                item { Text("Take a look", style = t(16, 700, c.text), modifier = Modifier.padding(20.dp, 18.dp, 20.dp, 8.dp)) }
                item { LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(pics) { i, u -> AsyncImage(u, null, Modifier.height(190.dp).width(if (i == 0) 280.dp else 170.dp).clip(RoundedCornerShape(22.dp)).clickable { viewer = i }, contentScale = ContentScale.Crop) } } }
            }
            if (b.about.isNotBlank()) { item { Text("About", style = t(16, 700, c.text), modifier = Modifier.padding(20.dp, 22.dp, 20.dp, 6.dp)) }; item { Text(b.about, style = t(15, 400, c.text), modifier = Modifier.padding(horizontal = 20.dp)) } }
            if (b.hours.isNotBlank()) { item { Text("Hours", style = t(16, 700, c.text), modifier = Modifier.padding(20.dp, 22.dp, 20.dp, 6.dp)) }; item { Text(b.hours, style = t(15, 500, c.muted), modifier = Modifier.padding(horizontal = 20.dp)) } }
            if (b.services.isNotEmpty()) {
                item { Text("What they do", style = t(16, 700, c.text), modifier = Modifier.padding(20.dp, 22.dp, 20.dp, 8.dp)) }
                item { LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { itemsIndexed(b.services) { _, s -> Text(s, style = t(14, 600, c.text), modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = .16f)).border(1.dp, accent.copy(alpha = .4f), RoundedCornerShape(16.dp)).padding(14.dp, 9.dp)) } } }
            }
            if (b.where.isNotBlank()) {
                item { Text("Find them", style = t(16, 700, c.text), modifier = Modifier.padding(20.dp, 22.dp, 20.dp, 8.dp)) }
                item {
                    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(b.where, style = t(15, 600, c.text))
                        if (b.lat != null && b.lng != null) Text("Open in Maps", style = t(14, 700, accent), modifier = Modifier.clickable { Haptic.tick(ctx, view); go(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${b.lat},${b.lng}?q=${b.lat},${b.lng}(" + Uri.encode(b.name) + ")"))) })
                    }
                }
            }
        }
    }
    BackHandler { onBack() }
}

@Composable
private fun BizHeroPremium(b: Biz, urls: List<String>, accent: Color, saved: Boolean, onBack: () -> Unit, onSave: () -> Unit) {
    val c = LocalWano.current; var i by remember(urls) { mutableStateOf(0) }
    LaunchedEffect(urls) { while (urls.size > 1) { delay(4500); i = (i + 1) % urls.size } }
    val logo = Api.mediaUrl(b.logo)
    Box(Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(0.dp, 0.dp, 34.dp, 34.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .9f), c.surface2)))) {
        if (urls.isEmpty()) Text(b.name.take(1).uppercase(), style = t(110, 800, Color.White.copy(alpha = .35f)), modifier = Modifier.align(Alignment.Center))
        else Crossfade(i, animationSpec = tween(900), label = "bizhero") { k -> AsyncImage(urls[k.coerceIn(0, urls.lastIndex)], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .38f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = .78f)))))
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(14.dp, 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = .38f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(26, 700, Color.White)) }
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = .38f)).clickable { onSave() }, contentAlignment = Alignment.Center) { Text(if (saved) "♥" else "♡", style = t(22, 700, if (saved) Color(0xFFFF5A6E) else Color.White)) }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp, 0.dp, 20.dp, 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (logo != null) AsyncImage(logo, null, Modifier.size(54.dp).clip(CircleShape).border(2.dp, Color.White.copy(alpha = .85f), CircleShape), contentScale = ContentScale.Crop)
                Text(b.name, style = t(28, 800, Color.White), maxLines = 2)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (b.where.isNotBlank()) Text(b.where, style = t(14, 500, Color.White.copy(alpha = .9f)))
                if (b.verified) Text("Verified", style = t(12, 700, Color.White), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .9f)).padding(9.dp, 3.dp))
            }
            if (urls.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 4.dp)) {
                for (k in urls.indices) Box(Modifier.size(if (k == i) 18.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (k == i) .95f else .5f)))
            }
        }
    }
}

@Composable
private fun PicViewer(pics: List<String>, start: Int, onClose: () -> Unit) {
    val st = rememberPagerState(initialPage = start.coerceIn(0, (pics.size - 1).coerceAtLeast(0))) { pics.size }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(st, Modifier.fillMaxSize()) { p -> AsyncImage(pics[p], null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            VistaClose({ onClose() }, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 16.dp))
            Text("${st.currentPage + 1} / ${pics.size}", style = t(13, 600, Color.White.copy(alpha = .85f)), modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(18.dp))
        }
    }
}

internal fun socialUrl(kind: String, v: String): String {
    if (v.startsWith("http://") || v.startsWith("https://")) return v
    val h = v.trim().trimStart('@')
    return when (kind) { "instagram" -> "https://instagram.com/$h"; "facebook" -> "https://facebook.com/$h"; "tiktok" -> "https://tiktok.com/@$h"; else -> "https://" + h }
}
