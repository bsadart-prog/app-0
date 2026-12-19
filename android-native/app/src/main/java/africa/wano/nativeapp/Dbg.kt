package africa.wano.nativeapp

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

/** Touch/screen tracing and draw timing for the test emulator only: off in every normal install, switched on by the test launch (--ez wano_dbg true). */
object Dbg {
    @Volatile var on = false
    fun i(msg: String) { if (on) android.util.Log.i("WANOTAP", msg) }
    private val n = HashMap<String, Int>(); private val sum = HashMap<String, Long>(); private val mx = HashMap<String, Long>(); private var last = 0L
    @Synchronized fun add(name: String, ns: Long) {
        n[name] = (n[name] ?: 0) + 1; sum[name] = (sum[name] ?: 0L) + ns; if (ns > (mx[name] ?: 0L)) mx[name] = ns
        val now = System.nanoTime()
        if (last == 0L) last = now
        if (now - last > 6_000_000_000L) { last = now
            n.keys.sortedByDescending { sum[it] ?: 0L }.forEach { k -> android.util.Log.i("WANOTAP", "PERF %-10s draws=%d avg=%.1fms max=%.1fms total=%.0fms".format(k, n[k], (sum[k] ?: 0L) / 1e6 / n[k]!!, (mx[k] ?: 0L) / 1e6, (sum[k] ?: 0L) / 1e6)) }
            n.clear(); sum.clear(); mx.clear() }
    }
}

/** times how long this layer takes to record its drawing (only when the test flag is on) */
fun Modifier.perf(name: String): Modifier = this.drawWithContent { if (Dbg.on) { val t0 = System.nanoTime(); drawContent(); Dbg.add(name, System.nanoTime() - t0) } else drawContent() }
