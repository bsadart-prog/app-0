package africa.wano.nativeapp

import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.focusRequester
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray

/* A business hub's landing, native, from the hub definitions bundled with the app (assets/hubdef.json) and the live business list.
 * Hero: slides that take pictures (the people's own photographs; a clear gradient where a hub has none yet).
 * Search: filters this hub's categories as you type. Every tile opens the category's real, listed businesses.
 * Nothing here is a sample: categories are the hub's own, businesses come from the server. */
private class HCat(val slug: String, val id: String, val name: String, val tag: String)
private class HGroup(val title: String, val cats: List<HCat>)
private class HSlide(val tag: String, val title: String, val sub: String, val cta: String, val to: String)
private class HDef(val id: String, val groups: List<HGroup>, val slides: List<HSlide>)

internal val HUB_PICS_STORY = mapOf(
    "H2" to listOf(15, 16, 17, 18, 19), "H3" to listOf(10, 12), "H4" to listOf(30, 31, 33, 35, 36), "H5" to listOf(0, 1, 3, 4, 5, 6, 8, 9),
    "H6" to listOf(14, 28), "H7" to listOf(20, 21, 22, 24), "H8" to listOf(25), "H9" to listOf(42, 43), "H10" to listOf(38, 39, 40), "H11" to listOf(29, 44),
)

private fun loadHubDef(ctx: android.content.Context, id: String): HDef? = try {
    val a = JSONArray(ctx.assets.open("hubdef.json").bufferedReader().use { it.readText() }); var out: HDef? = null
    for (i in 0 until a.length()) { val o = a.getJSONObject(i); if (o.getString("id") != id) continue
        val gs = o.getJSONArray("groups"); val groups = (0 until gs.length()).map { g -> val go = gs.getJSONObject(g); val cs = go.getJSONArray("cats")
            HGroup(go.getString("title"), (0 until cs.length()).map { k -> val c = cs.getJSONObject(k); HCat(c.getString("slug"), c.getString("id"), c.getString("name"), c.optString("tag")) }) }
        val ss = o.getJSONArray("slides"); val slides = (0 until ss.length()).map { s -> val so = ss.getJSONObject(s); HSlide(so.optString("tag"), so.getString("title"), so.optString("sub"), so.optString("cta"), so.optString("to")) }
        out = HDef(id, groups, slides) }
    out
} catch (e: Exception) { null }

/** the hubs this native landing serves: the twelve business hubs. Faith, Sports, Affairs and Trivia have their own native screens; the listing-style hubs follow. */
fun nativeHubLanding(hubId: String) = hubId.removePrefix("H").toIntOrNull()?.let { it in 1..12 } == true

/** WANO word with its own pin as the O */
@Composable
internal fun WanoWord(color: Color, size: Int = 18) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("WAN", style = t(size, 300, color))
        WanoPin((size + 6).dp, Color(0xFFF27D6B), Modifier.offset(y = (-1).dp))
    }
}

@Composable
fun HubLanding(hub: Hub, onCat: (Dest.DCat) -> Unit, onBack: () -> Unit, onBiz: (Biz) -> Unit = {}, startCat: String = "") {
    val c = LocalWano.current; val ctx = LocalContext.current; val view = LocalView.current
    val accent = Color(hub.color or 0xFF000000L)
    val def = remember(hub.id) { loadHubDef(ctx, hub.id) }
    var q by remember { mutableStateOf("") }
    val pics = remember(hub.id) { (HUB_PICS_STORY[hub.id] ?: emptyList()).map { i -> try { ctx.assets.open("story/s%02d.webp".format(i)).use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } }
    val have = remember(ctx) { try { ctx.assets.list("ico")?.toSet() ?: emptySet() } catch (e: Exception) { emptySet<String>() } }
    fun iconFor(cat: HCat): androidx.compose.ui.graphics.ImageBitmap? {
        val key = listOfNotNull("${hub.id.lowercase()}-${cat.slug}", catSlug(cat.name), cat.slug).firstOrNull { have.contains("$it.webp") } ?: return null
        return try { ctx.assets.open("ico/$key.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null }
    }
    val slides = def?.slides ?: emptyList()
    val st = rememberPagerState { slides.size.coerceAtLeast(1) }
    LaunchedEffect(slides.size) { while (slides.size > 1) { delay(5200); st.animateScrollToPage((st.currentPage + 1) % slides.size) } }
    val ql = q.trim().lowercase()
    val cats = remember(def, ql) { (def?.groups ?: emptyList()).flatMap { it.cats }.filter { ql.isEmpty() || it.name.lowercase().contains(ql) || it.tag.lowercase().contains(ql) } }
    // the vertical dial: whichever category sits on the line is the one listed below
    val rowDp = 52.dp; val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowDp.toPx() }
    val dial = androidx.compose.foundation.lazy.rememberLazyListState(); val scope = rememberCoroutineScope()
    val pos by remember { derivedStateOf { dial.firstVisibleItemIndex + dial.firstVisibleItemScrollOffset / rowPx } }
    val selIdx = pos.let { Math.round(it) }.coerceIn(0, (cats.size - 1).coerceAtLeast(0))
    val sel = cats.getOrNull(selIdx)
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(cats.size) { val i = cats.indexOfFirst { it.id == startCat }; if (i > 0 && !ready) dial.scrollToItem(i); if (cats.isNotEmpty()) ready = true }
    LaunchedEffect(selIdx) { if (cats.isNotEmpty()) Haptic.tick(ctx, view) }
    LaunchedEffect(dial.isScrollInProgress, cats, ready) { if (ready && !dial.isScrollInProgress && cats.isNotEmpty()) dial.animateScrollToItem(selIdx) }
    var list by remember { mutableStateOf<List<Biz>?>(null) }; var failed by remember { mutableStateOf(false) }; var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(sel?.id, tick) { list = null; failed = false; val id = sel?.id ?: return@LaunchedEffect; val r = loadList(hub.id, id); if (sel?.id == id) { list = r; failed = r == null } }
    val cdef = remember(sel?.id) { sel?.let { loadCatDef(ctx, it.id) } }
    val kits = remember(sel?.id) { sel?.let { KitData.forRoute(ctx, it.id) } }
    val adm by produceState(emptyList<String>(), hub.id) { value = Api.heroPics(hub.id) }   // pictures the admin attached to this hub; none = the placeholder
    val admBm by produceState(emptyList<androidx.compose.ui.graphics.ImageBitmap?>(), adm) { value = adm.take(5).map { u -> withContext(Dispatchers.IO) { try { java.net.URL(u).openStream().use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } } }
    val st2 = rememberPagerState { admBm.size.coerceAtLeast(1) }
    var wi by remember { mutableIntStateOf(0) }
    LaunchedEffect(slides.size) { while (slides.size > 1) { delay(4200); wi++ } }
    LaunchedEffect(admBm.size) { while (admBm.size > 1) { delay(5000); st2.animateScrollToPage((st2.currentPage + 1) % admBm.size) } }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        // header: back, the WANO word-logo | hub name | a mini search icon that opens in place, theme
        var searching by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(14.dp, 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).border(1.dp, c.line, CircleShape).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 700, c.text)) }
            Row(Modifier.weight(1f).padding(horizontal = 10.dp).height(40.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, accent.copy(alpha = .55f), RoundedCornerShape(22.dp)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (!searching) {
                    Spacer(Modifier.weight(1f)); WanoWord(c.text, 15); Box(Modifier.width(1.dp).height(16.dp).background(accent)); Text(hub.short, style = t(15, 700, accent)); Spacer(Modifier.weight(1f))
                    Text("⌕", style = t(21, 700, accent), modifier = Modifier.clickable { searching = true })
                } else {
                    Box(Modifier.weight(1f)) {
                        if (q.isEmpty()) Text("Search ${hub.short}", style = t(14, 400, c.muted))
                        val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                        LaunchedEffect(Unit) { try { fr.requestFocus() } catch (e: Exception) { } }
                        BasicTextField(q, { q = it }, singleLine = true, textStyle = t(14, 500, c.text), cursorBrush = SolidColor(accent), modifier = Modifier.fillMaxWidth().focusRequester(fr))
                    }
                    Text("✕", style = t(15, 600, c.muted), modifier = Modifier.clickable { q = ""; searching = false })
                }
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).border(1.dp, c.line, CircleShape).clickable { Haptic.tick(ctx, view); ThemePref.set(ctx, !c.dark) }, contentAlignment = Alignment.Center) { Text(if (c.dark) "☀" else "☾", style = t(18, 700, c.text)) }
        }
        // card 1: the active billboard, wording and pictures moving (pictures come from the admin; none yet = the coloured placeholder)
        Box(Modifier.padding(14.dp, 4.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .95f), accent.copy(alpha = .5f), Color(0xFF0C1714))))) {
            HorizontalPager(st2, Modifier.matchParentSize()) { p ->
                val bm = admBm.getOrNull(p)
                Box(Modifier.fillMaxSize()) {
                    if (bm != null) Image(bm, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(hub.short.take(1), style = t(190, 900, Color.White.copy(alpha = .12f)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .6f)))))
                }
            }
            val sl = slides.takeIf { it.isNotEmpty() }?.get(wi % slides.size)
            androidx.compose.animation.AnimatedContent(sl, Modifier.align(Alignment.BottomStart).padding(18.dp, 0.dp, 18.dp, 14.dp), transitionSpec = { (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(450)) + androidx.compose.animation.slideInVertically { it / 3 }).togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(250))) }, label = "hw") { s ->
                if (s != null) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (s.tag.isNotBlank()) Text(s.tag.uppercase(), style = t(10, 700, Color.White.copy(alpha = .85f), 1.4))
                    Text(s.title, style = t(21, 800, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (s.sub.isNotBlank()) Text(s.sub, style = t(12, 400, Color.White.copy(alpha = .9f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // card 2: the dial, its own card under the billboard
        if (def == null) Text("Could not load this section. Check your data and open it again.", style = t(13, 500, c.muted), modifier = Modifier.padding(20.dp))
        else if (cats.isEmpty()) Text("Nothing in ${hub.short} matches \"$q\".", style = t(13, 500, c.muted), modifier = Modifier.padding(20.dp))
        else Box(Modifier.padding(14.dp, 8.dp).fillMaxWidth().height(rowDp * 3 + 12.dp).clip(RoundedCornerShape(28.dp)).background(c.surface).border(1.dp, accent.copy(alpha = .35f), RoundedCornerShape(28.dp))) {
            Box(Modifier.align(Alignment.Center).padding(horizontal = 8.dp).fillMaxWidth().height(rowDp - 4.dp).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(accent.copy(alpha = .38f), accent.copy(alpha = .12f)))).border(1.2.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .6f), accent.copy(alpha = .25f))), RoundedCornerShape(20.dp)))
            LazyColumn(Modifier.fillMaxSize(), state = dial, contentPadding = PaddingValues(vertical = rowDp + 6.dp)) {
                itemsIndexed(cats) { i, cat ->
                    val d = i - pos; val ad = kotlin.math.abs(d).coerceAtMost(2f)
                    val ic = iconFor(cat)
                    Row(Modifier.fillMaxWidth().height(rowDp).padding(horizontal = 20.dp).graphicsLayer { rotationX = (-d * 24f).coerceIn(-50f, 50f); cameraDistance = 14f * density; scaleX = 1f - .06f * ad; scaleY = 1f - .06f * ad; alpha = 1f - .45f * ad }
                        .clickable { scope.launch { dial.animateScrollToItem(i) } }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            if (ic != null) { val ar = ic.width.toFloat() / ic.height; val w = (34f * ar).coerceAtMost(38f).coerceAtLeast(22f); Image(ic, null, Modifier.size(w.dp, (w / ar).dp), contentScale = ContentScale.Fit) }
                            else Text(cat.name.take(1), style = t(20, 800, accent))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, style = t(17, 800, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (cat.tag.isNotBlank()) Text(cat.tag, style = t(11, 400, c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (sel != null) LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 130.dp)) {
            item { Row(Modifier.fillMaxWidth().padding(20.dp, 14.dp, 20.dp, 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(sel.name, style = t(20, 800, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    cdef?.pro?.firstOrNull()?.let { Text(it, style = t(12, 500, c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                Text("All tools", style = t(13, 700, c.bg), modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(accent).clickable { Haptic.tick(ctx, view); onCat(Dest.DCat(hub, sel.id, sel.name)) }.padding(14.dp, 9.dp))
            } }
            if (kits != null) item(key = "kits-" + sel.id) { Box(Modifier.fillMaxWidth().height(206.dp)) { KitRoulette(kits, accent) { onCat(Dest.DCat(hub, sel.id, sel.name)) } } }
            val l = list
            when {
                l == null && !failed -> item { Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 56.dp) } }
                l == null -> item { Column(Modifier.padding(22.dp, 10.dp)) { Text("No connection. Check your data.", style = t(14, 500, c.muted)); Text("Try again", style = t(15, 700, accent), modifier = Modifier.padding(top = 10.dp).clickable { tick++ }) } }
                l.isEmpty() -> item { Text("Nothing listed under ${sel.name} near you yet.", style = t(14, 500, c.muted), modifier = Modifier.padding(22.dp, 10.dp)) }
                else -> { item { Text("Near you", style = t(13, 700, accent), modifier = Modifier.padding(22.dp, 6.dp, 22.dp, 0.dp)) }; items(l) { BizRow(it, accent, onBiz) } }
            }
        }
    }
    BackHandler { onBack() }
}

