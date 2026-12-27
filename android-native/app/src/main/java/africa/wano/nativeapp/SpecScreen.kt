package africa.wano.nativeapp

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal fun findEid(n: Node, e: String): Node? { if (n.eid == e) return n; for (k in n.ch) findEid(k, e)?.let { return it }; return null }
private fun firstTx(n: Node): Node? { if (n.tx != null) return n; for (k in n.ch) firstTx(k)?.let { return it }; return null }
private fun collectFixed(n: Node, out: MutableList<Node>) { if (n.fixed) out.add(n) else n.ch.forEach { collectFixed(it, out) } }

/**
 * The landing, native. Layers: the page (static), the billboard (swipes, snaps, plays, shows live ads, radar), the hub orbit (turns, opens panels),
 * and the fixed header, ticker and bottom bar. One gesture handler decides between page scroll, billboard swipe, orbit turn, strip scroll and taps.
 */
@Composable
fun SpecScreen(spec0: Spec, orbit: Orbit?, topInsetPx: Int, bottomInsetPx: Int, village: String?, onSearch: () -> Unit, onNavTop: (Float) -> Unit = {}, ownNav: Boolean = true, topTick: Int = 0, onAct: (Act) -> Unit) {
    val spec = remember(spec0) { Spec(spec0.w, spec0.vh, spec0.h, spec0.bg, dropGlyphs(spec0.root, false), spec0.tkY, spec0.tkH, spec0.ac) }   // the hub pictures replace the old line glyphs: never both
    val ctx = LocalContext.current
    val d = LocalDensity.current
    val tm = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val imgs = remember { mutableStateMapOf<String, ImageBitmap>() }
    val hs = remember { mutableStateMapOf<Int, Float>() }
    val scroll = rememberScrollState()
    LaunchedEffect(topTick) { if (topTick > 0) scroll.animateScrollTo(0) }   // the Home key lands at the top, from anywhere
    val cx = remember(spec) { Cx(tm, d.density * d.fontScale, imgs, hs).also { it.pageW = spec.w } }
    val hnodes = remember(spec) { ArrayList<Node>().also { hscrolls(spec.root, it) } }
    var kitCard by remember(spec) { mutableStateOf<Node?>(null) }
    fun kitTarget(st: Node, i: Int): Float = (st.ch[i].x + st.ch[i].w / 2f - (st.x + st.w / 2f)).coerceIn(0f, max(0f, (st.hs ?: st.w) - st.w))
    fun kitNearest(st: Node): Int { val cur = hs[st.id] ?: 0f; return st.ch.indices.minByOrNull { abs(kitTarget(st, it) - cur) } ?: 0 }
    fun kitGo(st: Node, i: Int) { val from = hs[st.id] ?: 0f; val to = kitTarget(st, i); scope.launch { animate(from, to, animationSpec = tween(260)) { v, _ -> hs[st.id] = v } } }
    fun kitTitle(n: Node): String? { n.tx?.let { return it.t }; for (k in n.ch) kitTitle(k)?.let { return it }; return null }
    val fixedNodes = remember(spec) { ArrayList<Node>().also { collectFixed(spec.root, it) } }
    val track = remember(spec) { findEid(spec.root, "bbTrack") }
    val sheetN = remember(spec) { findEid(spec.root, "hmSheet") }
    val panelN = remember(spec) { findEid(spec.root, "obPanel") }
    val stageN = remember(spec) { findEid(spec.root, "obStage") }
    val roll = remember(spec) { findEid(spec.root, "rollTxt") }
    val rollText = remember(roll) { roll?.ch?.firstOrNull { it.tx != null } }
    val fabN = remember(spec) { findEid(spec.root, "fab") }
    val tkNode = remember(spec) { findEid(spec.root, "tk") }
    val navN = remember(spec) { fun f(n: Node): Node? { if (n.fixed || n.fromBottom) { val r = n.r; if (r != null && r.size == 4 && r[0] == 30f && n.h in 60f..90f && n.w > 300f) return n }; for (k in n.ch) f(k)?.let { return it }; return null }; f(spec.root) }
    val reachBar = remember(spec) { fun f(n: Node, p: List<Node>): Node? { if (n.tx?.t == "Your area" && p.size >= 2) return p.lastOrNull { it.w >= 370f && it.bg.isNotEmpty() } ?: p[p.size - 2]; for (k in n.ch) f(k, p + n)?.let { return it }; return null }; f(spec.root, emptyList()) }
    val tkTexts = remember(spec) { ArrayList<Node>().also { l -> fun g(n: Node) { if (n.tx != null) l.add(n); n.ch.forEach { g(it) } }; tkNode?.let { g(it) } } }
    var ads by remember { mutableStateOf<List<Slide>>(emptyList()) }
    var items by remember { mutableStateOf<List<TickerItem>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    val tickV = remember { mutableIntStateOf(0) }
    val nOrb = orbit?.n ?: 12
    var ang by remember(orbit) { mutableFloatStateOf(-2f * 360f / nOrb) }
    var tgt by remember(orbit) { mutableFloatStateOf(-2f * 360f / nOrb) }
    var open by remember { mutableStateOf(false) }
    val front by remember(orbit) { derivedStateOf { frontOf(ang, nOrb) } }
    val view = androidx.compose.ui.platform.LocalView.current
    var popT0 by remember { mutableLongStateOf(0L) }
    var frontSeen by remember { mutableStateOf(false) }
    val orbTick = remember { mutableIntStateOf(0) }
    LaunchedEffect(front) {
        if (!frontSeen) { frontSeen = true; return@LaunchedEffect }
        Haptic.tick(ctx, view)      // a click for every hub that lands in front
        popT0 = System.nanoTime(); repeat(24) { androidx.compose.runtime.withFrameNanos { }; orbTick.intValue++ }
    }
    val goGeo = remember(spec) { findEid(spec.root, "frCard")?.let { GoGeo(it) }?.takeIf { it.ok } }
    var goMode by remember { mutableIntStateOf(0) }
    var goKm by remember { mutableFloatStateOf(7f) }
    var goInfo by remember { mutableStateOf(false) }
    var fares by remember { mutableStateOf(Fares.DEFAULT) }
    var goShown by remember { mutableFloatStateOf(Fares.DEFAULT.of(0, 7f)) }
    val goTick = remember { mutableIntStateOf(0) }
    val fabTick = remember { mutableIntStateOf(0) }
    var hold by remember { mutableLongStateOf(0L) }
    var bbJob by remember { mutableStateOf<Job?>(null) }
    var reachOpen by remember { mutableStateOf(false) }
    var tkShut by remember { mutableStateOf(false) }   // the floating ticker's close button; it comes back once you are at the top again
    val reachA by animateFloatAsState(if (reachOpen) 1f else 0f, tween(420), label = "reach")
    var reachV by remember { mutableStateOf(0f) }
    var reachJob by remember { mutableStateOf<Job?>(null) }
    val reachMap = remember { ReachMap() }

    // the admin app posts to /v1/ticker: the phone asks again every 20 s while the landing is open, so a test post shows up without restarting
    LaunchedEffect(spec) { while (true) { Api.ticker()?.let { if (it != items) items = it }; delay(20_000) } }
    LaunchedEffect(spec, village) { ads = HOUSE_SLIDES + Api.slides((System.currentTimeMillis() / 60000).toInt(), village) }
    LaunchedEffect(items.size) { while (items.size > 1) { delay(5000); idx = (idx + 1) % items.size } }
    LaunchedEffect(front) { open = false }
    LaunchedEffect(spec) { fares = Fares.load() }
    LaunchedEffect(goMode, goKm, fares) { val to = fares.of(goMode, goKm); val from = goShown; animate(from, to, animationSpec = tween(320)) { v, _ -> goShown = v } }
    val logoTick = remember { mutableIntStateOf(0) }
    // the search bar's tools slot: four tools turn over one at a time, a tap opens them as a list (same as the web header)
    val toolsN = orbit?.tools
    val hdrC = orbit?.hdrC?.let { h -> Node(h.id, h.x, h.y, h.w, h.h, h.o, h.fixed, h.fromBottom, h.r, h.bg, h.bd, emptyList(), h.clip, h.hs, h.act, h.svg, h.img, h.bgImg, h.cv, h.tx, h.ch, h.eid, h.an, h.ell, h.rot) }
    val hdrFull = remember(spec) { fixedNodes.firstOrNull { findEid(it, "hdrBg") != null } }
    remember(hdrC) { hdrC?.let { h -> findEid(h, "tools")?.let { cx.skip.add(it.id) } }; 0 }
    val dark = LocalWano.current.dark
    val logoAcC = LocalWano.current.teal
    cx.light = !dark
    var toolsOpen by remember { mutableStateOf(false) }
    var toolIdx by remember { mutableIntStateOf(0) }
    var toolPrev by remember { mutableIntStateOf(-1) }
    var toolFlipAt by remember { mutableLongStateOf(0L) }
    var toolHold by remember { mutableLongStateOf(0L) }
    val openA by animateFloatAsState(if (toolsOpen) 1f else 0f, tween(260), label = "tools")
    run { val bc = findEid(spec.root, "brandCol"); val lg = bc?.ch?.firstOrNull { it.w > 40f && it.h > 20f && it.eid != "localityBtn" }; cx.llCx = if (lg != null) lg.x + lg.w / 2f else Float.NaN }
    val locBox = remember(spec) { findEid(spec.root, "localityLabel") }
    val locLabel = remember(spec) { findEid(spec.root, "localityLabel")?.ch?.firstOrNull { it.tx != null } }
    LaunchedEffect(village, locLabel) { if (village != null && locLabel != null) { cx.over[locLabel.id] = village.uppercase(); tickV.intValue++ } }
    // the compact header's own village name (the web's .loc2) carries the same locality, not the compiled placeholder
    val locC = remember(hdrC) { ArrayList<Node>().also { l -> fun w(n: Node) { if (n.tx != null && n.tx.t.trim().equals("your village", true)) l.add(n); n.ch.forEach { w(it) } }; hdrC?.let { w(it) } } }
    LaunchedEffect(village, locC) { if (village != null) { locC.forEach { cx.over[it.id] = village.uppercase() }; tickV.intValue++ } }
    LaunchedEffect(toolFlipAt) { repeat(9) { androidx.compose.runtime.withFrameNanos { }; logoTick.intValue++ } }
    // the rent placard counts up to 1,200 each time its page slides in (web: rentOn, 1.1s ease-out in hundreds)
    val rentTx = remember(spec) { findEid(spec.root, "rentN")?.let { firstTx(it) } }
    val rentIdx = remember(spec) { track?.ch?.indexOfFirst { findEid(it, "rentN") != null } ?: -1 }
    LaunchedEffect(rentTx, rentIdx) {
        if (rentTx == null || track == null || rentIdx < 0) return@LaunchedEffect
        var last = -1; var t0 = 0L
        while (true) {
            val cur = Math.round((cx.hs[track.id] ?: 0f) / cx.pageW)
            if (cur != rentIdx && last != rentIdx) { delay(150); last = cur; continue }
            androidx.compose.runtime.withFrameNanos { now ->
                if (cur != last) { last = cur; t0 = now }
                val p = if (cur == rentIdx) ((now - t0) / 1e6f / 1100f).coerceIn(0f, 1f) else 1f
                val e = 1f - (1f - p) * (1f - p) * (1f - p); val v = if (p < 1f) Math.round(1200f * e / 100f) * 100 else 1200
                val txt = String.format(java.util.Locale.US, "%,d", v)
                if (cx.over[rentTx.id] != txt) { cx.over[rentTx.id] = txt; tickV.intValue++ }
            }
            if (cur != rentIdx) last = cur
        }
    }
    LaunchedEffect(toolsN) { while (toolsN != null) { delay(3300); if (!toolsOpen && System.currentTimeMillis() > toolHold) { toolPrev = toolIdx; toolIdx = (toolIdx + 1) % 4; toolFlipAt = System.currentTimeMillis() } } }
    LaunchedEffect(Unit) { while (true) { delay(66); logoTick.intValue++ } }   // the logo's own animation keeps playing, like the web favicon mark
    LaunchedEffect(tgt) { while (abs(tgt - ang) >= .05f) { androidx.compose.runtime.withFrameNanos { }; ang += (tgt - ang) * .16f }; ang = tgt }
    // the search hint rolls through ideas while idle, like the web header
    LaunchedEffect(rollText) { var i = 0; while (rollText != null) { delay(3300); i = (i + 1) % HINTS.size; cx.over[rollText.id] = HINTS[i]; tickV.intValue++ } }
    // real product pictures (transparent) replace the hub glyphs; one per hub in orbit order
    LaunchedEffect(orbit) {
        val o = orbit ?: return@LaunchedEffect
        val slugs = HUB_ICONS
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            for (i in 0 until o.n) {
                val slug = slugs.getOrNull(i) ?: continue
                val bm = try { ctx.assets.open("ico/$slug.webp").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null } ?: continue
                val ib = bm.asImageBitmap()
                for (look in o.nodes[i].values) { var k = 0; fun walk(n: Node) { if (n.svg != null) { k++; if (k == 2) imgs["ico:" + n.id] = ib }; n.ch.forEach { walk(it) } }; walk(look) }
            }
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            for (slug in CAT_ICO.values.toSet()) {
                val bm = try { ctx.assets.open("ico/$slug.webp").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null } ?: continue
                imgs["cat:$slug"] = bm.asImageBitmap()
            }
        }
    }
    LaunchedEffect(spec, orbit) {
        val urls = HashSet<String>(); collect(spec.root, urls); for (h in HUB_PICS) urls.add("asset:ico/hub-$h")
        orbit?.let { o -> o.nodes.forEach { m -> m.values.forEach { collect(it, urls) } }; o.panels.forEach { p -> p?.let { collect(it.first, urls); collect(it.second, urls) } } }
        for (u in urls) {
            try {
                if (u.startsWith("asset:")) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.assets.open(u.removePrefix("asset:") + ".webp").use { BitmapFactory.decodeStream(it) } }?.let { imgs[u] = it.asImageBitmap() } }
                else if (u.startsWith("data:")) { val b = Base64.decode(u.substringAfter("base64,"), Base64.DEFAULT); BitmapFactory.decodeByteArray(b, 0, b.size)?.let { imgs[u.take(80) + u.length] = it.asImageBitmap() } }
                else { val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(u).allowHardware(false).size(CoilSize.ORIGINAL).build()); (r.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { imgs[u] = it.asImageBitmap() } }
            } catch (e: Exception) { }
        }
    }
    LaunchedEffect(ads) {
        for (s in ads) { val u = Api.mediaUrl(s.img) ?: continue; if (imgs.containsKey(u)) continue
            if (u.startsWith("asset:")) { try { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.assets.open(u.removePrefix("asset:") + ".webp").use { BitmapFactory.decodeStream(it) } }?.let { imgs[u] = it.asImageBitmap() } } catch (e: Exception) { }; continue }
            try { val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(u).allowHardware(false).size(1200).build()); (r.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { imgs[u] = it.asImageBitmap() } } catch (e: Exception) { } }
    }

    cx.goLive = goGeo != null
    val hasTk = tkNode != null && spec.tkY >= 0f && tkTexts.size >= 2      // the ticker is always in its place; with nothing posted it simply stays empty
    val tkGap = if (hasTk || tkNode == null || spec.tkY < 0f) 0f else -spec.tkH
    SideEffect {
        cx.hideTk = tkGap != 0f || tkNode != null   // the ticker is drawn by drawTicker in the front layer, never twice
        if (hasTk) { val it = if (items.isEmpty()) null else items[idx % items.size]; val k0 = it?.kind ?: ""; val t0 = it?.text ?: ""; if (cx.over[tkTexts[0].id] != k0 || cx.over[tkTexts[1].id] != t0) { cx.over[tkTexts[0].id] = k0; cx.over[tkTexts[1].id] = t0; tickV.intValue++ } }
    }
    // hub panel of the hub in front, closed or open; opening it pushes the rest of the page down by exactly its extra height
    val pp = orbit?.panels?.getOrNull(front)
    val panelRep = if (pp != null) (if (open) pp.second else pp.first) else null
    val panelDy = if (panelRep != null && panelN != null) panelRep.h - panelN.h else 0f
    cx.rep.clear(); if (panelRep != null && panelN != null) cx.rep[panelN.id] = panelRep
    cx.gaps.clear(); if (tkGap != 0f) cx.gaps.add((spec.tkY + spec.tkH - 1f) to tkGap); if (panelDy != 0f && panelN != null) cx.gaps.add((panelN.y + panelN.h) to panelDy)
    // the area control lives in the header now (tap the village): its old slot is closed up so the hub stacks sit higher
    if (reachBar != null) { cx.skip.add(reachBar.id); cx.gaps.add((reachBar.y + reachBar.h) to -(reachBar.h + 30f + 10f)) }   // the whole slot AND its grid gap close: ticker to Hub Stacks is one short step
    findEid(spec.root, "hmSheet")?.let { sh -> if (tkNode != null) cx.gaps.add((sh.y + 1f) to -10f) }   // the ticker sits closer to the sheet's curved edge
    findEid(spec.root, "frInf")?.let { cx.skip.add(it.id) }
    // "For business owners" is the headline of its section (it was left at footnote size): the two lines trade text, so the big gradient line says it and the small line carries the question
    run {
        fun byText(n: Node, s: String): Node? { if (n.tx?.t == s) return n; for (k in n.ch) byText(k, s)?.let { return it }; return null }
        val ey = byText(spec.root, "For business owners"); val hd = byText(spec.root, "Why run your business here")
        if (ey != null && hd != null) { cx.over[ey.id] = "Why run your business here"; cx.over[hd.id] = "For business owners" }
    }
    // the Go card header is the web's own: the "Go" line, the title, both description lines, and the arrow cascade beside the bike disc
    val goHdr = remember(spec) { findEid(spec.root, "frCard")?.ch?.getOrNull(0)?.takeIf { it.ch.size >= 4 } }
    val tgN = remember(spec) { findEid(spec.root, "tg") }
    var tgExtra by remember(spec) { mutableFloatStateOf(0f) }
    if (tgN != null) { cx.skip.add(tgN.id); if (tgExtra != 0f) cx.gaps.add((tgN.y + tgN.h - 1f) to tgExtra) }   // the WANO Target card is native (TargetCard.kt); whatever it grows by moves the page below it
    cx.gaps.sortBy { it.first }
    val qdBand = remember(spec) { findEid(spec.root, "qd") }
    val hxBand = remember(spec) { findEid(spec.root, "hx") }
    val ripples = remember { ArrayList<Triple<Float, Float, Long>>() }
    val pages = HERO_N + ads.size
    val hclock = remember { HeroClock() }
    cx.pageCount = pages; cx.trackId = track?.id ?: -1
    val totalGap = cx.gaps.sumOf { it.second.toDouble() }.toFloat()
    fun dyAt(y: Float): Float { var t = 0f; for ((gy, dy) in cx.gaps) if (y >= gy) t += dy; return t }

    cx.noRootBg = true; cx.rootId = spec.root.id
    var compact by remember(spec) { mutableStateOf(false) }
    LaunchedEffect(spec) { snapshotFlow { scroll.value }.collect { v -> if (v > 70f * d.density) compact = true else if (v < 20f * d.density) compact = false } }
    val hdrA by animateFloatAsState(if (compact) 1f else 0f, tween(250), label = "hdr")
    fadeTo = spec.bg
    BoxWithConstraints(Modifier.fillMaxSize().background(spec.bg)) {
        val wPx = with(d) { maxWidth.toPx() }; val hPx = with(d) { maxHeight.toPx() }
        val s = wPx / spec.w
        val mw = maxWidth
        val fixedShiftBottom = (hPx / s - spec.vh) - bottomInsetPx / s
        val topShift = topInsetPx / s
        LaunchedEffect(hPx, s, fixedShiftBottom) { fabN?.let { onNavTop(hPx - (it.y + fixedShiftBottom - 14f) * s) } }
        val bbMax = (pages - 1) * spec.w
        fun reachTo(to: Float) { reachJob?.cancel(); val from = reachV; reachJob = scope.launch { animate(from, to, animationSpec = tween(max(220, (abs(to - from) * 260).toInt()))) { v, _ -> reachV = v } } }
        LaunchedEffect(NavBus.scroll.value) {
            val k = NavBus.scroll.value ?: return@LaunchedEffect; NavBus.scroll.value = null
            val n = when (k) { "@bf" -> findEid(spec.root, "bf"); "@hub" -> findEid(spec.root, "obStage"); "@area" -> reachBar; else -> findEid(spec.root, "qd") }
            if (k == "@area") reachOpen = true
            if (n != null) scroll.animateScrollTo(((n.y + dyAt(n.y) - 96f) * s).toInt().coerceAtLeast(0))
        }
        fun goPage(p: Int) {
            val t = track ?: return; bbJob?.cancel(); val from = hs[t.id] ?: 0f; val to = p.coerceIn(0, pages) * spec.w
            bbJob = scope.launch { animate(from, to, animationSpec = tween(380)) { v, _ -> hs[t.id] = v }; if (to >= pages * spec.w) hs[t.id] = 0f }
        }
        LaunchedEffect(spec, pages) {
            while (true) { delay(250); val t = track ?: continue
                val cur = ((((hs[t.id] ?: 0f) / spec.w).roundToInt() % pages) + pages) % pages
                val dw = if (cur < HERO_N) HERO_DWELL_MS[cur] else 11000L
                if (hclock.page == cur && System.nanoTime() / 1_000_000L - hclock.t0 > dw && System.currentTimeMillis() > hold && scroll.value < 420f * s && pages > 1) goPage(((hs[t.id] ?: 0f) / spec.w).roundToInt() + 1) }
        }
        var beat = 0
        LaunchedEffect(spec) { while (true) { delay(33); val t = track ?: continue; if (scroll.value < 520f * s) cx.tick.intValue++; if (scroll.value > 200f * s && scroll.value < 2200f * s) { orbTick.intValue++; if (++beat % 2 == 0) tickV.intValue++ }; if (qdBand != null && scroll.value > (qdBand.y - 950f) * s && scroll.value < (qdBand.y + 560f) * s) { if (++beat % 2 == 0) tickV.intValue++ }; if (ripples.isNotEmpty()) tickV.intValue++ } }
        LaunchedEffect(spec) { while (true) { delay(33); val g = goGeo ?: continue; val y = (g.top + dyAt(g.top)) * s; if (scroll.value + hPx > y && scroll.value < y + (g.bottom - g.top) * s) goTick.intValue++ } }
        LaunchedEffect(spec) { while (true) { delay(33); fabTick.intValue++ } }
        fun tkPinned(): Boolean = scroll.value / s > (tkNode?.y ?: 0f) - (92f + topShift)
        fun tkDy(): Float = 80f + topShift + 12f - (tkNode?.y ?: 80f)   // floats 12 units clear of the header so its curved edge stays untouched

        fun internalAct(a: Act): Boolean {
            val l = a.label
            when {
                l.startsWith("Turn the hubs left") -> { tgt = Math.round(ang / (360f / nOrb)) * (360f / nOrb) - 360f / nOrb; return true }
                l.startsWith("Turn the hubs right") -> { tgt = Math.round(ang / (360f / nOrb)) * (360f / nOrb) + 360f / nOrb; return true }
                l.startsWith("Expand all") || l.startsWith("Show fewer") -> { open = !open; return true }
                l.equals("Faith", true) || l.equals("Civic", true) -> { val y = findEid(spec.root, if (l.equals("Faith", true)) "qd" else "hx")?.let { it.y + dyAt(it.y) } ?: return false; scope.launch { scroll.animateScrollTo(((y - 120f) * s).toInt().coerceAtLeast(0)) }; return true }
            }
            return false
        }
        fun route(a: Act) { if (!internalAct(a)) onAct(a) }

        // the page's own background: a slow warm-to-mint wash with a coral glow, fixed to the screen so content glides over it
        Canvas(Modifier.fillMaxSize().perf("bgwash")) {
            val w = size.width; val h = size.height
            if (dark) {
                drawRect(Brush.verticalGradient(0f to Color(0xFF08130F), .55f to Color(0xFF060D0A), 1f to Color(0xFF040806)))
                drawRect(Brush.radialGradient(0f to Color(0x2A2DD6C1), 1f to Color.Transparent, center = Offset(w * .12f, h * .28f), radius = w * 1.0f))
                drawRect(Brush.radialGradient(0f to Color(0x1AFF7A59), 1f to Color.Transparent, center = Offset(w * .98f, h * .78f), radius = w * 1.0f))
            } else {
                drawRect(Brush.verticalGradient(0f to Color(0xFFFBF8F2), .5f to Color(0xFFF5F2EA), 1f to Color(0xFFEFEBE0)))
                drawRect(Brush.radialGradient(0f to Color(0x3A2DD6C1), 1f to Color.Transparent, center = Offset(w * .08f, h * .26f), radius = w * 1.05f))
                drawRect(Brush.radialGradient(0f to Color(0x30FF7A59), 1f to Color.Transparent, center = Offset(w * .98f, h * .74f), radius = w * 1.05f))
                drawRect(Brush.radialGradient(0f to Color(0x24F0C860), 1f to Color.Transparent, center = Offset(w * .55f, h * .02f), radius = w * .8f))
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(
                Modifier.width(mw).height(with(d) { ((spec.h + totalGap) * s).toDp() }).pointerInput(spec, orbit, pages) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val px = down.position.x / s; val py = down.position.y / s
                        val inBb = track != null && py >= track.y && py <= track.y + track.h
                        val stageDy = stageN?.let { dyAt(it.y) } ?: 0f
                        val inOrb = orbit != null && stageN != null && py >= stageN.y + stageDy && py <= stageN.y + stageDy + stageN.h
                        val goDy = goGeo?.let { dyAt(it.top) } ?: 0f
                        val inGoSlider = goGeo != null && px >= goGeo.range!!.x - 6f && px <= goGeo.range.x + goGeo.range.w + 6f && py >= goGeo.range.y + goDy - 8f && py <= goGeo.range.y + goDy + goGeo.range.h + 8f
                        if (inGoSlider && goGeo != null) { goKm = goGeo.kmAt(px); down.consume() }
                        val rbx = reachBar?.x ?: 0f; val rby = reachBar?.y ?: 0f
                        val inReach = false
                        val inReachSlider = inReach && ReachGeo.onSlider(px - rbx, py - rby)
                        val strip = if (inBb || inOrb || inGoSlider) null else hnodes.firstOrNull { !it.fixed && it !== track && px >= it.x && px <= it.x + it.w && py >= it.y + dyAt(it.y) && py <= it.y + dyAt(it.y) + it.h }
                        val horizontal = inBb || inOrb || strip != null || inGoSlider || inReachSlider
                        var tx = 0f; var ty = 0f; var dragging = false; var moved = false; var sum = 0f; var startHs = 0f
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (inGoSlider && goGeo != null) { if (ch.changedToUp()) { ch.consume(); break }; goKm = goGeo.kmAt(ch.position.x / s); ch.consume(); continue }
                            if (ch.isConsumed && !dragging) break
                            run { val dd = ch.position - down.position; if (abs(dd.x) > slop || abs(dd.y) > slop) moved = true }   // a finger that travelled is a scroll, never a tap
                            if (ch.changedToUp()) {
                                if (dragging) {
                                    if (inReachSlider) reachTo(Math.round(reachV).toFloat())
                                    else if (inBb && track != null) { val base = (startHs / spec.w).roundToInt(); goPage(if (abs(sum) > spec.w * .12f) base + (if (sum < 0) 1 else -1) else base); hold = System.currentTimeMillis() + 3500 }
                                    else if (inOrb) tgt = Math.round(ang / (360f / nOrb)) * (360f / nOrb)
                                    else if (strip != null && strip.eid == "hbKit" && strip.ch.isNotEmpty()) kitGo(strip, kitNearest(strip))
                                } else if (inGoSlider) { break
                                } else if (inReachSlider) { reachTo(Math.round(ReachGeo.vAt(px - rbx)).toFloat()); break
                                } else if (!moved) {
                                    var done = false
                                    if (strip != null && strip.eid == "hbKit") { val sc = hs[strip.id] ?: 0f; val ci = strip.ch.indexOfFirst { px >= it.x - sc && px <= it.x - sc + it.w }; if (ci >= 0) { done = true; if (ci == kitNearest(strip)) kitCard = strip.ch[ci] else kitGo(strip, ci) } }
                                    if (reachBar != null) {
                                        if (inReach) { done = true; if (ReachGeo.onFold(px - rbx, py - rby)) reachOpen = false else if (ReachGeo.onStops(px - rbx, py - rby)) reachTo(ReachGeo.stopAt(px - rbx).toFloat()) }
                                    }
                                    if (goGeo != null) {
                                        goGeo.km?.let { kr -> if (px >= kr.x + 70f && px <= kr.x + 128f && py >= kr.y + goDy - 12f && py <= kr.y + kr.h + goDy + 12f) { goInfo = !goInfo; done = true } else if (goInfo) goInfo = false }
                                        for ((i, tab) in listOf(goGeo.tabB!!, goGeo.tabC!!).withIndex()) if (px >= tab.x && px <= tab.x + tab.w && py >= tab.y + goDy && py <= tab.y + goDy + tab.h) { goMode = i; done = true }
                                    }
                                    if (inOrb && orbit != null && stageN != null) {
                                        val i = orbitHit(orbit, ang, OrbitGeo(stageN.w), px, py - stageDy)
                                        if (i >= 0) { done = true; if (i == front) open = !open else { val base = -(i * (360f / nOrb)); val k = Math.round((ang - base) / 360f); tgt = base + k * 360f } }
                                    }
                                    if (!done && inBb && track != null) {
                                        val p = (((hs[track.id] ?: 0f) + px) / spec.w).toInt()
                                        if (p == 3) { done = true; onAct(Act(null, null, "Advertise")) } else if (p >= HERO_N && p - HERO_N < ads.size) { val a = ads[p - HERO_N]; done = true; if (a.route.isNotBlank()) onAct(Act(a.route, null, a.cta)) }
                                    }
                                    if (!done) { hit(spec.root, px, py, 0f, cx, false)?.let { route(it) } }
                                }
                                break
                            }
                            val dp = ch.positionChange()
                            if (!dragging) {
                                tx += dp.x; ty += dp.y
                                if (horizontal && abs(tx) > slop && abs(tx) > abs(ty) * (if (inGoSlider) .6f else 1f)) {
                                    dragging = true; moved = true; startHs = track?.let { hs[it.id] } ?: 0f; bbJob?.cancel(); if (inBb) hold = System.currentTimeMillis() + 8000
                                } else if (abs(tx) > slop || abs(ty) > slop) moved = true
                            }
                            if (dragging) {
                                val dx = dp.x / s
                                when {
                                    inBb && track != null -> { hs[track.id] = ((hs[track.id] ?: 0f) - dx).coerceIn(0f, bbMax); sum += dx }
                                    inOrb -> { ang += dx * .5f; tgt = ang }
                                    inGoSlider && goGeo != null -> goKm = goGeo.kmAt(ch.position.x / s)
                                    inReachSlider -> { reachJob?.cancel(); reachV = ReachGeo.vAt(ch.position.x / s - rbx) }
                                    strip != null -> hs[strip.id] = ((hs[strip.id] ?: 0f) - dx).coerceIn(0f, max(0f, strip.hs!! - strip.w))
                                }
                                ch.consume()
                            }
                        }
                    }
                }
            ) {
                if (track != null) Canvas(Modifier.perf("ticker").absoluteOffset { IntOffset((track.x * s).roundToInt(), ((track.y - topShift) * s).roundToInt()) }.size(with(d) { (track.w * s).toDp() }, with(d) { ((track.h + topShift) * s).toDp() })) {
                    cx.tick.intValue; ads.size
                    cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f; cx.anim = true
                    withTransform({ scale(s, s, Offset.Zero); translate(-track.x, -track.y + topShift) }) {
                        cx.l1 = true
                        val off = hs[track.id] ?: 0f
                        val tt = off / spec.w; val p0 = kotlin.math.floor(tt).toInt(); val pc = max(1, pages)
                        val hcur = ((tt.roundToInt() % pc) + pc) % pc; if (hclock.page != hcur) { hclock.page = hcur; hclock.t0 = System.nanoTime() / 1_000_000L }
                        // the hero stops AT the sheet: only the corners outside the sheet's curve may show it, so nothing of the hero (or its light bottom wash) lies over the sheet
                        val heroClip = androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference,
                            androidx.compose.ui.graphics.Path().apply { addRect(androidx.compose.ui.geometry.Rect(track.x, track.y - topShift, track.x + track.w, track.y + track.h)) },
                            if (sheetN == null) androidx.compose.ui.graphics.Path() else androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(sheetN.x, sheetN.y, sheetN.x + sheetN.w, sheetN.y + sheetN.h, androidx.compose.ui.geometry.CornerRadius(28f, 28f), androidx.compose.ui.geometry.CornerRadius(28f, 28f), androidx.compose.ui.geometry.CornerRadius.Zero, androidx.compose.ui.geometry.CornerRadius.Zero)) })
                        clipPath(heroClip) {
                            listOf(p0, p0 + 1).sortedByDescending { abs(it - tt) }.forEach { p ->
                                val q = min(1f, abs(p - tt)); val ci = ((p % pc) + pc) % pc; val j = ci - HERO_N
                                if (q < 1f && (ci < HERO_N || j < ads.size)) {
                                    val f = 1f + .045f * q
                                    val paint = Paint().apply { alpha = min(1f, 2f * (1f - q)) }
                                    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(track.x, track.y - topShift, track.x + track.w, track.y + track.h), paint)
                                    withTransform({ scale(f, f, Offset(track.x + track.w / 2, track.y + track.h / 2)) }) {
                                        // the billboard runs up under the status bar: the strip above it is the billboard's own top edge, mirrored, so the clock and icons sit on the picture
                                        withTransform({ scale(1f, -1f, Offset(0f, track.y)) }) { clipRect(track.x, track.y, track.x + track.w, track.y + topShift) {
                                            if (ci < HERO_N) drawHero(ci, track.x, track.y, spec.w, track.h, if (ci == hcur) (System.nanoTime() / 1_000_000L - hclock.t0) / 1000f else 0f, cx)
                                            else drawAd(ads[j], track.x, track.y, spec.w, track.h, cx) } }
                                        if (ci < HERO_N) drawHero(ci, track.x, track.y, spec.w, track.h, if (ci == hcur) (System.nanoTime() / 1_000_000L - hclock.t0) / 1000f else 0f, cx)
                                        else drawAd(ads[j], track.x, track.y, spec.w, track.h, cx)
                                    }
                                    drawContext.canvas.restore()
                                }
                            }
                        }
                        findEid(spec.root, "bbDots")?.let { drawDots(it, cx) }
                        cx.l1 = false; cx.anim = false
                    }
                }
                val cullBucket by remember { derivedStateOf { (scroll.value / (hPx * .8f)).toInt().coerceAtLeast(0) } }   // the page is recorded for a window of a few screens and re-recorded only when the scroll leaves it
                Canvas(Modifier.fillMaxSize().perf("page")) {
                    front; open; tickV.intValue; cx.anim = false; run { val b = cullBucket; val hs0 = hPx / s; cx.cullTop = b * .8f * hs0 - 1.3f * hs0; cx.cullBot = b * .8f * hs0 + 2.3f * hs0 }; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f
                    withTransform({ scale(s, s, Offset.Zero) }) {
                        val gl = goHdr?.ch?.getOrNull(3)
                        if (gl != null) cx.skip.add(gl.id)
                        drawNode(spec.root, 0f, 1f, cx, false)
                        run { // Hexa: each card has its own shade; a tap sends water-like rings across the card that was touched
                            val tints = listOf(Color(0xFFF3C969), Color(0xFFFF7A59), Color(0xFF2DD6C1), Color(0xFF4ADE80), Color(0xFF6AA8FF), Color(0xFFB48CFF))
                            hxBand?.ch?.filter { it.bg.isNotEmpty() && it.w > 150f && it.h > 100f }?.forEachIndexed { i, k ->
                                val col = tints[i % tints.size]; val yy = k.y + dyAt(k.y)
                                drawRoundRect(Brush.linearGradient(listOf(col.copy(alpha = .20f), col.copy(alpha = .04f)), Offset(k.x, yy), Offset(k.x + k.w, yy + k.h)), Offset(k.x, yy), Size(k.w, k.h), CornerRadius(20f))
                                drawRoundRect(col.copy(alpha = .30f), Offset(k.x + .5f, yy + .5f), Size(k.w - 1f, k.h - 1f), CornerRadius(20f), style = Stroke(1f))
                            }
                            // each hub's own picture on its card: Quattro on the right of the wide cards, HEXA across the empty top of the narrow ones
                            fun pic(h: String, k: Node, wide: Boolean) {
                                val im = imgs["asset:ico/hub-$h"] ?: return; val yy = k.y + dyAt(k.y)
                                val tall = !wide && im.height > im.width * 1.1f   // a portrait picture (Civic, Free Stuff) gets the whole visible strip so it is not shrunk to a sliver
                                val box = if (wide) Size(66f, 54f) else if (tall) Size(64f, 56f) else Size(64f, 44f)
                                val bx = if (wide) k.x + k.w - box.width - 14f else k.x + 14f; val by = if (wide) yy + 7f else if (tall) yy + 5f else yy + 10f   // the Quattro cards overlap like a fan: only the top 66 px of each shows, so the picture stays inside that
                                val sc = minOf(box.width / im.width, box.height / im.height); val w = im.width * sc; val hh = im.height * sc
                                drawImage(im, IntOffset.Zero, IntSize(im.width, im.height), IntOffset((bx + (box.width - w) / 2f).roundToInt(), (by + (box.height - hh) / 2f).roundToInt()), IntSize(w.roundToInt(), hh.roundToInt()), alpha = 1f)
                            }
                            qdBand?.ch?.filter { it.bg.isNotEmpty() && it.w > 150f && it.h > 100f }?.forEachIndexed { i, k -> HUB_PICS.getOrNull(i)?.let { pic(it, k, true) } }
                            hxBand?.ch?.filter { it.bg.isNotEmpty() && it.w > 150f && it.h > 100f }?.forEachIndexed { i, k -> HUB_PICS.getOrNull(4 + i)?.let { pic(it, k, false) } }
                            val now = System.currentTimeMillis()
                            ripples.removeAll { now - it.third > 1100 }
                            for ((rx, ry, t0) in ripples) {
                                val cards = ((hxBand?.ch ?: emptyList()) + (qdBand?.ch ?: emptyList())).filter { it.bg.isNotEmpty() && it.w > 150f && it.h > 100f }
                                val k = cards.firstOrNull { rx >= it.x && rx <= it.x + it.w && ry >= it.y + dyAt(it.y) && ry <= it.y + dyAt(it.y) + it.h } ?: continue
                                val yy = k.y + dyAt(k.y); val age = (now - t0).toFloat()
                                clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(k.x, yy, k.x + k.w, yy + k.h, CornerRadius(20f))) }) {
                                    for (j in 0..2) { val pr = ((age - j * 120f) / 800f); if (pr in 0f..1f) { val rad = pr * max(k.w, k.h) * 1.15f; drawCircle(Color.White.copy(alpha = .30f * (1f - pr) * (1f - pr)), rad, Offset(rx, ry), style = Stroke(3f * (1f - pr) + 1f)); if (j == 0) drawCircle(Color(0xFF9FF3E6).copy(alpha = .16f * (1f - pr)), rad * .96f, Offset(rx, ry)) } }
                                }
                            }
                        }
                        if (gl != null) { cx.skip.remove(gl.id); val an0 = cx.anim; cx.anim = true; withTransform({ translate(0f, dyAt(gl.y)) }) { drawNode(gl, 0f, 1f, cx, false) }; cx.anim = an0 }   // rides with the card: the opened hub panel pushes the card down, and the cascade goes with it
                    }
                }
                if (goGeo != null) Canvas(Modifier.absoluteOffset { IntOffset(0, ((goGeo.top + dyAt(goGeo.top)) * s).roundToInt()) }.size(mw, with(d) { ((goGeo.bottom - goGeo.top) * s).toDp() }).perf("gocard")) {
                    goTick.intValue
                    withTransform({ scale(s, s, Offset.Zero); translate(0f, -goGeo.top) }) { drawGoCard(goGeo, goMode, goKm, goShown, cx, ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f, goInfo) }
                }
                if (orbit != null && stageN != null) {
                    val g = remember(stageN) { OrbitGeo(stageN.w) }
                    Canvas(Modifier.absoluteOffset { IntOffset(0, ((stageN.y + dyAt(stageN.y)) * s).roundToInt()) }.size(mw, with(d) { (stageN.h * s).toDp() }).perf("orbit")) {
                        withTransform({ scale(s, s, Offset.Zero); translate(-stageN.x, -stageN.y) }) { orbTick.intValue; cx.anim = true; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f; val q = if (popT0 == 0L) 1f else ((System.nanoTime() - popT0) / 1e6f / 340f).coerceIn(0f, 1f); val u = q - 1f; cx.pop = .8f + .2f * (1f + 2.70158f * u * u * u + 1.70158f * u * u); drawOrbit(orbit, ang, front, g, cx) }
                    }
                }
                // the Target card sits ABOVE the page's canvas (it was under the sheet's tint, which is what greyed it)
                if (tgN != null) TargetCard(s, dark, village, { val top = (tgN.y + dyAt(tgN.y)) * s; top + tgN.h * s > scroll.value && top < scroll.value + hPx }, { h -> val e = h - tgN.h; if (abs(e - tgExtra) > .5f) tgExtra = e },
                    Modifier.absoluteOffset { IntOffset((tgN.x * s).roundToInt(), ((tgN.y + dyAt(tgN.y)) * s).roundToInt()) })
            }
        }
        // fixed layer: header, ticker pinned under it, bottom bar and the Go button stay put whatever the page does
        Canvas(Modifier.fillMaxSize().perf("fixed")) {
            tickV.intValue; logoTick.intValue; cx.logoAc = logoAcC; cx.hdrA = hdrA; cx.anim = true; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f
            withTransform({ scale(s, s, Offset.Zero) }) {
                drawRect((hdrC?.bg?.firstOrNull()?.c ?: (if (dark) Color(0xFF050A08) else Color(0xFFF4F2EC))).let { it.copy(alpha = (it.alpha * 1.05f).coerceAtMost(1f) * hdrA) }, Offset.Zero, androidx.compose.ui.geometry.Size(spec.w, topShift + 2f))   // the header runs edge to edge under the status bar once the page scrolls, in the theme's own colour
                if (ownNav) run { // the web's .nav-glass: the page fades into the background colour behind the bar so scrolling content never fights the labels
                    val gb = hPx / s; val gt = gb - (84f + bottomInsetPx / s); val base = (if (dark) Color(0xFF060C09) else Color(0xFFF6F4EF)).copy(alpha = if (dark) .88f else .92f)
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, .55f to base, 1f to base, startY = gt, endY = gb), Offset(0f, gt), androidx.compose.ui.geometry.Size(spec.w, gb - gt))
                }
                if (hasTk && tkNode != null) {
                    // one ticker, drawn here: it rides with the page until it meets the nav, then floats just clear of it (never under the header glass)
                    val yScr = tkNode.y - scroll.value / s; val pinY = 92f + topShift; val pinned = yScr <= pinY
                    if (!pinned) tkShut = false
                    // closing only sends it back to its place in the page; it is never removed
                    if (yScr < size.height / s) withTransform({ translate(0f, (if (pinned && tkShut) yScr else max(yScr, pinY)) - tkNode.y) }) {
                        drawTicker(tkNode, cx, items, tkTexts[1].tx!!, dark, pinned, !(pinned && !tkShut))
                        if (pinned && !tkShut) {
                            val xc = Offset(tkNode.x + tkNode.w - 20f, tkNode.y + tkNode.h / 2f)
                            // the close button sits where the live pill is; the pill makes way for it
                            drawCircle(if (dark) Color(0xFF16221D) else Color(0xFFE6E1D4), 11f, xc); val xi = if (dark) Color(0xFFCFE8DF) else Color(0xFF3A3A33)
                            drawLine(xi, Offset(xc.x - 4f, xc.y - 4f), Offset(xc.x + 4f, xc.y + 4f), 1.8f, cap = androidx.compose.ui.graphics.StrokeCap.Round); drawLine(xi, Offset(xc.x - 4f, xc.y + 4f), Offset(xc.x + 4f, xc.y - 4f), 1.8f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                }
                fixedNodes.forEach { n -> if (n !== tkNode && (ownNav || !n.fromBottom)) withTransform({ translate(0f, if (n.fromBottom) fixedShiftBottom else topShift) }) { drawNode(n, 0f, if (hdrC != null && n === hdrFull) 1f - hdrA else 1f, cx, true) } }
                if (hdrC != null && hdrA > .01f) withTransform({ translate(0f, topShift) }) { drawNode(hdrC, 0f, hdrA, cx, true) }   // the header as the web shows it once the page has scrolled
                // after scroll only: the compact header's lower edge carries the same thin themed seam as the bottom bar's top edge, tracing its curved corners
                run {
                    val hb = hdrC?.let { it } ; val hf = hdrFull
                    for ((hn, al) in listOf(hb to hdrA)) {   // only once the page has scrolled and the header has compacted; never on the top screen
                        if (hn == null || al <= .01f) continue
                        val top = hn.y + topShift; val hh = hn.h
                        val cr = androidx.compose.ui.geometry.CornerRadius(30f); val z = androidx.compose.ui.geometry.CornerRadius(0f)
                        val rr = androidx.compose.ui.geometry.RoundRect(hn.x, top, hn.x + hn.w, top + hh, z, z, cr, cr)
                        val up = androidx.compose.ui.geometry.RoundRect(hn.x, top - 1.6f, hn.x + hn.w, top + hh - 1.6f, z, z, cr, cr)
                        val cres = Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, Path().apply { addRoundRect(rr) }, Path().apply { addRoundRect(up) })
                        // three theme colours (mint, coral, gold) drift slowly along the edge; lighter than the bottom bar's seam
                        val ph = (cx.time / 6f) % 1f; val m = if (dark) Color(0xFF2DD6C1) else Color(0xFF0B7D70); val co = Color(0xFFFF7A59); val go = if (dark) Color(0xFFF3C969) else Color(0xFFC9962B)
                        fun at(u: Float) = listOf(m, co, go, m).let { l -> val t = ((u % 1f) + 1f) % 1f * 3f; val i = t.toInt().coerceAtMost(2); androidx.compose.ui.graphics.lerp(l[i], l[i + 1], t - i) }
                        val stops = (0..6).map { k -> val u = k / 6f; u to at(u - ph).copy(alpha = .62f * al) }.toTypedArray()
                        drawPath(cres, Brush.horizontalGradient(colorStops = stops, startX = hn.x, endX = hn.x + hn.w))
                    }
                }
                // the nav's top seam: a thin teal crescent that rides the top edge and thins away down the sides (the web's inset 2px seam), tucked behind the Go button
                if (navN != null && ownNav) withTransform({ translate(0f, fixedShiftBottom) }) {
                    val rr = androidx.compose.ui.geometry.RoundRect(navN.x, navN.y, navN.x + navN.w, navN.y + navN.h, CornerRadius(30f))
                    val cres = Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, Path().apply { addRoundRect(rr) }, Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(navN.x, navN.y + 2.4f, navN.x + navN.w, navN.y + navN.h + 2.4f, CornerRadius(30f))) })
                    drawPath(cres, if (dark) Color(0xBF2DD6C1) else Color(0xCC0B7D70))
                }
                if (toolsN != null && !toolsOpen && openA < .01f) {
                    val cl = toolsN.first; val tls = cl.ch.filter { it.eid?.startsWith("tl") == true }
                    if (tls.size == 4) withTransform({ translate(0f, topShift) }) {
                        val pf = ((System.currentTimeMillis() - toolFlipAt) / 450f).coerceIn(0f, 1f); val mid = Offset(cl.x + cl.w / 2f, cl.y + cl.h / 2f)
                        fun one(i: Int, sy: Float) { if (sy > .02f) withTransform({ scale(1f, sy, mid) }) { drawNode(tls[i], 0f, sy, cx, true) } }
                        if (toolPrev >= 0 && pf < 1f) { one(toolPrev, 1f - pf); one(toolIdx, pf) } else one(toolIdx, 1f)
                        if (toolIdx != 3) cl.ch.lastOrNull { it.eid == null && it.bg.isNotEmpty() && it.w < 14f }?.let { drawNode(it, 0f, 1f, cx, true) }
                    }
                }
            }
        }
        if (fabN != null && ownNav) Canvas(Modifier.perf("fab").absoluteOffset { IntOffset(((fabN.x - 48f) * s).roundToInt(), ((fabN.y + fixedShiftBottom - 48f) * s).roundToInt()) }.size(with(d) { ((fabN.w + 96f) * s).toDp() }, with(d) { ((fabN.h + 96f) * s).toDp() })) {
            fabTick.intValue; cx.anim = true; cx.time = ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f
            withTransform({ scale(s, s, Offset.Zero); translate(-(fabN.x - 48f), -(fabN.y - 48f)) }) { drawFab(fabN, cx, ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f) }
        }
        if (toolsN != null && (toolsOpen || openA > .01f)) {
            Canvas(Modifier.fillMaxSize().pointerInput(toolsN, dark) {
                detectTapGestures { p ->
                    val a = hit(toolsN.second, p.x / s, p.y / s - topShift, 0f, cx, true)
                    toolsOpen = false; toolHold = System.currentTimeMillis() + 7000
                    when (a?.id) {
                        "tl0" -> onSearch()
                        "tl1" -> onAct(Act(null, null, "My QR code"))
                        "tl2" -> ThemePref.set(ctx, !dark)
                        "tl3" -> onAct(Act(null, null, "Notifications"))
                    }
                }
            }) {
                val cl = toolsN.first; val k = .97f + .03f * openA
                withTransform({ scale(s, s, Offset.Zero); translate(0f, topShift - 8f * (1f - openA)); scale(k, k, Offset(cl.x + cl.w + 6f, cl.y + cl.h + 6f)) }) { drawNode(toolsN.second, 0f, openA, cx, true) }
            }
        }
        fixedNodes.forEach { n ->
            if (n === tkNode || (!ownNav && n.fromBottom)) return@forEach
            val dy = if (n.fromBottom) fixedShiftBottom else topShift
            Box(Modifier.absoluteOffset { IntOffset((n.x * s).roundToInt(), ((n.y + dy) * s).roundToInt()) }.size(with(d) { (n.w * s).toDp() }, with(d) { (n.h * s).toDp() }).pointerInput(n) {
                detectTapGestures { p ->
                    val x = n.x + p.x / s; val y = n.y + p.y / s
                    if (toolsN != null) { val cl = toolsN.first; if (x >= cl.x - 8f && x <= cl.x + cl.w + 8f && y >= cl.y - 8f && y <= cl.y + cl.h + 8f) { toolsOpen = true; toolHold = System.currentTimeMillis() + 7000; return@detectTapGestures } }
                    if (hdrC != null && n === hdrFull && hdrA > .5f) {
                        if (x >= 308f && x <= 360f && y >= 16f && y <= 62f) { onSearch(); return@detectTapGestures }
                        if (x >= 46f && x <= 250f && y >= 18f && y <= 60f) { reachOpen = !reachOpen; return@detectTapGestures }
                        hit(hdrC, x, y, 0f, cx, true)?.let { route(it) }; return@detectTapGestures
                    }
                    if (locBox != null && x >= locBox.x - 8f && x <= locBox.x + locBox.w + 40f && y >= locBox.y - 6f && y <= locBox.y + locBox.h + 8f) { reachOpen = !reachOpen; return@detectTapGestures }
                    if (roll != null && x >= roll.x - 40f && x <= roll.x + roll.w + 70f && y >= roll.y - 14f && y <= roll.y + roll.h + 14f) { onSearch(); return@detectTapGestures }
                    hit(n, x, y, 0f, cx, true)?.let { route(it) }
                }
            })
        }
        // the Go button: the compiled spec gives the fab no action, so it gets its own tap target (the door kicker)
        if (hasTk && tkNode != null && tkPinned() && !tkShut) Box(Modifier.absoluteOffset { IntOffset(((tkNode.x + tkNode.w - 40f) * s).roundToInt(), ((80f + topShift + 12f) * s).roundToInt()) }.size(with(d) { (46f * s).toDp() }, with(d) { (tkNode.h * s).toDp() }).pointerInput(Unit) { detectTapGestures { tkShut = true } })
        kitCard?.let { kc ->
            Box(Modifier.fillMaxSize().padding(bottom = with(d) { NavGeo.px.toDp() }).background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { kitCard = null } }) {
                Column(Modifier.align(androidx.compose.ui.Alignment.BottomCenter).fillMaxWidth().background(if (dark) Color(0xFF14181C) else Color.White, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).pointerInput(Unit) { detectTapGestures { } }.padding(20.dp)) {
                    androidx.compose.foundation.text.BasicText(kitTitle(kc) ?: "Details", style = androidx.compose.ui.text.TextStyle(color = if (dark) Color.White else Color(0xFF101418), fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                    Spacer(Modifier.height(14.dp))
                    Canvas(Modifier.size(with(d) { (kc.w * s).toDp() }, with(d) { (kc.h * s).toDp() }).align(androidx.compose.ui.Alignment.CenterHorizontally)) {
                        withTransform({ scale(s, s, Offset.Zero); translate(-kc.x, -kc.y) }) { drawNode(kc, 0f, 1f, cx, true) }
                    }
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.foundation.text.BasicText("Sample figures. Live ones appear as people join.", style = androidx.compose.ui.text.TextStyle(color = if (dark) Color(0xFF9AA5AE) else Color(0xFF5B6670), fontSize = 12.sp))
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        if (fabN != null && ownNav) Box(rememberFabHold().absoluteOffset { IntOffset(((fabN.x - 6f) * s).roundToInt(), ((fabN.y + fixedShiftBottom - 6f) * s).roundToInt()) }.size(with(d) { ((fabN.w + 12f) * s).toDp() }, with(d) { ((fabN.h + 6f) * s).toDp() }).pointerInput(Unit) { detectTapGestures { if (!FabState.fired) onAct(Act(null, null, "Go")) } })
        // the reach patch: a small glowing tab on the belly of the ticker. One tap unfolds the area card in front of the orbit; any scroll folds it back.
        run {
            var base by remember { mutableStateOf(0) }
            LaunchedEffect(reachOpen) { base = scroll.value }
            LaunchedEffect(Unit) { snapshotFlow { scroll.value }.collect { v -> if (reachOpen && abs(v - base) > 26f * d.density) reachOpen = false } }
        }
        if (hasTk && tkNode != null && reachA < .98f) {
            val inf = rememberInfiniteTransition(label = "tab")
            val glow by inf.animateFloat(.25f, 1f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
            val tabW = 54f; val tabH = 22f
            Canvas(Modifier.absoluteOffset { IntOffset(((spec.w / 2f - tabW / 2f) * s).roundToInt(), (((max(tkNode.y - scroll.value / s, 80f + topShift) + tkNode.h) - tabH / 2f - 1f) * s).roundToInt()) }
                .graphicsLayer { alpha = (1f - reachA) * (if (tkPinned()) 0f else 1f) }   // gone while the ticker floats, so it never marks the items it would sit over
                .size(with(d) { (tabW * s).toDp() }, with(d) { (tabH * s).toDp() })
                .pointerInput(Unit) { detectTapGestures { if (!tkPinned()) reachOpen = true } }) {
                withTransform({ scale(s, s, Offset.Zero) }) {
                    // a thin pill, like the phone's own gesture bar: it sits on the ticker's lower edge and never covers its words
                    val m = if (dark) Color(0xFF2DD6C1) else Color(0xFF0B7D70)
                    val pw = 30f; val ph = 4.5f; val px0 = (tabW - pw) / 2f; val py0 = (tabH - ph) / 2f + 5f
                    drawRoundRect(if (dark) Color(0xEB0B1814) else Color(0xEBF7FBF8), Offset(px0 - 2f, py0 - 2f), Size(pw + 4f, ph + 4f), CornerRadius((ph + 4f) / 2f))
                    drawRoundRect(m.copy(alpha = .55f + .4f * glow), Offset(px0, py0), Size(pw, ph), CornerRadius(ph / 2f))
                }
            }
        }
        // the area card drops from the header over a soft scrim; it takes no room in the page
        if (reachA > .01f) {
            androidx.activity.compose.BackHandler(reachOpen) { reachOpen = false }
            val hdrBottom = fixedNodes.filter { !it.fromBottom && it !== tkNode }.maxOfOrNull { it.y + it.h } ?: 80f
            // the card is only as tall as the room between the ticker and the nav, so the nav (and Go) stay reachable while it is open
            var fit by remember { mutableStateOf(1f) }
            LaunchedEffect(reachOpen) { if (reachOpen) { val t0 = (if (tkNode != null) max(tkNode.y - scroll.value / s, 80f + topShift) + tkNode.h else hdrBottom + topShift) + 8f; val navTop = (navN?.y ?: fabN?.y ?: 818f) + fixedShiftBottom - 8f; fit = ((navTop - t0) / REACH_H).coerceIn(.62f, 1f) } }
            val cardPx = REACH_W * s * fit; val leftPx = ((wPx - cardPx) / 2f).roundToInt(); val s0 = s
            val s = s0 * fit
            Canvas(Modifier.absoluteOffset { IntOffset(leftPx, (((if (tkNode != null) max(tkNode.y - scroll.value / s0, 80f + topShift) + tkNode.h else hdrBottom + topShift) + 8f) * s0).roundToInt()) }.size(with(d) { cardPx.toDp() }, with(d) { (REACH_H * s).toDp() })
                .graphicsLayer { translationY = -(1f - reachA) * (REACH_H * s + 60f); alpha = reachA }
                .pointerInput(Unit) { detectTapGestures { p -> val x = p.x / s; val y = p.y / s; if (ReachGeo.onFold(x, y)) reachOpen = false else if (ReachGeo.onStops(x, y)) reachTo(ReachGeo.stopAt(x).toFloat()) else if (ReachGeo.onSlider(x, y)) reachTo(Math.round(ReachGeo.vAt(x)).toFloat()) } }
                .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> reachOpen = false; scroll.dispatchRawDelta(-dy) } }
                .pointerInput(Unit) { detectHorizontalDragGestures(onDragStart = { reachJob?.cancel() }, onDragEnd = { reachTo(Math.round(reachV).toFloat()) }, onDragCancel = { reachTo(Math.round(reachV).toFloat()) }) { ch: androidx.compose.ui.input.pointer.PointerInputChange, _: Float -> reachV = ReachGeo.vAt(ch.position.x / s) } }
            ) {
                tickV.intValue; reachV; cx.tick.intValue
                withTransform({ scale(s, s, Offset.Zero) }) { drawReach(cx, reachMap, reachV, 1f, ((System.nanoTime() / 1e6) % 1_000_000L).toFloat() / 1000f, village ?: "", Locate.near.value, !dark, reachA) }
            }
        }
    }
}

/** Orbit order (see HUBS in the web page) -> picture in assets/ico. */
internal val HUB_ICONS = listOf("house", "hub-h2", "grocery", "hub-h4", "car", "phone", "briefcase", "gradcap", "mannequin", "hub-h11", "hub-h12", "hub-h10")

private val HUB_PICS = listOf("h13", "h14", "h15", "h16", "h17", "h18", "h19", "h20", "h21", "h22")

/** Inside the Quattro (qd) and HEXA (hx) cards, drop the small old glyph box (44 px / 40 px square carrying an svg). */
private fun dropGlyphs(n: Node, inBand: Boolean): Node {
    val band = inBand || n.eid == "qd" || n.eid == "hx"
    fun hasSvg(k: Node): Boolean = k.svg != null || k.ch.any { hasSvg(it) }
    val kids = n.ch.filter { !(band && it.w <= 46f && it.h <= 46f && it.w >= 36f && it.h >= 36f && hasSvg(it)) }.map { dropGlyphs(it, band) }
    return if (kids.size == n.ch.size && kids.indices.all { kids[it] === n.ch[it] }) n else Node(n.id, n.x, n.y, n.w, n.h, n.o, n.fixed, n.fromBottom, n.r, n.bg, n.bd, n.sh, n.clip, n.hs, n.act, n.svg, n.img, n.bgImg, n.cv, n.tx, kids, n.eid, n.an, n.ell, n.rot, n.vs, n.bds)
}


/** WANO's own billboard slides, drawn from the pictures supplied for the app; each opens its real hub. Server ads follow them. */
internal val HOUSE_SLIDES = listOf(
    Slide("Fresh from the market", "Food, groceries and the stalls near you.", "Open Food", "../hub-food-groceries/#/H3-001", "teal", "asset:bb/b10", "WANO", true),
    Slide("Care close to home", "Pharmacies, clinics and dentists around you.", "Open Health", "../hub-health-wellness/#/H2-001", "blue", "asset:bb/b15", "WANO", true),
    Slide("From the farm to your door", "Farm inputs, produce and services.", "Open Farming", "../hub-farming-production/#/H4-001", "gold", "asset:bb/b31", "WANO", true),
    Slide("Move, your way", "Boda, taxi, bus and freight in one place.", "Open Mobility", "../hub-mobility-auto/#/H5-001", "teal", "asset:bb/b01", "WANO", true),
    Slide("Work and money", "Banks, offices and professionals near you.", "Open Work & Money", "../hub-professional-financial/#/H7-001", "blue", "asset:bb/b20", "WANO", true),
    Slide("Learn nearby", "Schools and training around you.", "Open Education", "../hub-education-support/#/H8-001", "gold", "asset:bb/b25", "WANO", true),
    Slide("Look your best", "Barbers, salons and beauty.", "Open Fashion & Beauty", "../hub-fashion-beauty/#/H9-001", "coral", "asset:bb/b42", "WANO", true),
    Slide("Pets and animals", "Vets, supplies and care.", "Open Pets", "../hub-pets-animals/#/H10-001", "teal", "asset:bb/b38", "WANO", true)
)
