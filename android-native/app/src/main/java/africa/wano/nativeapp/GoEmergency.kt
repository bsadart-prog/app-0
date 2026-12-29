package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/* GoEmergency, native: four helpers on one gliding pill (same look and feel as GoBoda/GoCab/GoHitch).
 * What works today: calling the emergency line, and sharing your exact position with whoever you call.
 * What does not exist yet: in-app dispatch (the server has no emergency routes), so this screen does not pretend to dispatch. */
private class Em(val key: String, val name: String, val art: String, val line: String, val lineLabel: String, val say: String, val steps: List<String>)

private val EMS = listOf(
    Em("amb", "Ambulance", "gomed", "999", "Call 999", "Medical emergency. Say what happened, how many people are hurt, and where you are.", listOf("Call the line and stay on it.", "Send your position so help finds you.", "Do not move someone who may have a neck or back injury.")),
    Em("tow", "Tow truck", "gotow", "112", "Call 112", "Broken down or crashed. Say the road, the direction and the vehicle.", listOf("Switch on hazard lights and stand clear of traffic.", "Send your position to the tow operator you call.", "Take photos of the damage before it is moved.")),
    Em("road", "Roadside", "goassistroad", "112", "Call 112", "Flat tyre, flat battery or no fuel. Say what failed and where you stopped.", listOf("Park as far off the road as you can.", "Send your position to the mechanic you call.", "Keep your phone charged and your doors locked.")),
    Em("fire", "Fire engine", "gofire", "999", "Call 999", "Fire. Get out first, then call. Say the building or vehicle and the nearest landmark.", listOf("Leave at once and do not go back for belongings.", "Call from outside and send your position.", "Keep people back from the building.")),
)

@Composable
internal fun GoEmergencyScreen(onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    BackHandler { onBack() }
    var sel by remember { mutableIntStateOf(emergPick.coerceIn(0, 3)) }
    val e = EMS[sel]; val red = Color(0xFFFF3B30)
    val arts = remember { EMS.map { m -> try { ctx.assets.open("goico/${m.art}.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (x: Exception) { null } } }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 36.dp, 36.dp)).background(Brush.linearGradient(listOf(red, Color(0xFF4A0A06)))).statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 22.dp)) {
            Column {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                Text("GoEmergency", style = t(34, 800, Color.White), modifier = Modifier.padding(top = 18.dp))
                Text("Pick the help you need.", style = t(14, 400, Color.White.copy(alpha = .9f)))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 16.dp, 16.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlidePill(4, sel, red.copy(alpha = .9f), (if (c.bg.luminance() < .5f) Color.White else Color.Black).copy(alpha = .07f), height = 104.dp, onSel = { sel = it }) { i, on ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    arts[i]?.let { bm -> val ar = bm.width.toFloat() / bm.height; val bw = minOf(Math.sqrt(2500.0 * ar).toFloat(), 56f * ar); Image(bm, null, Modifier.size(bw.dp, (bw / ar).dp), contentScale = ContentScale.Fit) }
                    Text(EMS[i].name, style = t(12, if (on) 800 else 600, if (on) Color.White else c.text), maxLines = 1)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(e.name, style = t(20, 700, c.text)); Text(e.say, style = t(14, 400, c.muted))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(red).clickable { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + e.line)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (x: Exception) { } }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) { Text(e.lineLabel, style = t(16, 700, Color.White)) }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface2).clickable {
                    val l = Locate.last(ctx)
                    val msg = if (l != null) "I need ${e.name.lowercase()} help. My position: https://maps.google.com/?q=${l.latitude},${l.longitude}" else "I need ${e.name.lowercase()} help. Please call me."
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, msg)
                    ctx.startActivity(android.content.Intent.createChooser(i, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) { Text("Send my position", style = t(15, 600, c.text)) }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("While you wait", style = t(16, 700, c.text)); e.steps.forEach { Text("•  $it", style = t(14, 400, c.muted)) }
            }
            Text("These numbers are the national emergency lines. In-app dispatch is not open yet, so WANO does not send anyone for you.", style = t(12, 400, c.muted))
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

internal var emergPick = 0
