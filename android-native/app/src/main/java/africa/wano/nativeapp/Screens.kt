package africa.wano.nativeapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.json.JSONObject

/* Real businesses, real data: hub -> category -> business, all from the live API. Nothing here is a sample. */
class Biz(val raw: String, val id: String, val hub: String, val cat: String, val name: String, val about: String, val area: String, val village: String, val district: String,
          val hours: String, val logo: String, val lat: Double?, val lng: Double?, val media: List<String>, val services: List<String>, val verified: Boolean, val phone: String) {
    val where get() = listOf(village, district).filter { it.isNotBlank() }.joinToString(", ").ifBlank { area }
}

fun parseBiz(o: JSONObject): Biz {
    fun list(k: String): List<String> { val a = o.optJSONArray(k) ?: return emptyList(); return (0 until a.length()).mapNotNull { i -> a.opt(i)?.let { v -> if (v is JSONObject) v.optString("name").ifBlank { v.optString("title") } else v.toString() } }.filter { it.isNotBlank() } }
    return Biz(o.toString(), o.optString("id"), o.optString("hub"), o.optString("cat"), o.optString("name"), o.optString("about"), o.optString("area"), o.optString("village"), o.optString("district"),
        o.optString("hours"), o.optString("logo"), if (o.isNull("lat")) null else o.optDouble("lat"), if (o.isNull("lng")) null else o.optDouble("lng"), list("media"), list("services"), o.optBoolean("verified"), o.optString("phone"))
}

sealed class Dest {
    class DHub(val hub: Hub, val cat: String = "") : Dest()
    class DCat(val hub: Hub, val catId: String, val name: String) : Dest()
    class DBiz(val biz: Biz) : Dest()
    object DFavs : Dest()
}

/** Turns a hub link from the web build ("../hub-faith/#/H13-C03") into a native destination, or null when it is not a hub page. */
fun destFor(url: String, label: String, hubs: List<Hub>): Dest? {
    val m = Regex("hub-([a-z0-9-]+)/(?:index\\.html)?(?:#/(H\\d+-(?:C\\d+|001)))?$").find(url) ?: return null
    val hub = hubs.firstOrNull { it.slug == m.groupValues[1] } ?: return null
    if (!nativeHubLanding(hub.id) && !nativeListingHub(hub.id)) return null   // only the twelve business hubs are native so far; the rest keep their own screens
    val cat = m.groupValues[2].takeIf { it.contains("-C") } ?: ""
    return if (cat.isNotBlank()) Dest.DCat(hub, cat, label) else Dest.DHub(hub)
}

object Favs {
    private fun sp(c: Context) = c.getSharedPreferences("wano", Context.MODE_PRIVATE)
    fun all(c: Context): List<Biz> = (sp(c).getStringSet("fav.ids", emptySet()) ?: emptySet()).mapNotNull { id -> sp(c).getString("fav.$id", null)?.let { try { parseBiz(JSONObject(it)) } catch (e: Exception) { null } } }
    fun has(c: Context, id: String) = (sp(c).getStringSet("fav.ids", emptySet()) ?: emptySet()).contains(id)
    fun toggle(c: Context, b: Biz): Boolean {
        val ids = HashSet(sp(c).getStringSet("fav.ids", emptySet()) ?: emptySet())
        val on = if (ids.contains(b.id)) { ids.remove(b.id); false } else { ids.add(b.id); true }
        sp(c).edit().putStringSet("fav.ids", ids).apply { if (on) putString("fav.${b.id}", b.raw) else remove("fav.${b.id}") }.apply(); return on
    }
}

internal suspend fun loadList(hub: String, cat: String): List<Biz>? {
    val body = Api.get("/v1/businesses?hub=" + hub + (if (cat.isBlank()) "" else "&cat=$cat"), 30_000) ?: return null
    return try { val a = JSONObject(body).optJSONArray("businesses"); if (a == null) emptyList() else (0 until a.length()).map { parseBiz(a.getJSONObject(it)) } } catch (e: Exception) { null }
}

@Composable
private fun Top(title: String, sub: String?, accent: Color, onBack: () -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().background(accent.copy(alpha = .16f)).statusBarsPadding().padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", style = t(32, 600, c.text), modifier = Modifier.clickable { onBack() }.padding(horizontal = 12.dp))
            Column(Modifier.weight(1f)) { Text(title, style = t(22, 800, c.text), maxLines = 2, overflow = TextOverflow.Ellipsis); if (!sub.isNullOrBlank()) Text(sub, style = t(13, 500, c.muted), maxLines = 2) }
        }
    }
}

@Composable
private fun Logo(b: Biz, size: Int, accent: Color) {
    val u = Api.mediaUrl(b.logo)
    Box(Modifier.size(size.dp).clip(CircleShape).background(accent.copy(alpha = .22f)), contentAlignment = Alignment.Center) {
        if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text(b.name.take(1).uppercase(), style = t((size / 2.4).toInt(), 800, accent))
    }
}

@Composable
internal fun BizRow(b: Biz, accent: Color, onOpen: (Biz) -> Unit) {
    val c = LocalWano.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(c.surface).clickable { onOpen(b) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Logo(b, 56, accent)
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(b.name, style = t(16, 700, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); if (b.verified) Text("  ✓ Verified", style = t(12, 700, c.teal)) }
            if (b.where.isNotBlank()) Text(b.where, style = t(13, 500, c.muted), maxLines = 1)
            if (b.about.isNotBlank()) Text(b.about, style = t(13, 400, c.text.copy(alpha = .8f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun HubScreen(hub: Hub, hubmap: Map<String, String>, onOpen: (Dest) -> Unit, onList: () -> Unit, onBack: () -> Unit) {
    val c = LocalWano.current; val accent = Color(hub.color or 0xFF000000L)
    val cats = remember(hubmap, hub) { hubmap.filter { (k, v) -> !k.startsWith("hub:") && v.contains("hub-${hub.slug}/") }.mapNotNull { (k, v) -> Regex("#/(H\\d+-C\\d+)").find(v)?.let { k to it.groupValues[1] } }.sortedBy { it.second } }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Top(hub.name, hub.tagline, accent, onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Text("Everyone in ${hub.short}", style = t(16, 800, accent), modifier = Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 4.dp).clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = .14f)).clickable { onOpen(Dest.DCat(hub, "", hub.name)) }.padding(16.dp)) }
            item { Text("Categories", style = t(13, 700, c.muted), modifier = Modifier.padding(20.dp, 18.dp, 20.dp, 6.dp)) }
            items(cats) { (name, id) ->
                Row(Modifier.fillMaxWidth().clickable { onOpen(Dest.DCat(hub, id, name)) }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(accent)); Text(name, style = t(16, 600, c.text), modifier = Modifier.padding(start = 14.dp).weight(1f)); Text("›", style = t(20, 600, c.muted))
                }
            }
            item { Text("Run a business here? List it free.", style = t(15, 800, c.bg), modifier = Modifier.fillMaxWidth().padding(16.dp, 20.dp).clip(RoundedCornerShape(26.dp)).background(accent).clickable { onList() }.padding(16.dp)) }
        }
    }
    BackHandler { onBack() }
}

@Composable
fun CategoryScreen(d: Dest.DCat, onOpen: (Biz) -> Unit, onList: () -> Unit, onBack: () -> Unit, onCat: (Dest.DCat) -> Unit = {}) {
    val c = LocalWano.current; val accent = Color(d.hub.color or 0xFF000000L); val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<Biz>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var hubAll by remember { mutableStateOf<List<Biz>?>(null) }
    var form by remember { mutableStateOf(false) }; var tick by remember { mutableIntStateOf(0) }
    val def = remember(d.catId) { loadCatDef(ctx, d.catId) }
    val ls = rememberLazyListState(); val sc = rememberCoroutineScope()
    LaunchedEffect(d, tick) { val r = loadList(d.hub.id, d.catId); list = r; failed = r == null; hubAll = if (r != null && r.isEmpty() && d.catId.isNotBlank()) loadList(d.hub.id, "") else null }
    if (form) { BizFormScreen(d.hub.id, d.hub.name, d.catId, d.name, accent) { added -> form = false; if (added) { list = null; tick++ } }; return }
    val canList = d.catId.isNotBlank()
    val fk = remember(d) { faithKeyOf(d) }
    val fAcc = remember(fk) { if (fk != null) try { val p = org.json.JSONObject(ctx.assets.open("faith.json").bufferedReader().use { it.readText() }).getJSONObject(fk).getString("rgb").split(",").map { it.trim().toInt() }; Color(p[0], p[1], p[2]) } catch (e: Exception) { accent } else accent }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        if (fk == null) Top(d.name, d.hub.name, accent, onBack)
        val l = list
        LazyColumn(Modifier.fillMaxSize(), state = ls, contentPadding = PaddingValues(bottom = 130.dp)) {
            if (fk != null) item { FaithHero(fk, onBack) } else item { CatHero(d.hub.id, d.catId, d.name, def?.tag ?: "", accent) }
            if (def != null) {
                if (def.pro.isNotEmpty()) item { CatPromises(def.pro, fAcc) }
                if (def.look.isNotEmpty()) item { if (fk != null) FaithLooking(fk, def.look) { sc.launch { ls.animateScrollToItem(4) } } else CatLooking(def.look, accent) { sc.launch { ls.animateScrollToItem(4) } } }
                item { CatRelated(def.rel, accent) { id, name -> onCat(Dest.DCat(d.hub, id, name)) } }
            }
            item { Text(if (l != null && l.isNotEmpty()) "Listed near you" else "Listed here", style = t(17, 800, c.text), modifier = Modifier.padding(20.dp, 24.dp, 20.dp, 6.dp)) }
            when {
                l == null && !failed -> item { Box(Modifier.fillMaxWidth().padding(vertical = 30.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 64.dp) } }
                l == null -> item { Column(Modifier.padding(20.dp, 4.dp)) { Text("No connection. Check your data.", style = t(14, 500, c.muted)); Text("Try again", style = t(15, 700, accent), modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, accent, RoundedCornerShape(16.dp)).clickable { failed = false; tick++ }.padding(20.dp, 11.dp)) } }
                l.isEmpty() -> {
                    val h = hubAll
                    item { Text(if (h == null || h.isEmpty()) "Nothing listed under ${d.name} near you yet." else "Nothing listed under ${d.name} near you yet. Here is everything listed in ${d.hub.name}.", style = t(14, 500, c.muted), modifier = Modifier.padding(20.dp, 0.dp)) }
                    items(h ?: emptyList()) { BizRow(it, accent, onOpen) }
                }
                else -> items(l) { BizRow(it, accent, onOpen) }
            }
            if (canList) item { Text("Own a business here? List it free", style = t(13, 600, c.muted), modifier = Modifier.padding(20.dp, 24.dp, 20.dp, 0.dp).clickable { form = true }) }
        }
    }
    BackHandler { onBack() }
}

@Composable
fun FavsScreen(onOpen: (Biz) -> Unit, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    val l = remember { Favs.all(ctx) }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Top("Saved", "The businesses you saved", c.teal, onBack)
        if (l.isEmpty()) Text("Nothing saved yet. Open a business and tap Save.", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp))
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp)) { items(l) { BizRow(it, c.teal, onOpen) } }
    }
    BackHandler { onBack() }
}

/** Top of a business page: the pictures WANO approved, one fading into the next; before any are approved, a clear frame that shows where they will go. */
@Composable
fun BizHero(bizId: String, urls: List<String>, accent: Color, name: String) {
    val c = LocalWano.current; val sc = rememberCoroutineScope(); var reported by remember { mutableStateOf(false) }
    var i by remember(urls) { mutableStateOf(0) }
    LaunchedEffect(urls) { while (urls.size > 1) { kotlinx.coroutines.delay(5000); i = (i + 1) % urls.size } }
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp).fillMaxWidth().height(270.dp).clip(shape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(accent.copy(alpha = .35f), c.surface2)))) {
        if (urls.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(name.take(1).uppercase(), style = t(56, 800, accent))
                Text("Pictures of this business appear here", style = t(12, 500, c.muted))
            }
        } else {
            androidx.compose.animation.Crossfade(targetState = i, animationSpec = androidx.compose.animation.core.tween(1000), label = "hero") { k ->
                AsyncImage(urls[k.coerceIn(0, urls.lastIndex)], null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
            Text(if (reported) "Reported" else "Report", style = t(10, 600, Color.White.copy(alpha = .8f)), modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .35f)).clickable(enabled = !reported) { reported = true; sc.launch { Api.call("POST", "/v1/businesses/$bizId/hero/report", JSONObject().put("reason", "report")) } }.padding(6.dp, 3.dp))
            if (urls.size > 1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (k in urls.indices) Box(Modifier.size(if (k == i) 16.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (k == i) .95f else .5f)))
            }
        }
    }
}
