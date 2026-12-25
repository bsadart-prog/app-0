package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.json.JSONObject

/** the category slug of a compiled page route (H15-C01), from the hub data */
private object CatSlugs {
    private var m: Map<String, String>? = null
    fun of(ctx: android.content.Context, route: String): String? {
        if (m == null) m = try { val o = JSONObject(ctx.assets.open("catslugs.json").bufferedReader().use { it.readText() }); o.keys().asSequence().associateWith { o.getString(it) } } catch (e: Exception) { emptyMap() }
        return m!![route]
    }
}

/**
 * The compiled category pages carry sample cards. The real businesses that joined this category are fetched here and shown under the page, so
 * they are never hidden behind samples. It shows nothing at all while no business has joined.
 */
@Composable
internal fun LiveBizStrip(route: String?, accent: androidx.compose.ui.graphics.Color, onOpen: (Biz) -> Unit) {
    if (route == null) return
    val c = LocalWano.current; val ctx = LocalContext.current
    var list by remember(route) { mutableStateOf<List<Biz>>(emptyList()) }
    LaunchedEffect(route) {
        val slug = CatSlugs.of(ctx, route) ?: return@LaunchedEffect
        val body = Api.get("/v1/businesses?hub=" + route.substringBefore("-C") + "&cat=" + slug, 20_000) ?: return@LaunchedEffect
        list = try { val a = JSONObject(body).optJSONArray("businesses"); if (a == null) emptyList() else (0 until a.length()).map { parseBiz(a.getJSONObject(it)) } } catch (e: Exception) { emptyList() }
    }
    if (list.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = (NavGeo.px / ctx.resources.displayMetrics.density).dp + 8.dp)) {
        Text("Live on WANO", style = t(18, 900, c.text), modifier = Modifier.padding(horizontal = 16.dp))
        Text("Real businesses that joined this category", style = t(12, 500, c.muted), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            list.forEach { b ->
                Column(Modifier.width(230.dp).clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(20.dp)).clickable { onOpen(b) }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val u = Api.mediaUrl(b.logo)
                        Box(Modifier.size(44.dp).clip(CircleShape).background(accent.copy(alpha = .22f)), contentAlignment = Alignment.Center) { if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text(b.name.take(1).uppercase(), style = t(18, 800, accent)) }
                        Column(Modifier.padding(start = 10.dp)) { Text(b.name, style = t(15, 800, c.text), maxLines = 1, overflow = TextOverflow.Ellipsis); if (b.verified) Text("✓ Verified", style = t(11, 700, c.teal)) }
                    }
                    if (b.where.isNotBlank()) Text(b.where, style = t(12, 600, c.muted), maxLines = 1)
                    if (b.about.isNotBlank()) Text(b.about, style = t(12, 400, c.text.copy(alpha = .8f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
