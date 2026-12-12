package africa.wano.nativeapp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.debounce
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

/**
 * WANO Target, native. A one-for-one port of the web card (landing/home/home-preview.html, "WANO Target"):
 * audience wheel, District / Sub-county / Village wheels, the sketch map with animated arcs, up to seven targets,
 * the delivery note and "Save this plan". The geography is the same localities export the web card reads
 * (home/geo/index.json plus one file per district); the plan is kept on the phone under wano.target.draft,
 * exactly as the web keeps it. All sizes below are the web's CSS pixels, scaled by [s].
 */
private const val MAX = 7
private const val OTHERV = "Other villages"
private const val H = 38f
private val SLOTS = listOf(196f to 54f, 266f to 92f, 300f to 166f, 206f to 190f, 146f to 136f, 122f to 60f, 96f to 198f)
private val HOME = 58f to 112f

private class Tgt(val v: String, val s: String, val d: String, val slot: Int, val born: Double) { var died = -1.0 }
private class Sub(val n: String, val v: List<String>)
private class Dist(val n: String, val f: String?, var subs: List<Sub>?)

private val tgGeoCache = HashMap<String, List<Sub>>()

private fun glyph(k: String): Path? = TG_GLYPH[k]?.let { d -> try { PathParser().parsePathString(d).toPath() } catch (e: Exception) { null } }

private suspend fun fetchGeo(ctx: android.content.Context, name: String): String? = withContext(Dispatchers.IO) {
    val f = java.io.File(ctx.filesDir, "tg-$name")
    fun net(): Boolean = try {
        val c = java.net.URL("${Cfg.SITE}/home/geo/$name").openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 30000; c.setRequestProperty("user-agent", Cfg.UA)
        if (c.responseCode == 200) { val tmp = java.io.File(f.path + ".tmp"); c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o, 64 * 1024) } }; tmp.renameTo(f) } else false
    } catch (e: Exception) { false }
    val had = f.exists() && f.length() > 20
    if (!had) net()
    val txt = try { if (f.exists()) f.readText() else null } catch (e: Exception) { null }
    if (had) launch { net() }
    txt
}

private fun parseSubs(txt: String): List<Sub> {
    val a = JSONObject(txt).getJSONArray("s"); val out = ArrayList<Sub>()
    for (i in 0 until a.length()) {
        val o = a.getJSONObject(i); val v = o.getJSONArray("v"); val names = ArrayList<String>(v.length())
        for (j in 0 until v.length()) { val e = v.get(j); names.add(if (e is JSONArray) e.optString(0) else e.toString()) }
        out.add(Sub(o.getString("n"), names))
    }
    return out
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TargetCard(s: Float, dark: Boolean, village: String?, inView: () -> Boolean, onHeight: (Float) -> Unit, modifier: Modifier = Modifier) {
    val d = LocalDensity.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tm = rememberTextMeasurer()
    fun U(v: Float) = with(d) { (v * s).toDp() }
    fun S(v: Float) = with(d) { (v * s).toSp() }
    val ink = if (dark) Color(0xFFEEF7F4) else Color(0xFF10201B)
    val faint = if (dark) Color(0xADEEF7F4) else Color(0xB310201B)
    val line = if (dark) Color(0x12FFFFFF) else Color(0x1A0A1410)
    val cardBg = if (dark) Color(0x8C0E1614) else Color(0xBFFFFFFF)
    val halo = if (dark) Color(0xFF0B1512) else Color(0xFFF7F5EE)
    val teal = Color(0xFF2DD6C1)
    fun st(fs: Float, w: Int = 400, c: Color = ink) = TextStyle(fontFamily = Figtree, fontSize = S(fs), fontWeight = wt(w), color = c, platformStyle = PlatformTextStyle(includeFontPadding = false), lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))

    // ---- state -----------------------------------------------------------------------------------------------------------
    var aud by remember { mutableIntStateOf(0) }
    val a = TG_AUD[aud]
    val tc by androidx.compose.animation.animateColorAsState(a.c, tween(500), label = "tc")
    var org by remember { mutableStateOf(village?.takeIf { it.isNotBlank() } ?: "Your village") }
    var orgManual by remember { mutableStateOf(false) }
    LaunchedEffect(village) { if (!orgManual && !village.isNullOrBlank() && village != org) org = village }
    var orgOpen by remember { mutableStateOf(false) }
    var orgQ by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { delay(400); if (active && !inView()) active = false } }   // the wheels re-lock when the card scrolls away, as on the web

    var dists by remember { mutableStateOf(TG_GEO0.map { g -> Dist(g.first, null, g.second.map { Sub(it.first, it.second) }) }) }
    var dI by remember { mutableIntStateOf(0) }; var sI by remember { mutableIntStateOf(1) }; var vI by remember { mutableIntStateOf(0) }
    var geoVer by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {   // the real district list: the same localities export the web card reads
        try {
            val txt = fetchGeo(ctx, "index.json") ?: return@LaunchedEffect
            val arr = JSONObject(txt).getJSONArray("d"); if (arr.length() == 0) return@LaunchedEffect
            val l = ArrayList<Dist>(); for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); l.add(Dist(o.getString("n"), o.optString("f"), null)) }
            dists = l; val k = l.indexOfFirst { it.n == "Kampala" }; dI = if (k < 0) 0 else k; sI = 0; vI = 0; geoVer++
        } catch (e: Exception) { }
    }
    val dist = dists.getOrNull(dI)
    LaunchedEffect(dists, dI) {
        val dd = dists.getOrNull(dI) ?: return@LaunchedEffect
        if (dd.subs == null && dd.f != null) {
            val got = tgGeoCache[dd.f]
            val subs = got ?: try { fetchGeo(ctx, dd.f + ".json")?.let { parseSubs(it) } } catch (e: Exception) { null }
            if (subs != null) tgGeoCache[dd.f] = subs
            dd.subs = subs ?: listOf(Sub("Unavailable", listOf("Try again later")))
            geoVer++; sI = 0; vI = 0
        }
    }
    geoVer
    val subs = dist?.subs
    val sub = subs?.getOrNull(sI)
    val vname = sub?.v?.getOrNull(vI)

    val tg = remember { mutableStateListOf<Tgt>().also { l -> listOf(Triple("Kampala", "", "Ggaba"), Triple("Wakiso", "", "Kasenyi"), Triple("Wakiso", "", "Lutembe")).forEachIndexed { i, x -> l.add(Tgt(x.third, x.second, x.first, i, -10.0)) } } }
    val n = tg.count { it.died < 0 }
    val has = vname != null && sub != null && tg.any { it.died < 0 && it.v == vname && it.d == dist?.n && it.s == sub.n }
    val canAdd = vname != null && !has && n < MAX

    fun add() {
        val dd = dist ?: return; val ss = sub ?: return; val v = vname ?: return
        if (n >= MAX || has) return
        val used = tg.filter { it.died < 0 }.map { it.slot }; var slot = 0; while (slot in used) slot++
        tg.add(Tgt(v, if (ss.n == OTHERV) "" else ss.n, dd.n, slot, System.nanoTime() / 1e9))
    }
    fun rm(t: Tgt) { t.died = System.nanoTime() / 1e9; scope.launch { delay(520); tg.remove(t) } }

    var height by remember { mutableFloatStateOf(0f) }
    Column(
        modifier.width(U(380f)).onSizeChanged { height = it.height / s; onHeight(it.height / s) }
            .clip(RoundedCornerShape(U(26f)))
            .drawBehind {
                drawRect(cardBg)
                drawRect(Brush.radialGradient(0f to tc.copy(alpha = .16f), 1f to Color.Transparent, center = Offset(size.width * .8f, 0f), radius = size.width * .8f))
            }
            .border(U(1f), line, RoundedCornerShape(U(26f)))
            .padding(start = U(13f), end = U(13f), top = U(13f), bottom = U(14f)),
        verticalArrangement = Arrangement.spacedBy(U(12f))
    ) {
        // ---- origin ---------------------------------------------------------------------------------------------------------
        Column(Modifier.padding(bottom = U(10f)).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(U(33f)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(U(8f))) {
                Text("Your business is in", style = st(13f, 400, Color(0xFF9AA8A2)))
                Row(
                    Modifier.height(U(33f)).clip(RoundedCornerShape(U(16.5f))).background(tc.copy(alpha = .14f)).border(U(1f), tc, RoundedCornerShape(U(16.5f)))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { orgOpen = !orgOpen; orgQ = "" }.padding(horizontal = U(12f)),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(U(8f))
                ) {
                    Text(org, style = st(14f, 700), maxLines = 1)
                    Text("Change", style = st(11.5f, 500).copy(textDecoration = TextDecoration.Underline), modifier = Modifier.alpha(.75f))
                }
            }
            if (orgOpen) {
                LaunchedEffect(Unit) { Geo.load(ctx) }
                val res = remember(orgQ, Geo.idx) { if (orgQ.trim().length < 2) emptyList() else Geo.search(orgQ.trim(), 0.3476, 32.5825).take(6) }
                Column(Modifier.padding(top = U(8f)), verticalArrangement = Arrangement.spacedBy(U(6f))) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(U(99f))).border(U(1f), line, RoundedCornerShape(U(99f))).padding(horizontal = U(12f), vertical = U(7f))) {
                        if (orgQ.isEmpty()) Text("Type your village", style = st(13f, 500, faint))
                        BasicTextField(orgQ, { orgQ = it }, textStyle = st(13f, 500), singleLine = true, cursorBrush = SolidColor(tc), modifier = Modifier.fillMaxWidth())
                    }
                    res.forEach { g ->
                        Text(g.n + if (g.d.isNotBlank()) " · ${g.d}" else "", style = st(13f, 500), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(U(99f))).border(U(1f), line, RoundedCornerShape(U(99f))).clickable { org = g.n; orgManual = true; orgOpen = false }.padding(horizontal = U(12f), vertical = U(7f)))
                    }
                }
            }
        }

        // ---- sketch map -----------------------------------------------------------------------------------------------------
        Box(Modifier.fillMaxWidth().height(U(232.8f)).clip(RoundedCornerShape(U(20f))).background(tc.copy(alpha = .06f)).border(U(1f), tc.copy(alpha = .22f), RoundedCornerShape(U(20f)))) {
            var tick by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) { while (true) { withFrameNanos { tick++ } } }
            val homeLabel = if (org == "Your village") "Your business" else org + " " + a.home
            val arcPath = remember { HashMap<Int, android.graphics.Path>() }
            Canvas2(tick) { now ->
                val k = min(size.width / 360f, size.height / 236f); val ox = (size.width - 360f * k) / 2f; val oy = (size.height - 236f * k) / 2f
                fun X(x: Float) = ox + x * k
                fun Y(y: Float) = oy + y * k
                for (gx in 0..360 step 40) drawLine(tc.copy(alpha = .07f), Offset(X(gx.toFloat()), Y(0f)), Offset(X(gx.toFloat()), Y(236f)), 1f)
                for (gy in 0..236 step 40) drawLine(tc.copy(alpha = .07f), Offset(X(0f), Y(gy.toFloat())), Offset(X(360f), Y(gy.toFloat())), 1f)
                if (a.water) {
                    val p = Path().apply { moveTo(X(150f), Y(176f)); cubicTo(X(170f), Y(140f), X(236f), Y(150f), X(292f), Y(132f)); cubicTo(X(350f), Y(114f), X(350f), Y(150f), X(360f), Y(188f)); lineTo(X(360f), Y(236f)); lineTo(X(138f), Y(236f)); cubicTo(X(132f), Y(210f), X(138f), Y(192f), X(150f), Y(176f)); close() }
                    drawPath(p, tc.copy(alpha = .13f))
                    val lt = tm.measure("Lake Victoria", TextStyle(fontFamily = Figtree, fontSize = (8.5f * k / density).sp, letterSpacing = (.12f * 8.5f * k / density).sp, color = ink.copy(alpha = .7f)))
                    drawText(lt, topLeft = Offset(X(236f), Y(226f) - lt.size.height * .78f))
                }
                val dash = PathEffect.dashPathEffect(floatArrayOf(2f * k, 5f * k))
                listOf(40f, 86f, 132f).forEach { r -> drawCircle(tc.copy(alpha = .12f), r * k, Offset(X(HOME.first), Y(HOME.second)), style = Stroke(1f, pathEffect = dash)) }
                val dash2 = PathEffect.dashPathEffect(floatArrayOf(2f * k, 3f * k))
                SLOTS.forEach { sl -> drawCircle(tc.copy(alpha = .4f), 5f * k, Offset(X(sl.first), Y(sl.second)), style = Stroke(1f * k, pathEffect = dash2)) }
                // home: a pulse ring and the coral dot
                run { val u = ((now / 2.8) % 1.0).toFloat(); val e = 1f - (1f - u).pow(1.8f); drawCircle(teal.copy(alpha = .8f * (1f - e)), 7f * k * (.6f + 2.0f * e), Offset(X(HOME.first), Y(HOME.second)), style = Stroke(1.2f * k)) }
                drawCircle(Color(0xFFFF7A59), 5.5f * k, Offset(X(HOME.first), Y(HOME.second)))
                label(this, tm, homeLabel, X(HOME.first - 14f), Y(HOME.second + 20f), 10.5f * k, 500, ink, halo, k, false)
                // targets
                tg.forEach { t ->
                    val sl = SLOTS[t.slot]; val age = now - t.born
                    val al = (if (t.died >= 0) 1.0 - (now - t.died) / .48 else min(1.0, age / .45)).coerceIn(0.0, 1.0).toFloat()
                    if (al <= 0f) return@forEach
                    val prog = (1f - (1f - min(1.0, age / .9).toFloat()).pow(3f)).coerceIn(0f, 1f)
                    val mx = (HOME.first + sl.first) / 2f; val my = (HOME.second + sl.second) / 2f - min(40f, abs(sl.first - HOME.first) * .26f + 12f)
                    val full = Path().apply { moveTo(X(HOME.first), Y(HOME.second)); quadraticBezierTo(X(mx), Y(my), X(sl.first), Y(sl.second)) }
                    val pm = PathMeasure(); pm.setPath(full, false); val len = pm.length
                    val seg = Path(); pm.getSegment(0f, len * prog, seg, true)
                    drawPath(seg, tc.copy(alpha = al), style = Stroke(1.6f * k, cap = StrokeCap.Round))
                    val u = (((now - t.slot * .3) / (2.4)) % 1.0).toFloat().let { if (it < 0) it + 1f else it }; val e = 1f - (1f - u).pow(1.8f)
                    drawCircle(tc.copy(alpha = .8f * (1f - e) * al), 6f * k * (.6f + 2.0f * e), Offset(X(sl.first), Y(sl.second)), style = Stroke(1.2f * k))
                    drawCircle(tc.copy(alpha = al), 4f * k, Offset(X(sl.first), Y(sl.second)))
                    val end = sl.first > 250f
                    label(this, tm, t.v, if (end) X(sl.first - 8f) else X(sl.first + 8f), Y(sl.second + 3.5f), 9.5f * k, 400, ink.copy(alpha = al), halo.copy(alpha = al), k, end)
                    val dur = 2.6 + t.slot * .3; val ph = now - t.slot * .3
                    if (ph >= 0 && prog >= 1f) { val f = ((ph % dur) / dur).toFloat(); val pos = pm.getPosition(len * f); drawCircle(Color.White.copy(alpha = al), 2.3f * k, pos) }
                }
            }
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = U(10f), bottom = U(8f)).height(U(26f)).clip(RoundedCornerShape(U(13f)))
                    .background(if (dark) Color(0x770E1614) else Color(0xA2FFFFFF)).border(U(1f), tc.copy(alpha = .4f), RoundedCornerShape(U(13f))).padding(horizontal = U(10f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(buildAnnotatedString {
                    if (n > 0) { append("Your ad hits "); withStyle(SpanStyle(color = tc, fontWeight = wt(500))) { append("$n") }; append(" target" + if (n > 1) "s" else "") } else append("Add a village to aim your ad.")
                }, style = st(11.5f))
            }
        }

        // ---- activate -------------------------------------------------------------------------------------------------------
        Box(Modifier.padding(vertical = U(12f)).fillMaxWidth()) {
            val pulse = remember { Animatable(0f) }
            LaunchedEffect(active) { if (!active) while (true) { pulse.snapTo(0f); pulse.animateTo(1f, tween(1500)) } }
            Row(
                Modifier.fillMaxWidth().height(U(43f)).clip(RoundedCornerShape(U(14f))).background(if (active) tc else tc.copy(alpha = .18f)).border(U(1f), tc, RoundedCornerShape(U(14f)))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { active = !active },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                Box(Modifier.size(U(9f)).drawBehind {
                    val c = if (active) Color(0xFF06110D) else tc
                    if (!active) drawCircle(tc.copy(alpha = .7f * (1f - pulse.value)), size.minDimension / 2f + 10f * s * pulse.value)
                    drawCircle(c)
                })
                Spacer(Modifier.width(U(10f)))
                Text(if (active) "Wheels active. Tap here when done" else "Activate to pick who and where", style = st(14f, 600, if (active) Color(0xFF06110D) else ink))
            }
        }

        // ---- who ------------------------------------------------------------------------------------------------------------
        Column(verticalArrangement = Arrangement.spacedBy(U(6f))) {
            Text("Who you want to reach", style = st(12.5f, 400, faint))
            WheelBox(s, dark, tc, line, active, 1) {
                Wheel(s, ink, active, TG_AUD.map { it.n }, 0, "aud", Modifier.fillMaxSize()) { aud = it }
                Box(Modifier.padding(start = U(18f)).align(Alignment.CenterStart).size(U(22f)).drawBehind { glyph(a.g)?.let { p -> withTransform({ scale(size.width / 24f, size.width / 24f, Offset.Zero) }) { drawPath(p, tc) } } })
            }
        }

        // ---- where ----------------------------------------------------------------------------------------------------------
        Column(verticalArrangement = Arrangement.spacedBy(U(6f))) {
            Text("Where they live", style = st(12.5f, 400, faint))
            Row(Modifier.fillMaxWidth()) {
                listOf("District" to 1f, "Sub-county" to 1.15f, "Village" to 1f).forEach { (t, w) -> Text(t, style = st(11.5f, 400, faint).copy(textAlign = TextAlign.Center), modifier = Modifier.weight(w)) }
            }
            WheelBox(s, dark, tc, line, active, 3) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { Wheel(s, ink, active, dists.map { it.n }, dI, "d$geoVer${dists.size}", Modifier.fillMaxSize()) { dI = it; sI = 0; vI = 0 } }
                    Box(Modifier.weight(1.15f).fillMaxHeight()) { Wheel(s, ink, active, subs?.map { it.n } ?: listOf("Loading"), sI, "s$dI${subs?.size}", Modifier.fillMaxSize()) { if (subs != null) { sI = it; vI = 0 } } }
                    Box(Modifier.weight(1f).fillMaxHeight()) { Wheel(s, ink, active, sub?.v ?: listOf("…"), vI, "v$dI$sI${sub?.v?.size}", Modifier.fillMaxSize()) { vI = it } }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(U(38f)).alpha(if (canAdd) 1f else .45f).clip(RoundedCornerShape(U(19f)))
                    .background(if (canAdd) tc.copy(alpha = .18f) else Color.Transparent).border(U(1f), if (canAdd) tc else line, RoundedCornerShape(U(19f)))
                    .clickable(enabled = canAdd, interactionSource = remember { MutableInteractionSource() }, indication = null) { add() },
                contentAlignment = Alignment.Center
            ) {
                Text(if (vname == null) "Loading villages" else if (has) "$vname is already a target" else if (n >= MAX) "You have $MAX targets. Remove one to add another" else "Add $vname as a target", style = st(13.5f, 500), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // ---- targets --------------------------------------------------------------------------------------------------------
        Column(verticalArrangement = Arrangement.spacedBy(U(7f))) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Your targets", style = st(12.5f, 400, faint))
                Text("$n of $MAX", style = st(12.5f, 400, tc))
            }
            FlowRow(Modifier.fillMaxWidth().heightIn(min = U(34f)), horizontalArrangement = Arrangement.spacedBy(U(6f)), verticalArrangement = Arrangement.spacedBy(U(6f))) {
                if (n == 0) Text("Nothing yet. Pick a village above and add it.", style = st(12.5f, 400, faint), modifier = Modifier.padding(horizontal = U(2f), vertical = U(7f)))
                tg.filter { it.died < 0 }.forEach { t ->
                    key(t) {
                        val a1 = remember { Animatable(if (t.born < 0) 1f else 0f) }
                        LaunchedEffect(Unit) { if (a1.value < 1f) a1.animateTo(1f, tween(450)) }
                        Row(
                            Modifier.height(U(32f)).graphicsLayer { alpha = a1.value; translationY = -14f * s * (1f - a1.value); scaleX = .9f + .1f * a1.value; scaleY = .9f + .1f * a1.value }
                                .clip(RoundedCornerShape(U(16f))).background(tc.copy(alpha = .16f)).border(U(1f), tc, RoundedCornerShape(U(16f)))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { rm(t) }.padding(start = U(12f), end = U(7f)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t.v, style = st(13f), maxLines = 1)
                            Spacer(Modifier.width(U(7f)))
                            Text(t.s.ifEmpty { t.d }, style = st(11f, 400, faint), maxLines = 1)
                            Spacer(Modifier.width(U(7f)))
                            Box(Modifier.size(U(18f)).clip(CircleShape).background(tc.copy(alpha = .28f)), contentAlignment = Alignment.Center) { Text("×", style = st(12f)) }
                        }
                    }
                }
            }
        }

        // ---- delivery note --------------------------------------------------------------------------------------------------
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(U(16f))).background(tc.copy(alpha = .09f)).padding(horizontal = U(11f), vertical = U(9f)), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(U(22f)).drawBehind { glyph(a.vg)?.let { p -> withTransform({ scale(size.width / 24f, size.width / 24f, Offset.Zero) }) { drawPath(p, tc) } } })
            Spacer(Modifier.width(U(9f)))
            val b = SpanStyle(fontWeight = wt(500))
            Text(buildAnnotatedString {
                if (n > 0) { withStyle(b) { append(a.home) }; append(" needs no shop in " + (if (n > 1) "these villages" else "this village") + ". Delivery goes by "); withStyle(b) { append(a.via) }; append(".") }
                else { append("No shop needed in the villages you pick. Delivery goes by "); withStyle(b) { append(a.via) }; append(".") }
            }, style = st(12.5f).copy(lineHeight = S(16.9f)))
        }

        // ---- save -----------------------------------------------------------------------------------------------------------
        Column(Modifier.padding(top = U(2f), bottom = U(4f)), verticalArrangement = Arrangement.spacedBy(U(5f))) {
            Box(
                Modifier.fillMaxWidth().height(U(43f)).clip(RoundedCornerShape(U(14f))).background(if (n > 0) tc else Color.Transparent).border(U(1f), if (n > 0) tc else line, RoundedCornerShape(U(14f)))
                    .clickable(enabled = n > 0, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        val live = tg.filter { it.died < 0 }
                        try {
                            val o = JSONObject().put("audience", a.n).put("origin", org).put("perTarget", 1000).put("weeks", 1).put("total", live.size * 1000).put("saved", System.currentTimeMillis())
                            val arr = JSONArray(); live.forEach { arr.put(JSONObject().put("v", it.v).put("s", it.s).put("d", it.d)) }; o.put("targets", arr)
                            ctx.getSharedPreferences("wano", 0).edit().putString("wano.target.draft", o.toString()).apply()
                        } catch (e: Exception) { }
                        android.widget.Toast.makeText(ctx, "Plan saved: ${live.size} target${if (live.size > 1) "s" else ""}, UGX ${"%,d".format(live.size * 1000)}/- for a week", android.widget.Toast.LENGTH_SHORT).show()
                    },
                contentAlignment = Alignment.Center
            ) { Text("Save this plan", style = st(14f, 600, if (n > 0) Color(0xFF06110D) else faint)) }
            Text("Pay and start it from Promote in your business cockpit.", style = st(11.5f, 400, faint).copy(textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
        }
        Text(
            "Target ads are set up, priced and paid for in your business cockpit, by the term you choose. Each village has a daily limit, and shops from the village itself always show first. The map is a sketch, not to scale.",
            style = st(11f, 400, faint).copy(lineHeight = S(15.95f)), modifier = Modifier.padding(horizontal = U(4f))
        )
    }
}

/** A canvas that is redrawn every frame with the wall-clock in seconds. */
@Composable
private fun Canvas2(tick: Int, draw: DrawScope.(Double) -> Unit) {
    Box(Modifier.fillMaxSize().drawBehind { tick; draw(System.nanoTime() / 1e9) })
}

private fun label(ds: DrawScope, tm: TextMeasurer, t: String, x: Float, baseY: Float, px: Float, w: Int, c: Color, halo: Color, k: Float, endAnchor: Boolean) = with(ds) {
    val style = TextStyle(fontFamily = Figtree, fontSize = (px / density).sp, fontWeight = wt(w))
    val l = tm.measure(t, style)
    val tl = Offset(if (endAnchor) x - l.size.width else x, baseY - l.firstBaseline)
    drawText(l, color = c, topLeft = tl, shadow = androidx.compose.ui.graphics.Shadow(halo.copy(alpha = .85f), Offset.Zero, 4f * k))
}

@Composable
private fun WheelBox(s: Float, dark: Boolean, tc: Color, line: Color, active: Boolean, cols: Int, content: @Composable BoxScope.() -> Unit) {
    val d = LocalDensity.current
    fun U(v: Float) = with(d) { (v * s).toDp() }
    val sh = RoundedCornerShape(U(18f))
    Box(
        Modifier.fillMaxWidth().height(U(114f)).alpha(if (active) 1f else .62f).clip(sh).background(tc.copy(alpha = .05f))
            .border(U(if (active) 2f else 1f), if (active) tc else line, sh)
    ) {
        content()
        Box(Modifier.padding(horizontal = U(10f)).padding(top = U(37f)).fillMaxWidth().height(U(38f)).drawBehind {
            val w = 1f * s; drawLine(tc.copy(alpha = .5f), Offset(0f, 0f), Offset(size.width, 0f), w); drawLine(tc.copy(alpha = .5f), Offset(0f, size.height), Offset(size.width, size.height), w)
        })
    }
}

/** One column of the wheel: 38-unit rows that snap to the centre band, the centred row at full strength, the ones beside it dimmer. */
@OptIn(ExperimentalFoundationApi::class, kotlinx.coroutines.FlowPreview::class)
@Composable
private fun Wheel(s: Float, ink: Color, active: Boolean, items: List<String>, start: Int, ck: Any, modifier: Modifier, onPick: (Int) -> Unit) {
    key(ck) {
        val d = LocalDensity.current
        val rowPx = H * s
        val st = rememberLazyListState(initialFirstVisibleItemIndex = start.coerceIn(0, max(0, items.size - 1)))
        val sel by remember { derivedStateOf { (st.firstVisibleItemIndex + if (st.firstVisibleItemScrollOffset > rowPx / 2f) 1 else 0).coerceIn(0, max(0, items.size - 1)) } }
        var last by remember { mutableIntStateOf(start) }
        LaunchedEffect(Unit) { snapshotFlow { sel }.debounce(120).collect { if (it != last) { last = it; onPick(it) } } }
        val scope = rememberCoroutineScope()
        val padV = with(d) { (38f * s).toDp() }
        LazyColumn(
            state = st, userScrollEnabled = active, flingBehavior = rememberSnapFlingBehavior(st),
            contentPadding = PaddingValues(vertical = padV),
            modifier = modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithMask()
        ) {
            itemsIndexed(items) { j, t ->
                val dd = abs(j - sel)
                Box(
                    Modifier.fillMaxWidth().height(with(d) { (H * s).toDp() }).alpha(if (dd == 0) 1f else if (dd == 1) .5f else .2f)
                        .clickable(enabled = active, interactionSource = remember { MutableInteractionSource() }, indication = null) { scope.launch { st.animateScrollToItem(j) } }.padding(horizontal = with(d) { (6f * s).toDp() }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(t, style = TextStyle(fontFamily = Figtree, fontSize = with(d) { ((if (dd == 0) 15.5f else 15f) * s).toSp() }, fontWeight = if (dd == 0) wt(400) else FontWeight.Light, color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun Modifier.drawWithMask(): Modifier = this.drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(0f to Color.Transparent, .32f to Color.Black, .68f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}
