package africa.wano.nativeapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sqrt

/** Where the person is: the phone's location resolved to the nearest WANO village (the web's own tile maths), with the backend's nearest-place list as the fallback. */
object Locate {
    fun granted(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun fine(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** the best recent position: the most accurate of the fresh ones, never a stale coarse network guess over a GPS fix */
    @SuppressLint("MissingPermission")
    fun last(ctx: Context): Location? {
        if (!granted(ctx)) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val all = lm.getProviders(true).mapNotNull { try { lm.getLastKnownLocation(it) } catch (e: Exception) { null } }
        val fresh = all.filter { System.currentTimeMillis() - it.time < 10 * 60_000L }
        return fresh.minByOrNull { if (it.hasAccuracy()) it.accuracy else 9999f } ?: all.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    suspend fun fix(ctx: Context): Location? {
        if (!granted(ctx)) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val last = last(ctx)
        if (Build.VERSION.SDK_INT >= 30) {
            val on = lm.getProviders(true)
            val p = (if (fine(ctx) && on.contains(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER else null) ?: on.firstOrNull { it != LocationManager.PASSIVE_PROVIDER } ?: return last
            return kotlin.coroutines.suspendCoroutine { k ->
                try { lm.getCurrentLocation(p, null, ContextCompat.getMainExecutor(ctx)) { l -> k.resumeWith(Result.success(l ?: last)) } } catch (e: Exception) { k.resumeWith(Result.success(last)) }
            }
        }
        return last
    }

    private fun km(a: Double, b: Double, c: Double, d: Double): Double { val dy = (c - a) * 110.57; val dx = (d - b) * 111.32 * cos(a * Math.PI / 180); return sqrt(dx * dx + dy * dy) }
    private val junk = Regex("^(village|zone|cell|unknown)\\s*[\\dA-Za-z]{0,3}$", RegexOption.IGNORE_CASE)

    /** Village name for a position, or null when WANO has no village within 8 km. */
    data class Pl(val n: String, val p: String, val s: String, val d: String, val km: Double)
    val near = androidx.compose.runtime.mutableStateOf<List<Pl>>(emptyList())

    suspend fun village(la: Double, ln: Double): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        // the village label is the nearest VILLAGE (the tiles the web reads); named places and buildings are for hailing and navigation only
        try {
            val i = floor((la + 2) / 0.2).toInt(); val j = floor(ln / 0.2).toInt()
            val all = ArrayList<Pl>()
            for (a in -1..1) for (b in -1..1) {
                val txt = try { java.net.URL("${Cfg.SITE}/home/geo/cells/${i + a}_${j + b}.json").openConnection().apply { connectTimeout = 6000; readTimeout = 8000 }.getInputStream().bufferedReader().use { it.readText() } } catch (e: Exception) { continue }
                val arr = org.json.JSONArray(txt)
                for (k in 0 until arr.length()) { val v = arr.getJSONArray(k); val n = v.optString(0).trim(); if (n.isNotEmpty() && !junk.matches(n)) all.add(Pl(n, v.optString(3).trim(), v.optString(4).trim(), v.optString(5).trim(), km(la, ln, v.optDouble(1), v.optDouble(2)))) }
            }
            val seen = HashSet<String>()
            near.value = all.sortedBy { it.km }.filter { it.km <= 40.0 && seen.add(it.n) }.take(14)
            val best = all.minByOrNull { it.km }
            if (best != null && best.km <= 8.0) best.n else null
        } catch (e: Exception) { null }
    }
}
