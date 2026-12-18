package africa.wano.nativeapp

import android.view.Choreographer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A 10-second speed check on the real phone: it times every frame while the person uses the app normally
 * (scroll, swipe, open sheets), then shows the numbers to screenshot. Menu, type "speed" in the search, tap the line.
 */
@Composable
fun PerfCheck(onClose: () -> Unit) {
    val c = LocalWano.current; val ctx = androidx.compose.ui.platform.LocalContext.current
    val frames = remember { ArrayList<Long>(1400) }
    var left by remember { mutableIntStateOf(10) }
    var result by remember { mutableStateOf<List<String>?>(null) }
    DisposableEffect(Unit) {
        var last = 0L; var run = true
        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(t: Long) { if (last != 0L) frames.add((t - last) / 1000L); last = t; if (run) Choreographer.getInstance().postFrameCallback(this) }
        }
        Choreographer.getInstance().postFrameCallback(cb)
        onDispose { run = false }
    }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1000); left-- }
        val d = frames.sorted()
        if (d.isEmpty()) { result = listOf("No frames were drawn. Use the app during the check (scroll, swipe)."); return@LaunchedEffect }
        fun pct(p: Double) = d[((d.size - 1) * p).toInt()] / 1000.0
        val slow = d.count { it > 33_000 } * 100.0 / d.size; val jank = d.count { it > 20_000 } * 100.0 / d.size
        result = listOf(
            "Frames drawn: ${d.size} in 10 s",
            "Typical frame: %.1f ms  (60 fps = 16.7)".format(pct(.5)),
            "Slowest 5%%: %.1f ms or worse".format(pct(.95)),
            "Worst frame: %.0f ms".format(d.last() / 1000.0),
            "Frames over 20 ms: %.0f%%   over 33 ms: %.0f%%".format(jank, slow),
            "Phone: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + ", Android " + android.os.Build.VERSION.RELEASE,
            "App build: " + buildLabel(ctx)
        )
    }
    val r = result
    if (r == null) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
            Text("Speed check: use the app normally, ${left}s left", style = t(13, 700, Color.White), modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    } else {
        Box(Modifier.fillMaxSize().background(Color(0xAA000000)), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(24.dp).background(c.surface, RoundedCornerShape(22.dp)).padding(20.dp)) {
                Text("Speed check", style = t(20, 800, c.text))
                r.forEach { Text(it, style = t(14, 500, c.text), modifier = Modifier.padding(top = 8.dp)) }
                Text("Screenshot this and send it to me.", style = t(12, 500, c.muted), modifier = Modifier.padding(top = 12.dp))
                Text("Close", style = t(15, 800, c.teal), modifier = Modifier.padding(top = 14.dp).clickable { onClose() })
            }
        }
    }
}

private fun buildLabel(ctx: android.content.Context): String = try { val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0); pi.versionName + " (" + (if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else 0L) + ")" } catch (e: Exception) { "?" }
