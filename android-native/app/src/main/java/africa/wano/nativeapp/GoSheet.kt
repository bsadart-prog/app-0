package africa.wano.nativeapp

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Calendar

private val CORAL = Color(0xFFFF7A59)
private val RIDE = listOf("GoBoda" to Color(0xFFFF7A59), "GoCab" to Color(0xFFFFB84C), "GoHitch" to Color(0xFF2DD6C1))
private val CLASSES = listOf(Triple("Pearl", "Sedan, 4 seats", 1f), Triple("Rwenzori", "SUV, 5 seats, rough roads", 1.5f), Triple("Nile", "7-seater, up to 7 riders", 1.75f))

/** A Go picture: assets/ico/<slug>.webp when it exists, otherwise a tinted disc with the first letter until the picture is made. */
@Composable
fun GoIco(slug: String, label: String, tint: Color, size: Int = 38) {
    val ctx = LocalContext.current
    val bm = remember(slug) { try { ctx.assets.open("ico/$slug.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } }
    if (bm != null) Image(bm, null, Modifier.size(size.dp))
    else Box(Modifier.size(size.dp).clip(CircleShape).background(tint.copy(alpha = .18f)), contentAlignment = Alignment.Center) { Text(label.removePrefix("Go").take(1).uppercase(), style = t((size * .42).toInt(), 800, tint)) }
}

private class Tile(val name: String, val sub: String, val slug: String, val color: Color, val url: String)
private const val G = "/go/Go/"
private val MOVE_ME = listOf(Tile("GoBoda", "Fare by distance", "go-boda", Color(0xFFFF7A59), G + "001-pickup.html"), Tile("GoCab", "Fare by distance", "go-cab", Color(0xFFFFB84C), G + "001-pickup.html?tab=cab"), Tile("GoHitch", "Below hail fare", "go-hitch", Color(0xFF2DD6C1), G + "042-browse-scheduled-routes.html"), Tile("GoBus", "Pick your seat", "go-bus", Color(0xFF7DD3FC), G + "089-search-routes.html"))
private val MOVE_STUFF = listOf(Tile("GoErrands", "List, live, heavy", "go-tuma", Color(0xFFFF9A3C), G + "029-list-shopping-input.html"), Tile("GoRelay", "Parcels, tracked", "go-relay", Color(0xFF2DD6C1), "/go/GoRelay/GC-001-landing.html"), Tile("GoRunners", "Abayiribi", "go-runners", Color(0xFFD69650), G + "050-browse-runners-nearby.html"), Tile("GoHeavy", "Operators bid", "go-truck", Color(0xFF7DB2E8), G + "077-post-job.html"))
private val MORE = listOf(Tile("GoFreight", "Long-haul cargo", "go-freight", Color(0xFF7DB2E8), G + "106-post-cargo.html"), Tile("GoCharter", "Hire a coaster", "go-charter", Color(0xFFFFB84C), G + "120-browse-charters.html"), Tile("GoWater", "Ferries and islands", "go-water", Color(0xFF50A0FF), G + "134-ferry-browse.html"), Tile("GoCharter Water", "Speedboats", "go-speedboat", Color(0xFF28D6BE), G + "140-speedboat-browse.html"), Tile("GoMaterials", "Sand, cement, steel", "go-materials", Color(0xFFEDC978), G + "062-category-browse.html"))

private fun fmt(n: Float) = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(n.toLong())

/**
 * The Go sheet. Pure Compose, no network on the way in: it is composed the moment the Go button is pressed, slides up in 170 ms and drops back in 130 ms.
 * It stops above the landing's bottom bar, so the bar and the Go button stay exactly where they are while it is open.
 * Booking steps after "Go" (pickup, matching, tracking) still open as compiled screens; they are the next native build.
 */
@Composable
fun GoSheet(visible: Boolean, bottomPx: Float, village: String?, onOpen: (String, String) -> Unit, onClose: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val d = androidx.compose.ui.platform.LocalDensity.current
    val p by animateFloatAsState(if (visible) 1f else 0f, tween(if (visible) 170 else 130), label = "go")
    if (!visible && p <= 0.001f) return
    BackHandler(visible) { onClose() }
    var mode by remember { mutableIntStateOf(0) }
    var km by remember { mutableFloatStateOf(7f) }
    var cls by remember { mutableIntStateOf(0) }
    var hv by remember { mutableIntStateOf(0) }          // GoHitch: 0 motobike, 1 car
    var to by remember { mutableStateOf("") }
    var fares by remember { mutableStateOf(Fares.DEFAULT) }
    LaunchedEffect(Unit) { fares = Fares.load() }
    val name = Auth.user?.optString("name")?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    val hr = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val hi = (if (hr < 12) "Good morning" else if (hr < 17) "Good afternoon" else "Good evening") + (name?.let { ", $it" } ?: "")
    val mc = RIDE[mode].second
    val fareTxt = when (mode) {
        0 -> fmt(fares.of(0, km))
        1 -> fmt(Math.floor((fares.of(1, km) * CLASSES[cls].third / fares.roundTo + .5f).toDouble()).toFloat() * fares.roundTo)
        else -> { val b = fares.of(if (hv == 1) 1 else 0, km); fmt(Math.floor((b * .4f / fares.roundTo + .5f).toDouble()).toFloat() * fares.roundTo) + "–" + fmt(Math.floor((b * .6f / fares.roundTo + .5f).toDouble()).toFloat() * fares.roundTo) }
    }
    val bottomDp = with(d) { bottomPx.toDp() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(bottom = bottomDp).fillMaxHeight().graphicsLayer { translationY = (1f - p) * size.height; alpha = .2f + .8f * p }.background(c.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(c.surface).clickable { onClose() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 600, c.text)) }
                Spacer(Modifier.weight(1f)); Text("WANO", style = t(13, 800, c.muted, 3.0))
            }
            Text("Go", style = t(34, 800, CORAL), modifier = Modifier.padding(top = 10.dp))
            Text("Where do you need to move, ship or send today?", style = t(13, 500, c.muted), modifier = Modifier.padding(top = 2.dp))
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, mc.copy(alpha = .35f), RoundedCornerShape(22.dp)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(hi, style = t(13, 600, c.muted)); Text(village ?: "Your village", style = t(15, 800, c.text)) }
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF2DD6C1))); Text("  " + (if (mode == 1) "Drivers" else "Riders") + " near you", style = t(12, 600, c.muted))
                }
                Row(Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(c.bg).padding(3.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(mc).padding(horizontal = 18.dp, vertical = 7.dp)) { Text("Ride", style = t(13, 800, Color(0xFF0B1F18))) }
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable { onOpen(G + "016-operator-dashboard.html", "Drive and earn") }.padding(horizontal = 18.dp, vertical = 7.dp)) { Text("Drive and earn", style = t(13, 700, c.muted)) }
                }
                Text("Where to?", style = t(26, 800, c.text), modifier = Modifier.padding(top = 14.dp))
                Text(when (mode) { 0 -> "Fair rides, priced by distance."; 1 -> "A car at your door, priced by distance."; else -> "Share a road already going, below the hail fare." }, style = t(13, 500, c.muted), modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                Fld("From", "My location", "now", true, "", c) {}
                Spacer(Modifier.height(8.dp))
                Fld("To", "Type a village, stage or place", "", false, to, c) { to = it }
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF9A3C).copy(alpha = .12f)).clickable { onOpen(G + "PK-01-peak-offer.html", "Peak Mode") }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⚡", style = t(15, 600)); Text("  No riders available? Try Peak Mode", style = t(13, 700, c.text), modifier = Modifier.weight(1f)); Text("›", style = t(18, 700, c.muted))
                }
                Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RIDE.forEachIndexed { i, r -> val on = mode == i
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) r.second else c.bg).border(1.dp, if (on) r.second else c.line, RoundedCornerShape(14.dp)).clickable { mode = i }.padding(vertical = 9.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            GoIco(listOf("go-boda", "go-cab", "go-hitch")[i], r.first, if (on) Color(0xFF0B1F18) else r.second, 22); Text(" " + r.first, style = t(12, 800, if (on) Color(0xFF0B1F18) else c.text))
                        } }
                }
                if (mode == 1) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CLASSES.forEachIndexed { i, k -> val on = cls == i
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) mc.copy(alpha = .16f) else c.bg).border(1.dp, if (on) mc else c.line, RoundedCornerShape(12.dp)).clickable { cls = i }.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            GoIco(listOf("go-sedan", "go-suv", "go-van7")[i], k.first, mc, 30); Column(Modifier.padding(start = 10.dp)) { Text(k.first, style = t(14, 800, c.text)); Text(k.second, style = t(11, 500, c.muted)) }
                        } }
                }
                if (mode == 2) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Motobike" to "go-bike", "Car" to "go-sedan").forEachIndexed { i, v -> val on = hv == i
                        Row(Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) mc.copy(alpha = .18f) else c.bg).border(1.dp, if (on) mc else c.line, RoundedCornerShape(20.dp)).clickable { hv = i }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { GoIco(v.second, v.first, mc, 20); Text(" " + v.first, style = t(12, 700, c.text)) } }
                }
                Row(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) { Text(fareTxt, style = t(36, 800, c.text)); Text(" UGX", style = t(14, 700, c.muted), modifier = Modifier.padding(bottom = 6.dp)) }
                        Text(RIDE[mode].first + ", " + (if (km < 10f) "%.1f".format(km) else "${km.toInt()}") + " km. Priced by distance, not guesswork.", style = t(12, 500, c.muted))
                    }
                    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(mc).clickable { onOpen(G + (if (mode == 1) "001-pickup.html?tab=cab" else if (mode == 2) "042-browse-scheduled-routes.html" else "001-pickup.html"), RIDE[mode].first) }.padding(horizontal = 30.dp, vertical = 14.dp)) { Text("Go", style = t(20, 800, Color(0xFF0B1F18))) }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text("Try a distance", style = t(12, 600, c.muted), modifier = Modifier.weight(1f)); Text((if (km < 10f) "%.1f".format(km) else "${km.toInt()}") + " km", style = t(13, 800, c.text)) }
                Slider(km, { km = (Math.round(it * 2f) / 2f) }, valueRange = .5f..25f, colors = SliderDefaults.colors(thumbColor = mc, activeTrackColor = mc, inactiveTrackColor = c.line))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Home", "Work", "+ Save a place").forEach { Box(Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, c.line, RoundedCornerShape(20.dp)).clickable { onOpen(G + "001-pickup.html", "Pickup") }.padding(horizontal = 12.dp, vertical = 6.dp)) { Text(it, style = t(12, 700, c.muted)) } } }
            }
            MoreWays(onOpen)
            Sec("Move me", c); Grid(MOVE_ME, onOpen)
            Sec("Move stuff", c); Grid(MOVE_STUFF, onOpen)
            Row(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFFF3B30).copy(alpha = .12f)).border(1.dp, Color(0xFFFF3B30).copy(alpha = .4f), RoundedCornerShape(18.dp)).clickable { onOpen("/go/GoEmergency/GE-003-goemergency-home.html", "GoEmergency") }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                GoIco("go-emergency", "GoEmergency", Color(0xFFFF3B30), 40); Column(Modifier.padding(start = 12.dp).weight(1f)) { Text("GoEmergency", style = t(16, 800, c.text)); Text("Breakdown, accident or medical. Help is one tap away.", style = t(12, 500, c.muted)) }; Text("›", style = t(22, 700, c.muted))
            }
            EmergencyStrip(onOpen)
            Row(Modifier.padding(top = 18.dp, bottom = 20.dp).clip(RoundedCornerShape(20.dp)).background(c.surface).clickable { onOpen(G + "146-trackme-setup.html", "Track Me") }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { GoIco("go-trackme", "Track me", Color(0xFF2DD6C1), 20); Text(" Track me", style = t(13, 700, c.text)) }
        }
    }
}

@Composable private fun Sec(s: String, c: WanoColors) { Text(s, style = t(16, 800, c.text), modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)) }

@Composable private fun Grid(items: List<Tile>, onOpen: (String, String) -> Unit) {
    val c = LocalWano.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { m -> Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, m.color.copy(alpha = .28f), RoundedCornerShape(16.dp)).clickable { onOpen(m.url, m.name) }.padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GoIco(m.slug, m.name, m.color, 44); Text(m.name, style = t(12, 800, c.text), modifier = Modifier.padding(top = 6.dp), maxLines = 1); Text(m.sub, style = t(9, 500, c.muted), maxLines = 1)
        } }
    }
}

@Composable private fun Fld(k: String, hint: String, tag: String, locked: Boolean, v: String, c: WanoColors, on: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.bg).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(k.uppercase(), style = t(10, 800, c.muted, 1.0), modifier = Modifier.width(44.dp))
        Box(Modifier.weight(1f)) {
            if (locked) Text(hint, style = t(15, 700, c.text))
            else { if (v.isEmpty()) Text(hint, style = t(15, 500, c.muted)); BasicTextField(v, on, singleLine = true, textStyle = t(15, 700, c.text), cursorBrush = SolidColor(c.teal), modifier = Modifier.fillMaxWidth()) }
        }
        if (tag.isNotEmpty()) Text(tag, style = t(11, 700, Color(0xFF2DD6C1)))
    }
}


/** "More ways to move", up under the booking card where it cannot be missed: coaster hire leads (group travel is urgent), then cargo, materials and the ferries; speedboats are last and small. */
@Composable private fun MoreWays(onOpen: (String, String) -> Unit) {
    val c = LocalWano.current
    val pulse = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { repeat(3) { pulse.animateTo(1f, androidx.compose.animation.core.tween(520)); pulse.animateTo(0f, androidx.compose.animation.core.tween(520)) } }
    val ch = MORE[1]; val sb = MORE[3]
    Row(Modifier.padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("More ways to move", style = t(17, 800, c.text), modifier = Modifier.weight(1f))
        Text("5 more", style = t(11, 800, Color(0xFF06110D)), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(ch.color).padding(horizontal = 8.dp, vertical = 3.dp))
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(ch.color.copy(alpha = .30f), c.surface))).border(1.5.dp, ch.color.copy(alpha = .4f + .5f * pulse.value), RoundedCornerShape(20.dp)).clickable { onOpen(ch.url, ch.name) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        GoIco(ch.slug, ch.name, ch.color, 56)
        Column(Modifier.padding(start = 14.dp).weight(1f)) { Text("GoCharter", style = t(18, 900, c.text)); Text("Hire a coaster or minibus for your group. Weddings, funerals, trips.", style = t(12, 500, c.muted)) }
        Text("›", style = t(26, 700, ch.color))
    }
    Spacer(Modifier.height(8.dp))
    Grid(listOf(MORE[0], MORE[4], MORE[2]), onOpen)
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable { onOpen(sb.url, sb.name) }.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        GoIco(sb.slug, sb.name, sb.color, 28); Text("GoCharter Water", style = t(13, 800, c.text), modifier = Modifier.padding(start = 10.dp)); Text("Speedboats and yachts", style = t(11, 500, c.muted), modifier = Modifier.padding(start = 8.dp).weight(1f)); Text("›", style = t(18, 700, c.muted))
    }
}
            MoreWays(onOpen)


/** The four emergency modules as the same sliding pill the booking card uses for GoBoda, GoCab and GoHitch. */
@Composable private fun EmergencyStrip(onOpen: (String, String) -> Unit) {
    val c = LocalWano.current; val ctx = androidx.compose.ui.platform.LocalContext.current; val red = Color(0xFFFF3B30)
    var sel by remember { mutableIntStateOf(-1) }
    val arts = remember { listOf("gomed", "gotow", "goassistroad", "gofire").map { a -> try { ctx.assets.open("goico/$a.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (x: Exception) { null } } }
    val names = listOf("Ambulance", "Tow", "Roadside", "Fire")
    Box(Modifier.padding(top = 10.dp)) {
        GlidePill(4, sel.coerceAtLeast(0), if (sel < 0) Color.Transparent else red.copy(alpha = .9f), Color.White.copy(alpha = .07f), height = 72.dp, onSel = { sel = it; emergPick = it; onOpen("/go/GoEmergency/GE-001.html", "GoEmergency") }) { i, on ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                arts[i]?.let { bm -> val ar = bm.width.toFloat() / bm.height; val bw = minOf(Math.sqrt(900.0 * ar).toFloat(), 28f * ar); androidx.compose.foundation.Image(bm, null, Modifier.size(bw.dp, (bw / ar).dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                Text(names[i], style = t(11, if (on && sel >= 0) 700 else 500, if (on && sel >= 0) Color.White else c.text), maxLines = 1)
            }
        }
    }
}
