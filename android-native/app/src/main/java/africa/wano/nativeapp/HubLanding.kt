package africa.wano.nativeapp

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
        Text("WAN", style = t(size, 700, color))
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
    val rowDp = 70.dp; val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowDp.toPx() }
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
    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 150.dp)) {
            item { // hero: top edge to side edges, carousel rolls, header + search sit inside it
                Box(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(0.dp, 0.dp, 38.dp, 38.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .95f), accent.copy(alpha = .35f), c.surface2)))) {
                    HorizontalPager(st, Modifier.fillMaxSize()) { p ->
                        val bm = pics.takeIf { it.isNotEmpty() }?.get(p % pics.size)
                        Box(Modifier.fillMaxSize()) {
                            if (bm != null) Image(bm, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -.35f))
                            else Text(hub.short.take(1), style = t(190, 800, Color.White.copy(alpha = .16f)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .45f), Color.Transparent, Color.Black.copy(alpha = .8f)))))
                        }
                    }
                    slides.getOrNull(st.currentPage)?.let { s ->
                        Column(Modifier.align(Alignment.BottomStart).padding(22.dp, 0.dp, 22.dp, 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (s.tag.isNotBlank()) Text(s.tag.uppercase(), style = t(11, 700, Color.White.copy(alpha = .85f)))
                            Text(s.title, style = t(27, 800, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (s.sub.isNotBlank()) Text(s.sub, style = t(13, 400, Color.White.copy(alpha = .9f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Column(Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(14.dp, 8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = .35f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(26, 700, Color.White)) }
                            Row(Modifier.clip(RoundedCornerShape(26.dp)).background(Color.Black.copy(alpha = .35f)).border(1.dp, Color.White.copy(alpha = .35f), RoundedCornerShape(26.dp)).padding(18.dp, 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                WanoWord(Color.White, 16); Box(Modifier.width(1.dp).height(18.dp).background(accent)); Text(hub.short, style = t(16, 700, accent))
                            }
                            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = .35f)).clickable { Haptic.tick(ctx, view); ThemePref.set(ctx, !c.dark) }, contentAlignment = Alignment.Center) { Text(if (c.dark) "☀" else "☾", style = t(20, 700, Color.White)) }
                        }
                        Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.Black.copy(alpha = .38f)).border(1.dp, Color.White.copy(alpha = .35f), RoundedCornerShape(26.dp)).padding(18.dp, 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("⌕", style = t(20, 600, Color.White.copy(alpha = .85f))); Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f)) {
                                if (q.isEmpty()) Text("Search ${hub.short}", style = t(15, 400, Color.White.copy(alpha = .75f)))
                                BasicTextField(q, { q = it }, singleLine = true, textStyle = t(15, 500, Color.White), cursorBrush = SolidColor(Color.White), modifier = Modifier.fillMaxWidth())
                            }
                            if (q.isNotEmpty()) Text("✕", style = t(16, 600, Color.White), modifier = Modifier.clickable { q = "" }.padding(start = 8.dp))
                        }
                    }
                    if (slides.size > 1) Row(Modifier.align(Alignment.BottomEnd).padding(22.dp, 0.dp, 22.dp, 30.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (k in slides.indices) Box(Modifier.size(if (k == st.currentPage) 18.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (k == st.currentPage) .95f else .5f)))
                    }
                }
            }
            if (def == null) item { Text("This hub is not available right now.", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp)) }
            else if (cats.isEmpty()) item { Text("Nothing in ${hub.short} matches \"$q\".", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp)) }
            else {
                item { Text("Turn the dial", style = t(13, 700, accent), modifier = Modifier.padding(22.dp, 20.dp, 22.dp, 0.dp)) }
                item { // the dial
                    Box(Modifier.padding(16.dp, 6.dp).fillMaxWidth().height(rowDp * 5).clip(RoundedCornerShape(28.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(28.dp))) {
                        Box(Modifier.align(Alignment.Center).padding(horizontal = 8.dp).fillMaxWidth().height(rowDp).clip(RoundedCornerShape(22.dp)).background(accent.copy(alpha = .20f)).border(1.5.dp, accent.copy(alpha = .8f), RoundedCornerShape(22.dp)))
                        LazyColumn(Modifier.fillMaxSize(), state = dial, contentPadding = PaddingValues(vertical = rowDp * 2)) {
                            itemsIndexed(cats) { i, cat ->
                                val d = i - pos; val ad = kotlin.math.abs(d).coerceAtMost(2.5f)
                                val ic = iconFor(cat)
                                Row(Modifier.fillMaxWidth().height(rowDp).padding(horizontal = 22.dp).graphicsLayer { rotationX = (-d * 26f).coerceIn(-60f, 60f); cameraDistance = 14f * density; scaleX = 1f - .07f * ad; scaleY = 1f - .07f * ad; alpha = 1f - .28f * ad }
                                    .clickable { scope.launch { dial.animateScrollToItem(i) } }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                                        if (ic != null) { val ar = ic.width.toFloat() / ic.height; val w = (46f * ar).coerceAtMost(50f).coerceAtLeast(30f); Image(ic, null, Modifier.size(w.dp, (w / ar).dp), contentScale = ContentScale.Fit) }
                                        else Text(cat.name.take(1), style = t(26, 800, accent))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(cat.name, style = t(20, 800, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (cat.tag.isNotBlank()) Text(cat.tag, style = t(12, 400, c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                if (sel != null) {
                    item { Column(Modifier.padding(22.dp, 22.dp, 22.dp, 4.dp)) {
                        Text(sel.name, style = t(24, 800, c.text))
                        cdef?.pro?.takeIf { it.isNotEmpty() }?.let { Text(it.first(), style = t(13, 500, c.muted), modifier = Modifier.padding(top = 2.dp)) }
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Tools and more", style = t(14, 700, c.bg), modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(accent).clickable { Haptic.tick(ctx, view); onCat(Dest.DCat(hub, sel.id, sel.name)) }.padding(18.dp, 11.dp))
                        }
                    } }
                    val l = list
                    when {
                        l == null && !failed -> item { Box(Modifier.fillMaxWidth().padding(vertical = 30.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 64.dp) } }
                        l == null -> item { Column(Modifier.padding(22.dp, 10.dp)) { Text("No connection. Check your data.", style = t(14, 500, c.muted)); Text("Try again", style = t(15, 700, accent), modifier = Modifier.padding(top = 10.dp).clickable { tick++ }) } }
                        l.isEmpty() -> item { Text("Nobody has listed in ${sel.name} yet. WANO ambassadors are adding businesses village by village.", style = t(14, 500, c.muted), modifier = Modifier.padding(22.dp, 10.dp)) }
                        else -> items(l) { BizRow(it, accent, onBiz) }
                    }
                }
            }
        }
    }
    BackHandler { onBack() }
}

