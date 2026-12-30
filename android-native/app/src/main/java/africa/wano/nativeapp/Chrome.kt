package africa.wano.nativeapp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Icons are drawn, not fetched, so they cost no download and never fail to load. */
@Composable
fun Glyph(kind: String, color: Color, size: Int = 24) {
    Canvas(Modifier.size(size.dp)) {
        val s = this.size.width / 24f
        val st = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(f: Path.() -> Unit) = drawPath(Path().apply(f), color, style = st)
        fun m(x: Float) = x * s
        when (kind) {
            "home" -> { p { moveTo(m(12f), m(21.5f)); cubicTo(m(5.5f), m(15f), m(4.5f), m(11.5f), m(4.5f), m(9.8f)); cubicTo(m(4.5f), m(5.6f), m(7.8f), m(2.8f), m(12f), m(2.8f)); cubicTo(m(16.2f), m(2.8f), m(19.5f), m(5.6f), m(19.5f), m(9.8f)); cubicTo(m(19.5f), m(11.5f), m(18.5f), m(15f), m(12f), m(21.5f)) }
                p { moveTo(m(8.3f), m(11.2f)); lineTo(m(12f), m(7.4f)); lineTo(m(15.7f), m(11.2f)); moveTo(m(9.6f), m(10.2f)); lineTo(m(9.6f), m(13.4f)); lineTo(m(14.4f), m(13.4f)); lineTo(m(14.4f), m(10.2f)) } }
            "heart" -> p { moveTo(m(12f), m(20f)); cubicTo(m(3f), m(13.5f), m(4.5f), m(5f), m(9.5f), m(5.5f)); cubicTo(m(11f), m(5.7f), m(12f), m(7f), m(12f), m(7f)); cubicTo(m(12f), m(7f), m(13f), m(5.7f), m(14.5f), m(5.5f)); cubicTo(m(19.5f), m(5f), m(21f), m(13.5f), m(12f), m(20f)) }
            "chat" -> p { moveTo(m(4f), m(12f)); cubicTo(m(4f), m(7f), m(8f), m(4f), m(12f), m(4f)); cubicTo(m(16f), m(4f), m(20f), m(7f), m(20f), m(12f)); cubicTo(m(20f), m(17f), m(16f), m(20f), m(12f), m(20f)); cubicTo(m(10.5f), m(20f), m(9f), m(19.7f), m(8f), m(19.2f)); lineTo(m(4f), m(20.5f)); lineTo(m(5.2f), m(16.8f)); cubicTo(m(4.4f), m(15.5f), m(4f), m(13.8f), m(4f), m(12f)) }
            "person" -> { drawCircle(color, radius = m(3.6f), center = Offset(m(12f), m(8.5f)), style = st); p { moveTo(m(4.5f), m(20f)); cubicTo(m(5.5f), m(15f), m(18.5f), m(15f), m(19.5f), m(20f)) } }
            "search" -> { drawCircle(color, radius = m(6.5f), center = Offset(m(10.5f), m(10.5f)), style = st); p { moveTo(m(15.5f), m(15.5f)); lineTo(m(20f), m(20f)) } }
            "menu" -> p { moveTo(m(4f), m(7f)); lineTo(m(20f), m(7f)); moveTo(m(4f), m(12f)); lineTo(m(20f), m(12f)); moveTo(m(4f), m(17f)); lineTo(m(20f), m(17f)) }
            "back" -> p { moveTo(m(15f), m(5f)); lineTo(m(8f), m(12f)); lineTo(m(15f), m(19f)) }
            "go" -> { drawCircle(color, radius = m(3f), center = Offset(m(6f), m(17f)), style = st); drawCircle(color, radius = m(3f), center = Offset(m(18f), m(17f)), style = st); p { moveTo(m(6f), m(17f)); lineTo(m(10f), m(10f)); lineTo(m(15f), m(10f)); lineTo(m(18f), m(17f)); moveTo(m(10f), m(10f)); lineTo(m(9f), m(7f)); lineTo(m(12f), m(7f)) } }
            "pin" -> { p { moveTo(m(12f), m(21f)); cubicTo(m(6f), m(14.5f), m(5f), m(11f), m(5f), m(9.5f)); cubicTo(m(5f), m(5.5f), m(8.2f), m(3f), m(12f), m(3f)); cubicTo(m(15.8f), m(3f), m(19f), m(5.5f), m(19f), m(9.5f)); cubicTo(m(19f), m(11f), m(18f), m(14.5f), m(12f), m(21f)) }; drawCircle(color, radius = m(2.4f), center = Offset(m(12f), m(9.5f)), style = st) }
        }
    }
}

@Composable
fun TopBar(locality: String, onMenu: () -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalWano.current
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(c.bg.copy(alpha = if (c.dark) 0.96f else 0.97f))
            .statusBarsPadding().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, c.line, RoundedCornerShape(14.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) { Glyph("menu", c.text) }
            Column(Modifier.width(92.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("WANO", style = t(24, 300, c.text, 1.5)); Spacer(Modifier.width(2.dp)); Glyph("pin", c.accent, 18) }
                Text(locality.uppercase(), style = t(9, 600, c.muted, 2.0), maxLines = 1)
            }
            Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(22.dp)).clickable(onClick = onSearch).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) { Glyph("search", c.teal, 20); Text("Search WANO", style = t(15, 400, c.muted), maxLines = 1) }
        }
    }
}

/** Four tabs and the Go button in the middle, drawn over the content so it never moves while the page scrolls. */
@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit, onGo: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalWano.current
    val tabs = listOf("Home" to "home", "Favorites" to "heart", "Chats" to "chat", "Profile" to "person")
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 10.dp).height(96.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(33.dp)).background(c.surface).border(1.dp, c.teal.copy(alpha = 0.55f), RoundedCornerShape(33.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { i, (label, g) ->
                if (i == 2) Spacer(Modifier.weight(1.1f))
                val on = tab == i
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Glyph(g, if (on) c.teal else c.text.copy(alpha = 0.85f), 24)
                    Text(label, style = t(11, if (on) 700 else 500, if (on) c.teal else c.text.copy(alpha = 0.85f)))
                }
            }
        }
        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(70.dp).clip(CircleShape).background(c.bg).border(BorderStroke(3.dp, Brush.sweepGradient(listOf(c.teal, c.accent, c.teal))), CircleShape)
                    .clickable(onClick = onGo), contentAlignment = Alignment.Center
            ) { Glyph("go", c.text, 30) }
        }
        Text("Go", style = t(12, 700, c.text), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp))
    }
}
