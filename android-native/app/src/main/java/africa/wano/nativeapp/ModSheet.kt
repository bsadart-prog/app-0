package africa.wano.nativeapp

import androidx.compose.ui.graphics.asImageBitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private class Mod(val name: String, val slug: String, val color: Color, val url: String, val ride: Int = -1)
private const val GP = "/go/Go/"
private val MODS = listOf(
    "Move me" to listOf(Mod("GoBoda", "goboda", Color(0xFFFF7A59), "", 0), Mod("GoCab", "gocab", Color(0xFFFFB84C), "", 1), Mod("GoHitch", "gohitch", Color(0xFF2DD6C1), "", 2), Mod("GoBus", "gobus", Color(0xFF7DD3FC), GP + "089-search-routes.html")),
    "Move stuff" to listOf(Mod("GoErrands", "goerrands", Color(0xFFFF9A3C), GP + "029-list-shopping-input.html"), Mod("GoRelay", "gorelay", Color(0xFF2DD6C1), "/go/GoRelay/GC-001-landing.html"), Mod("GoRunners", "gorunners", Color(0xFFD69650), GP + "050-browse-runners-nearby.html"), Mod("GoHeavy", "goheavy", Color(0xFF7DB2E8), GP + "077-post-job.html")),
    "More ways to move" to listOf(Mod("GoFreight", "gofreight", Color(0xFF7DB2E8), GP + "106-post-cargo.html"), Mod("GoCharter", "gocharter", Color(0xFFFFB84C), GP + "120-browse-charters.html"), Mod("GoWater", "gowater", Color(0xFF50A0FF), GP + "134-ferry-browse.html"), Mod("GoCharter Water", "gocharterwater", Color(0xFF28D6BE), GP + "140-speedboat-browse.html"), Mod("GoMaterials", "gomaterials", Color(0xFFEDC978), GP + "062-category-browse.html")),
    "SOS" to listOf(Mod("GoEmergency", "goemergency", Color(0xFFFF3B30), "/go/GoEmergency/GE-003-goemergency-home.html"), Mod("Track Me", "go-trackme", Color(0xFFFF7A59), GP + "146-trackme-setup.html")),
)

/** The Go module switcher: rises from the bottom as on the web (modsw.js), one pick and it folds away. */
@Composable
internal fun ModSheet(live: GoLive, onOpen: (String, String) -> Unit) {
    val c = LocalWano.current
    val a by animateFloatAsState(if (live.switcher) 1f else 0f, tween(if (live.switcher) 200 else 140), label = "ms")
    if (a <= 0.01f && !live.switcher) return
    BackHandler(live.switcher) { live.switcher = false }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f * a)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { live.switcher = false }) {
        val navDp = with(androidx.compose.ui.platform.LocalDensity.current) { (if (NavGeo.px > 50f) NavGeo.px else 300f).toDp() }   // the sheet ends where the bar begins, so nothing of it sits behind the bar
        Box(Modifier.fillMaxSize().padding(bottom = navDp), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - a) * size.height * .5f; alpha = a }
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(c.bg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 22.dp)
        ) {
            MODS.forEach { (g, list) ->
                Text(g, style = t(12, 600, c.muted), modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                list.chunked(if (g == "SOS") 2 else 4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            val on = m.ride >= 0 && m.ride == live.mode
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(m.color.copy(alpha = if (on) .22f else .10f))
                                    .border(1.dp, m.color.copy(alpha = if (on) .8f else .3f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        live.switcher = false
                                        if (m.ride >= 0) { live.mode = m.ride; live.barX = 0f } else onOpen(m.url, m.name)
                                    }.padding(vertical = 12.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) { ModPic(m.slug, m.name, m.color); Text(m.name, style = t(11, 600, c.text), modifier = Modifier.padding(top = 6.dp), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                        }
                        repeat((if (g == "SOS") 2 else 4) - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Text("Account and settings", style = t(14, 600, c.text), modifier = Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable { live.switcher = false; onOpen("/go/Go/169-settings-master.html", "Account and settings") }.padding(14.dp))
        }
        }
    }
}

/** the chooser's picture for a module: his own image from assets/goico, shown whole (never cropped or re-tinted); a tinted initial only where he has not supplied one */
@Composable
private fun ModPic(slug: String, label: String, tint: Color) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val bm = remember(slug) { try { ctx.assets.open("goico/$slug.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Throwable) { null } }
    Box(Modifier.size(width = 64.dp, height = 40.dp), contentAlignment = Alignment.Center) {
        if (bm != null) androidx.compose.foundation.Image(bm, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        else Box(Modifier.size(38.dp).clip(androidx.compose.foundation.shape.CircleShape).background(tint.copy(alpha = .18f)), contentAlignment = Alignment.Center) { Text(label.removePrefix("Go").take(1).uppercase(), style = t(16, 800, tint)) }
    }
}
