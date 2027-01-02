package africa.wano.nativeapp

import coil.compose.AsyncImage
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.focusRequester
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.drawBehind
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

/** A tapped label on the main landing (a category, a type) opens that category's own screen. Matches the bundled hub definitions by name, ignoring case and '&' versus 'and'. */
fun findCategoryDest(ctx: android.content.Context, hubs: List<Hub>, label: String): Dest.DCat? = try {
    fun nz(x: String) = x.lowercase().replace("&", "and").replace(Regex("[^a-z0-9]+"), " ").trim()
    val want = nz(label); var out: Dest.DCat? = null
    if (want.isNotEmpty()) {
        val a = JSONArray(ctx.assets.open("hubdef.json").bufferedReader().use { it.readText() })
        loop@ for (i in 0 until a.length()) { val o = a.getJSONObject(i); val hub = hubs.firstOrNull { it.id == o.getString("id") } ?: continue
            val gs = o.getJSONArray("groups")
            for (g in 0 until gs.length()) { val cs = gs.getJSONObject(g).getJSONArray("cats")
                for (k in 0 until cs.length()) { val c = cs.getJSONObject(k); if (nz(c.getString("name")) == want) { out = Dest.DCat(hub, c.getString("id"), c.getString("name")); break@loop } } } }
    }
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
fun HubLanding(hub: Hub, onCat: (Dest.DCat) -> Unit, onBack: () -> Unit, onBiz: (Biz) -> Unit = {}, startCat: String = "", onHome: () -> Unit = {}, hubs: List<Hub> = emptyList(), onHub: (Hub) -> Unit = {}) {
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
    val rowDp = 36.dp; val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowDp.toPx() }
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
    var menu by remember { mutableStateOf(false) }
    val magBm = remember { try { ctx.assets.open("ico/search-glass.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } }
    var kitIx by remember { mutableIntStateOf(0) }; var fSeg by remember { mutableStateOf<String?>(null) }; var fMode by remember { mutableStateOf<String?>(null) }; var fArea by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sel?.id) { fSeg = null; fMode = null; fArea = null }
    var kitOpen by remember { mutableStateOf<KCard?>(null) }; var kitShown by remember { mutableStateOf<KCard?>(null) }
    LaunchedEffect(kitOpen) { if (kitOpen != null) kitShown = kitOpen }
    val lower = androidx.compose.foundation.lazy.rememberLazyListState()
    val tint by androidx.compose.animation.animateColorAsState(catTint(sel?.id ?: "", hub.id), androidx.compose.animation.core.tween(380), label = "tint")
    val sbH = with(androidx.compose.ui.platform.LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    val hInk = if (c.dark) Color.White else Color(0xFF101410)
    val glass = if (c.dark) Color(0xCC0E1512) else Color(0xE6FFFFFF)
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(c.bg)) {
        // the billboard runs to the very top edge of the phone; header floats over it, the dial sits in its lower part
        Box(Modifier.fillMaxWidth().height(sbH + 236.dp).clip(RoundedCornerShape(0.dp, 0.dp, 30.dp, 30.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .95f), accent.copy(alpha = .5f), Color(0xFF0C1714))))) {
            HorizontalPager(st2, Modifier.matchParentSize()) { p ->
                val bm = admBm.getOrNull(p)
                Box(Modifier.fillMaxSize()) {
                    if (bm != null) Image(bm, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(hub.short.take(1), style = t(220, 900, Color.White.copy(alpha = .12f)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, top = 40.dp))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .35f), Color.Transparent, Color.Black.copy(alpha = .65f)))))
                }
            }
            val sl = slides.takeIf { it.isNotEmpty() }?.get(wi % slides.size)
            androidx.compose.animation.AnimatedContent(sl, Modifier.align(Alignment.BottomStart).padding(14.dp, 0.dp, 14.dp, 66.dp), transitionSpec = { (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(450)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(300))) }, label = "bill") { s ->
                if (s != null) Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = .46f)).padding(14.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (s.tag.isNotBlank()) Text(s.tag.uppercase(), style = t(10, 700, Color.White.copy(alpha = .85f), 1.4))
                    Text(s.title, style = t(21, 800, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (s.sub.isNotBlank()) Text(s.sub, style = t(12, 400, Color.White.copy(alpha = .9f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // header: back | compact pill (logo = home, hub name = switch hub, search icon grows the pill) | theme
            var searching by remember { mutableStateOf(false) }
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(14.dp, 6.dp)) {
                Box(Modifier.align(Alignment.CenterStart).size(40.dp).clip(CircleShape).background(glass).border(1.dp, hInk.copy(alpha = .25f), CircleShape).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 700, hInk)) }
                Row(Modifier.align(Alignment.Center).then(if (searching) Modifier.fillMaxWidth().padding(horizontal = 52.dp) else Modifier).animateContentSize().height(38.dp).clip(CircleShape).background(glass).border(1.dp, accent.copy(alpha = .7f), CircleShape).padding(start = 14.dp, end = if (searching) 14.dp else 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (!searching) {
                        Box(Modifier.clickable { Haptic.tick(ctx, view); q = ""; searching = false; scope.launch { dial.animateScrollToItem(0); lower.animateScrollToItem(0) } }) { WanoWord(hInk, 15) }
                        Box(Modifier.width(1.dp).height(16.dp).background(accent))
                        Box {
                            Row(Modifier.clickable { menu = true }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) { Text(hub.short, style = t(15, 300, accent)); Text("▾", style = t(11, 300, accent)) }
                        }
                        Box(Modifier.size(30.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color.White.copy(alpha = .96f), Color(0xFFD9DEE2)))).border(1.dp, Color.White.copy(alpha = .8f), CircleShape).clickable { searching = true }, contentAlignment = Alignment.Center) { magBm?.let { Image(it, "Search", Modifier.size(22.dp), contentScale = ContentScale.Fit) } }
                    } else {
                        Box(Modifier.weight(1f)) {
                            if (q.isEmpty()) Text("Search ${hub.short}", style = t(14, 400, hInk.copy(alpha = .6f)))
                            val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                            LaunchedEffect(Unit) { try { fr.requestFocus() } catch (e: Exception) { } }
                            BasicTextField(q, { q = it }, singleLine = true, textStyle = t(14, 500, hInk), cursorBrush = SolidColor(accent), modifier = Modifier.fillMaxWidth().focusRequester(fr))
                        }
                        Text("✕", style = t(15, 600, hInk.copy(alpha = .7f)), modifier = Modifier.clickable { q = ""; searching = false })
                    }
                }
                Box(Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).background(glass).border(1.dp, hInk.copy(alpha = .25f), CircleShape).clickable { Haptic.tick(ctx, view); ThemePref.set(ctx, !c.dark) }, contentAlignment = Alignment.Center) { Text(if (c.dark) "☀" else "☾", style = t(18, 700, hInk)) }
            }
            // the dial, a glass strip inside the billboard's lower part
            if (def == null) Text("Could not load this section. Check your data and open it again.", style = t(13, 500, hInk), modifier = Modifier.align(Alignment.BottomStart).padding(20.dp))
            else if (cats.isEmpty()) Text("Nothing in ${hub.short} matches \"$q\".", style = t(13, 500, hInk), modifier = Modifier.align(Alignment.BottomStart).padding(20.dp))
        }
        if (sel != null) LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = lower, contentPadding = PaddingValues(bottom = 130.dp)) {
            item { Row(Modifier.fillMaxWidth().padding(20.dp, 62.dp, 20.dp, 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(sel.name, style = t(20, 800, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    cdef?.pro?.firstOrNull()?.let { Text(it, style = t(12, 500, c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            } }
            if (kits != null) item(key = "kits-" + sel.id) { Box(Modifier.fillMaxWidth().height(214.dp)) { KitRoulette(kits, tint) { kitOpen = it; kitIx = kits.indexOf(it).coerceAtLeast(0) } } }
            item(key = "filters-" + sel.id) {
                val vb = bizVerb(sel.name + " " + sel.tag)
                Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterDrop("Segment", segOptions(hub.id), fSeg, tint, Modifier.weight(1f)) { fSeg = it }
                    FilterDrop(if (vb == "book") "How" else "Get it", modeOptions(vb), fMode, tint, Modifier.weight(1f)) { fMode = it }
                    FilterDrop("Area", AREAS, fArea, tint, Modifier.weight(1f)) { fArea = it }
                }
            }
            val l = list
            when {
                l == null && !failed -> item { Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { WanoLoader(size = 56.dp) } }
                l == null -> item { Column(Modifier.padding(22.dp, 10.dp)) { Text("No connection. Check your data.", style = t(14, 500, c.muted)); Text("Try again", style = t(15, 700, accent), modifier = Modifier.padding(top = 10.dp).clickable { tick++ }) } }
                l.isEmpty() -> { item { Text("${sel.name} near you", style = t(15, 800, c.text), modifier = Modifier.padding(22.dp, 8.dp, 22.dp, 4.dp)) }; items(exampleBiz(hub.id, sel.id, sel.name, sel.tag, fSeg, fMode, fArea).chunked(2)) { pr -> BizPair(pr, accent, tint, sel.id) { b -> if (b != null) onBiz(b) else kitOpen = kits?.firstOrNull() } } }
                else -> {
                    val shown = l.filter { b -> val tx = (b.name + " " + b.about + " " + b.services.joinToString(" ")).lowercase()
                        (fSeg == null || tx.contains(fSeg!!.lowercase())) && (fMode == null || tx.contains(fMode!!.lowercase().substringBefore(" "))) && (fArea == null || b.where.lowercase().contains(fArea!!.lowercase())) }
                    item { Text("${sel.name} near you", style = t(15, 800, c.text), modifier = Modifier.padding(22.dp, 8.dp, 22.dp, 4.dp)) }
                    if (shown.isEmpty()) item { Text("Nothing matches those filters yet. Clear one to see everyone.", style = t(14, 500, c.muted), modifier = Modifier.padding(22.dp, 6.dp)) }
                    items(shown.chunked(2)) { pr -> BizPair(pr, accent, tint, sel.id) { b -> if (b != null) onBiz(b) } }
                }
            }
        }
    }
    if (def != null && cats.isNotEmpty()) Row(Modifier.align(Alignment.TopCenter).offset(y = sbH + 236.dp - rowDp * 1.5f).padding(horizontal = 14.dp).fillMaxWidth().height(rowDp * 3).clip(RoundedCornerShape(24.dp)).background(glass).background(Brush.horizontalGradient(listOf(tint.copy(alpha = .06f), tint.copy(alpha = .22f)))).border(1.dp, tint.copy(alpha = .26f), RoundedCornerShape(24.dp)).padding(start = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.align(Alignment.Center).fillMaxWidth().height(rowDp - 4.dp).clip(RoundedCornerShape(16.dp)).background(Brush.verticalGradient(listOf(tint.copy(alpha = .50f), tint.copy(alpha = .24f)))).border(1.dp, Color.White.copy(alpha = .34f), RoundedCornerShape(16.dp)))
            LazyColumn(Modifier.fillMaxSize(), state = dial, contentPadding = PaddingValues(vertical = rowDp), flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(dial)) {
                itemsIndexed(cats) { i, cat ->
                    val d = i - pos; val ad = kotlin.math.abs(d).coerceAtMost(2f)
                    Row(Modifier.fillMaxWidth().height(rowDp).padding(start = 16.dp, end = 4.dp).graphicsLayer { rotationX = (-d * 24f).coerceIn(-50f, 50f); cameraDistance = 14f * density; scaleX = 1f - .06f * ad; scaleY = 1f - .06f * ad; alpha = 1f - .38f * ad }
                        .clickable { scope.launch { dial.animateScrollToItem(i) } }, verticalAlignment = Alignment.CenterVertically) {
                        Text(cat.name, style = t(17, if (ad < .5f) 600 else 500, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        // a thin rod from the highlight to a glass bubble that holds the picture of the selected category
        Box(Modifier.width(12.dp).height(3.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(tint.copy(alpha = .9f), tint.copy(alpha = .35f)))))
        Box(Modifier.size(100.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color.White.copy(alpha = .26f), tint.copy(alpha = .14f)))).border(1.dp, Color.White.copy(alpha = .5f), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = .45f), Color.Transparent))))
            androidx.compose.animation.AnimatedContent(sel, transitionSpec = { (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)) + androidx.compose.animation.scaleIn(initialScale = .75f, animationSpec = androidx.compose.animation.core.tween(260))) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) }, label = "bigic") { cs ->
                val bi = cs?.let { iconFor(it) }
                if (bi != null) Image(bi, null, Modifier.size(80.dp), contentScale = ContentScale.Fit) else Text((cs?.name ?: "").take(1), style = t(42, 900, Color.White.copy(alpha = .9f)))
            }
        }
    }
    androidx.compose.animation.AnimatedVisibility(kitOpen != null, enter = androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing), .3f, androidx.compose.ui.graphics.TransformOrigin(.5f, .66f)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)), exit = androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(220), .3f, androidx.compose.ui.graphics.TransformOrigin(.5f, .66f)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .6f)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { kitOpen = null }) {
            kitShown?.let { kc ->
                Column(Modifier.align(Alignment.Center).padding(horizontal = 16.dp).fillMaxWidth().heightIn(max = 620.dp).clip(RoundedCornerShape(30.dp)).background(Brush.verticalGradient(listOf(tint.copy(alpha = .30f).compositeOver(c.surface), c.surface))).border(1.dp, tint.copy(alpha = .55f), RoundedCornerShape(30.dp))
                    .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { }.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(sel?.name ?: "", style = t(18, 800, c.text), modifier = Modifier.weight(1f)); VistaClose({ kitOpen = null }) }
                    KitFace(kc, tint, Modifier.fillMaxWidth().heightIn(min = 170.dp), true)
                    InlineTools(bizVerb((sel?.name ?: "") + " " + (sel?.tag ?: "")), sel?.name ?: "", tint, start = kitIx)
                    Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(tint).clickable { kitOpen = null; scope.launch { lower.animateScrollToItem(3) } }, contentAlignment = Alignment.Center) { Text("See businesses", style = t(15, 800, Color.White)) }
                }
            }
        }
    }
    androidx.compose.animation.AnimatedVisibility(menu, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .6f)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { menu = false }) {
            Column(Modifier.align(Alignment.TopCenter).padding(top = sbH + 58.dp).width(300.dp).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(Color(0xF4172420), Color(0xF40A100E)))).border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(28.dp))
                .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { }.padding(10.dp)) {
                Text("SWITCH SECTION", style = t(10, 700, Color.White.copy(alpha = .55f), 1.6), modifier = Modifier.padding(12.dp, 8.dp, 12.dp, 6.dp))
                Column(Modifier.heightIn(max = 470.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    hubs.filter { nativeHubLanding(it.id) }.forEach { h ->
                        val hc = Color(h.color or 0xFF000000L); val on = h.id == hub.id
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (on) hc.copy(alpha = .20f) else Color.Transparent).border(1.dp, if (on) hc.copy(alpha = .7f) else Color.Transparent, RoundedCornerShape(18.dp))
                            .clickable { menu = false; if (!on) onHub(h) }.padding(10.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Brush.linearGradient(listOf(hc, hc.copy(alpha = .45f)))), contentAlignment = Alignment.Center) { HubGlyph(h.id, Color(0xFF101410)) }
                            Text(h.name, style = t(15, if (on) 800 else 600, if (on) Color.White else Color.White.copy(alpha = .86f)), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (on) Box(Modifier.size(8.dp).clip(CircleShape).background(hc))
                        }
                    }
                }
            }
        }
    }
    }
    BackHandler { if (kitOpen != null) kitOpen = null else if (menu) menu = false else onBack() }
}


/** what a customer can narrow a category by, per section: the real segments of that kind of business */
private fun segOptions(hub: String): List<String> = when (hub) {
    "H1" -> listOf("Residential", "Commercial", "New builds", "Repairs", "Supply only")
    "H2" -> listOf("Clinics", "Pharmacy", "Dental", "Wellness", "Home visits")
    "H3" -> listOf("Fresh", "Packaged", "Ready to eat", "Wholesale", "Organic")
    "H4" -> listOf("Crops", "Livestock", "Inputs", "Processing", "Equipment")
    "H5" -> listOf("New", "Used", "Parts", "Repairs", "Hire")
    "H6" -> listOf("New", "Refurbished", "Accessories", "Repairs", "Wholesale")
    "H7" -> listOf("Individuals", "Small business", "Licensed", "Walk-in", "Online")
    "H8" -> listOf("Early years", "Primary", "Secondary", "Adult and skills", "Tutoring")
    "H9" -> listOf("Women", "Men", "Kids", "Made to order", "Second-hand")
    "H10" -> listOf("Dogs", "Cats", "Livestock", "Birds", "Exotic")
    "H11" -> listOf("Weddings", "Corporate", "Parties", "Concerts", "Outdoor")
    else -> listOf("Popular", "New", "Verified", "Open now")
}
private fun modeOptions(verb: String): List<String> = when (verb) { "book" -> listOf("At their place", "They come to you", "Online"); "order" -> listOf("Dine in", "Delivery", "Pickup"); else -> listOf("Walk in", "Delivery", "Pickup") }
private val AREAS = listOf("Ntinda", "Kololo", "Bugolobi", "Nakawa", "Kansanga", "Muyenga", "Mengo", "Wandegeya", "Naalya", "Kisaasi")

/** One of the three drop-downs under the roulette. Tap to pick; pick again (or "All") to clear. */
@Composable
private fun FilterDrop(label: String, options: List<String>, value: String?, tint: Color, modifier: Modifier, onPick: (String?) -> Unit) {
    val c = LocalWano.current; var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (value != null) tint.copy(alpha = .26f) else c.surface).border(1.dp, if (value != null) tint else c.line, RoundedCornerShape(22.dp)).clickable { open = true }.padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(value ?: label, style = t(13, if (value != null) 700 else 500, if (value != null) c.text else c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("▾", style = t(12, 700, if (value != null) tint else c.muted))
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            androidx.compose.material3.DropdownMenuItem(text = { Text("All", style = t(14, if (value == null) 800 else 500, c.text)) }, onClick = { open = false; onPick(null) })
            options.forEach { o -> androidx.compose.material3.DropdownMenuItem(text = { Text(o, style = t(14, if (o == value) 800 else 500, c.text)) }, onClick = { open = false; onPick(if (o == value) null else o) }) }
        }
    }
}

/** a few listings to show under a category with no live businesses yet; they go the moment a real business registers */
private fun exampleBiz(hubId: String, catId: String, cat: String, tag: String, seg: String?, mode: String?, area: String?): List<Biz> {
    val pre = listOf("Sunrise", "Golden", "Pearl", "Lakeview", "Savannah", "Crested")
    var h = ((catId + (seg ?: "") + (mode ?: "")).hashCode() and 0x7fffffff)
    return (0 until 4).map { k ->
        h = (h * 31 + 7 + k) and 0x7fffffff
        val ar = area ?: AREAS[h % AREAS.size]; val name = pre[(h / 7) % pre.size] + " " + (if (seg != null) "$cat · $seg" else cat)
        Biz("{}", "ex-$catId-$k", hubId, catId, name, tag, ar, ar, "Kampala", "", "", null, null, emptyList(), listOfNotNull(seg, mode), false, "")
    }
}

/** a tint per category: hue walks the colour wheel in golden-angle steps, so neighbours on the dial never look alike */
private fun catTint(id: String, hub: String): Color {
    val n = id.substringAfter("-C", "0").toIntOrNull() ?: (id.hashCode() and 0xff)
    val h = ((n * 137.5f) + (hub.removePrefix("H").toIntOrNull() ?: 0) * 31f) % 360f
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(h, .55f, .95f)))
}

@Composable
private fun BizPair(pr: List<Biz>, accent: Color, tint: Color, catId: String, onOpen: (Biz?) -> Unit) {
    val ctx = LocalContext.current
    val ic = remember(catId) { try { ctx.assets.list("ico")?.firstOrNull { it.endsWith("-" + catId.lowercase() + ".webp") }?.let { f -> ctx.assets.open("ico/$f").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } } catch (e: Exception) { null } }
    Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        pr.forEach { b -> BizTile(b, tint, ic, Modifier.weight(1f).fillMaxHeight()) { onOpen(if (b.id.startsWith("ex-")) null else b) } }
        if (pr.size == 1) Spacer(Modifier.weight(1f))
    }
}

/** A listed business: its picture on a tinted field, name, area, and one button that says what you do there (Shop, Order or Book). */
@Composable
private fun BizTile(b: Biz, tint: Color, ic: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier, onOpen: () -> Unit) {
    val c = LocalWano.current; val shape = RoundedCornerShape(22.dp)
    val example = b.id.startsWith("ex-")
    val verb = bizVerbLabel(bizVerb(b.name + " " + b.about + " " + b.services.joinToString(" ")))
    Column(modifier.clip(shape).background(c.surface).border(1.dp, tint.copy(alpha = .35f), shape).clickable { onOpen() }) {
        Box(Modifier.fillMaxWidth().height(118.dp).background(Brush.verticalGradient(listOf(tint.copy(alpha = .34f), tint.copy(alpha = .08f)))), contentAlignment = Alignment.Center) {
            val u = Api.mediaUrl(b.logo)
            if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(listOf(tint.copy(alpha = .55f), tint.copy(alpha = .2f)))).border(1.5.dp, Color.White.copy(alpha = .55f), CircleShape), contentAlignment = Alignment.Center) {
                if (ic != null) Image(ic, null, Modifier.size(50.dp), contentScale = ContentScale.Fit) else Text(b.name.take(1).uppercase(), style = t(28, 800, Color.White))
            }
            if (b.verified) Text("Verified", style = t(10, 700, Color.White), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape).background(tint).padding(8.dp, 3.dp))
        }
        Column(Modifier.padding(12.dp, 10.dp, 12.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(b.name, style = t(15, 700, c.text), maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (b.where.isNotBlank()) b.where.substringBefore(",") else "Near you", style = t(12, 500, c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(38.dp).clip(RoundedCornerShape(19.dp)).background(tint), contentAlignment = Alignment.Center) {
                Text(if (example) "Browse" else verb, style = t(14, 800, Color.White), maxLines = 1)
            }
        }
    }
}
