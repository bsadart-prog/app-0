package africa.wano.nativeapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** The close button every sheet and pop-up wears: the glossy red Vista one, flat on top, rounded at the bottom. */
@Composable
fun VistaClose(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 7.dp, bottomEnd = 7.dp)
    Box(modifier.width(46.dp).height(24.dp).clip(shape)
        .background(Brush.verticalGradient(0f to Color(0xFFE8A79F), .47f to Color(0xFFD25A4B), .5f to Color(0xFFB5301F), .85f to Color(0xFFCF452F), 1f to Color(0xFFE3704F)))
        .border(1.dp, Color(0xCC4A140D), shape)
        .clickable { onClick() }, contentAlignment = Alignment.Center) {
        // glossy sheen on the top half
        Box(Modifier.fillMaxWidth().fillMaxHeight(.48f).align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .38f), Color.White.copy(alpha = .08f)))))
        Canvas(Modifier.size(12.dp)) {
            val w = 2.4.dp.toPx(); val o = 1.dp.toPx()
            fun x(col: Color, dx: Float, dy: Float) { drawLine(col, Offset(1.5.dp.toPx() + dx, 1.5.dp.toPx() + dy), Offset(size.width - 1.5.dp.toPx() + dx, size.height - 1.5.dp.toPx() + dy), w, StrokeCap.Butt); drawLine(col, Offset(size.width - 1.5.dp.toPx() + dx, 1.5.dp.toPx() + dy), Offset(1.5.dp.toPx() + dx, size.height - 1.5.dp.toPx() + dy), w, StrokeCap.Butt) }
            x(Color(0x88300A05), o, o); x(Color.White, 0f, 0f)
        }
    }
}

/** A small line-drawn picture for each section in the section switcher, so the list reads at a glance. */
@Composable
fun HubGlyph(hubId: String, ink: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.width / 24f; val sw = Stroke(1.8f * u, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        fun P(b: Path.() -> Unit) = drawPath(Path().apply(b), ink, style = sw)
        fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
        fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
        fun Path.q(a: Float, b: Float, c: Float, d: Float) = quadraticBezierTo(a * u, b * u, c * u, d * u)
        fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) = drawRoundRect(ink, Offset(x * u, y * u), androidx.compose.ui.geometry.Size(w * u, h * u), androidx.compose.ui.geometry.CornerRadius(r * u), style = sw)
        fun dot(x: Float, y: Float, r: Float, fill: Boolean = false) = drawCircle(ink, r * u, Offset(x * u, y * u), style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else sw)
        when (hubId) {
            "H1" -> { P { m(3f, 11f); l(12f, 3.5f); l(21f, 11f) }; P { m(5.5f, 9.5f); l(5.5f, 20.5f); l(18.5f, 20.5f); l(18.5f, 9.5f) }; P { m(10f, 20.5f); l(10f, 14.5f); l(14f, 14.5f); l(14f, 20.5f) } }
            "H2" -> { P { m(12f, 20.5f); q(2f, 13f, 5f, 8f); q(8f, 4.5f, 12f, 8.5f); q(16f, 4.5f, 19f, 8f); q(22f, 13f, 12f, 20.5f) }; P { m(12f, 9.5f); l(12f, 15f) }; P { m(9.3f, 12.2f); l(14.7f, 12.2f) } }
            "H3" -> { P { m(7f, 3f); l(7f, 21f) }; P { m(4.5f, 3f); l(4.5f, 8f); q(4.5f, 10.5f, 7f, 10.5f); q(9.5f, 10.5f, 9.5f, 8f); l(9.5f, 3f) }; P { m(17f, 21f); l(17f, 3f); q(13.5f, 6f, 13.5f, 12f); l(17f, 12f) } }
            "H4" -> { P { m(12f, 21f); l(12f, 10f) }; P { m(12f, 13f); q(5f, 13f, 4.5f, 6.5f); q(11f, 6.5f, 12f, 13f) }; P { m(12f, 10f); q(12.5f, 4f, 19.5f, 4f); q(19.5f, 10.5f, 12f, 10f) } }
            "H5" -> { P { m(3f, 15f); l(3f, 11.5f); l(5.5f, 6.5f); l(18.5f, 6.5f); l(21f, 11.5f); l(21f, 15f); close() }; P { m(3f, 11.5f); l(21f, 11.5f) }; dot(7.5f, 17f, 2f); dot(16.5f, 17f, 2f) }
            "H6" -> { rr(7f, 2.5f, 10f, 19f, 2.5f); P { m(10.5f, 18.5f); l(13.5f, 18.5f) }; P { m(10.5f, 5.5f); l(13.5f, 5.5f) } }
            "H7" -> { rr(3f, 8f, 18f, 12f, 2.5f); P { m(9f, 8f); l(9f, 5.5f); l(15f, 5.5f); l(15f, 8f) }; P { m(3f, 13.5f); l(21f, 13.5f) } }
            "H8" -> { P { m(2f, 9.5f); l(12f, 5f); l(22f, 9.5f); l(12f, 14f); close() }; P { m(6.5f, 11.8f); l(6.5f, 16.5f); q(12f, 20f, 17.5f, 16.5f); l(17.5f, 11.8f) }; P { m(22f, 9.5f); l(22f, 15f) } }
            "H9" -> { P { m(12f, 7f); q(12f, 3f, 15f, 4f); q(16.5f, 5.5f, 14.5f, 7.2f); l(21.5f, 17f); q(22.3f, 18.5f, 21f, 18.5f); l(3f, 18.5f); q(1.7f, 18.5f, 2.5f, 17f); l(12f, 10.5f); l(12f, 7f) } }
            "H10" -> { dot(6.5f, 10f, 1.7f, true); dot(10f, 5.8f, 1.7f, true); dot(14f, 5.8f, 1.7f, true); dot(17.5f, 10f, 1.7f, true); P { m(12f, 11.5f); q(6f, 13f, 7f, 18f); q(8f, 20.5f, 12f, 19f); q(16f, 20.5f, 17f, 18f); q(18f, 13f, 12f, 11.5f) } }
            "H11" -> { P { m(12f, 2.5f); q(12.8f, 9.5f, 20f, 12f); q(12.8f, 14.5f, 12f, 21.5f); q(11.2f, 14.5f, 4f, 12f); q(11.2f, 9.5f, 12f, 2.5f) }; dot(19f, 5f, 1.1f, true); dot(5f, 19f, 1.1f, true) }
            else -> { dot(12f, 12f, 8f); dot(12f, 12f, 2.2f, true) }
        }
    }
}
