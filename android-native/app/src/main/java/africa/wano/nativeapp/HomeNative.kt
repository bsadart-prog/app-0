package africa.wano.nativeapp

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyListScope
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.abs

private val TONES = mapOf(
    "mint" to (0xFF0F6F66 to 0xFF2DD6C1), "coral" to (0xFF9A3B2B to 0xFFFF7A59), "gold" to (0xFF7A5A12 to 0xFFF0C860),
    "sky" to (0xFF1D4F8A to 0xFF5FB0FF), "rose" to (0xFF8A2A55 to 0xFFFF7ACB), "violet" to (0xFF4B3A99 to 0xFF9A8CFF), "sand" to (0xFF6B5A3E to 0xFFD9C7A0)
)
private val WELCOME = Slide("Everything near you, in one app", "Shops, services, rides and people around your village.", "", "", "mint", "", "", true)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Billboard(slides: List<Slide>, height: Dp, topInset: Dp, onSlide: (Slide) -> Unit) {
    val c = LocalWano.current
    val list = if (slides.isEmpty()) listOf(WELCOME) else slides
    val st = rememberPagerState { list.size }
    LaunchedEffect(list.size) { while (list.size > 1) { delay(6500); st.animateScrollToPage((st.currentPage + 1) % list.size, animationSpec = tween(650)) } }
    Box(Modifier.fillMaxWidth().height(height)) {
        // The slides do not travel: each one stays put and fades into the next (a morph, not a slide), with no gap showing between them.
        HorizontalPager(st, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            val s = list[page]
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val off = (st.currentPage - page) + st.currentPageOffsetFraction
                    val q = abs(off).coerceIn(0f, 1f)
                    translationX = off * size.width
                    alpha = minOf(1f, 2f * (1f - q))
                    val sc = 1f + 0.045f * q; scaleX = sc; scaleY = sc
                }
            ) {
                val (a, b) = TONES[s.tone] ?: TONES["mint"]!!
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(a), Color(b)))))
                val img = Api.mediaUrl(s.img)
                if (img != null) {
                    AsyncImage(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xB3000000)))))
                }
                Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 22.dp, bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        (if (s.house) "WANO" else "Promoted" + (if (s.by.isNotBlank()) " · " + s.by else "")),
                        style = t(13, 600, Color.White),
                        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(50)).background(Color(0x33000000)).padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                    Text(s.headline, style = t(34, 700, Color.White).copy(lineHeight = 38.sp))
                    if (s.line.isNotBlank()) Text(s.line, style = t(15, 500, Color(0xE6FFFFFF)), maxLines = 2)
                    if (s.cta.isNotBlank()) Text(
                        s.cta, style = t(16, 700, Color(0xFF14201A)),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White).clickable { onSlide(s) }.padding(horizontal = 22.dp, vertical = 13.dp)
                    )
                }
            }
        }
        if (list.size > 1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            list.indices.forEach { i -> Box(Modifier.height(6.dp).width(if (i == st.currentPage) 22.dp else 6.dp).clip(CircleShape).background(if (i == st.currentPage) Color.White else Color(0x66FFFFFF))) }
        }
    }
}

@Composable
fun TickerPill(items: List<TickerItem>) {
    val c = LocalWano.current
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(items.size) { while (items.size > 1) { delay(5000); i = (i + 1) % items.size } }
    val it = items[i % items.size]
    Box(Modifier.fillMaxWidth().background(c.bg).padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(25.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(it.kind, style = t(14, 700, c.teal))
            Crossfade(it.text, animationSpec = tween(400), label = "tk") { tx -> Text(tx, style = t(14, 500, c.text), maxLines = 1) }
            Spacer(Modifier.weight(1f)); Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
        }
    }
}

@Composable
fun HubCard(h: Hub, onClick: () -> Unit, modifier: Modifier) {
    val c = LocalWano.current
    val col = Color(h.color or 0xFF000000L)
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(col.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { Text(h.short.take(1).uppercase(), style = t(18, 800, col)) }
        Text(h.short, style = t(16, 700, c.text), maxLines = 1)
        Text(h.tagline, style = t(12, 400, c.muted), maxLines = 2, minLines = 2)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(hubs: List<Hub>, slides: List<Slide>, ticker: List<TickerItem>, headerPx: Int, bottomPad: Dp, onHub: (Hub) -> Unit, onSlide: (Slide) -> Unit) {
    val c = LocalWano.current
    val d = LocalDensity.current
    val hdp = with(d) { headerPx.toDp() }
    val lift = with(d) { 28.dp.roundToPx() }
    LazyColumn(Modifier.fillMaxSize().background(c.bg), contentPadding = PaddingValues(top = hdp, bottom = bottomPad)) {
        // the picture runs underneath the header, so it is pulled up by the header's own height
        item {
            Box(Modifier.layout { m, cs -> val p = m.measure(cs); layout(p.width, p.height - headerPx) { p.place(0, -headerPx) } }) { Billboard(slides, 440.dp, hdp, onSlide) }
        }
        item {
            // the curved lip of the page rising over the bottom of the billboard
            Box(Modifier.layout { m, cs -> val p = m.measure(cs); layout(p.width, 0) { p.place(0, -lift) } }) {
                Box(Modifier.fillMaxWidth().height(28.dp).background(c.bg, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)))
            }
        }
        if (ticker.isNotEmpty()) stickyHeader { TickerPill(ticker) }   // pinned right under the header while the page scrolls; absent when there is nothing real to say
        item { Text("Explore WANO", style = t(22, 700, c.text), modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp)) }
        items(hubs.chunked(2)) { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { h -> HubCard(h, { onHub(h) }, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
