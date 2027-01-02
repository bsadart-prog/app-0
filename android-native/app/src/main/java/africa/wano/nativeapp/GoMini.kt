package africa.wano.nativeapp

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * The Go landing's little map, alive: riders drift along the streets, your dot pulses, the route to where you are going
 * keeps marching and the pin bobs. Everything moves all the time; nothing here is a picture.
 */
@Composable
internal fun LiveMiniMap(modifier: Modifier, mc: Color, dark: Boolean, riders: Int, hasDest: Boolean) {
    val tr = rememberInfiniteTransition(label = "mini")
    val t by tr.animateFloat(0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "t")
    val ink = if (dark) Color.White else Color(0xFF1B1812)
    val n = riders.coerceIn(3, 9)
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun p(x: Float, y: Float) = Offset(x * w, y * h)
        // the tile itself
        drawRoundRect(ink.copy(alpha = .06f), cornerRadius = CornerRadius(h * .22f))
        val road = Stroke(h * .055f, cap = StrokeCap.Round)
        val rc = ink.copy(alpha = .13f)
        drawLine(rc, p(.03f, .3f), p(.97f, .3f), road.width, StrokeCap.Round); drawLine(rc, p(.03f, .78f), p(.97f, .78f), road.width, StrokeCap.Round)
        for (vx in floatArrayOf(.2f, .5f, .8f)) drawLine(rc, p(vx, .04f), p(vx, .96f), road.width, StrokeCap.Round)
        drawLine(rc, p(.1f, .92f), p(.38f, .12f), road.width, StrokeCap.Round); drawLine(rc, p(.68f, .92f), p(.95f, .16f), road.width, StrokeCap.Round)
        // the route: you -> along the lower street -> up the middle -> along the upper street -> pin. It marches while it waits.
        val you = p(.2f, .78f); val pin = p(.8f, .3f)
        val path = Path().apply { moveTo(you.x, you.y); lineTo(p(.5f, .78f).x, p(.5f, .78f).y); lineTo(p(.5f, .3f).x, p(.5f, .3f).y); lineTo(pin.x, pin.y) }
        val dash = h * .09f
        drawPath(path, mc.copy(alpha = if (hasDest) .95f else .7f), style = Stroke(h * .035f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * .9f), -(t * 26f * density) % (dash * 1.9f))))
        // riders: each one drives back and forth on its own street at its own pace
        data class R(val a: Offset, val b: Offset, val sp: Float, val ph: Float)
        val lanes = listOf(R(p(.03f, .3f), p(.97f, .3f), .55f, 0f), R(p(.03f, .78f), p(.97f, .78f), .4f, 1.7f), R(p(.2f, .04f), p(.2f, .96f), .5f, .9f), R(p(.5f, .04f), p(.5f, .96f), .35f, 2.6f), R(p(.8f, .04f), p(.8f, .96f), .6f, 3.4f),
            R(p(.1f, .92f), p(.38f, .12f), .45f, 4.1f), R(p(.68f, .92f), p(.95f, .16f), .5f, 5.2f), R(p(.03f, .3f), p(.97f, .3f), .3f, 2.2f), R(p(.03f, .78f), p(.97f, .78f), .62f, 4.6f))
        for (i in 0 until n) {
            val l = lanes[i]; val u = (Math.sin((t * l.sp + l.ph).toDouble()).toFloat() + 1f) / 2f
            val o = Offset(l.a.x + (l.b.x - l.a.x) * u, l.a.y + (l.b.y - l.a.y) * u)
            drawCircle(mc.copy(alpha = .25f), h * .07f, o); drawCircle(mc, h * .036f, o)
        }
        // you: a steady dot with two rings that swell and fade
        for (k in 0..1) { val q = ((t * .55f + k * .5f) % 1f); drawCircle(mc.copy(alpha = .5f * (1f - q)), h * (.05f + .16f * q), you, style = Stroke(h * .02f)) }
        drawCircle(Color.White, h * .062f, you); drawCircle(Color(0xFF3DDC97), h * .046f, you)
        // the pin bobs
        val bob = (Math.sin((t * 3f).toDouble()).toFloat()) * h * .018f
        val pc = Offset(pin.x, pin.y - h * .09f + bob)
        drawCircle(Color(0xFFFFB13D), h * .072f, pc); drawCircle(Color.White.copy(alpha = .9f), h * .026f, pc)
        drawPath(Path().apply { moveTo(pc.x - h * .05f, pc.y + h * .04f); lineTo(pc.x + h * .05f, pc.y + h * .04f); lineTo(pin.x, pin.y + bob * .3f); close() }, Color(0xFFFFB13D))
    }
}
