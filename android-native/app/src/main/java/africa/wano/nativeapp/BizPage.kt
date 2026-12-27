package africa.wano.nativeapp

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import org.json.JSONObject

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
    LaunchedEffect(seed.id) { if (Auth.token?.isNotEmpty() == true) { val (st, tx) = Api.call("GET", "/v1/businesses/mine"); if (st == 200) mine = try { val a = JSONObject(tx).getJSONArray("businesses"); (0 until a.length()).any { a.getJSONObject(it).optString("id") == seed.id } } catch (e: Exception) { false } } }
    if (managing) { HeroManage(seed.id, accent) { managing = false }; BackHandler { managing = false }; return }
    fun toast(m: String) = android.widget.Toast.makeText(ctx, m, android.widget.Toast.LENGTH_SHORT).show()
    fun go(i: Intent) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { toast("Nothing on this phone can do that") } }
    val heroUrls = try { JSONObject(b.raw).optJSONArray("hero")?.let { a -> (0 until a.length()).mapNotNull { Api.mediaUrl(a.optString(it)) } } } catch (e: Exception) { null } ?: emptyList()
    val pics = b.media.mapNotNull { Api.mediaUrl(it) }
    val top = if (heroUrls.isNotEmpty()) heroUrls else pics.take(5)   // until WANO approves hero pictures, the business's own pictures lead the page
    val digits = b.phone.filter { it.isDigit() }.let { if (it.startsWith("0")) "256" + it.drop(1) else it }
    val share = "${b.name}${if (b.where.isNotBlank()) ", " + b.where else ""} on WANO"

    if (viewer >= 0) PicViewer(pics, viewer) { viewer = -1 }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp)) {
            item { BizHeroPremium(b, top, accent, saved, onBack, { saved = Favs.toggle(ctx, b); Haptic.tick(ctx, view) }) }
            if (mine) item { Text("Manage pictures", style = t(13, 700, accent), modifier = Modifier.padding(20.dp, 12.dp, 20.dp, 0.dp).clickable { managing = true }) }
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    @Composable fun Act(label: String, primary: Boolean, on: Boolean, why: String, click: () -> Unit) {
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(if (primary && on) accent else c.surface).border(1.dp, if (primary && on) accent else c.line, RoundedCornerShape(20.dp))
                            .clickable { Haptic.tick(ctx, view); if (on) click() else toast(why) }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = t(14, 700, if (primary && on) c.bg else if (on) c.text else c.muted))
                        }
                    }
                    Act("Call", true, b.phone.isNotBlank(), "No phone number listed") { go(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + b.phone))) }
                    Act("Message", false, b.phone.isNotBlank(), "No phone number listed") { go(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=" + Uri.encode("Hello ${b.name}, I found you on WANO.")))) }
                    Act("Directions", false, b.lat != null && b.lng != null, "No location listed") { go(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${b.lat},${b.lng}?q=${b.lat},${b.lng}(" + Uri.encode(b.name) + ")"))) }
                    Act("Share", false, true, "") { go(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, share), null)) }
                }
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
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp).size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f)).clickable { onClose() }, contentAlignment = Alignment.Center) { Text("✕", style = t(18, 700, Color.White)) }
            Text("${st.currentPage + 1} / ${pics.size}", style = t(13, 600, Color.White.copy(alpha = .85f)), modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(18.dp))
        }
    }
}
