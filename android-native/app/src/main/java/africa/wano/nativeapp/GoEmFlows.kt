package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/* GoEmergency, one isolated step-by-step flow per service (client side only).
 * Every flow ends in something that really works on the phone: a call to the national line,
 * a structured message shared to whoever the person picks, and the exact position.
 * There is no server dispatch behind these flows, so nothing here pretends a vehicle is on its way. */
private class Q(val id: String, val title: String, val hint: String, val opts: List<String>, val multi: Boolean = false, val note: Boolean = false, val gate: Boolean = false)
private class Call(val label: String, val number: String)
private class Svc(val key: String, val verb: String, val line: String, val qs: List<Q>, val wait: List<String>, val tail: String)

private val SVCS = mapOf(
    "amb" to Svc("amb", "Medical help", "999",
        listOf(
            Q("sev", "What is happening?", "Pick the closest. If someone is not breathing, call now and do not wait for this form.", listOf("Road accident", "Serious illness or injury", "Stable patient needs transport", "Needs air evacuation")),
            Q("veh", "What was involved?", "Skip if it is not a road accident.", listOf("Motorcycle", "Car", "Pedestrian hit", "Bus or truck", "Not a road accident")),
            Q("n", "How many people are hurt?", "Six or more is treated as a mass casualty event.", listOf("1", "2", "3 to 5", "6 or more")),
            Q("st", "How are they?", "Pick everything that applies.", listOf("Not breathing", "Heavy bleeding", "Unconscious", "Awake and talking", "Trapped in a vehicle"), multi = true),
            Q("lm", "Landmark or note", "A shop, a stage, a junction. Help finds you faster with it.", emptyList(), note = true),
        ),
        listOf("Stay on the line and keep the phone near you.", "Do not move anyone who may have a neck or back injury.", "Press firmly on heavy bleeding with clean cloth.", "Send a person to the roadside to wave the crew in.", "Add family to Track Me so they know where the patient is taken."),
        "Medical emergency. Tell them the number of people hurt and whether anyone is trapped."),
    "tow" to Svc("tow", "Tow truck", "112",
        listOf(
            Q("veh", "What are we moving?", "Operators price by vehicle size.", listOf("Saloon car", "SUV or pickup", "Van or light truck", "Heavy vehicle", "Motorcycle")),
            Q("why", "What happened?", "No one hurt. If anyone is hurt, call 999 first.", listOf("Engine will not run", "Accident, nobody hurt", "Stuck or off the road", "Gearbox or axle", "Flat tyres, no spare")),
            Q("to", "Where should it go?", "", listOf("A workshop I name", "My home", "Nearest garage")),
            Q("lm", "Landmark, road, direction", "Example: Entebbe Road, towards Kampala, past Abayita.", emptyList(), note = true),
            Q("tc", "Before you send", "The operator is independent. Agree the price in writing before they hook up, and photograph your vehicle from four sides before it moves. Liability for damage while towing rests with the operator.", listOf("I understand"), gate = true),
        ),
        listOf("Switch on hazard lights and stand well off the road.", "Agree the price before the truck is hooked up.", "Photograph the vehicle from all four sides first.", "Take your valuables and documents out.", "Share your position with someone you trust."),
        "Tow request. Send this to the operator you choose and agree the price before they move."),
    "road" to Svc("road", "Roadside help", "112",
        listOf(
            Q("what", "What do you need?", "", listOf("Jump-start", "Change a tyre", "Fuel delivered", "Locked out")),
            Q("fuel", "Which fuel?", "Skip unless you picked fuel.", listOf("Petrol", "Diesel", "Not fuel")),
            Q("veh", "Your vehicle", "", listOf("Car", "Pickup or van", "Motorcycle")),
            Q("lm", "Landmark, road, direction", "Where you stopped and which way you face.", emptyList(), note = true),
        ),
        listOf("Park as far off the road as you can.", "Keep doors locked until help is beside you.", "Keep your phone charged and your lights on.", "Agree the fee, plus fuel cost if fuel is brought, before work starts."),
        "Roadside request. Agree the fee before work starts."),
    "fire" to Svc("fire", "Fire help", "999",
        listOf(
            Q("what", "What is burning?", "Get out first. Answer this from outside.", listOf("A house or building", "A shop or market", "A vehicle", "Bush or rubbish", "Fuel or gas")),
            Q("ppl", "Is anyone inside or trapped?", "", listOf("Yes", "No", "Not sure")),
            Q("sp", "Is it spreading?", "", listOf("Yes, fast", "Slowly", "Contained")),
            Q("lm", "Landmark or road", "Fire crews need the nearest junction or well-known building.", emptyList(), note = true),
        ),
        listOf("Leave at once and do not go back for belongings.", "Call from outside the building.", "Keep people and vehicles back and away from fuel or gas.", "Send someone to the road to wave the fire engine in.", "Do not use water on an oil, fuel or electrical fire."),
        "Fire. Say what is burning, whether anyone is trapped, and the nearest landmark."),
)

private fun extras(k: String, a: Map<String, List<String>>): List<Call> {
    val out = ArrayList<Call>()
    if (k == "amb") {
        if (a["veh"]?.firstOrNull() != null && a["veh"]!!.first() != "Not a road accident" && a["sev"]?.firstOrNull() == "Road accident") out.add(Call("Tell Traffic Police", "999"))
        if (a["st"]?.contains("Trapped in a vehicle") == true || a["n"]?.firstOrNull() == "6 or more") out.add(Call("Call Fire Brigade", "999"))
    }
    if (k == "tow" && a["why"]?.firstOrNull() == "Accident, nobody hurt") out.add(Call("Report to Traffic Police", "999"))
    return out
}

@Composable
internal fun GoEmFlow(key: String, red: Color) {
    val c = LocalWano.current; val ctx = LocalContext.current
    val s = SVCS[key] ?: return
    val ans = remember(key) { mutableStateMapOf<String, List<String>>() }
    var step by remember(key) { mutableIntStateOf(0) }
    var note by remember(key) { mutableStateOf("") }
    var pos by remember(key) { mutableStateOf<android.location.Location?>(Locate.last(ctx)) }
    var place by remember(key) { mutableStateOf<String?>(null) }
    LaunchedEffect(key) {
        if (Locate.granted(ctx)) {
            val f = try { Locate.fix(ctx) } catch (x: Exception) { null }
            if (f != null) pos = f
        }
        val p = pos
        if (p != null) place = try { Locate.village(p.latitude, p.longitude) } catch (x: Exception) { null }
    }
    val dial = { n: String -> try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$n")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (x: Exception) { } }
    val last = s.qs.size
    val done = step >= last
    fun message(): String {
        val sb = StringBuilder(s.tail).append("\n")
        s.qs.forEach { q -> if (!q.note && !q.gate) { val v = ans[q.id]; if (!v.isNullOrEmpty() && v.first() != "Not fuel" && v.first() != "Not a road accident") sb.append(q.title.trimEnd('?')).append(": ").append(v.joinToString(", ")).append("\n") } }
        if (note.isNotBlank()) sb.append("Landmark: ").append(note.trim()).append("\n")
        val p = pos
        if (p != null) sb.append("Position: https://maps.google.com/?q=").append(p.latitude).append(",").append(p.longitude).append("\n") else sb.append("Please call me back to confirm where I am.\n")
        return sb.toString().trim()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(red, Color(0xFF8E1B14)))).clickable { dial(if (key == "tow" || key == "road") "999" else s.line) }.padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (key == "tow" || key == "road") "Anyone hurt? Call 999 now" else "Call ${s.line} now", style = t(17, 800, Color.White))
                Text(if (key == "tow" || key == "road") "Injuries go to the emergency line first." else "Call first. Fill this in while they come.", style = t(12, 400, Color.White.copy(alpha = .85f)))
            }
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .22f)), contentAlignment = Alignment.Center) { Text("☎", style = t(18, 700, Color.White)) }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0..last) Box(Modifier.height(5.dp).weight(1f).clip(CircleShape).background(if (i <= step) red else c.surface2))
            }
            if (!done) {
                val q = s.qs[step]
                Text(q.title, style = t(20, 800, c.text))
                if (q.hint.isNotBlank()) Text(q.hint, style = t(13, 400, c.muted))
                if (q.note) {
                    BasicTextField(note, { note = it }, textStyle = t(15, 500, c.text), cursorBrush = SolidColor(red),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(14.dp, 14.dp),
                        decorationBox = { inner -> Box { if (note.isEmpty()) Text("Type here, or skip", style = t(15, 400, c.muted)); inner() } })
                } else {
                    val cur = ans[q.id] ?: emptyList()
                    q.opts.forEach { o ->
                        val on = o in cur
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) red.copy(alpha = .16f) else c.surface2).border(1.5.dp, if (on) red else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { ans[q.id] = if (q.multi) (if (on) cur - o else cur + o) else listOf(o) }.padding(14.dp, 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(o, style = t(15, if (on) 700 else 500, c.text), modifier = Modifier.weight(1f))
                            if (on) Text("✓", style = t(15, 800, red))
                        }
                    }
                }
                val ready = q.note || q.multi || (ans[q.id]?.isNotEmpty() == true)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                    if (step > 0) Box(Modifier.clip(RoundedCornerShape(14.dp)).background(c.surface2).clickable { step -= 1 }.padding(20.dp, 14.dp), contentAlignment = Alignment.Center) { Text("Back", style = t(15, 600, c.text)) }
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (ready) red else red.copy(alpha = .35f)).clickable(enabled = ready) { step += 1 }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text(if (step == last - 1) "Build my request" else "Next", style = t(15, 700, Color.White))
                    }
                }
            } else {
                Text("Your request", style = t(20, 800, c.text))
                Text(message(), style = t(14, 400, c.text), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(14.dp))
                val pl = place
                Text(if (pos != null) (if (pl != null) "Position found near $pl." else "Position found.") else "Location is off, so the request asks them to call you back. Say where you are on the call.", style = t(12, 400, c.muted))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(red).clickable { dial(s.line) }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) { Text("Call ${s.line}", style = t(16, 700, Color.White)) }
                extras(key, ans).forEach { x ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(red.copy(alpha = .16f)).border(1.5.dp, red, RoundedCornerShape(14.dp)).clickable { dial(x.number) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) { Text("${x.label} (${x.number})", style = t(15, 700, c.text)) }
                }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).clickable {
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, message())
                    ctx.startActivity(android.content.Intent.createChooser(i, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                    Text(if (key == "amb" || key == "fire") "Send this to family or a driver" else "Send this to an operator", style = t(15, 600, c.text)) }
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).clickable { step = 0 }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Text("Start over", style = t(14, 500, c.muted)) }
            }
        }
        if (done) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("While you wait", style = t(16, 700, c.text)); s.wait.forEach { Text("•  $it", style = t(14, 400, c.muted)) }
        }
    }
}
