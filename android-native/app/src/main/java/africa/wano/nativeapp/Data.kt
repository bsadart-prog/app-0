package africa.wano.nativeapp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Cfg {
    const val API = "https://wano-api.wanoapp.workers.dev"
    const val SITE = "https://wano-preview.wanoapp.workers.dev"
    const val UA = "Mozilla/5.0 (Linux; Android 13; WANO-Native) AppleWebKit/537.36 Mobile"
}

data class Hub(val id: String, val slug: String, val name: String, val short: String, val color: Long, val tagline: String) {
    val url get() = Cfg.SITE + "/hub-" + slug + "/"
}
data class Slide(val headline: String, val line: String, val cta: String, val route: String, val tone: String, val img: String, val by: String, val house: Boolean)
data class TickerItem(val kind: String, val text: String)

object Api {
    private val cache = HashMap<String, Pair<Long, String>>()

    /** An authenticated call (the signed-in person's session). Returns the HTTP status and body; status 0 means the network failed, 401 means sign in. */
    suspend fun call(method: String, path: String, body: JSONObject? = null, idem: String? = null): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            val c = URL(Cfg.API + path).openConnection() as HttpURLConnection
            c.requestMethod = method; c.connectTimeout = 6000; c.readTimeout = 15000
            c.setRequestProperty("accept", "application/json"); c.setRequestProperty("user-agent", Cfg.UA)
            Auth.token?.takeIf { it.isNotEmpty() }?.let { c.setRequestProperty("authorization", "Bearer $it") }
            if (idem != null) c.setRequestProperty("idempotency-key", idem)
            if (body != null) { c.doOutput = true; c.setRequestProperty("content-type", "application/json"); c.outputStream.use { it.write(body.toString().toByteArray()) } }
            val code = c.responseCode
            val s = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            code to s
        } catch (e: Exception) { 0 to "" }
    }

    /** One bounded GET with a short in-memory cache; null on any trouble, so screens show nothing instead of inventing something. */
    suspend fun get(path: String, ttl: Long = 60_000, readMs: Int = 5000): String? = withContext(Dispatchers.IO) {
        val hit = synchronized(cache) { cache[path] }
        if (hit != null && System.currentTimeMillis() - hit.first < ttl) return@withContext hit.second
        try {
            val c = URL(Cfg.API + path).openConnection() as HttpURLConnection
            c.connectTimeout = 4000; c.readTimeout = readMs
            c.setRequestProperty("accept", "application/json"); c.setRequestProperty("user-agent", Cfg.UA)
            if (c.responseCode in 200..299) {
                val s = c.inputStream.bufferedReader().use { it.readText() }
                synchronized(cache) { cache[path] = System.currentTimeMillis() to s }; s
            } else null
        } catch (e: Exception) { null }
    }

    fun slug(s: String?) = (s ?: "").lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).trim('-')
    suspend fun slides(seed: Int, village: String? = null): List<Slide> {
        val cell = slug(village)
        val s = get("/v1/ads/feed?placement=home&s=$seed" + (if (cell.isNotEmpty()) "&cell=$cell" else ""), 60_000) ?: return emptyList()
        return try {
            val a = JSONObject(s).optJSONArray("slides") ?: JSONArray()
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Slide(o.optString("headline"), o.optString("line"), o.optString("cta"), o.optString("route"), o.optString("tone", "mint"), o.optString("img"), o.optString("by"), o.optString("kind") == "house")
            }.filter { it.headline.isNotBlank() }
        } catch (e: Exception) { emptyList() }
    }

    /** the pictures the admin attached to one category (H1-C04), then its group's, as full media addresses; empty = none uploaded */
    suspend fun heroPics(cat: String): List<String> {
        val s = get("/v1/ads/feed?placement=cat&hub=$cat", 60_000) ?: return emptyList()
        return try {
            val a = JSONObject(s).optJSONArray("slides") ?: JSONArray()
            val all = (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("img").isNotBlank() && it.optString("kind") == "house" }
            val own = all.filter { it.optString("hub") == cat }
            (if (own.isNotEmpty()) own else all).mapNotNull { mediaUrl(it.optString("img")) }.distinct().take(6)
        } catch (e: Exception) { emptyList() }
    }

    /** null = the network failed (keep what is on screen); empty = the admin cleared the ticker. */
    suspend fun ticker(): List<TickerItem>? {
        val s = get("/v1/ticker", 15_000) ?: return null
        return try {
            val a = JSONObject(s).optJSONArray("items") ?: JSONArray()
            (0 until a.length()).map { i -> a.getJSONObject(i).let { TickerItem(it.optString("kind", "Announcement"), it.optString("text")) } }.filter { it.text.isNotBlank() }
        } catch (e: Exception) { null }
    }

    fun hubs(ctx: Context): List<Hub> = try {
        val a = JSONArray(ctx.assets.open("hubs.json").bufferedReader().use { it.readText() })
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Hub(o.getString("id"), o.getString("slug"), o.getString("name"), o.getString("short"), android.graphics.Color.parseColor(o.getString("color")).toLong() and 0xFFFFFFFFL, o.optString("tagline"))
        }
    } catch (e: Exception) { emptyList() }

    fun mediaUrl(u: String): String? = when {
        u.startsWith("m:M-") -> Cfg.API + "/v1/media/" + u.substring(2)
        u.startsWith("https:") -> u
        u.startsWith("asset:") -> u
        else -> null
    }
}
