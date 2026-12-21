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
    @Volatile private var fg = 0   // started activities: a backgrounded app is frozen by the system, which is not a hang

    fun install(ctx: Context) {
        dir = ctx.filesDir
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { File(dir, "crash.txt").writeText("CRASH on thread ${t.name} at ${java.util.Date()}\n" + android.util.Log.getStackTraceString(e).take(6000)) } catch (_: Throwable) { }
            prev?.uncaughtException(t, e)
        }
        (ctx.applicationContext as? android.app.Application)?.registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: android.app.Activity) { fg++; lastBeat = System.currentTimeMillis(); reported = false }
            override fun onActivityStopped(a: android.app.Activity) { fg = maxOf(0, fg - 1) }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) { lastBeat = System.currentTimeMillis(); reported = false }
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
        val main = Handler(Looper.getMainLooper())
        Thread {
            while (true) {
                main.post { lastBeat = System.currentTimeMillis(); reported = false }
                try { Thread.sleep(1000) } catch (_: Throwable) { }
                if (fg > 0 && System.currentTimeMillis() - lastBeat > 4000 && !reported) {
                    reported = true
                    try {
                        val raw = Looper.getMainLooper().thread.stackTrace; if (raw.isNotEmpty() && raw[0].methodName == "nativePollOnce") { reported = false; continue }
                        val st = raw.joinToString("\n") { "  at $it" }
                        android.util.Log.e("WANOCRASH", "HANG"); File(dir, "hang.txt").writeText("HANG (main thread silent ${(System.currentTimeMillis() - lastBeat) / 1000}s) at ${java.util.Date()}\n$st".take(6000))
                    } catch (_: Throwable) { }
                }
            }
        }.apply { isDaemon = true; name = "wano-watchdog" }.start()
    }

    fun pending(): String? = try {
        listOf("crash.txt", "hang.txt").mapNotNull { n -> File(dir, n).takeIf { it.exists() }?.readText() }.joinToString("\n\n").ifBlank { null }
    } catch (_: Throwable) { null }

    fun clear() { try { File(dir, "crash.txt").delete(); File(dir, "hang.txt").delete() } catch (_: Throwable) { } }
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
