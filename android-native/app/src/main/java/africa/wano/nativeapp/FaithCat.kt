package africa.wano.nativeapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/* Each faith's own landing: its colour, its pattern, the picture that is its own, the shape of its tiles. Nothing here is shared between two faiths except the plumbing. */

internal val FAITH_KEYS = listOf("islam", "catholic", "anglican", "pentecostal", "sda", "baptist", "presbyterian", "methodist", "salvation-army", "lutheran", "jehovahs-witnesses", "orthodox", "bahai", "hindu", "jewish-abayudaya", "traditional")

internal fun faithKeyOf(d: Dest.DCat): String? { if (d.hub.id != "H13") return null; val m = Regex("^H13-C(\\d\\d)$").find(d.catId) ?: return null; return FAITH_KEYS.getOrNull(m.groupValues[1].toInt() - 1) }

internal fun faithName(ctx: android.content.Context, key: String): String = try { JSONObject(ctx.assets.open("faith.json").bufferedReader().use { it.readText() }).getJSONObject(key).optString("name", key) } catch (e: Exception) { key }

private fun accentOf(ctx: android.content.Context, key: String): Color = try {
    val p = JSONObject(ctx.assets.open("faith.json").bufferedReader().use { it.readText() }).getJSONObject(key).getString("rgb").split(",").map { it.trim().toInt() }
    Color(p[0], p[1], p[2])
} catch (e: Exception) { Color(0xFF3DDC97) }

/** pattern, picture side (-1 left, 0 centre, 1 right), tile shape (0 arch, 1 pill, 2 bar) */
private class Look(val motif: String, val side: Int, val tiles: Int)
private fun lookOf(k: String) = when (k) {
    "islam" -> Look("star", 1, 0); "catholic" -> Look("arch", 0, 0); "orthodox" -> Look("arch", -1, 0); "anglican" -> Look("arch", 1, 2)
    "pentecostal" -> Look("rays", 0, 1); "sda" -> Look("rays", -1, 2); "baptist" -> Look("ripple", 1, 2); "presbyterian" -> Look("ripple", -1, 2)
    "methodist" -> Look("petal", 0, 2); "lutheran" -> Look("petal", 1, 0); "salvation-army" -> Look("stripe", 1, 2); "jehovahs-witnesses" -> Look("lines", 0, 1)
    "bahai" -> Look("petal9", 0, 1); "hindu" -> Look("petal", -1, 1); "jewish-abayudaya" -> Look("hex", 1, 0); else -> Look("ripple", 0, 1)
}

private fun DrawScope.motif(kind: String, col: Color) {
    val w = size.width; val h = size.height; val st = Stroke(2f)
    when (kind) {
        "star" -> { val s = 74f; var y = -s / 2; while (y < h) { var x = -s / 2; while (x < w) { val c = Offset(x + s / 2, y + s / 2)
            drawRect(col, Offset(c.x - s * .3f, c.y - s * .3f), Size(s * .6f, s * .6f), style = st); rotate(45f, c) { drawRect(col, Offset(c.x - s * .3f, c.y - s * .3f), Size(s * .6f, s * .6f), style = st) }; x += s }; y += s } }
        "arch" -> { val aw = 64f; val ah = 120f; var row = 0; var y = 20f; while (y < h) { var x = if (row % 2 == 0) 0f else -aw / 2; while (x < w) {
            val p = Path().apply { moveTo(x, y + ah); lineTo(x, y + ah * .5f); quadraticBezierTo(x, y + ah * .12f, x + aw / 2, y); quadraticBezierTo(x + aw, y + ah * .12f, x + aw, y + ah * .5f); lineTo(x + aw, y + ah) }
            drawPath(p, col, style = st); x += aw }; y += ah * .62f; row++ } }
        "rays" -> { val c = Offset(w * .5f, h * .30f); for (i in 0 until 28) { val a = i * 2 * PI / 28; drawLine(col, Offset(c.x + cos(a).toFloat() * 60f, c.y + sin(a).toFloat() * 60f), Offset(c.x + cos(a).toFloat() * w * 1.4f, c.y + sin(a).toFloat() * w * 1.4f), 2f) } }
        "ripple" -> { val c = Offset(w * .15f, h * 1.05f); for (i in 1..9) drawCircle(col, i * 62f, c, style = st) }
        "petal", "petal9" -> { val n = if (kind == "petal9") 9 else 12; val c = Offset(w * .5f, h * .42f); for (r in 1..3) for (i in 0 until n) { val a = i * 2 * PI / n + r * .2; drawCircle(col, 46f + r * 14f, Offset(c.x + cos(a).toFloat() * r * 64f, c.y + sin(a).toFloat() * r * 64f), style = st) } }
        "stripe" -> { var x = -h; while (x < w) { drawLine(col, Offset(x, h), Offset(x + h, 0f), 14f); x += 54f } }
        "lines" -> { var y = 30f; while (y < h) { drawLine(col, Offset(24f, y), Offset(w - 24f, y), 2f); y += 26f }; drawLine(col, Offset(w / 2, 0f), Offset(w / 2, h), 3f) }
        "hex" -> { val c = Offset(w * .5f, h * .4f); for (r in 1..4) { val R = r * 70f; for (d in 0..1) { val p = Path(); for (i in 0..2) { val a = (i * 120 + d * 60 - 90) * PI / 180; val x = c.x + cos(a).toFloat() * R; val y = c.y + sin(a).toFloat() * R; if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close(); drawPath(p, col, style = st) } } }
    }
}

@Composable
fun FaithHero(key: String, onBack: () -> Unit) {
    val ctx = LocalContext.current; val c = LocalWano.current
    val acc = remember(key) { accentOf(ctx, key) }; val lk = remember(key) { lookOf(key) }
    val name = remember(key) { faithName(ctx, key) }
    var tag by remember(key) { mutableStateOf("") }
    LaunchedEffect(key) { tag = try { JSONObject(ctx.assets.open("faith.json").bufferedReader().use { it.readText() }).getJSONObject(key).optString("tag") } catch (e: Exception) { "" } }
    val pic = remember(key) { listOf("ico/h13-$key.webp", "goico/herofaith.webp").firstNotNullOfOrNull { p -> try { ctx.assets.open(p).use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } }
    val dark = Color(acc.red * .28f, acc.green * .28f, acc.blue * .28f)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().height(top + 330.dp).clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(Brush.verticalGradient(listOf(acc.copy(alpha = .85f), dark, c.bg)))) {
        Canvas(Modifier.fillMaxSize()) { motif(lk.motif, Color.White.copy(alpha = .09f)) }
        if (pic != null) Image(pic, null, Modifier.align(when (lk.side) { -1 -> Alignment.BottomStart; 1 -> Alignment.BottomEnd; else -> Alignment.BottomCenter }).padding(bottom = 6.dp).height(210.dp).fillMaxWidth(if (lk.side == 0) .8f else .72f), contentScale = ContentScale.Fit, alignment = when (lk.side) { -1 -> Alignment.BottomStart; 1 -> Alignment.BottomEnd; else -> Alignment.BottomCenter })
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, c.bg.copy(alpha = .92f)), startY = with(androidx.compose.ui.platform.LocalDensity.current) { (top + 150.dp).toPx() })))
        Box(Modifier.padding(start = 14.dp, top = top + 10.dp).size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = .35f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(26, 500, Color.White)) }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 22.dp, bottom = 18.dp)) {
            Text(name, style = t(34, 800, Color.White))
            if (tag.isNotBlank()) Text(tag, style = t(14, 500, Color.White.copy(alpha = .86f)), modifier = Modifier.padding(top = 4.dp), maxLines = 2)
        }
    }
}

@Composable
fun FaithLooking(key: String, look: List<String>, onTap: (String) -> Unit) {
    val ctx = LocalContext.current; val c = LocalWano.current; val acc = remember(key) { accentOf(ctx, key) }; val lk = remember(key) { lookOf(key) }
    val shape = when (lk.tiles) { 0 -> RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp, bottomStart = 12.dp, bottomEnd = 12.dp); 1 -> RoundedCornerShape(40.dp); else -> RoundedCornerShape(6.dp) }
    Column(Modifier.padding(16.dp, 22.dp, 16.dp, 0.dp)) {
        Text("What are you looking for?", style = t(17, 800, c.text), modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        for (row in look.chunked(2)) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (x in row) Box(Modifier.weight(1f).height(if (lk.tiles == 0) 92.dp else 70.dp).clip(shape).background(acc.copy(alpha = .14f)).border(1.dp, acc.copy(alpha = .4f), shape).clickable { onTap(x) }, contentAlignment = if (lk.tiles == 0) Alignment.BottomCenter else Alignment.CenterStart) {
                if (lk.tiles == 2) Box(Modifier.align(Alignment.CenterStart).width(5.dp).fillMaxHeight().background(acc))
                Text(x, style = t(14, 700, c.text), modifier = Modifier.padding(start = if (lk.tiles == 2) 18.dp else 14.dp, end = 12.dp, top = 10.dp, bottom = if (lk.tiles == 0) 14.dp else 10.dp), maxLines = 2)
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
