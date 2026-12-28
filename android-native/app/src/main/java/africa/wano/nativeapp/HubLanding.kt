package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@Composable
fun HubLanding(hub: Hub, onCat: (Dest.DCat) -> Unit, onBack: () -> Unit) {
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
    fun open(cat: HCat) { Haptic.tick(ctx, view); onCat(Dest.DCat(hub, cat.id, cat.name)) }
    val slides = def?.slides ?: emptyList()
    val st = rememberPagerState { slides.size.coerceAtLeast(1) }
    LaunchedEffect(slides.size) { while (slides.size > 1) { delay(5200); st.animateScrollToPage((st.currentPage + 1) % slides.size) } }
    val ql = q.trim().lowercase()
    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 150.dp)) {
            item { // top bar: back, WANO | hub, theme
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(14.dp, 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = .22f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(26, 700, c.text)) }
                    Row(Modifier.clip(RoundedCornerShape(26.dp)).background(accent.copy(alpha = .18f)).border(1.dp, accent.copy(alpha = .45f), RoundedCornerShape(26.dp)).padding(18.dp, 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("WANO", style = t(16, 700, c.text)); Box(Modifier.width(1.dp).height(18.dp).background(accent)); Text(hub.short, style = t(16, 700, accent))
                    }
                    Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = .22f)).clickable { Haptic.tick(ctx, view); ThemePref.set(ctx, !c.dark) }, contentAlignment = Alignment.Center) { Text(if (c.dark) "☀" else "☾", style = t(20, 700, c.text)) }
                }
            }
            item { // search that really filters
                Row(Modifier.padding(16.dp, 4.dp, 16.dp, 12.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(26.dp)).padding(18.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⌕", style = t(20, 600, c.muted)); Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (q.isEmpty()) Text("Search ${hub.short}", style = t(15, 400, c.muted))
                        BasicTextField(q, { q = it }, singleLine = true, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(accent), modifier = Modifier.fillMaxWidth())
                    }
                    if (q.isNotEmpty()) Text("✕", style = t(16, 600, c.muted), modifier = Modifier.clickable { q = "" }.padding(start = 8.dp))
                }
            }
            if (ql.isEmpty() && slides.isNotEmpty()) item { // hero carousel
                Box(Modifier.padding(16.dp, 0.dp).fillMaxWidth().height(250.dp).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .95f), accent.copy(alpha = .35f), c.surface2)))) {
                    HorizontalPager(st, Modifier.fillMaxSize()) { p ->
                        val s = slides[p]; val bm = pics.takeIf { it.isNotEmpty() }?.get(p % pics.size)
                        Box(Modifier.fillMaxSize()) {
                            if (bm != null) Image(bm, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -.35f))
                            else Text(hub.short.take(1), style = t(150, 800, Color.White.copy(alpha = .16f)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .78f)))))
                            Column(Modifier.align(Alignment.BottomStart).padding(20.dp, 0.dp, 20.dp, 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (s.tag.isNotBlank()) Text(s.tag.uppercase(), style = t(11, 700, Color.White.copy(alpha = .85f)))
                                Text(s.title, style = t(24, 800, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (s.sub.isNotBlank()) Text(s.sub, style = t(13, 400, Color.White.copy(alpha = .88f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val target = def?.groups?.flatMap { it.cats }?.firstOrNull { it.slug == s.to }
                                if (target != null && s.cta.isNotBlank()) Text(s.cta, style = t(14, 700, Color(0xFF1A0D08)), modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).clickable { open(target) }.padding(18.dp, 10.dp))
                            }
                        }
                    }
                    if (slides.size > 1) Row(Modifier.align(Alignment.TopEnd).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (k in slides.indices) Box(Modifier.size(if (k == st.currentPage) 18.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (k == st.currentPage) .95f else .5f)))
                    }
                }
            }
            val groups = (def?.groups ?: emptyList()).map { g -> HGroup(g.title, g.cats.filter { ql.isEmpty() || it.name.lowercase().contains(ql) || it.tag.lowercase().contains(ql) }) }.filter { it.cats.isNotEmpty() }
            if (def == null) item { Text("This hub is not available right now.", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp)) }
            else if (groups.isEmpty()) item { Text("Nothing in ${hub.short} matches \"$q\".", style = t(14, 500, c.muted), modifier = Modifier.padding(24.dp)) }
            groups.forEach { g ->
                item { Text(g.title, style = t(18, 700, c.text), modifier = Modifier.padding(20.dp, 24.dp, 20.dp, 10.dp)) }
                items(g.cats.chunked(2)) { row ->
                    Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { cat ->
                            val ic = iconFor(cat)
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(24.dp)).clickable { open(cat) }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = .30f), accent.copy(alpha = .10f)))), contentAlignment = Alignment.Center) {
                                    if (ic != null) { val ar = ic.width.toFloat() / ic.height; val h = 62f; val w = (h * ar).coerceAtMost(110f); Image(ic, null, Modifier.size(w.dp, (w / ar).dp), contentScale = ContentScale.Fit) }
                                    else Text(cat.name.take(1), style = t(34, 800, accent))
                                }
                                Text(cat.name, style = t(15, 700, c.text), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (cat.tag.isNotBlank()) Text(cat.tag, style = t(12, 400, c.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    BackHandler { onBack() }
}
