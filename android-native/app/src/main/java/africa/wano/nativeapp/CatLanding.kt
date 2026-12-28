package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.json.JSONObject

/** What a category is, from the definitions bundled with the app (assets/catdef.json): it never depends on whether anyone has listed yet. */
class CatDef(val tag: String, val look: List<String>, val pro: List<String>, val rel: List<Triple<String, String, String>>)

fun loadCatDef(ctx: android.content.Context, catId: String): CatDef? = try {
    val o = JSONObject(ctx.assets.open("catdef.json").bufferedReader().use { it.readText() }).optJSONObject(catId)
    o?.let {
        fun strs(k: String) = it.getJSONArray(k).let { a -> (0 until a.length()).map { i -> a.getString(i) } }
        val r = it.getJSONArray("rel")
        CatDef(it.optString("tag"), strs("look"), strs("pro"), (0 until r.length()).map { i -> r.getJSONObject(i).let { x -> Triple(x.getString("slug"), x.getString("id"), x.getString("name")) } })
    }
} catch (e: Exception) { null }

/** The category's own hero: pictures crossfading (the category's pushed pictures, else the hub's own photographs), with its name and promise over them. */
@Composable
fun CatHero(hubId: String, catId: String, name: String, tagline: String, accent: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var urls by remember(catId) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(catId) { urls = Api.heroPics(catId) }
    val local = remember(hubId) { (HUB_PICS_STORY[hubId] ?: emptyList()).mapNotNull { i -> try { ctx.assets.open("story/s%02d.webp".format(i)).use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } }
    val n = if (urls.isNotEmpty()) urls.size else local.size
    var i by remember(catId, n) { mutableStateOf(0) }
    LaunchedEffect(n) { while (n > 1) { kotlinx.coroutines.delay(4500); i = (i + 1) % n } }
    val shape = RoundedCornerShape(26.dp)
    Box(Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp).fillMaxWidth().height(250.dp).clip(shape).background(Brush.linearGradient(listOf(accent.copy(alpha = .55f), c.surface2)))) {
        if (n > 0) androidx.compose.animation.Crossfade(targetState = i, animationSpec = androidx.compose.animation.core.tween(1100), label = "cat") { k ->
            if (urls.isNotEmpty()) AsyncImage(urls[k.coerceIn(0, urls.lastIndex)], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else androidx.compose.foundation.Image(local[k.coerceIn(0, local.lastIndex)], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0f, -.4f))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD06110D)), startY = 200f)))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(name, style = t(30, 800, Color.White))
            if (tagline.isNotBlank()) Text(tagline, style = t(14, 500, Color.White.copy(alpha = .85f)), modifier = Modifier.padding(top = 4.dp), maxLines = 2)
        }
        if (n > 1) Row(Modifier.align(Alignment.TopEnd).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (k in 0 until n) Box(Modifier.size(if (k == i) 16.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = if (k == i) .95f else .5f))) }
    }
}

@Composable
fun CatPromises(pro: List<String>, accent: Color) {
    val c = LocalWano.current
    Column(Modifier.padding(20.dp, 16.dp, 20.dp, 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (p in pro) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .22f)), contentAlignment = Alignment.Center) { Text("✓", style = t(12, 800, accent)) }
            Text(p, style = t(14, 600, c.text), modifier = Modifier.padding(start = 10.dp))
        }
    }
}

@Composable
fun CatLooking(look: List<String>, accent: Color, onTap: (String) -> Unit) {
    val c = LocalWano.current
    Column(Modifier.padding(16.dp, 22.dp, 16.dp, 0.dp)) {
        Text("What are you looking for?", style = t(17, 800, c.text), modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        for (row in look.chunked(2)) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (x in row) Box(Modifier.weight(1f).height(74.dp).clip(RoundedCornerShape(20.dp)).background(accent.copy(alpha = .13f)).border(1.dp, accent.copy(alpha = .35f), RoundedCornerShape(20.dp)).clickable { onTap(x) }.padding(14.dp), contentAlignment = Alignment.CenterStart) { Text(x, style = t(15, 700, c.text), maxLines = 2) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
fun CatRelated(rel: List<Triple<String, String, String>>, accent: Color, onTap: (String, String) -> Unit) {
    val c = LocalWano.current
    if (rel.isEmpty()) return
    Column(Modifier.padding(top = 12.dp)) {
        Text("Related", style = t(17, 800, c.text), modifier = Modifier.padding(start = 20.dp, bottom = 10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((_, id, name) in rel) Text(name, style = t(14, 700, accent), modifier = Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, accent.copy(alpha = .5f), RoundedCornerShape(18.dp)).clickable { onTap(id, name) }.padding(16.dp, 10.dp))
        }
    }
}
