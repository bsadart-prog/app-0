package africa.wano.nativeapp

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** The GoEmergency strip on the Go landing, drawn natively over the page's glass frame (eid goEmg): four vehicles that breathe, glow and answer a touch. */
@Composable
internal fun GoEmStrip(sp: Spec, s: Float, onLink: (String, String) -> Unit) {
    val n = findEid(sp.root, "goEmg") ?: return
    val d = LocalDensity.current; val ctx = LocalContext.current; val c = LocalWano.current
    fun px(v: Float) = with(d) { (v * s).toDp() }
    val names = listOf("GoTow", "GoMed", "GoAssist", "GoFire"); val arts = listOf("gotow", "gomed", "goassistroad", "gofire")
    val hrefs = listOf("../GoEmergency/GE-005-x.html", "../GoEmergency/GE-076-x.html", "../GoEmergency/GE-016-x.html", "../GoEmergency/GE-003-x.html?m=fire")
    val tints = listOf(Color(0xFFFFB020), Color(0xFFFF4D5E), Color(0xFFFF8A3D), Color(0xFFFF3B30))
    val bmps = remember { arts.map { a -> try { ctx.assets.open("goico/$a.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null } } }
    val tr = rememberInfiniteTransition(label = "emg")
    val ph by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "ph")
    val pad = 8f; val titleH = 30f; val tw = (n.w - pad * 2) / 4f
    Box(Modifier.absoluteOffset { IntOffset((n.x * s).roundToInt(), (n.y * s).roundToInt()) }.width(px(n.w)).height(px(n.h))) {
        Text("GoEmergency", style = t(16, 500, if (c.dark) Color(0xFFEEF7F4) else Color(0xFF1B1812)), modifier = Modifier.padding(start = px(18f), top = px(7f)))
        for (k in 0..3) {
            val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState()
            val sc by animateFloatAsState(if (down) .94f else 1f, spring(dampingRatio = .45f, stiffness = 500f), label = "p$k")
            val wave = ((sin((ph + k * .25f) * 2 * PI) + 1) / 2).toFloat()   // each tile breathes a quarter turn after its neighbour
            val tc = tints[k]
            Box(Modifier.absoluteOffset { IntOffset(((pad + k * tw + 2f) * s).roundToInt(), (titleH * s).roundToInt()) }.width(px(tw - 4f)).height(px(86f))
                .graphicsLayer { scaleX = sc; scaleY = sc }
                .clip(RoundedCornerShape(px(22f))).background(Color(0xFF3A2321))
                .border(BorderStroke(1.2.dp, tc.copy(alpha = .28f + .5f * wave)), RoundedCornerShape(px(22f)))
                .clickable(src, null) { onLink(hrefs[k], names[k]) }) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = px(7f)).size(px(62f)).clip(CircleShape).background(tc.copy(alpha = .10f + .16f * wave)))
                val b = bmps[k]
                if (b != null) Image(b, names[k], Modifier.align(Alignment.TopCenter).padding(top = px(14f)).size(px(48f)).graphicsLayer { translationY = -3f * wave * s; rotationZ = (wave - .5f) * 2.2f }, contentScale = ContentScale.Fit)
                Text(names[k], style = t(14, 500, if (c.dark) Color(0xFFEEF7F4) else Color.White), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = px(8f)), maxLines = 1)
            }
        }
    }
}
