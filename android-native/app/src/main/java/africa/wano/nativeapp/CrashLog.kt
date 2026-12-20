package africa.wano.nativeapp

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/**
 * Evidence for the next build: when the app dies or hangs on a real phone, the stack is written down and shown on the next launch,
 * so a screenshot of it is enough to find the cause. A hang is a main thread that does not answer for 4 seconds.
 */
object CrashLog {
    private var dir: File? = null
    @Volatile private var lastBeat = System.currentTimeMillis()
    @Volatile private var reported = false

    fun install(ctx: Context) {
        dir = ctx.filesDir
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { File(dir, "crash.txt").writeText("CRASH on thread ${t.name} at ${java.util.Date()}\n" + android.util.Log.getStackTraceString(e).take(6000)) } catch (_: Throwable) { }
            prev?.uncaughtException(t, e)
        }
        val main = Handler(Looper.getMainLooper())
        Thread {
            while (true) {
                main.post { lastBeat = System.currentTimeMillis(); reported = false }
                try { Thread.sleep(1000) } catch (_: Throwable) { }
                if (System.currentTimeMillis() - lastBeat > 4000 && !reported) {
                    reported = true
                    try {
                        val st = Looper.getMainLooper().thread.stackTrace.joinToString("\n") { "  at $it" }
                        File(dir, "hang.txt").writeText("HANG (main thread silent ${(System.currentTimeMillis() - lastBeat) / 1000}s) at ${java.util.Date()}\n$st".take(6000))
                    } catch (_: Throwable) { }
                }
            }
        }.apply { isDaemon = true; name = "wano-watchdog" }.start()
        // where the main thread spends its time: a sample every 50 ms, busy samples counted by the first WANO frame and the leaf frame
        Thread {
            val mt = Looper.getMainLooper().thread; val hot = HashMap<String, Int>(); var busy = 0; var all = 0; var n = 0
            while (true) {
                try { Thread.sleep(50) } catch (_: Throwable) { }
                val st = mt.stackTrace; all++
                if (st.isNotEmpty() && st[0].methodName != "nativePollOnce" && st[0].className != "android.os.MessageQueue") {
                    busy++
                    val mine = st.firstOrNull { it.className.startsWith("africa.wano") }
                    val k = (mine?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" } ?: "(framework)") + "  <-  " + st[0].className.substringAfterLast('.') + "." + st[0].methodName
                    hot[k] = (hot[k] ?: 0) + 1
                }
                if (++n % 200 == 0) try {
                    File(dir, "perf.txt").writeText("MAIN THREAD LOAD last session: busy $busy of $all samples (${busy * 100 / all.coerceAtLeast(1)}%)\n" + hot.entries.sortedByDescending { it.value }.take(14).joinToString("\n") { "${it.value}  ${it.key}" })
                } catch (_: Throwable) { }
            }
        }.apply { isDaemon = true; name = "wano-sampler" }.start()
    }

    fun pending(): String? = try {
        listOf("crash.txt", "hang.txt", "perf.txt").mapNotNull { n -> File(dir, n).takeIf { it.exists() }?.readText() }.joinToString("\n\n").ifBlank { null }
    } catch (_: Throwable) { null }

    fun clear() { try { File(dir, "crash.txt").delete(); File(dir, "hang.txt").delete(); File(dir, "perf.txt").delete() } catch (_: Throwable) { } }
}

@Composable
fun CrashBanner() {
    // read once and wiped at once, so it never comes back on the next opens
    var txt by remember { mutableStateOf(CrashLog.pending()?.also { CrashLog.clear() }) }
    val t = txt ?: return
    val lines = t.lines().filter { !it.contains("android.view.") && !it.contains("com.android.internal") && !it.contains("android.app.") }.take(30).joinToString("\n")
    Column(Modifier.fillMaxSize().background(Color(0xF2101010)).clickable { txt = null }.padding(16.dp).padding(top = 28.dp)) {
        Text("Tap anywhere to close", color = Color(0xFFFFB84C), fontSize = 18.sp)
        Text("Caught last time. Screenshot, then close.", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        Text(lines, color = Color(0xFFDDDDDD), fontSize = 10.sp, lineHeight = 13.sp)
    }
}
