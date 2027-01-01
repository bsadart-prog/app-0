package africa.wano.nativeapp

import android.os.Bundle
import kotlin.math.max
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.json.JSONObject
import kotlinx.coroutines.launch
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CrashLog.install(applicationContext)
        ThemePref.load(this)
        // the locality index is fetched and read in the background as the app opens, so Go never waits on it
        Pages.dir = java.io.File(applicationContext.filesDir, "pages").also { it.mkdirs() }
        GoPics.ctx = applicationContext
        ThemePref.load(applicationContext); Pages.warm(Cfg.SITE, ThemePref.dark ?: ((resources.configuration.uiMode and 0x30) == 0x20))
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Default) { try { Geo.load(applicationContext) } catch (e: Exception) { }
            // a ride in progress lights the Go button even before Go is opened (background activity)
            try { Auth.load(applicationContext); if (!Auth.token.isNullOrBlank()) { val (c, j) = Auth.api("GET", "/v1/go/active"); val st = j?.optJSONObject("trip")?.optString("st"); if (c in 200..299 && st != null) FabState.set(if (st == "started") "green" else "orange") } } catch (e: Exception) { } }
        setContent {
            // fixed-height rows, pills and the price odometer are laid out at 1.0: a larger system font clipped and overlapped them
            val dn = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dn.density, minOf(dn.fontScale, 1f))) {
                WanoTheme { Box { App(); CrashBanner() } }
            }
        }
    }
}

/** Build 5: the landing is drawn natively from the spec the web build produces (assets/home.spec.json). Pages not yet in the spec open as web screens. */
@Composable
fun App() {
    val ctx = LocalContext.current
    remember { Auth.load(ctx); 0 }
    val act = ctx as ComponentActivity
    val c = LocalWano.current
    var spec by remember { mutableStateOf<Spec?>(null) }
    var pages by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var profile by remember { mutableStateOf(false) }
    var orbit by remember { mutableStateOf<Orbit?>(null) }
    var search by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(false) }
    var adv by remember { mutableStateOf(false) }
    var goOpen by remember { mutableStateOf(false) }
    var toolkit by remember { mutableStateOf<String?>(null) }
    var hasBiz by remember { mutableStateOf<Boolean?>(null) }; var ctxTray by remember { mutableStateOf(false) }; var recents by remember { mutableStateOf(listOf("Home")) }
    var mybiz by remember { mutableStateOf(false) }; var cockpitBiz by remember { mutableStateOf<JSONObject?>(null) }
    var tkRole by remember { mutableIntStateOf(-1) }
    var kitOpen by remember { mutableStateOf(false) }
    var tkTool by remember { mutableStateOf<String?>(null) }
    var splash by remember { mutableStateOf(true) }
    var story by remember { mutableStateOf(false) }
    val storyMotion = Fx.motion()
    var navB by remember { mutableFloatStateOf(0f) }
    var upd by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { upd = Update.newer(ctx) }
    var stack by remember { mutableStateOf<List<Dest>>(emptyList()) }
    val hubList = remember { Api.hubs(ctx) }
    var perfOn by remember { mutableStateOf(false) }
    SideEffect { HubColors.byName = hubList.associate { it.name to it.color } }
    // a business category opens its own compiled screen (card roulette, per-category layout, toolkits); only hubs with no compiled screens keep the plain native list
    fun openTools(d: Dest.DCat) { pages = pages + ("${Cfg.SITE}/hub-${d.hub.slug}/#/${d.catId}" to d.name) }
    fun push(d: Dest) {
        if (d is Dest.DCat && d.catId.isNotBlank() && d.hub.id != "H13" && !nativeListingHub(d.hub.id)) {
            if (nativeHubLanding(d.hub.id)) stack = stack + Dest.DHub(d.hub, d.catId) else openTools(d)
            return
        }
        stack = stack + d
    }
    var bus by remember { mutableStateOf(false) }
    var homeTick by remember { mutableIntStateOf(0) }
    var gomod by remember { mutableStateOf<String?>(null) }; var emerg by remember { mutableStateOf(false) }
    fun openRaw(url: String, label: String) {
        val d = destFor(url, label, hubList)
        if (d != null) push(d)
        else if (url.startsWith(Cfg.SITE)) pages = pages + ((if (Regex("#/H\\d+-").containsMatchIn(url)) url else url.substringBefore('#')) to label)
        else try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (e: Exception) { }
    }
    fun openUrl(url: String, label: String) {
        if (url.contains("089-search-routes")) { bus = true; return }
        if (url.contains("/GoEmergency/")) { emergPick = when { url.contains("GE-076") -> 0; url.contains("GE-005") -> 1; url.contains("GE-016") -> 2; url.contains("m=fire") -> 3; else -> 0 }; emerg = true; return }
        GoMods.byUrl(url)?.let { gomod = it.key; return }   // a Go module opens on its own hero page first; its button opens the real form
        if (url.contains("001-pickup")) { GoLive.wantMode = if (url.contains("tab=cab")) 1 else 0; goOpen = true; return }   // GoBoda/GoCab have no screen of their own: the Go landing and its map are the whole flow   // GoBus: the native passenger screen
        val d = destFor(url, label, hubList)
        if (d != null) push(d)
        else if (url.startsWith(Cfg.SITE)) pages = pages + ((if (Regex("#/H\\d+-").containsMatchIn(url)) url else url.substringBefore('#')) to label)      // a WANO screen: drawn natively from its compiled spec
        else try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (e: Exception) { }
    }
    var hubmap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) { hubmap = HubMap.load() }
    // whether this person owns a business decides if the FAB hold has a second shell to switch to
    LaunchedEffect(Auth.token, homeTick) { if (Auth.token.isNullOrBlank()) hasBiz = false else { val (st, tx) = Api.call("GET", "/v1/businesses/mine"); hasBiz = st == 200 && (try { JSONObject(tx).getJSONArray("businesses").length() > 0 } catch (e: Exception) { false }) } }
    // the landing is drawn from the theme the person is in: the web build writes a dark and a light copy
    val dark = c.dark
    // both themes are parsed once in the background (the current one first), so flipping the theme is a swap, not a load
    val themed = remember { HashMap<Boolean, Pair<Orbit?, Spec>>() }
    suspend fun loadTheme(dk: Boolean): Pair<Orbit?, Spec> {
        val sfx = if (dk) "" else ".light"
        fun read(name: String, alt: String): String = try { ctx.assets.open(name).bufferedReader().use { it.readText() } } catch (e: Exception) { ctx.assets.open(alt).bufferedReader().use { it.readText() } }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val o = try { OrbitParser.parse(read("orbit$sfx.json", "orbit.json")) } catch (e: Exception) { null }
            o to SpecParser.parse(read("home$sfx.spec.json", "home.spec.json"))
        }
    }
    LaunchedEffect(dark) {
        val hit = themed[dark]
        if (hit != null) { orbit = hit.first; spec = hit.second }
        else { val r = loadTheme(dark); themed[dark] = r; orbit = r.first; spec = r.second }
        if (themed[!dark] == null) themed[!dark] = loadTheme(!dark)
    }
    // where the person is: ask once, resolve to the nearest WANO village, remember it for the next start
    var village by remember { mutableStateOf<String?>(ctx.getSharedPreferences("wano", 0).getString("village", null)) }
    var faith by remember { mutableStateOf(false) }; var faithPage by remember { mutableStateOf<String?>(null) }; var chats by remember { mutableStateOf(false) }; var startRoom by remember { mutableStateOf(false) }; var trivia by remember { mutableStateOf<String?>(null) }; var room by remember { mutableStateOf<String?>(null) }; var faithHub by remember { mutableStateOf("") }; var sport by remember { mutableStateOf<String?>(null) }; var hubOpen by remember { mutableStateOf<String?>(null) }
    var locTick by remember { mutableIntStateOf(0) }
    val locAsk = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.any { it }) locTick++ }
    LaunchedEffect(locTick) {
        if (Locate.granted(ctx)) {
            suspend fun settle(l: android.location.Location) { val vv = Locate.village(l.latitude, l.longitude); android.util.Log.i("WANO", "village=" + vv + " at " + l.latitude + "," + l.longitude); vv?.let { v -> village = v; ctx.getSharedPreferences("wano", 0).edit().putString("village", v).apply() } }
            Locate.last(ctx)?.let { settle(it) }                                                   // instant answer from the phone's last position
            // always take a fresh, accurate fix (the saved village is only a first guess): refine until accuracy is good
            var tries = 0; var good = false
            while (tries < 12 && !good) {
                tries++
                val f = kotlinx.coroutines.withTimeoutOrNull(20_000) { Locate.fix(ctx) }
                android.util.Log.i("WANO", "locate try=$tries fix=" + (f != null) + " acc=" + f?.accuracy)
                if (f != null) { settle(f); good = f.accuracy <= 60f || tries >= 3 }
                if (!good) kotlinx.coroutines.delay(3_000)
            }
        } else locAsk.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION))
    }
    // asked again each time the app comes back to the front (Android shows nothing once the person has refused for good), so a first refusal is never the end of location
    val lo = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lo) { val ob = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME && !Locate.granted(ctx)) locTick++ }; lo.lifecycle.addObserver(ob); onDispose { lo.lifecycle.removeObserver(ob) } }
    val d = androidx.compose.ui.platform.LocalDensity.current
    // status-bar icons follow the screen's theme (dark icons on the light screens, light on dark), and the phone adds no grey scrim under the gesture bar
    val sysView = androidx.compose.ui.platform.LocalView.current; val darkNow = c.dark
    SideEffect {
        val w = (sysView.context as? android.app.Activity)?.window ?: return@SideEffect
        val ic = androidx.core.view.WindowCompat.getInsetsController(w, sysView)
        ic.isAppearanceLightStatusBars = !darkNow; ic.isAppearanceLightNavigationBars = !darkNow
        if (android.os.Build.VERSION.SDK_INT >= 29) { w.isNavigationBarContrastEnforced = false; w.isStatusBarContrastEnforced = false }
    }
    val top = with(d) { WindowInsets.statusBars.getTop(this) }
    val bottom = max(with(d) { WindowInsets.navigationBars.getBottom(this) }, with(d) { 22.dp.roundToPx() })
    SideEffect { NavGeo.px = navB + 30f * ctx.resources.displayMetrics.density }   // the Go button bulges above the bar: sheets end above that too, nothing ever sits under it
    // test hook: `am start -n ... --es wano_open <url>` opens that screen (used by the CI emulator run, harmless otherwise)
    val actx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { (actx as? android.app.Activity)?.intent?.let { it0 -> if (it0.getBooleanExtra("wano_dbg", false)) Dbg.on = true; it0.getStringExtra("wano_toolkit")?.let { toolkit = it; tkRole = it0.getIntExtra("wano_tkrole", -1); tkTool = it0.getStringExtra("wano_tool") }; it0.getStringExtra("wano_open")?.takeIf { it.startsWith(Cfg.SITE + "/") }?.let { u -> kotlinx.coroutines.delay(2500); openUrl(u, "test") } } }   // test hook: only our own site, whoever sends the intent
    Box(Modifier.fillMaxSize().background(c.bg).pointerInput(Unit) {
        // diagnostic: every raw touch at the very top of the app, before any screen sees it
        awaitPointerEventScope { while (true) { val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); val ch = e.changes.firstOrNull() ?: continue
            if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Press || e.type == androidx.compose.ui.input.pointer.PointerEventType.Release) Dbg.i("ROOT ${e.type} x=${ch.position.x} y=${ch.position.y}") } }
    }) {
        spec?.let { sp ->
            SpecScreen(sp, orbit, top, bottom, village, { search = true }, { navB = it }, ownNav = false, topTick = homeTick) { a ->
                val h = a.href
                android.util.Log.d("WANO", "act label=" + a.label + " href=" + h)
                if (goOpen && !a.label.equals("Go", true)) goOpen = false
                when {
                    a.id == "theme" -> ThemePref.set(ctx, !dark)   // the landing's sun/moon button
                    h != null && h.startsWith("#") -> {}
                    h == null && hubmap.containsKey(a.label) -> openUrl(java.net.URI(Cfg.SITE + "/home/").resolve(hubmap[a.label]!!).toString(), a.label)
                    h == null && quattroHexa(a.label, hubmap) != null -> quattroHexa(a.label, hubmap)!!.let { (n, r) -> faithHub = r; hubOpen = Regex("H\\d\\d").find(r)?.value }
                    h != null -> openUrl(java.net.URI(Cfg.SITE + "/home/").resolve(h).toString(), a.label.ifBlank { "WANO" })
                    a.label.equals("Favorites", true) || a.label.equals("Favourites", true) || a.label.equals("Saved", true) -> push(Dest.DFavs)
                    a.label.equals("Menu", true) -> menu = true
                    a.label.equals("My QR code", true) -> qr = true
                    a.label.equals("Notifications", true) -> notes = true
                    a.label.equals("Advertise", true) -> adv = true
                    a.label.equals("Go", true) -> goOpen = !goOpen
                    a.label.equals("Profile", true) || a.label.equals("Account", true) -> profile = true
                    else -> { val cd = findCategoryDest(ctx, hubList, a.label); if (cd != null) push(cd) else search = true }
                }
            }
        }
        GoPage(goOpen, village, { u, l -> openUrl(if (u.startsWith("/")) Cfg.SITE + u else u, l) }) { goOpen = false }
        if (search) SearchScreen(hubmap, { search = false }, { b -> search = false; push(Dest.DBiz(b)) }) { url, label -> search = false; openUrl(url, label) }
        stack.lastOrNull()?.let { d ->
            val back = { stack = stack.dropLast(1) }
            val hubOf = { id: String -> hubList.firstOrNull { it.id == id } }
            when (d) {
                is Dest.DHub -> if (nativeListingHub(d.hub.id)) ListingsHub(d.hub, back) else HubLanding(d.hub, { openTools(it) }, back, { push(Dest.DBiz(it)) }, d.cat, { stack = emptyList() }, hubList, { h -> stack = stack.dropLast(1) + Dest.DHub(h) })
                is Dest.DCat -> CategoryScreen(d, { push(Dest.DBiz(it)) }, { openUrl(d.hub.url, d.hub.name) }, back, { push(it) })
                is Dest.DBiz -> BizScreen(d.biz, hubOf(d.biz.hub)?.let { androidx.compose.ui.graphics.Color(it.color or 0xFF000000L) } ?: c.teal, back)
                is Dest.DFavs -> FavsScreen({ push(Dest.DBiz(it)) }, back)
            }
        }
        if (profile) Box(Modifier.fillMaxSize().background(c.bg)) { ProfileScreen(androidx.compose.ui.unit.Dp(0f), { mybiz = true }) { }; BackDot(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp)) { profile = false } }
        if (menu) MenuDrawer(village, { menu = false }, { perfOn = true }) { r, title ->
            menu = false
            when {
                r.startsWith("@") -> NavBus.scroll.value = r
                r == "#fav" -> push(Dest.DFavs)
                r == "#profile" -> profile = true
                r == "#qr" -> qr = true
                r == "#notes" -> notes = true
                else -> openUrl(java.net.URI(Cfg.SITE + "/home/").resolve(r).toString(), title)
            }
        }
        if (qr) QrScreen { qr = false }
        if (mybiz) { if (cockpitBiz == null) MyBusinessesScreen({ mybiz = false }) { cockpitBiz = it } else CockpitScreen(cockpitBiz!!, { cockpitBiz = null }) { adv = true } }
        if (adv) AdvertiseScreen(village) { adv = false }
        if (faith) FaithScreen({ faith = false }) { faith = false; openUrl(java.net.URI(Cfg.SITE + "/home/").resolve(faithHub).toString(), "Faith") }
        hubOpen?.let { id -> Quattro.load(androidx.compose.ui.platform.LocalContext.current)[id]?.let { hd ->
            HubChooser(hd, null, { cat -> if (id == "H16" && cat.route.endsWith("C01")) { chats = true } else if (id == "H16" && cat.route.endsWith("C07")) { startRoom = true } else if (id == "H16") { trivia = mapOf("C02" to "topics", "C03" to "levels", "C04" to "mod", "C05" to "safety", "C06" to "name", "C08" to "me")[cat.route.takeLast(3)] } else if (id == "H13") { val ix = Regex("C(\\d+)").find(cat.route)?.groupValues?.get(1)?.toIntOrNull(); faithPage = FAITH_ORDER.getOrNull((ix ?: 1) - 1) ?: "islam" } else if (id == "H14") { val ix = Regex("C(\\d+)").find(cat.route)?.groupValues?.get(1)?.toIntOrNull(); sport = SportsData.ORDER.getOrNull((ix ?: 1) - 1) ?: "football" } else openUrl(java.net.URI(Cfg.SITE + "/home/").resolve(faithHub.replace(Regex("H\\d\\d-001"), cat.route)).toString(), cat.name) }, { hubOpen = null })
        } }
        sport?.let { sp -> SportsScreen(sp) { sport = null } }
        faithPage?.let { k -> FaithPageScreen(k, { faithPage = null }, { r -> room = r }, { val keys = listOf("islam", "catholic", "anglican", "pentecostal", "sda", "baptist", "presbyterian", "methodist", "salvation-army", "lutheran", "jehovahs-witnesses", "orthodox", "bahai", "hindu", "jewish-abayudaya", "traditional"); val fk = faithPage; val i = keys.indexOf(fk); val hub13 = hubList.firstOrNull { it.id == "H13" }
                if (i >= 0 && hub13 != null) { faithPage = null; hubOpen = null; faith = false; push(Dest.DCat(hub13, "H13-C%02d".format(i + 1), faithName(ctx, keys[i]))) } else android.widget.Toast.makeText(ctx, "Could not open this page", android.widget.Toast.LENGTH_SHORT).show() }) }
        trivia?.let { k -> TriviaPage(k, { trivia = null }, { trivia = null; chats = true }) }
        if (startRoom) RoomStartScreen { startRoom = false }
        if (chats) ChatsHome({ r -> room = r }, { chats = false })
        room?.let { r -> ChatRoomScreen(r) { room = null } }
        if (bus) GoBusScreen { bus = false }
        if (emerg) GoEmergencyScreen { emerg = false }
        gomod?.let { k -> GoModuleScreen(k, { u -> gomod = null; openRaw(if (u.startsWith("/")) Cfg.SITE + u else u, GoMods.byKey(k)?.title ?: "Go") }, { gomod = null }) }
        if (notes) NotesScreen { notes = false }
        upd?.let { v -> UpdateDialog(v) { upd = null } }
        pages.lastOrNull()?.let { p -> PageScreen(p.first, p.second, { u, l -> openUrl(u, l) }, onTool = { tk, tool -> toolkit = tk; tkRole = -1; tkTool = tool }, onSheet = { kitOpen = it }, onBiz = { b -> pages = emptyList(); push(Dest.DBiz(b)) }) { pages = pages.dropLast(1) } }
        // a trade's own toolkit: a working native screen (calculators, logs, vault), reached from that trade's category page
        val tkHere = pages.lastOrNull()?.first?.let { Toolkits.forUrl(it) }
        if (tkHere != null && toolkit == null && !kitOpen) Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 128.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFFF3C969)).clickable { toolkit = tkHere }.padding(18.dp, 12.dp)) { Text("Open toolkit", style = t(14, 800, Color(0xFF1A1306))) }
        toolkit?.let { tk -> Toolkits.load(ctx, tk)?.let { spec0 -> ToolkitScreen(spec0, tkRole, tkTool) { toolkit = null; tkRole = -1; tkTool = null } } }
        // the landing's own bottom bar and Go button sit over every screen that covers the landing (the WANO admin is the only exception)
        // FAB gestures (locked spec): tap opens or closes Go, hold alternates between the shells you have, swipe opens the tray of recent screens
        val doNav: (String) -> Unit = { label ->
            Dbg.i("NAV onNav label=$label stack=${stack.size} pages=${pages.size} goOpen=$goOpen")
            fun clear() { stack = emptyList(); profile = false; adv = false; notes = false; pages = emptyList(); goOpen = false; chats = false; room = null; faithPage = null; startRoom = false; trivia = null; sport = null; bus = false; gomod = null; emerg = false; hubOpen = null; faith = false; toolkit = null; kitOpen = false; tkTool = null; search = false; menu = false; qr = false; mybiz = false; cockpitBiz = null; ctxTray = false }
            fun rec(l: String) { recents = (listOf(l) + recents.filter { it != l }).take(4) }
            when {
                label == "FabHold" -> {
                    if (hasBiz == true) { if (mybiz) { clear(); homeTick++; android.widget.Toast.makeText(ctx, "Home", android.widget.Toast.LENGTH_SHORT).show() } else { clear(); mybiz = true; rec("Business"); android.widget.Toast.makeText(ctx, "Business", android.widget.Toast.LENGTH_SHORT).show() } }
                    else android.widget.Toast.makeText(ctx, "You have one shell. List your business and hold here to switch to your business cockpit.", android.widget.Toast.LENGTH_SHORT).show()
                }
                label == "FabSwipe" -> { if (recents.size < 2 && hasBiz != true) android.widget.Toast.makeText(ctx, "Nothing recent yet. Screens you visit appear here.", android.widget.Toast.LENGTH_SHORT).show() else ctxTray = !ctxTray }
                label.equals("Business", true) -> { clear(); mybiz = true; rec("Business") }
                label.equals("Home", true) -> { clear(); homeTick++; rec("Home") }
                label.equals("Favorites", true) || label.equals("Favourites", true) -> { clear(); push(Dest.DFavs); rec("Favorites") }
                label.equals("Go", true) -> { val was = goOpen && stack.isEmpty() && pages.isEmpty() && !profile; clear(); goOpen = !was; rec("Go") }
                label.equals("Profile", true) || label.equals("Account", true) -> { clear(); profile = true; rec("Profile") }
                label.equals("Chats", true) -> { clear(); chats = true; rec("Chats") }
                else -> clear()
            }
        }
        val cover = goOpen || chats || startRoom || stack.isNotEmpty() || profile || pages.isNotEmpty() || adv || notes
        val adminUp = pages.lastOrNull()?.first?.contains("admin", true) == true
        if (!adminUp && !splash && !search) spec?.let { sp ->
            NavLayer(sp, bottom, doNav)
        }
        if (ctxTray) Box(Modifier.fillMaxSize().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { ctxTray = false }) {
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xF2101814)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(28.dp)).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val opts = (recents + (if (hasBiz == true) listOf("Business") else emptyList())).distinct().take(4)
                opts.forEachIndexed { i, l -> Text(l, style = t(14, if (i == 0) 800 else 600, if (i == 0) Color(0xFF101814) else Color.White), modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (i == 0) Color(0xFF2DD6C1) else Color(0x1FFFFFFF)).clickable { ctxTray = false; doNav(l) }.padding(16.dp, 10.dp)) }
            }
        }
        if (perfOn) PerfCheck { perfOn = false }
        if (splash) Splash(spec != null) { splash = false; if (storyMotion && !android.os.Build.FINGERPRINT.contains("generic") && !android.os.Build.MODEL.contains("sdk", true) && !actx.getSharedPreferences("wano", 0).getBoolean("story_seen", false)) story = true }
        if (story) StoryIntro { story = false }
    }
    BackHandler(enabled = profile && pages.isEmpty()) { profile = false }
}


/** Quattro and HEXA landing cards carry a long label ("FaithPrayer times, events..."): match by the hub name it starts with. */
fun quattroHexa(label: String, hubmap: Map<String, String>): Pair<String, String>? {
    val names = listOf("News & Announcements", "State of Affairs", "Barter Trade", "Free Stuff", "Classifieds", "MealShare", "Sports", "Faith", "Civic", "UID")
    val n = names.firstOrNull { label.startsWith(it) } ?: return null
    // the hub id is known from the app's own hub list, so these tiles open with no network at all; the downloaded map is only a fallback for names not listed here
    val local = mapOf("News & Announcements" to "H21", "State of Affairs" to "H15", "Barter Trade" to "H17", "Free Stuff" to "H20", "Classifieds" to "H22", "MealShare" to "H18", "Sports" to "H14", "Faith" to "H13", "Civic" to "H19")
    val r = local[n] ?: hubmap["hub:$n"] ?: hubmap[n] ?: return null
    return n to r
}

internal val FAITH_ORDER = listOf("islam","catholic","anglican","pentecostal","sda","baptist","presbyterian","methodist","salvation-army","lutheran","jehovahs-witnesses","orthodox","bahai","hindu","jewish-abayudaya","traditional")
