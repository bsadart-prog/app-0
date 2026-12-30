package africa.wano.nativeapp

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.absoluteOffset
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

/** Where compiled screens live. CI compiles each web screen with dom2spec (the same compiler as the landing) into one JSON per screen and theme. */
object Pages {
    const val BASE = "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/pages/"
    /** "https://site/go/Go/go-sheet.html?m=boda#x" -> "go__Go__go-sheet.html@m=boda" */
    fun key(url: String): String? = try {
        val u = java.net.URI(url); val p = u.path.trimStart('/'); if (p.isEmpty()) null else p.replace("/", "__") + (u.rawQuery?.let { "@$it" } ?: "") + (u.rawFragment?.takeIf { it.matches(Regex("/H\\d+-.*")) }?.let { "~" + it.substring(1) } ?: "")
    } catch (e: Exception) { null }
    private val mem = HashMap<String, Spec>()
    /** set once at start: compiled screens are kept on the phone, so a screen opens from disk at once and is refreshed behind the scenes */
    @Volatile var dir: java.io.File? = null
    private fun url(k: String, dark: Boolean) = BASE + java.net.URLEncoder.encode(k, "UTF-8").replace("+", "%20") + (if (dark) ".dark" else ".light") + ".json"
    private fun fileOf(ck: String) = dir?.let { java.io.File(it, ck.replace(Regex("[^A-Za-z0-9._@-]"), "_") + ".json") }
    /** downloads one screen to disk (the server sends it gzipped); true when the file is fresh */
    /** why the last load failed (shown on the failure screen, so a failure is never silent) */
    @Volatile var err: String = ""
    private fun fetch(k: String, ck: String, dark: Boolean): String? {
        var last = ""
        for (i in 1..3) {
            try {
                val c = URL(url(k, dark)).openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 45000
                val code = c.responseCode
                if (code != 200) { last = "HTTP $code"; if (code == 404) break; continue }
                val t = c.inputStream.bufferedReader().use { it.readText() }
                fileOf(ck)?.let { f -> try { f.writeText(t) } catch (e: Exception) {} }
                return t
            } catch (e: Throwable) { last = e.javaClass.simpleName + ": " + (e.message ?: "").take(80) }
            try { Thread.sleep(700L * i) } catch (e: Exception) {}
        }
        err = "download: $last"; return null
    }
    suspend fun load(url: String, dark: Boolean): Spec? = withContext(Dispatchers.IO) {
        val k = key(url) ?: return@withContext null; val ck = k + if (dark) ".d" else ".l"
        synchronized(mem) { mem[ck] }?.let { return@withContext it }
        val f = fileOf(ck)
        if (f != null && f.exists()) {
            val sp = try { unfade(fixCap(growHero(fixHeader(fixBack(SpecParser.parse(f.readText())))))) } catch (e: Throwable) { err = "saved copy: " + e.javaClass.simpleName + " " + (e.message ?: "").take(80); null }
            if (sp != null) {
                synchronized(mem) { mem[ck] = sp }
                if (System.currentTimeMillis() - f.lastModified() > 20 * 60_000L) kotlinx.coroutines.GlobalScope.launch(Dispatchers.IO) { fetch(k, ck, dark) }
                return@withContext sp
            }
        }
        val t = fetch(k, ck, dark) ?: return@withContext null
        val sp = try { unfade(fixCap(growHero(fixHeader(fixBack(SpecParser.parse(t)))))) } catch (e: Throwable) { err = "read: " + e.javaClass.simpleName + " " + (e.message ?: "").take(80); null } ?: return@withContext null
        synchronized(mem) { mem[ck] = sp }; sp
    }
    /** quietly stores the Go screens on disk right after start, so tapping Go or a module never waits for the network */
    fun warm(site: String, dark: Boolean) {
        val paths = listOf("/go/Go/go-sheet.html", "/go/Go/029-list-shopping-input.html", "/go/Go/050-browse-runners-nearby.html", "/go/Go/062-category-browse.html", "/go/Go/077-post-job.html", "/go/Go/089-search-routes.html", "/go/Go/106-post-cargo.html", "/go/Go/120-browse-charters.html", "/go/Go/134-ferry-browse.html", "/go/Go/140-speedboat-browse.html", "/go/Go/146-trackme-setup.html", "/go/GoRelay/GC-001-landing.html", "/go/GoEmergency/GE-003-goemergency-home.html")
        kotlinx.coroutines.GlobalScope.launch(Dispatchers.IO) {
            for (th in listOf(dark, !dark)) for (p in paths) {
                val k = key(site + p) ?: continue; val ck = k + if (th) ".d" else ".l"
                val f = fileOf(ck); if (f != null && f.exists() && System.currentTimeMillis() - f.lastModified() < 6 * 3600_000L) continue
                fetch(k, ck, th)
            }
        }
    }
}

private fun fixedOf(n: Node, out: MutableList<Node>) { if (n.fixed) out.add(n) else n.ch.forEach { fixedOf(it, out) } }

/** Any WANO screen, drawn natively from its compiled spec. Links go back to the host (onLink gets an absolute url); nothing here is a web view. */
@Composable
internal fun PageScreen(url: String, title: String, onLink: (String, String) -> Unit, live: GoLive? = null, onMap: () -> Unit = {}, onTool: (String, String) -> Unit = { _, _ -> }, onSheet: (Boolean) -> Unit = {}, onBiz: (Biz) -> Unit = {}, onBack: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val d = LocalDensity.current; val tm = rememberTextMeasurer()
    var spec by remember { mutableStateOf<Spec?>(null) }   // kept across a theme flip: the new theme swaps in the moment it is ready
    var failed by remember(url) { mutableStateOf(false) }
    var wa by remember(url) { mutableStateOf<WaReq?>(null) }
    var xr by remember(url) { mutableStateOf<XReq?>(null) }
    var capOrg by remember(url) { mutableStateOf(androidx.compose.ui.geometry.Offset(.5f, .85f)) }   // where the tap landed: the sheet grows from there
    var cap by remember(url) { mutableStateOf<Node?>(null) }   // the sheet a button opened on the web, read at compile time
    val link: (String, String) -> Unit = { h, tt -> onLink(try { java.net.URI(url).resolve(h).toString() } catch (e: Exception) { h }, tt) }   // the sheet a data-a button of the web opens (call, message, book, report...)
    var tryN by remember { mutableIntStateOf(0) }
    LaunchedEffect(url, c.dark, tryN) { failed = false; Pages.err = ""; val l = Pages.load(url, c.dark); if (l != null) { spec = l; Pages.load(url, !c.dark) } else if (spec == null) failed = true }   // the other theme is fetched behind it, so the flip is instant
    val me = remember { Any() }
    LaunchedEffect(spec) { val sp0 = spec; Accent.stack.removeAll { it.first === me }; if (sp0 != null) accentOf(sp0)?.let { Accent.stack.add(me to it) } }
    DisposableEffect(Unit) { onDispose { Accent.stack.removeAll { it.first === me } } }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        val base = spec
        if (base == null) {
            Box(Modifier.fillMaxSize().then(if (failed) Modifier.padding(24.dp) else Modifier), contentAlignment = Alignment.Center) {
                if (!failed) SkeletonScreen()
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("This screen could not open. Check your data and try again.", style = t(15, 700, c.text))
                    Text("It is built from the live site; if the page is new it appears after the next screen build.", style = t(12, 500, c.muted), modifier = Modifier.padding(top = 6.dp))
                    if (Pages.err.isNotBlank()) Text(Pages.err, style = t(11, 500, c.muted), modifier = Modifier.padding(top = 8.dp))
                    Text("Try again", style = t(14, 700, c.teal), modifier = Modifier.padding(top = 14.dp).clickable { tryN++ })
                }
            }
        } else {
            val sp = if (live == null) base else remember(base, live.mode, live.km, live.barX, live.cls, live.hv, live.bk, live.dialP, live.riders, live.dlH, live.fares, live.dest, live.focus, c.dark) { live.view(base, tm, d.density * d.fontScale, !c.dark) }
            val spNow by rememberUpdatedState(sp)
            if (live != null) LaunchedEffect(live.cls, live.hv, live.bk, live.mode) {
                val target = live.dialSel().toFloat()
                val an = androidx.compose.animation.core.Animatable(live.dialP)
                if (kotlin.math.abs(live.dialP - target) > 1.5f) live.dialP = target else an.animateTo(target, androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { live.dialP = value }
            }
            val imgs = remember(base) { mutableStateMapOf<String, ImageBitmap>() }
            val hs = remember(base) { mutableStateMapOf<Int, Float>() }
            val gctx = androidx.compose.ui.platform.LocalGraphicsContext.current
            val cx = remember(base) { Cx(tm, d.density * d.fontScale, imgs, hs).also { it.pageW = sp.w; it.skipInert = true; it.light = !c.dark; it.gctx = gctx } }
            // the expertise picker: what was chosen is written into the field itself, so a chosen row is visibly locked in
            LaunchedEffect(base, xr) {
                fun xs(n: Node, out: MutableList<Node>) { val x = n.act?.let { xParse(it) }; if (x != null && x.kind != "go" && x.roles.startsWith("[")) out.add(n) else n.ch.forEach { xs(it, out) } }
                fun firstTx(n: Node): Node? = if (n.tx != null) n else n.ch.firstNotNullOfOrNull { firstTx(it) }
                val l = ArrayList<Node>(); xs(base.root, l)
                for (f in l) { val x = xParse(f.act!!)!!; val tn = firstTx(f) ?: continue; val sel = xSel(ctx, x.hub)
                    val names = try { val a = org.json.JSONArray(x.roles); (0 until a.length()).flatMap { i -> val rs = a.getJSONArray(i).getJSONArray(2); (0 until rs.length()).map { rs.getJSONArray(it) } }.filter { sel.contains(it.getString(0)) }.map { it.getString(1) } } catch (e: Exception) { emptyList() }
                    if (names.isEmpty()) cx.over.remove(tn.id) else cx.over[tn.id] = "✓  " + names.take(2).joinToString(", ") + (if (names.size > 2) "  +" + (names.size - 2) else "")
                }
                cx.redraw.intValue++
            }
            val fixed = ArrayList<Node>().also { fixedOf(sp.root, it) }.filter { !it.fromBottom }   // the bar and Go button are the landing's, laid over the screen by NavLayer
            // the banner of a category page: pictures from the admin app, found here by walking to the first big rounded card under the page content
            var heroOn by remember(base) { mutableStateOf(false) }; val extTick = remember(base) { mutableIntStateOf(0) }
            var kitSel by remember(base) { mutableStateOf<Node?>(null) }
            var kitCard by remember(base) { mutableStateOf<KCard?>(null) }
            val kitRoute = remember(url) { Regex("#/(H\\d{1,3}-C\\d{1,2})").find(url)?.groupValues?.get(1) }
            val art = remember(kitRoute) { if (live == null) HeroArt.load(ctx, kitRoute) else null }; var picsOn by remember(base) { mutableStateOf(false) }
            LaunchedEffect(base, art) { if (art != null) base.hl?.let { hl -> if (hl.cur < hl.tall) androidx.compose.animation.core.Animatable(hl.cur).animateTo(hl.tall, androidx.compose.animation.core.tween(520, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { hl.setExtra(value); extTick.intValue++; cx.redraw.intValue++ } } }
            val kitNat = remember(kitRoute) { kitRoute?.let { KitData.forRoute(ctx, it) } }
            cx.nativeKit = kitNat != null && live == null
            LaunchedEffect(kitCard) { onSheet(kitCard != null || kitSel != null) }
            LaunchedEffect(base) {
                val cat = Regex("#/(H\\d{1,3}-C\\d{1,2})").find(url)?.groupValues?.get(1) ?: return@LaunchedEffect
                fun inContent(n: Node): Node? = if (n.eid == "app-content") n else n.ch.firstNotNullOfOrNull { inContent(it) }
                fun hasTx(n: Node): Boolean = n.tx != null || n.ch.any { hasTx(it) }
                fun hero(n: Node): Node? = null
                val hn = base.hl?.hero ?: findHero(base.root) ?: return@LaunchedEffect
                val bms = ArrayList<ImageBitmap>()
                for (u in Api.heroPics(cat)) try {
                    val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(u).allowHardware(false).size(1000).build())
                    (r.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { bms.add(it.asImageBitmap()) }
                } catch (e: Exception) { }
                if (bms.isNotEmpty()) { cx.heroId = hn.id; cx.heroImgs = bms; heroOn = bms.size > 1; cx.redraw.intValue++
                    // pictures were pushed onto this banner: it opens up to take them, smoothly, and everything under it moves down with it
                    picsOn = true; base.hl?.let { hl -> if (hl.cur < hl.tall) androidx.compose.animation.core.Animatable(hl.cur).animateTo(hl.tall, androidx.compose.animation.core.tween(520, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { hl.setExtra(value); extTick.intValue++; cx.redraw.intValue++ } } }
            }
            // a Go module's landing picture: where the module has more than one picture, the icon keeps its own and the landing shows the rest in turn (never the same picture twice)
            LaunchedEffect(base) {
                fun pic(n: Node): Node? = if (n.img?.startsWith("asset:goico/") == true && n.w >= 140f && n.h >= 90f) n else n.ch.firstNotNullOfOrNull { pic(it) }
                val hn = pic(base.root) ?: return@LaunchedEffect
                val set = GO_HERO[hn.img!!.removePrefix("asset:goico/")] ?: return@LaunchedEffect
                val bms = set.mapNotNull { s -> try { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.assets.open("goico/$s.webp").use { BitmapFactory.decodeStream(it) } }?.asImageBitmap() } catch (e: Exception) { null } }
                if (bms.isNotEmpty()) { cx.heroPlain = true; cx.heroId = hn.id; cx.heroImgs = bms; heroOn = bms.size > 1; cx.redraw.intValue++ }
            }
            LaunchedEffect(base) {
                val urls = HashSet<String>(); collect(base.root, urls); if (live != null) { urls.addAll(GoLive.DIAL_URLS); urls.addAll(GoLive.EMG_URLS) }
                for (u in urls) try {
                    if (u.startsWith("asset:")) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.assets.open(u.removePrefix("asset:") + ".webp").use { BitmapFactory.decodeStream(it) } }?.let { imgs[u] = it.asImageBitmap() } }
                    else if (u.startsWith("data:")) { val b = Base64.decode(u.substringAfter("base64,"), Base64.DEFAULT); BitmapFactory.decodeByteArray(b, 0, b.size)?.let { imgs[u.take(80) + u.length] = it.asImageBitmap() } }
                    else { val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(java.net.URI(url).resolve(u).toString()).allowHardware(false).size(1200).build()); (r.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { imgs[u] = it.asImageBitmap() } }
                } catch (e: Exception) { }
            }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val wPx = with(d) { maxWidth.toPx() }; val hPx = with(d) { maxHeight.toPx() }
                val s = wPx / sp.w; val sc = rememberScrollState(); if (live != null) LaunchedEffect(live.topTick) { if (live.topTick > 0) sc.animateScrollTo(0) }
                val rip = remember { androidx.compose.animation.core.Animatable(1f) }; var ripPt by remember { mutableStateOf(Offset.Zero) }; val ripScope = androidx.compose.runtime.rememberCoroutineScope()   // every tap answers with a soft ring under the finger
                fun go(x: Float, y: Float, fixedPass: Boolean) {
                    val sp = spNow
                    Dbg.i("go x=$x y=$y s=$s fixedPass=$fixedPass scroll=${sc.value} live=${live != null} fixedN=${fixed.size} vh=${sp.vh} hPx=$hPx")
                    // the "WANO | Go" pill in the Go header is one button with two jobs: WANO takes you back to the category screen, Go opens the module switcher. Checked first, whatever sits under the finger.
                    run { val px = x / s; val py = (y + (if (fixedPass) 0f else sc.value.toFloat())) / s
                        if (live != null && py in 38f..98f && px in 108f..304f) { if (px < 232f) onBack() else live.switcher = true; return }
                    }
                    if (live != null && !fixedPass && live.tap(sp, x / s, (y + sc.value) / s)) return
                    // category screens: the "WANO | Category ⌄" pill is two buttons. The logo (left third) goes to the hub home, the rest opens the category switcher. Both come from the compiled pill, never a guess.
                    if (live == null && fixedPass) {
                        fun pillOf(n: Node): Node? = if (n.act?.sheet != null && n.y < 70f && n.w in 150f..260f && n.h in 30f..60f) n else n.ch.firstNotNullOfOrNull { pillOf(it) }
                        fun homeOf(n: Node): String? = if (n.act?.href?.startsWith("#/H") == true && n.act.label.contains("Hub home")) n.act.href else n.ch.firstNotNullOfOrNull { homeOf(it) }
                        val pill = fixed.firstNotNullOfOrNull { pillOf(it) }
                        if (pill != null) { val px = x / s; val py = y / s
                            if (px >= pill.x && px <= pill.x + pill.w && py >= pill.y - 4f && py <= pill.y + pill.h + 4f) {
                                val home = if (px < pill.x + pill.w * .36f) pill.act?.sheet?.let { homeOf(it) } else null
                                if (home != null) { link(home, title); return }
                                pill.act?.sheet?.let { cap = it; return }
                            }
                        } else if (y / s in 9f..53f && x / s in 107f..311f) android.widget.Toast.makeText(ctx, "Refreshing. Try again in a moment.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    val a = if (fixedPass) fixed.asReversed().firstNotNullOfOrNull { n -> hit(n, x / s, (y / s) - (if (n.fromBottom) hPx / s - sp.vh else 0f), 0f, cx, true) }
                            else hit(sp.root, x / s, (y + sc.value) / s, 0f, cx, false)
                    Dbg.i("hit -> " + (if (a == null) "null" else "id=${a.id} sheet=${a.sheet != null} href=${a.href}"))
                    if (a == null) {
                        // the web draws its own round back arrow top-left and a Go button in the bar; neither carries an action in the compiled screen
                        val fx = x / s; val fy = if (fixedPass) y / s else (y + sc.value) / s
                        val fab = findEid(sp.root, "fab")
                        val kitN = if (!fixedPass && live == null) findEid(sp.root, "hbKit") else null
                        val kitCard = kitN?.let { kn -> kn.ch.getOrNull(cx.kitCurS.intValue.coerceIn(0, (kn.ch.size - 1).coerceAtLeast(0))) }
                        if (kitN != null && kitCard != null && fx >= kitCard.x - (cx.hs[kitN.id] ?: 0f) && fx <= kitCard.x - (cx.hs[kitN.id] ?: 0f) + kitCard.w && fy >= kitCard.y && fy <= kitCard.y + kitCard.h) { kitSel = kitCard; return }
                        if (fixedPass && fab != null && fx >= fab.x - 6f && fx <= fab.x + fab.w + 6f && (y / s) - (hPx / s - sp.vh) >= fab.y - 6f) { if (FabState.fired) { } else if (live != null) onBack() else onLink(java.net.URI(url).resolve("go-sheet.html").toString(), "Go") }
                        else if (fixedPass) { go(x, y, false) }   // nothing fixed was hit: the tap belongs to the page underneath
                        else if (live != null && fx in 105f..305f && fy in 40f..115f) live.switcher = true   // the "WAN Go" pill picks the Go module, as on the web
                        else if (fx <= 78f && fy <= 84f) onBack()
                        else if (x >= ctx.resources.displayMetrics.widthPixels - 78f * s && fy <= 84f) { Dbg.i("THEME toggle (corner)"); ThemePref.set(ctx, !c.dark) }   // the round sun/moon button in the Go header, as on the web
                        return
                    }
                    if (a.id != null && a.id.startsWith("af")) { val sp0 = ctx.getSharedPreferences("wano", 0); sp0.edit().putStringSet("saved.af", (sp0.getStringSet("saved.af", emptySet()) ?: emptySet()) + (title + "|" + a.label)).apply(); android.widget.Toast.makeText(ctx, "Saved on this phone", android.widget.Toast.LENGTH_SHORT).show(); return }
                    if (a.id == "close") { cap = null; return }
                    if (a.id == "back") { onBack(); return }
                    if (a.id == "theme") { Dbg.i("THEME toggle dark=${c.dark}"); ThemePref.set(ctx, !c.dark); return }   // the web's "Light / dark" row
                    a.sheet?.let { capOrg = androidx.compose.ui.geometry.Offset((x / ctx.resources.displayMetrics.widthPixels).coerceIn(0f, 1f), (y / hPx).coerceIn(0f, 1f)); cap = it; return }
                    waParse(a)?.let { wa = it; return }
                    xParse(a)?.let { if (it.kind == "go") { if (xSel(ctx, it.hub).isNotEmpty()) link("#/" + it.cat + "-R", "Operations cockpit") else { android.widget.Toast.makeText(ctx, "Select your expertise first", android.widget.Toast.LENGTH_SHORT).show(); xr = it } } else xr = it; return }
                    val h = a.href
                    if (h != null && (!h.startsWith("#") || h.startsWith("#/H")) && !h.startsWith("javascript") && !h.startsWith("tel:") && !h.startsWith("mailto:")) onLink(try { java.net.URI(url).resolve(h).toString() } catch (e: Exception) { h }, a.label.ifBlank { title })
                    else if (h != null && (h.startsWith("tel:") || h.startsWith("mailto:"))) try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(h))) } catch (e: Exception) { }
                }
                val hph = remember(sp) { var f = false; fun w(n: Node) { if (n.eid?.startsWith("hph") == true) f = true; n.ch.forEach { w(it) } }; w(sp.root); f }
                val heroTick = remember { mutableIntStateOf(0) }
                LaunchedEffect(hph, heroOn) { if (hph || heroOn) while (true) { kotlinx.coroutines.delay(60); cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f; heroTick.intValue++ } }
                Box(Modifier.fillMaxSize().verticalScroll(sc)) {
                    // the page is cut into tiles, each kept as its own cached layer, so scrolling only slides finished pictures instead of re-drawing thousands of shapes, shadows and gradients every frame
                    val extNow = extTick.intValue; val tileH = 520f; val nT = kotlin.math.ceil(sp.h / tileH).toInt().coerceAtLeast(1)
                    Column(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().pointerInput(base) {
                        awaitPointerEventScope { while (true) { val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final); val ch = e.changes.firstOrNull() ?: continue
                            if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Release) Dbg.i("PAGE release x=${ch.position.x} y=${ch.position.y} consumed=${ch.isConsumed} scroll=${sc.value}") } }
                    }.pointerInput(base) {
                        var inBar = false; var inDial = false; var acc = 0f
                        if (live != null) detectHorizontalDragGestures(
                            onDragStart = { o -> val b = findEid(spNow.root, "ghBar"); val x = o.x / s; val y = o.y / s; inBar = b != null && x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h
                                val dl = findEid(spNow.root, "ghCls")?.takeIf { it.h > 0f && live.mode != 2 } ?: findEid(spNow.root, "ghHv")?.takeIf { it.h > 0f && live.mode == 2 }; inDial = dl != null && x >= dl.x && x <= dl.x + dl.w && y >= dl.y - 6f && y <= dl.y + dl.h; acc = 0f },
                            onDragEnd = { if (inDial && Math.abs(acc / s) > 28f) live.dialStep(if (acc < 0) 1 else -1); inBar = false; inDial = false }, onDragCancel = { inBar = false; inDial = false },
                            onHorizontalDrag = { ch, dx -> if (inDial) { ch.consume(); acc += dx }; if (inBar) { ch.consume(); live.barX = (live.barX - dx / s).coerceIn(0f, live.barMax(spNow)) } })
                    }.pointerInput(base) {
                        // every sideways row of a compiled screen now moves under the finger (the roulette snaps card by card, chip rows run free)
                        var tgt: Node? = null; val vt = androidx.compose.ui.input.pointer.util.VelocityTracker(); var startI = 0
                        fun kt(n: Node, i: Int) = (n.ch[i].x + n.ch[i].w / 2f - (n.x + n.w / 2f)).coerceIn(0f, maxOf(0f, (n.hs ?: n.w) - n.w))
                        fun nearest(n: Node): Int { val cur = cx.hs[n.id] ?: 0f; return n.ch.indices.minByOrNull { Math.abs(kt(n, it) - cur) } ?: 0 }
                        fun settle(n: Node, vx: Float = 0f) { if (n.eid != "hbKit" || n.ch.isEmpty()) return; val cur0 = cx.hs[n.id] ?: 0f; val proj = cur0 - vx * .2f; val i = n.ch.indices.minByOrNull { Math.abs(kt(n, it) - proj) }!!.coerceIn(startI - 2, startI + 2).coerceIn(0, n.ch.size - 1); val from = cx.hs[n.id] ?: 0f; val to = kt(n, i); cx.kitCurS.intValue = i
                            ripScope.launch { androidx.compose.animation.core.animate(from, to, animationSpec = androidx.compose.animation.core.tween(260)) { v, _ -> cx.hs[n.id] = v } } }
                        detectHorizontalDragGestures(
                            onDragStart = { o -> val x = o.x / s; val y = o.y / s; val l = ArrayList<Node>(); hscrolls(spNow.root, l)
                                vt.resetTracking(); tgt = l.filter { x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h && (it.hs ?: 0f) > it.w + 1f && it.eid != "bbTrack" }.minByOrNull { it.w * it.h }; tgt?.let { if (it.eid == "hbKit") startI = nearest(it) } },
                            onDragEnd = { val vx = vt.calculateVelocity().x / s; tgt?.let { settle(it, vx) }; tgt = null }, onDragCancel = { tgt?.let { settle(it) }; tgt = null },
                            onHorizontalDrag = { ch, dx -> vt.addPosition(ch.uptimeMillis, ch.position); tgt?.let { n -> ch.consume(); cx.hs[n.id] = ((cx.hs[n.id] ?: 0f) - dx / s).coerceIn(0f, maxOf(0f, (n.hs ?: n.w) - n.w)); if (n.eid == "hbKit" && n.ch.isNotEmpty()) cx.kitCurS.intValue = nearest(n) } })
                    }.pointerInput(base) {
                        // the distance slider: a finger on it sets the value at once and then follows, like the web's range input
                        if (live == null) return@pointerInput   // an awaitEachGesture that returns before it suspends spins the main thread forever
                        awaitEachGesture {
                            val lv = live ?: return@awaitEachGesture
                            val d0 = awaitFirstDown(requireUnconsumed = false)
                            val sr = lv.sliderRect(spNow) ?: return@awaitEachGesture
                            val px = d0.position.x / s; val py = d0.position.y / s
                            if (py < sr[1] - 14f || py > sr[1] + sr[3] + 14f || px < sr[0] - 12f || px > sr[0] + sr[2] + 12f) return@awaitEachGesture
                            lv.km = lv.kmAtX(sr, px); d0.consume()
                            // follow the finger and swallow the release too: the tap handler under this one otherwise fires on lift and snaps the slider to where the finger left it
                            while (true) { val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull { it.id == d0.id } ?: break; ch.consume(); if (!ch.pressed) break; lv.km = lv.kmAtX(sr, ch.position.x / s) }
                        }
                    }.pointerInput(base) {
                        // a box that scrolls inside itself (the web's overflow-y:auto sheets): a vertical drag that starts on it moves its content, not the page
                        awaitEachGesture {
                            val d0 = awaitFirstDown(requireUnconsumed = false)
                            val px = d0.position.x / s; val sy = (d0.position.y - sc.value) / s; val cy = d0.position.y / s
                            val fl = ArrayList<Node>(); fixed.forEach { vscrolls(it, fl, true) }
                            val pl = ArrayList<Node>(); vscrolls(spNow.root, pl, false)
                            val tgt = (fl.filter { px >= it.x && px <= it.x + it.w && sy >= it.y && sy <= it.y + it.h } + pl.filter { px >= it.x && px <= it.x + it.w && cy >= it.y && cy <= it.y + it.h }).minByOrNull { it.w * it.h } ?: return@awaitEachGesture
                            val moved = awaitVerticalTouchSlopOrCancellation(d0.id) { ch, _ -> ch.consume() } ?: return@awaitEachGesture
                            Dbg.i("VSCROLL start node=${tgt.id} vs=${tgt.vs} at=${cx.vy[tgt.id] ?: 0f}")
                            cx.vy[tgt.id] = ((cx.vy[tgt.id] ?: 0f) - moved.positionChange().y / s).coerceIn(0f, tgt.vs)
                            while (true) { val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull { it.id == moved.id } ?: break; ch.consume(); if (!ch.pressed) break; cx.vy[tgt.id] = ((cx.vy[tgt.id] ?: 0f) - ch.positionChange().y / s).coerceIn(0f, tgt.vs) }
                        }
                    }.pointerInput(base) { detectTapGestures { o -> go(o.x, o.y - sc.value, fixed.isNotEmpty()) } }) {
                        for (i in 0 until nT) {
                            val top = i * tileH; val hh = minOf(tileH, sp.h - top)
                            Canvas(Modifier.fillMaxWidth().height(with(d) { (hh * s).toDp() }).graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.perf("tile")) {
                            cx.redraw.intValue; if ((hph || heroOn) && i < 2) heroTick.intValue
                                clipRect(0f, 0f, size.width, size.height) {
                                    withTransform({ scale(s, s, Offset.Zero); translate(0f, -top) }) { drawRect(sp.bg, size = androidx.compose.ui.geometry.Size(sp.w, sp.h)); drawNode(sp.root, 0f, 1f, cx, false) }
                                }
                            }
                        }
                    }
                    if (live == null) LiveBizStrip(kitRoute, sp.ac ?: c.teal, onBiz)
                    }
                    if (live == null && art != null && !picsOn) base.hl?.let { hl ->
                        val e = extTick.intValue; val prog = ((hl.hero.h - hl.fit) / hl.tall).coerceIn(0f, 1f)
                        if (prog > 0.02f) Box(Modifier.absoluteOffset { androidx.compose.ui.unit.IntOffset((hl.hero.x * s).roundToInt(), (hl.hero.y * s).roundToInt()) }.width(with(d) { (hl.hero.w * s).toDp() }).height(with(d) { (hl.hero.h * s).toDp() }), contentAlignment = androidx.compose.ui.Alignment.BottomEnd) {
                            androidx.compose.foundation.Image(art, null, Modifier.padding(end = 12.dp, bottom = 6.dp).height(with(d) { ((hl.hero.h - hl.fit + 30f) * s).toDp() }).widthIn(max = with(d) { (hl.hero.w * .5f * s).toDp() }).graphicsLayer { alpha = prog }, contentScale = androidx.compose.ui.layout.ContentScale.Fit, alignment = androidx.compose.ui.Alignment.BottomEnd)
                        }
                    }
                    if (live != null) GoFields(live, sp, s, c.dark) { onMap() }
                    if (live != null) GoEmStrip(sp, s, onLink)
                    if (kitNat != null && live == null) findEid(sp.root, "hbKit")?.let { kn ->
                        val dn = findEid(sp.root, "hbDots"); val bot = maxOf(kn.y + kn.h, (dn?.let { it.y + it.h } ?: 0f)) + 6f
                        Box(Modifier.absoluteOffset { androidx.compose.ui.unit.IntOffset(0, (kn.y * s).roundToInt()) }.width(with(d) { (sp.w * s).toDp() }).height(with(d) { ((bot - kn.y) * s).toDp() })) {
                            KitRoulette(kitNat, sp.ac ?: c.teal) { kitCard = it }
                        }
                    }
                }
                // the Go button with its animated rings, the same drawing as the landing's
                val fabN: Node? = null
                if (fabN != null) {
                    val tick = remember { mutableIntStateOf(0) }
                    LaunchedEffect(base) { while (true) { kotlinx.coroutines.delay(33); tick.intValue++ } }
                    val fy = fabN.y + (hPx / s - sp.vh)
                    Box(rememberFabHold().absoluteOffset { androidx.compose.ui.unit.IntOffset(((fabN.x - 6f) * s).roundToInt(), ((fy - 6f) * s).roundToInt()) }.size(with(d) { ((fabN.w + 12f) * s).toDp() }, with(d) { ((fabN.h + 6f) * s).toDp() }))
                    Canvas(Modifier.absoluteOffset { androidx.compose.ui.unit.IntOffset(((fabN.x - 48f) * s).roundToInt(), ((fy - 48f) * s).roundToInt()) }.size(with(d) { ((fabN.w + 96f) * s).toDp() }, with(d) { ((fabN.h + 96f) * s).toDp() })) {
                        tick.intValue; cx.anim = true; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f
                        withTransform({ scale(s, s, Offset.Zero); translate(-(fabN.x - 48f), -(fabN.y - 48f)) }) { drawFab(fabN, cx, cx.time) }
                    }
                }
                kitCard?.let { kc -> KitSheetN(kc, sp.ac ?: c.teal, Toolkits.forUrl(url)?.let { tk -> KIT_TOOL[tk]?.firstOrNull { kc.title.lowercase().contains(it.first) }?.second }, { kitCard = null }, { tool -> kitCard = null; Toolkits.forUrl(url)?.let { onTool(it, tool) } }, { kitCard = null; val kn = findEid(sp.root, "hbKit"); if (kn != null) ripScope.launch { sc.animateScrollTo(((kn.y + kn.h + 70f) * s).roundToInt()) } }) }
                kitSel?.let { cd -> KitSheet(cd, cx, s, Toolkits.forUrl(url), { kitSel = null }, { tool -> kitSel = null; Toolkits.forUrl(url)?.let { onTool(it, tool) } }, { kitSel = null; val kn = findEid(sp.root, "hbKit"); if (kn != null) ripScope.launch { sc.animateScrollTo(((kn.y + kn.h + 70f) * s).roundToInt()) } }) }
                // the header never lets the page's words run behind it: a band of the page's own colour sits under the pill and its buttons
                run { val hb = fixed.filter { !it.fromBottom && it.y < 140f && it.h < 140f }.maxOfOrNull { it.y + it.h } ?: 0f
                    if (hb > 0f) Canvas(Modifier.fillMaxSize()) { withTransform({ scale(s, s, Offset.Zero) }) { drawRect(Brush.verticalGradient(0f to sp.bg, ((hb - 8f) / (hb + 30f)) to sp.bg, ((hb + 8f) / (hb + 30f)) to sp.bg.copy(alpha = .5f), 1f to sp.bg.copy(alpha = 0f), startY = 0f, endY = hb + 30f), Offset.Zero, androidx.compose.ui.geometry.Size(sp.w, hb + 30f)) } } }
                // fixed header/nav: drawn only, it never takes touches, so the page keeps its scrolling and taps reach the page or the nav through one handler above
                if (fixed.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
                    withTransform({ scale(s, s, Offset.Zero) }) {
                        run { // the web's nav-glass: content fades into the page colour behind the bar so it never fights the labels
                            val gb = hPx / s; val gt = gb - 84f; val base = (if (c.dark) Color(0xFF060C09) else Color(0xFFF6F4EF)).copy(alpha = if (c.dark) .88f else .92f)
                            if (false) drawRect(Brush.verticalGradient(0f to Color.Transparent, .55f to base, 1f to base, startY = gt, endY = gb), Offset(0f, gt), androidx.compose.ui.geometry.Size(sp.w, gb - gt))
                        }
                        fixed.forEach { n -> withTransform({ translate(0f, if (n.fromBottom) hPx / s - sp.vh else 0f) }) { drawNode(n, 0f, 1f, cx, true) } } }
                }
                // the logo's map pin breathes on the web: two rings leave it in turn. Drawn natively over the header, on its own small layer.
                run {
                    fun logoOf(n: Node): Node? = if (n.svg != null && n.y < 120f && n.h in 10f..40f && n.w in 36f..120f && n.svg.vb.size >= 4 && n.svg.vb[2] in 280f..360f) n else n.ch.firstNotNullOfOrNull { logoOf(it) }
                    val logo = fixed.firstNotNullOfOrNull { logoOf(it) }
                    if (logo != null) {
                        var tt by remember { mutableFloatStateOf(0f) }
                        LaunchedEffect(logo) { while (true) { androidx.compose.runtime.withFrameNanos { tt = (it / 1_000_000L % 1_000_000L) / 1000f } } }
                        val ring = sp.ac ?: c.teal; cx.logoAc = ring; LaunchedEffect(logo) { if (cx.skipAnim.add(logo.id)) cx.redraw.intValue++ }
                        Canvas(Modifier.fillMaxSize()) {
                            val px = (logo.x + logo.w * .86f) * s; val py = (logo.y + logo.h * .80f) * s   // the pin's tip: the ripples spread on the ground beneath it
                            drawCircle(Color(0xFFF27D6B), logo.h * .085f * s * (1f + .3f * kotlin.math.sin(tt * 2.6f).coerceAtLeast(0f)), Offset(px, (logo.y + logo.h * .42f) * s))
                            for (k in 0..1) { val p = ((tt / 2.4f) + k * .5f) % 1f; val rw = (logo.h * .10f + logo.h * .75f * p) * s; val rh = rw * .36f
                                drawOval(ring.copy(alpha = .6f * (1f - p)), Offset(px - rw, py - rh), androidx.compose.ui.geometry.Size(rw * 2f, rh * 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f * s * (1f - p * .6f))) }
                        }
                    }
                }
                run {   // the Go landing's little map, live like the web's: the route's dots flow, riders drift, rings leave the green dot
                    val mv = live?.mapSvg
                    val mapN = if (live != null && mv != null) remember(spNow) { findGoMap(spNow.root) } else null
                    if (mapN != null && mv != null) {
                        val mcx = remember(base) { Cx(tm, d.density * d.fontScale, imgs, hs).also { it.pageW = spNow.w; it.light = !c.dark; it.anim = true } }
                        var mt by remember { mutableFloatStateOf(0f) }
                        val vis = (mapN.y + mapN.h) * s - sc.value > 0f && mapN.y * s - sc.value < hPx
                        LaunchedEffect(vis) { if (vis) while (true) { androidx.compose.runtime.withFrameNanos { mt = (it / 1_000_000L % 1_000_000L) / 1000f } } }
                        Canvas(Modifier.fillMaxSize()) { mt; mcx.time = mt
                            clipRect(0f, 96f * s, size.width, size.height) { withTransform({ translate(0f, -sc.value.toFloat()); scale(s, s, Offset.Zero) }) { drawLiveSvg(mv, mapN, mcx) } } }
                    }
                }
                cap?.let { sn ->
                    val bizI = remember(sn) { if (isBizSheet(sn)) bizInfo(sn) else null }
                    if (bizI != null) {
                        var bpage by remember(sn) { mutableStateOf(false) }
                        DisposableEffect(Unit) { SheetUp.n.intValue++; onDispose { SheetUp.n.intValue-- } }
                        BizSheet(bizI, cx, capOrg, bpage, { bpage = it }, { cap = null }, { a -> waParse(a)?.let { wa = WaReq(it.verb, bizI.name, it.cat.ifBlank { bizI.cat }) } }, { nm -> sheetByName(base.root, nm)?.let { cap = it } })
                    } else {
                    DisposableEffect(Unit) { SheetUp.n.intValue++; onDispose { SheetUp.n.intValue-- } }   // a sheet covers the bottom bar, as on the web
                    val off0 = hPx / s - sp.vh; val offB = if (off0 < 0f && sn.y <= 12f) 0f else off0
                    val off = if (sn.y > 12f) offB - maxOf(0f, ((sn.y + sn.h + offB) * s - (hPx - NavGeo.px - 12f * d.density)) / s) else offB   // a bottom sheet is lifted until its last line clears the bar and the Go button   // a full-height sheet hangs from the top; a bottom sheet (sign in, pickers) rides up so it clears the bar and the Go button
                    Canvas(Modifier.fillMaxSize().padding(bottom = with(d) { NavGeo.px.toDp() }).pointerInput(sn) { detectTapGestures { o -> val a = hit(sn, o.x / s, o.y / s - off, 0f, cx, true); if (a != null && a.id == "theme") ThemePref.set(ctx, !c.dark) else if (a == null || a.id == "close") cap = null else if (a.sheet != null) cap = a.sheet else { cap = null; val h = a.href; if (h != null && (!h.startsWith("#") || h.startsWith("#/H")) && !h.startsWith("javascript")) link(h, a.label) else waParse(a)?.let { wa = it } } } }) {
                        withTransform({ scale(s, s, Offset.Zero); translate(0f, off) }) { drawNode(sn, 0f, 1f, cx, true) }
                    }
                    }
                }
                wa?.let { r -> WaSheet(r, { wa = null }, link) }
                xr?.let { r -> ExpertSheet(r, { xr = null }) }
            }
        }
    }
}

private fun findGoMap(n: Node): Node? = if (n.svg != null && n.svg.vb.size >= 4 && n.svg.vb[2] == 360f && n.svg.vb[3] == 96f) n else n.ch.firstNotNullOfOrNull { findGoMap(it) }


internal val KIT_TOOL = mapOf(
    "fabrication" to listOf("job card" to "order", "gate quote" to "est", "material" to "compare", "site visit" to "measure"),
    "construction" to listOf("milestone" to "paymile", "money goes" to "cost", "licensed" to "hirepro", "site start" to "stages"),
    "realestate" to listOf("listings compared" to "compare", "buying a plot" to "diligence", "rent guide" to "upfront", "title verified" to "verify"),
    "hardware" to listOf("materials basket" to "shoplist", "cement price" to "compare", "delivery" to "delivery", "stock check" to "buycheck"),
)

/** the front roulette card, opened up the way the web hub opens it: a price card becomes a chart with range buttons, an options card becomes a picker, anything else shows the card itself */
@Composable
private fun KitSheet(cd: Node, cx: Cx, s: Float, tk: String?, onClose: () -> Unit, onTool: (String) -> Unit, onList: () -> Unit) {
    val c = LocalWano.current; val d = LocalDensity.current
    BackHandler { onClose() }
    fun texts(n: Node, o: MutableList<Node>) { if (n.tx != null && n.tx.t.isNotBlank()) o.add(n); n.ch.forEach { texts(it, o) } }
    val tl = remember(cd) { ArrayList<Node>().also { texts(cd, it) } }
    val title = tl.firstOrNull()?.tx?.t ?: ""
    val big = tl.maxByOrNull { it.tx!!.fs }?.takeIf { it.tx!!.fs >= 17f && Regex("\\d").containsMatchIn(it.tx!!.t) }
    val sub = if (big != null) tl.firstOrNull { it !== big && it.tx!!.fs < big.tx!!.fs && it.y > big.y }?.tx?.t ?: "" else ""
    val hasLine = remember(cd) { kitHasSvg(cd) }
    // option pills: short texts sharing a row, each on its own rounded chip
    val pills = remember(cd) { kitPills(cd) }
    val pillT = pills.map { pv -> ArrayList<Node>().also { texts(pv, it); if (pv.tx != null) it.add(pv) }.firstOrNull()?.tx?.t ?: "" }.filter { it.isNotBlank() }
    var pick by remember(cd) { mutableIntStateOf(0) }
    var range by remember(cd) { mutableIntStateOf(0) }
    val kind = if (big != null && (hasLine || Regex("UGX|USh|Shs|\\$").containsMatchIn(big.tx!!.t))) 1 else if (pillT.size >= 2) 2 else 0
    val tool = tk?.let { k -> KIT_TOOL[k]?.firstOrNull { title.lowercase().contains(it.first) }?.second }
    val none = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val ink = c.text; val acc = Color(0xFFF3C969)
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(indication = null, interactionSource = none) { onClose() }) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.bg).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { }.padding(20.dp, 18.dp, 20.dp, 132.dp)) {
            Text(title.lowercase().replaceFirstChar { it.uppercase() }, style = t(20, 800, ink))
            Spacer(Modifier.height(10.dp))
            if (kind == 1) {
                val bt = big!!.tx!!.t
                val cur = Regex("([\\d,]+(?:\\.\\d+)?)\\s*([kKmM])?").find(bt)?.let { m -> (m.groupValues[1].replace(",", "").toFloatOrNull() ?: 0f) * (when (m.groupValues[2].lowercase()) { "k" -> 1e3f; "m" -> 1e6f; else -> 1f }) } ?: 0f
                val weeks = intArrayOf(4, 12, 26, 52)
                Text(bt, style = t(30, 800, ink)); if (sub.isNotBlank()) Text(sub, style = t(14, 500, ink.copy(alpha = .65f)))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for ((i, w) in weeks.withIndex()) Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (range == i) acc else c.surface2).clickable { range = i }.padding(12.dp, 7.dp)) { Text("$w weeks", style = t(13, 700, if (range == i) Color(0xFF1A1306) else ink)) } }
                Spacer(Modifier.height(12.dp))
                val ser = remember(cur, sub, range) { kitSeries(cur, sub, weeks[range], title + weeks[range]) }
                Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                    val lo = ser.min(); val hi = ser.max(); val sp = maxOf(hi - lo, (lo + hi) / 2f * .08f).coerceAtLeast(1f); val mn = (lo + hi) / 2f - sp / 2f
                    fun pt(i: Int) = Offset(i * size.width / (ser.size - 1), size.height - 12f - ((ser[i] - mn) / sp) * (size.height - 28f))
                    val ln = androidx.compose.ui.graphics.Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1 until ser.size) lineTo(pt(i).x, pt(i).y) }
                    val ar = androidx.compose.ui.graphics.Path().apply { addPath(ln); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                    drawPath(ar, Brush.verticalGradient(listOf(acc.copy(alpha = .35f), acc.copy(alpha = 0f))))
                    drawPath(ln, acc, style = Stroke(width = 4f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawCircle(acc, 9f, pt(ser.size - 1))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Low ${kitMoney(bt, ser.min())}", style = t(12, 600, ink.copy(alpha = .6f))); Text("High ${kitMoney(bt, ser.max())}", style = t(12, 600, ink.copy(alpha = .6f))) }
            } else if (kind == 2) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for ((i, p) in pillT.withIndex()) Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (pick == i) acc else c.surface2).clickable { pick = i }.padding(16.dp, 10.dp)) { Text(p, style = t(15, 700, if (pick == i) Color(0xFF1A1306) else ink)) } }
                Spacer(Modifier.height(10.dp)); Text("$title: ${pillT.getOrElse(pick) { "" }}", style = t(14, 500, ink.copy(alpha = .7f)))
            } else {
                val k = 1.25f
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Canvas(Modifier.size(with(d) { (cd.w * k * s).toDp() }, with(d) { (cd.h * k * s).toDp() })) { withTransform({ scale(s * k, s * k, Offset.Zero); translate(-cd.x, -cd.y) }) { drawNode(cd, 0f, 1f, cx, false) } } }
            }
            Spacer(Modifier.height(16.dp))
            if (tool != null) { Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface2).clickable { onTool(tool) }.padding(16.dp), contentAlignment = Alignment.Center) { Text("Open the tool for this", style = t(16, 700, ink)) }; Spacer(Modifier.height(10.dp)) }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(acc).clickable { onList() }.padding(16.dp), contentAlignment = Alignment.Center) { Text(if (kind == 2) "Ask nearby: ${pillT.getOrElse(pick) { "" }}" else "Get quotes from nearby", style = t(16, 800, Color(0xFF1A1306))) }
            Spacer(Modifier.height(8.dp))
            Text("Figures update as more people join.", style = t(12, 500, ink.copy(alpha = .6f)), modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** the web's own sample price curve: seeded by the card's name, ends at today's figure, leans up or down by the percentage in the caption */
internal fun kitSeries(cur: Float, sub: String, weeks: Int, key: String): List<Float> {
    var h = 2166136261L; for (ch in key) { h = (h xor ch.code.toLong()) * 16777619L and 0xFFFFFFFFL }
    fun rnd(): Float { h = (h xor (h shl 13)) and 0xFFFFFFFFL; h = h xor (h ushr 17); h = (h xor (h shl 5)) and 0xFFFFFFFFL; return ((h % 10000L).toFloat() / 10000f) }
    val pm = Regex("(\\d+(?:\\.\\d+)?)\\s*%").find(sub)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
    val l = sub.lowercase(); val sg = if (Regex("\\b(down|fall|falls|drop|ease|eases|lower|less|cheaper)\\b").containsMatchIn(l)) -1f else if (Regex("\\b(up|rise|rises|more|higher|grow|grows)\\b").containsMatchIn(l)) 1f else 0f
    val tot = sg * pm / 100f * Math.sqrt((weeks / 4f).toDouble()).toFloat()
    val start = cur / (1f + tot); val n = 26
    return List(n) { i -> if (i == n - 1) cur else { val f = i / (n - 1f); start + (cur - start) * f + (rnd() - .5f) * .05f * cur * Math.sin(Math.PI * f).toFloat() } }
}
internal fun kitMoney(sample: String, v: Float): String { val pre = Regex("^[^\\d]*").find(sample)?.value ?: ""; return pre + Math.round(v).toString().replace(Regex("\\B(?=(\\d{3})+(?!\\d))"), ",") }

private fun kitHasSvg(n: Node): Boolean = n.svg != null || n.ch.any { kitHasSvg(it) }
private fun kitPills(cd: Node): List<Node> {
    val o = ArrayList<Node>()
    fun f(n: Node) {
        val chip = n.r != null && n.h in 14f..44f && n.w < 150f && (n.tx != null || n.ch.any { it.tx != null })
        if (chip) o.add(n) else n.ch.forEach { f(it) }
    }
    f(cd)
    return o.filter { pv -> o.count { kotlin.math.abs(it.y - pv.y) < 4f } >= 2 }
}


/** Landing pictures for modules that have several: the icon is the module's own picture, so the landing carries the others. */
internal val GO_HERO = mapOf(
    "goemergency" to listOf("gotow", "goassistroad", "goassistbike"),
    "gofreight" to listOf("gofreight", "gofreightb"),
)
