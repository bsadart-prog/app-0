package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

class HubCat(val name: String, val route: String, val icon: String?, val tag: String?, val rgb: Color?)
class HubDef(val id: String, val name: String, val tag: String, val color: Color, val cats: List<HubCat>)

object Quattro {
    private var cache: Map<String, HubDef>? = null
    fun load(ctx: android.content.Context): Map<String, HubDef> = cache ?: try {
        val j = JSONObject(ctx.assets.open("quattro.json").use { it.readBytes().toString(Charsets.UTF_8) })
        j.keys().asSequence().associateWith { id ->
            val h = j.getJSONObject(id); val a = h.getJSONArray("cats")
            HubDef(id, h.getString("name"), h.getString("tag"), Color(android.graphics.Color.parseColor(h.getString("color"))), (0 until a.length()).map { k ->
                val c = a.getJSONObject(k); val rgb = c.optString("c").split(",").mapNotNull { it.trim().toIntOrNull() }
                HubCat(c.getString("n"), c.getString("r"), c.optString("i").ifBlank { null }, c.optString("t").ifBlank { null }, if (rgb.size == 3) Color(rgb[0], rgb[1], rgb[2]) else null)
            })
        }.also { cache = it }
    } catch (e: Throwable) { emptyMap() }
}

/** Every Quattro and HEXA hub opens on the full set of what it holds (all the faiths, all the sports, every desk), each with its own picture. */
@Composable
fun HubChooser(hub: HubDef, tools: (() -> Unit)?, onOpen: (HubCat) -> Unit, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface2).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 600, c.text)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(hub.name, style = t(22, 800, c.text)); Text(hub.tag, style = t(12, 500, c.muted), maxLines = 2) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 130.dp)) {
            if (tools != null) Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(16.dp)).background(hub.color.copy(alpha = .16f)).border(1.dp, hub.color.copy(alpha = .6f), RoundedCornerShape(16.dp)).clickable { tools() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Prayer times, zakat and giving", style = t(15, 700, c.text)); Text("Working tools, on your phone", style = t(12, 500, c.muted)) }
                Text("›", style = t(24, 600, hub.color))
            }
            hub.cats.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { cat ->
                        val col = cat.rgb ?: hub.color
                        val bm = remember(cat.icon) { cat.icon?.let { try { ctx.assets.open("ico/$it.webp").use { s -> android.graphics.BitmapFactory.decodeStream(s) }?.asImageBitmap() } catch (e: Throwable) { null } } }
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, col.copy(alpha = .45f), RoundedCornerShape(18.dp)).clickable { onOpen(cat) }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                                if (bm != null) Image(bm, cat.name, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
                                else Text(cat.name.take(1).uppercase(), style = t(34, 800, col))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(cat.name, style = t(14, 700, c.text), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            if (cat.tag != null) Text(cat.tag, style = t(11, 400, c.muted), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
