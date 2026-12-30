package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent

/* ----------------------------------------------------------------------------------------------------------------------------
 * The Go modules that start with a form (GoHeavy, GoFreight, GoRunners, GoRelay, GoErrands, GoCharter, GoWater, GoMaterials):
 * each gets a living hero, a tool the person can use before posting anything, and the plain facts, then the real form.
 * ------------------------------------------------------------------------------------------------------------------------- */

internal class GoMod(val key: String, val frag: String, val title: String, val tag: String, val arts: List<String>, val a: Color, val b: Color,
                     val start: String, val tool: String, val steps: List<Pair<String, String>>, val tips: List<String>, val chips: List<String>)

internal object GoMods {
    private val all = listOf(
        GoMod("heavy", "077-post-job", "GoHeavy", "Big loads, bold operators", listOf("goheavy"), Color(0xFF3B82F6), Color(0xFF0B2A5E), "Post a job", "brief",
            listOf("Describe it" to "Say what is moving, how heavy, from where to where.", "Operators bid" to "Verified operators with the right machine send their price.", "You choose" to "Pick the bid you like. Track the job to the last metre."),
            listOf("Photograph the load. Operators bid closer when they can see it.", "Say if loading or offloading help is needed at either end.", "Note narrow roads, gates or low bridges on the way."),
            listOf("Verified operators", "Bids in minutes", "Tracked")),
        GoMod("freight", "106-post-cargo", "GoFreight", "Long haul, no surprises", listOf("gofreight", "gofreightb"), Color(0xFFEF4444), Color(0xFF3B0A0A), "Post cargo", "brief",
            listOf("List the cargo" to "What it is, how much, and the towns it travels between.", "Carriers bid" to "Long-haul carriers send a price for the whole trip.", "Load and track" to "Confirm the carrier, load, and follow the truck."),
            listOf("Give the cargo's weight in kilograms or tonnes, not 'a lot'.", "Border trip? Have the papers ready before loading.", "Fragile or perishable cargo should be said up front."),
            listOf("Long distance", "Carrier bids", "Live tracking")),
        GoMod("runners", "050-browse-runners-nearby", "GoRunners", "Abayiribi, close to you", listOf("gorunners"), Color(0xFFD69650), Color(0xFF4A2E0B), "See runners near me", "list",
            listOf("Pick a runner" to "See who is near you and what they have done before.", "Say the errand" to "Queue, pay a bill, collect a parcel, carry something light.", "Follow it" to "Know where your runner is until it is done."),
            listOf("Write the errand as a short list, one thing per line.", "Say how much cash the runner should carry, if any.", "Keep receipts: the runner sends them."),
            listOf("Nearby", "Rated", "On foot or bike")),
        GoMod("relay", "GC-001-landing", "GoRelay", "Parcels, tracked", listOf("gorelay"), Color(0xFF2DD6C1), Color(0xFF053B38), "Send a parcel", "brief",
            listOf("Say what and where" to "Size, who receives it, and where it goes.", "Hand it over" to "Drop at a Custodian Point or have it collected.", "Follow it" to "Every handover is scanned, so you always know where it is."),
            listOf("Pack it so it survives being stacked.", "Write the receiver's name and phone on the parcel itself.", "Keep the handover code until it arrives."),
            listOf("Tracked", "Handover scans", "Custodian Points")),
        GoMod("errands", "029-list-shopping-input", "GoErrands", "List it. Someone brings it.", listOf("goerrands"), Color(0xFFFF9A3C), Color(0xFF5A2A06), "Make my list", "list",
            listOf("Make a list" to "Type what you need, one item to a line.", "Someone takes it" to "A runner near you accepts and starts shopping.", "It arrives" to "Pay the way you chose. Check the items at the door."),
            listOf("Name the shop if you care which one.", "Write brand and size: 'Blue Band 500g', not 'margarine'.", "Say what to do if an item is out of stock."),
            listOf("Live list", "Pay your way", "Door to door")),
        GoMod("charter", "120-browse-charters", "GoCharter", "A coaster for your people", listOf("gocharter"), Color(0xFFFFB84C), Color(0xFF5A3A06), "Browse vehicles", "seats",
            listOf("Browse" to "See coasters and buses available for your day.", "Ask" to "Say the date, the route and how many people.", "Confirm" to "Agree the price with the owner, then go."),
            listOf("Weddings, funerals, tours: say which, the driver plans around it.", "Ask what is included: fuel, driver allowance, waiting time.", "Confirm pick-up times for every stop."),
            listOf("Weddings", "Tours", "Teams")),
        GoMod("water", "134-ferry-browse", "GoWater", "Ferries and islands", listOf("herowater-ferry", "herowater-yacht"), Color(0xFF50A0FF), Color(0xFF062B5C), "See ferries", "seats",
            listOf("Pick the crossing" to "Ferries and islands, with times.", "Book your place" to "Say how many people and what you carry.", "Board" to "Show your code at the landing."),
            listOf("Life jackets are your right. Ask for them.", "Arrive early on market days.", "Vehicles and bikes may need their own booking."),
            listOf("Ferries", "Islands", "Safe crossing")),
        GoMod("speedboat", "140-speedboat-browse", "GoCharter Water", "Speedboats on your schedule", listOf("herowater-speed", "mobyacht"), Color(0xFF28D6BE), Color(0xFF053B3A), "See speedboats", "seats",
            listOf("Browse" to "Speedboats and what each carries.", "Ask" to "Say the day, the route and the group.", "Confirm" to "Agree the price with the captain."),
            listOf("Check life jackets for every person, children included.", "Say if you want a stop at an island.", "Weather can change a plan: agree what happens then."),
            listOf("Private", "Island stops", "Fast")),
        GoMod("materials", "062-category-browse", "GoMaterials", "Sand, cement, steel, delivered", listOf("gomaterials"), Color(0xFFEDC978), Color(0xFF4A3A10), "Browse materials", "est",
            listOf("Work out what you need" to "Use the estimator below for a slab.", "Compare suppliers" to "See who delivers to your site.", "Receive" to "Check the quantity when the truck tips."),
            listOf("Order 10% more than the sum: some is always lost.", "Ask the supplier how they measure a tipper load.", "Cement is bought in 50 kg bags."),
            listOf("Delivered", "Compare", "By the load")),
    )
    fun byUrl(u: String): GoMod? = all.firstOrNull { u.contains(it.frag) }
    fun byKey(k: String): GoMod? = all.firstOrNull { it.key == k }
}

@Composable
internal fun GoModuleScreen(key: String, onStart: (String) -> Unit, onBack: () -> Unit) {
    val m = GoMods.byKey(key) ?: return
    val c = LocalWano.current; val ctx = LocalContext.current
    BackHandler { onBack() }
    val artNames = remember(key) { val have = try { ctx.assets.list("goico")?.toSet() ?: emptySet() } catch (e: Exception) { emptySet<String>() }; (m.arts + listOf("b", "c", "d", "e").map { m.arts.first() + it }.filter { have.contains("$it.webp") }).distinct() }
    val arts = remember(key) { artNames.map { n -> try { ctx.assets.open("goico/$n.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } }
    var ix by remember { mutableStateOf(0) }
    LaunchedEffect(key) { while (arts.size > 1) { delay(3800); ix = (ix + 1) % arts.size } }
    val tr = rememberInfiniteTransition(label = "gm")
    val bob by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val spin by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(40000, easing = LinearEasing)), label = "spin")
    val shine by tr.animateFloat(-1f, 2f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "shine")
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxWidth().height(270.dp).clip(RoundedCornerShape(0.dp, 0.dp, 36.dp, 36.dp)).background(Brush.linearGradient(listOf(m.a, m.b)))) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 70.dp, y = (-60).dp).size(260.dp).rotate(spin).clip(CircleShape).background(Brush.sweepGradient(listOf(Color.White.copy(alpha = .20f), Color.Transparent, Color.White.copy(alpha = .10f), Color.Transparent))))
            Text(m.title.uppercase(), style = t(64, 900, Color.White.copy(alpha = .08f)), maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 58.dp))
            Crossfade(ix, animationSpec = tween(700), modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 74.dp), label = "art") { k ->
                arts.getOrNull(k)?.let { Image(it, null, Modifier.width(208.dp).height(120.dp).offset(y = (bob * -6f).dp), contentScale = ContentScale.Fit) }
            }
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp, 0.dp, 20.dp, 20.dp)) {
                Text(m.title, style = t(36, 900, Color.White), maxLines = 1)
                Text(m.tag, style = t(14, 500, Color.White.copy(alpha = .9f)))
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { m.chips.forEach { Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = .18f)).padding(horizontal = 9.dp, vertical = 4.dp)) { Text(it, style = t(11, 800, Color.White)) } } }
            }
        }
        val sc = rememberScrollState(); val scope = rememberCoroutineScope(); var toolY by remember { mutableStateOf(0) }
        Column(Modifier.weight(1f).imePadding().verticalScroll(sc).padding(16.dp, 16.dp, 16.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(m.a, m.b))).clickable { scope.launch { sc.animateScrollTo(toolY) } }.padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .22f), Color.Transparent), startX = shine * 600f, endX = shine * 600f + 300f)))
                Text(m.start, style = t(17, 900, Color.White))
            }
            GmCard { Text("How it works", style = t(16, 900, c.text)); m.steps.forEachIndexed { k, (h, d) -> Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Brush.linearGradient(listOf(m.a, m.b))), contentAlignment = Alignment.Center) { Text("${k + 1}", style = t(12, 900, Color.White)) }
                Column(Modifier.padding(start = 10.dp)) { Text(h, style = t(14, 800, c.text)); Text(d, style = t(13, 500, c.muted)) } } } }
            Box(Modifier.onGloballyPositioned { toolY = it.positionInParent().y.toInt() }) { when (m.tool) {
                "brief" -> GmBrief(m) {}
                "list" -> GmList(m) {}
                "seats" -> GmSeats(m)
                "est" -> GmEstimate(m)
            } }
            GmCard { Text("Good to know", style = t(16, 900, c.text)); m.tips.forEach { Text("•  $it", style = t(13, 500, c.muted)) } }
        }
    }
}

internal fun GoMods.urlOf(m: GoMod): String = when (m.key) {
    "heavy" -> "/go/Go/077-post-job.html"; "freight" -> "/go/Go/106-post-cargo.html"; "runners" -> "/go/Go/050-browse-runners-nearby.html"; "relay" -> "/go/GoRelay/GC-001-landing.html"
    "errands" -> "/go/Go/029-list-shopping-input.html"; "charter" -> "/go/Go/120-browse-charters.html"; "water" -> "/go/Go/134-ferry-browse.html"; "speedboat" -> "/go/Go/140-speedboat-browse.html"; else -> "/go/Go/062-category-browse.html"
}

@Composable private fun GmCard(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable private fun GmField(v: String, hint: String, kb: KeyboardType = KeyboardType.Text, onV: (String) -> Unit) {
    val c = LocalWano.current; val br = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }; val sc2 = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth().bringIntoViewRequester(br).onFocusEvent { if (it.isFocused) sc2.launch { delay(350); br.bringIntoView() } }.clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp)) {
        if (v.isEmpty()) Text(hint, style = t(14, 500, c.muted))
        BasicTextField(v, onV, textStyle = t(14, 600, c.text), cursorBrush = SolidColor(c.text), keyboardOptions = KeyboardOptions(keyboardType = kb), modifier = Modifier.fillMaxWidth())
    }
}

@Composable private fun GmBtn(label: String, m: GoMod, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(m.a, m.b))).clickable { onClick() }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) { Text(label, style = t(15, 900, Color.White)) }
}

/** a short brief the person can copy and send to anyone, and carry into the form */
@Composable private fun GmBrief(m: GoMod, onForm: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var what by remember { mutableStateOf("") }; var kg by remember { mutableStateOf("") }; var from by remember { mutableStateOf("") }; var to by remember { mutableStateOf("") }; var help by remember { mutableStateOf(false) }
    val text = buildString { append(m.title + " brief\n"); if (what.isNotBlank()) append("What: $what\n"); if (kg.isNotBlank()) append("Weight: $kg kg\n"); if (from.isNotBlank()) append("From: $from\n"); if (to.isNotBlank()) append("To: $to\n"); append(if (help) "Loading help needed\n" else "No loading help needed\n"); append("Sent from WANO") }
    GmCard {
        Text("Write your brief", style = t(16, 900, c.text)); Text("Fill what you know. Copy it, share it, or carry on to the form.", style = t(12, 500, c.muted))
        GmField(what, "What is it? e.g. 40 bags of cement") { what = it }
        GmField(kg, "Weight in kg", KeyboardType.Number) { kg = it.filter { ch -> ch.isDigit() }.take(7) }
        GmField(from, "From where") { from = it }; GmField(to, "To where") { to = it }
        Row(Modifier.clickable { help = !help }, verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (help) m.a else c.surface2).border(1.dp, c.line, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) { if (help) Text("✓", style = t(13, 900, Color.White)) }; Text("  I need loading help", style = t(13, 600, c.text)) }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(12.dp)) { Text(text, style = t(12, 500, c.text)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { GmBtn("Share", m) { val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text); ctx.startActivity(android.content.Intent.createChooser(i, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            Box(Modifier.weight(1f)) { GmBtn("Copy", m) { (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("brief", text)); android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show() } }
        }
        Text("Share or copy it to whoever will do the job.", style = t(11, 500, c.muted))
    }
}

/** a list of lines the person builds, checks off and shares */
@Composable private fun GmList(m: GoMod, onForm: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<Pair<String, Boolean>>>(emptyList()) }; var cur by remember { mutableStateOf("") }
    GmCard {
        Text("Build your list", style = t(16, 900, c.text)); Text("Add one thing at a time. Tick them off as they arrive.", style = t(12, 500, c.muted))
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { GmField(cur, "e.g. Blue Band 500g") { cur = it } }
            Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(m.a, m.b))).clickable { if (cur.isNotBlank()) { items = items + (cur.trim() to false); cur = "" } }.padding(horizontal = 16.dp, vertical = 13.dp)) { Text("Add", style = t(14, 900, Color.White)) } }
        items.forEachIndexed { k, (tx, done) -> Row(Modifier.fillMaxWidth().clickable { items = items.toMutableList().also { it[k] = tx to !done } }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (done) m.a else c.surface2).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) { if (done) Text("✓", style = t(12, 900, Color.White)) }
            Text("  $tx", style = t(14, 600, if (done) c.muted else c.text), modifier = Modifier.weight(1f)); Text("✕", style = t(13, 800, c.muted), modifier = Modifier.clickable { items = items.filterIndexed { i, _ -> i != k } }.padding(8.dp)) } }
        if (items.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { GmBtn("Share list", m) { val txt = m.title + " list\n" + items.joinToString("\n") { "- " + it.first }; val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, txt); ctx.startActivity(android.content.Intent.createChooser(i, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            Box(Modifier.weight(1f)) { GmBtn("Copy", m) { (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("list", items.joinToString("\n") { it.first })); android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show() } }
        }
    }
}

/** how many people, what to hire: a guide, never a promise, vehicles differ */
@Composable private fun GmSeats(m: GoMod) {
    val c = LocalWano.current
    var n by remember { mutableStateOf("") }
    val k = n.toIntOrNull() ?: 0
    val say = when { k <= 0 -> ""; k <= 4 -> "A saloon car or a small van is enough."; k <= 14 -> "A Hiace or similar 14-seater fits you. A rider count near 14 leaves no room for bags."; k <= 30 -> "A coaster (about 25 to 30 seats) fits you."; else -> "You need a coach (about 50 or more seats), or two coasters for ${k} people." }
    GmCard {
        Text("How big a vehicle?", style = t(16, 900, c.text)); GmField(n, "How many people?", KeyboardType.Number) { n = it.filter { ch -> ch.isDigit() }.take(3) }
        if (say.isNotEmpty()) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(m.a.copy(alpha = .16f)).padding(12.dp)) { Text(say, style = t(14, 700, c.text)) }
        Text("A guide only. Seat counts differ from vehicle to vehicle: ask the owner.", style = t(11, 500, c.muted))
    }
}

/** concrete slab: volume, then cement bags, sand and stones for a 1:2:4 mix, with 10% for waste */
@Composable private fun GmEstimate(m: GoMod) {
    val c = LocalWano.current
    var l by remember { mutableStateOf("") }; var w by remember { mutableStateOf("") }; var th by remember { mutableStateOf("10") }
    val L = l.toDoubleOrNull() ?: 0.0; val W = w.toDoubleOrNull() ?: 0.0; val T = (th.toDoubleOrNull() ?: 0.0) / 100.0
    val vol = L * W * T * 1.10
    GmCard {
        Text("Slab estimator", style = t(16, 900, c.text)); Text("Length and width in metres, thickness in centimetres. Mix 1:2:4, 10% added for waste.", style = t(12, 500, c.muted))
        GmField(l, "Length (m)", KeyboardType.Decimal) { l = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) }
        GmField(w, "Width (m)", KeyboardType.Decimal) { w = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) }
        GmField(th, "Thickness (cm)", KeyboardType.Decimal) { th = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) }
        if (vol > 0) {
            val bags = Math.ceil(vol * 6.3).toInt(); val sand = vol * 0.44; val stones = vol * 0.88
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(m.a.copy(alpha = .16f)).padding(12.dp)) { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(String.format(java.util.Locale.US, "Concrete: %.2f m³", vol), style = t(14, 800, c.text)); Text("Cement: $bags bags of 50 kg", style = t(14, 700, c.text))
                Text(String.format(java.util.Locale.US, "Sand: %.2f m³", sand), style = t(14, 700, c.text)); Text(String.format(java.util.Locale.US, "Stones: %.2f m³", stones), style = t(14, 700, c.text)) } }
        }
        Text("A guide for planning an order. Your builder's figures come first.", style = t(11, 500, c.muted))
    }
}
