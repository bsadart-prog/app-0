package africa.wano.nativeapp

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Motion that WANO adds on top of the screens. All of it is skipped when the phone's "remove animations" setting is on. */
object Fx {
    @Composable
    fun motion(): Boolean {
        val ctx = LocalContext.current
        return remember { try { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f } catch (e: Exception) { true } }
    }
}

/** A segmented control whose highlight glides between the choices instead of jumping. */
@Composable
fun GlidePill(n: Int, sel: Int, hl: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 46.dp, onSel: (Int) -> Unit, item: @Composable BoxScope.(Int, Boolean) -> Unit) {
    val motion = Fx.motion(); val hctx = androidx.compose.ui.platform.LocalContext.current; val hview = androidx.compose.ui.platform.LocalView.current
    var wPx by remember { mutableFloatStateOf(1f) }; val selNow by rememberUpdatedState(sel)
    BoxWithConstraints(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track).onSizeChanged { wPx = it.width.toFloat().coerceAtLeast(1f) }.pointerInput(n) {
        detectHorizontalDragGestures { ch, _ -> val i = (ch.position.x / wPx * n).toInt().coerceIn(0, n - 1); if (i != selNow) { Haptic.tick(hctx, hview); onSel(i) }; ch.consume() }
    }) {
        val seg = (maxWidth - 6.dp) / n
        val x by animateDpAsState(seg * sel + 3.dp, if (motion) spring(dampingRatio = .72f, stiffness = 420f) else snap(), label = "glide")
        Box(Modifier.offset(x = x, y = 3.dp).width(seg).height(height - 6.dp).clip(CircleShape).background(hl))
        Row(Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
            for (i in 0 until n) Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { if (i != sel) Haptic.tick(hctx, hview); onSel(i) }, contentAlignment = Alignment.Center) { item(i, i == sel) }
        }
    }
}

/** A number that counts smoothly to its new value. (The per-digit odometer clipped and overlapped on some phones; one line of text cannot.) */
@Composable
fun Odometer(value: Int, size: Int, weight: Int, color: Color, modifier: Modifier = Modifier) {
    val motion = Fx.motion()
    val v by animateIntAsState(value, if (motion) tween(520, easing = FastOutSlowInEasing) else snap(), label = "odo")
    Text(java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(v), style = t(size, weight, color), maxLines = 1, softWrap = false, modifier = modifier)
}
private fun Modifier.clipToBounds2(): Modifier = this.clip(androidx.compose.ui.graphics.RectangleShape)

/**
 * A button that needs a deliberate press: a fill sweeps across while held and the action fires when it is full.
 * Let go early and it drains back. A plain tap through TalkBack (or switch access) confirms at once.
 */
@Composable
fun HoldButton(label: String, holdLabel: String, bg: Color, fg: Color, modifier: Modifier = Modifier, holdMs: Int = 650, onConfirm: () -> Unit) {
    val p = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val hap = LocalHapticFeedback.current
    val motion = Fx.motion()
    var held by remember { mutableStateOf(false) }
    Box(modifier.clip(CircleShape).background(bg)
        .drawBehind { drawRect(fg.copy(alpha = .22f), size = Size(size.width * p.value, size.height)) }
        .semantics { role = Role.Button; onClick { onConfirm(); true } }
        .pointerInput(Unit) {
            detectTapGestures(onPress = {
                held = true
                val job = scope.launch { p.snapTo(0f); p.animateTo(1f, tween(if (motion) holdMs else 1, easing = LinearEasing)); hap.performHapticFeedback(HapticFeedbackType.LongPress); onConfirm() }
                val ok = tryAwaitRelease()
                held = false
                if (!(p.value >= 1f)) { job.cancel(); scope.launch { p.animateTo(0f, tween(220)) } } else scope.launch { p.snapTo(0f) }
                ok
            })
        }.padding(horizontal = 22.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
        Text(if (held) holdLabel else label, style = t(15, 700, fg))
    }
}

/** A circle that closes, then a tick that draws itself. */
@Composable
fun CheckDraw(color: Color, size: Dp = 64.dp, modifier: Modifier = Modifier) {
    val motion = Fx.motion()
    val ring = remember { Animatable(if (motion) 0f else 1f) }; val tick = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion) { ring.animateTo(1f, tween(380, easing = FastOutSlowInEasing)); tick.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) } }
    Canvas(modifier.size(size)) {
        val w = this.size.width; val sw = w * .07f
        drawArc(color, -90f, 360f * ring.value, false, topLeft = Offset(sw, sw), size = Size(w - 2 * sw, w - 2 * sw), style = Stroke(sw, cap = StrokeCap.Round))
        val path = Path().apply { moveTo(w * .30f, w * .52f); lineTo(w * .44f, w * .66f); lineTo(w * .71f, w * .37f) }
        val seg = Path(); val pm = PathMeasure(); pm.setPath(path, false)
        pm.getSegment(0f, pm.length * tick.value, seg, true)
        drawPath(seg, color, style = Stroke(sw * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A switch whose thumb stretches as it travels and settles with a little give. */
@Composable
fun SquashSwitch(on: Boolean, onColor: Color, offColor: Color, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    val motion = Fx.motion()
    val sq = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(on) { if (first) { first = false } else if (motion) { sq.snapTo(1f); sq.animateTo(0f, spring(dampingRatio = .45f, stiffness = 260f)) } }
    val track by animateColorAsState(if (on) onColor else offColor, if (motion) tween(200) else snap(), label = "trk")
    val w = (16f + 9f * sq.value.coerceIn(0f, 1.3f)).dp; val hh = (16f - 3f * sq.value.coerceIn(0f, 1.3f)).dp
    Box(modifier.size(34.dp, 20.dp).clip(CircleShape).background(track).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { onToggle() }.padding(2.dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.offset(x = if (on) 30.dp - w else 0.dp).size(w, hh).clip(CircleShape).background(Color.White))
    }
}

/** A shimmering stand-in shaped like a screen (header, banner, cards) while the real one loads. */
@Composable
fun SkeletonScreen(modifier: Modifier = Modifier) {
    val c = LocalWano.current; val motion = Fx.motion()
    val ph by rememberInfiniteTransition(label = "sk").animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "skp")
    val base = c.text.copy(alpha = .07f); val hi = c.text.copy(alpha = .14f)
    fun Modifier.sh(): Modifier = this.drawBehind {
        drawRect(base)
        if (motion) { val x = (ph * 2.2f - .6f) * size.width; drawRect(Brush.horizontalGradient(listOf(Color.Transparent, hi, Color.Transparent), x, x + size.width * .6f)) }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(92.dp, 44.dp).clip(CircleShape).sh()); Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).sh()); Box(Modifier.size(44.dp).clip(CircleShape).sh())
        }
        Box(Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(28.dp)).sh())
        Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(26.dp)).sh())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(3) { Box(Modifier.weight(1f).height(38.dp).clip(CircleShape).sh()) } }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(2) { Box(Modifier.weight(1f).height(170.dp).clip(RoundedCornerShape(20.dp)).sh()) } }
    }
}

/** WANO's own pin (the favicon): outline pin with its dot; two ellipse ripples spread on the ground beneath the tip. */
@androidx.compose.runtime.Composable
fun WanoPin(size: androidx.compose.ui.unit.Dp, color: androidx.compose.ui.graphics.Color, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "pin")
    val t by tr.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.LinearEasing)), label = "pt")
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 100f
        for (k in 0..1) { val p = (t + k * .5f) % 1f; val sc = .12f + .88f * p
            drawOval(color.copy(alpha = .9f * (1f - p)), androidx.compose.ui.geometry.Offset((50f - 26f * sc) * u, (77f - 7.5f * sc) * u), androidx.compose.ui.geometry.Size(52f * sc * u, 15f * sc * u), style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f * u)) }
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(50f * u, 75f * u); lineTo(66.77f * u, 55.24f * u)
            arcTo(androidx.compose.ui.geometry.Rect(28f * u, 19f * u, 72f * u, 63f * u), 40.3f, -260.6f, false); close() }
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(7f * u, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(color, 6.5f * u * (1f + .3f * kotlin.math.sin(t * 6.2832f).coerceAtLeast(0f)), androidx.compose.ui.geometry.Offset(50f * u, 41f * u))
    }
}

/** The map's pickup mark: one clean solid pin, no pulsing rings (the animated logo pin smeared at small size). */
@Composable
fun StaticPin(size: androidx.compose.ui.unit.Dp, color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 100f
        val p = androidx.compose.ui.graphics.Path().apply { moveTo(50f * u, 94f * u); cubicTo(22f * u, 62f * u, 20f * u, 46f * u, 20f * u, 38f * u); arcTo(androidx.compose.ui.geometry.Rect(20f * u, 6f * u, 80f * u, 66f * u), 180f, 180f, false); cubicTo(80f * u, 46f * u, 78f * u, 62f * u, 50f * u, 94f * u); close() }
        drawPath(p, color)
        drawCircle(Color.White, 12f * u, androidx.compose.ui.geometry.Offset(50f * u, 36f * u))
    }
}
