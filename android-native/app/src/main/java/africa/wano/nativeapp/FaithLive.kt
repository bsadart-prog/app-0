package africa.wano.nativeapp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.*
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import kotlin.math.*

/** Faith live cards: same maths as pipeline/hubs/faith.js, computed on the phone, nothing leaves it. Kampala. */
object Faith {
    private const val LAT = 0.3476; private const val LON = 32.5825; private const val TZ = 3.0; private const val R = PI / 180
    private class Sun(val dec: Double, val eqt: Double)
    private fun jd(d: LocalDate) = d.atTime(12, 0).toEpochSecond(ZoneOffset.ofHours(3)) / 86400.0 + 2440587.5
    private fun sun(d: LocalDate): Sun {
        val n = jd(d) - 2451545.0; val L = (280.46 + 0.9856474 * n).mod(360.0); val g = ((357.528 + 0.9856003 * n).mod(360.0)) * R
        val lam = (L + 1.915 * sin(g) + 0.02 * sin(2 * g)) * R; val eps = (23.439 - 0.0000004 * n) * R
        val dec = asin(sin(eps) * sin(lam)); val ra = atan2(cos(eps) * sin(lam), cos(lam)) / R / 15
        var e = L / 15 - ((ra + 24) % 24); if (e > 12) e -= 24; if (e < -12) e += 24
        return Sun(dec, e * 60)
    }
    private fun at(ang: Double, rise: Boolean, s: Sun): Double? {
        val c = (sin(-ang * R) - sin(LAT * R) * sin(s.dec)) / (cos(LAT * R) * cos(s.dec)); if (c > 1 || c < -1) return null
        val h = acos(c) / R / 15; val noon = 12 + TZ - LON / 15 - s.eqt / 60; return if (rise) noon - h else noon + h
    }
    private fun asr(s: Sun): Double {
        val a = atan(1 / (1 + tan(abs(LAT * R - s.dec)))); val c = (sin(a) - sin(LAT * R) * sin(s.dec)) / (cos(LAT * R) * cos(s.dec))
        return 12 + TZ - LON / 15 - s.eqt / 60 + acos(c) / R / 15
    }
    val METHODS = listOf(Triple("Muslim World League", 18.0, 17.0), Triple("Umm al-Qura", 18.5, 0.0), Triple("Egyptian General Authority", 19.5, 17.5), Triple("Karachi", 18.0, 18.0))
    fun prayer(d: LocalDate, m: Int): List<Pair<String, Double?>> {
        val me = METHODS[m]; val s = sun(d); val mg = at(.833, false, s)
        val isha = if (m == 1) mg?.plus(1.5) else at(me.third, false, s)
        return listOf("Fajr" to at(me.second, true, s), "Sunrise" to at(.833, true, s), (if (d.dayOfWeek == java.time.DayOfWeek.FRIDAY) "Jumu'ah" else "Dhuhr") to (12 + TZ - LON / 15 - s.eqt / 60 + 2 / 60.0), "Asr" to asr(s), "Maghrib" to mg, "Isha" to isha)
    }
    fun clock(h: Double?): String { if (h == null) return "--:--"; val m = (((h + 24) % 24) * 60).roundToInt(); return "%02d:%02d".format((m / 60) % 24, m % 60) }
    fun left(ms: Long): String { val m = max(0, (ms / 60000.0).roundToInt()); val h = m / 60; return if (h > 0) "$h h ${m % 60} min" else "$m min" }
    private fun ms(d: LocalDate, h: Double) = d.atStartOfDay(ZoneOffset.ofHours(3)).toInstant().toEpochMilli() + (h * 3600000).toLong()
    fun easterW(y: Int): LocalDate { val a = y % 19; val b = y / 100; val c = y % 100; val d = b / 4; val e = b % 4; val f = (b + 8) / 25; val g = (b - f + 1) / 3; val h = (19 * a + b - d - g + 15) % 30; val i = c / 4; val k = c % 4; val l = (32 + 2 * e + 2 * i - h - k) % 7; val m = (a + 11 * h + 22 * l) / 451; val mo = (h + l - 7 * m + 114) / 31; val da = (h + l - 7 * m + 114) % 31 + 1; return LocalDate.of(y, mo, da) }
    fun easterO(y: Int): LocalDate { val a = y % 4; val b = y % 7; val c = y % 19; val d = (19 * c + 15) % 30; val e = (2 * a + 4 * b - d + 34) % 7; val mo = (d + e + 114) / 31; val da = (d + e + 114) % 31 + 1; return LocalDate.of(y, mo, da).plusDays(if (y > 2099) 14 else 13) }
    fun season(day: LocalDate): Pair<String, Color> {
        val y = day.year; val e = easterW(y); val x = LocalDate.of(y, 12, 25); val adv = x.minusDays(((x.dayOfWeek.value % 7) + 6) % 7 + 21L)
        val ash = e.minusDays(46); val pent = e.plusDays(49); val bap = LocalDate.of(y, 1, 13)
        return when {
            !day.isBefore(adv) -> "Advent" to Color(0xFF6A3B8C)
            !day.isAfter(bap) -> "Christmas" to Color(0xFFD9D2C0)
            !day.isBefore(ash) && day.isBefore(e.minusDays(7)) -> "Lent" to Color(0xFF6A3B8C)
            !day.isBefore(e.minusDays(7)) && day.isBefore(e) -> "Holy Week" to Color(0xFF8A1C2B)
            !day.isBefore(e) && !day.isAfter(pent) -> if (day == pent) "Pentecost" to Color(0xFFB3202E) else "Easter" to Color(0xFFD9D2C0)
            else -> "Ordinary Time" to Color(0xFF2E8B57)
        }
    }
    fun hijri(d: LocalDate): String = try {
        val h = HijrahDate.from(d.atStartOfDay().atZone(ZoneId.of("Africa/Kampala")).toLocalDate().let { HijrahChronology.INSTANCE.date(it) })
        val names = listOf("Muharram", "Safar", "Rabiʻ I", "Rabiʻ II", "Jumada I", "Jumada II", "Rajab", "Shaʻban", "Ramadan", "Shawwal", "Dhu al-Qiʻdah", "Dhu al-Hijjah")
        "${h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)} ${names[h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1]} ${h.get(java.time.temporal.ChronoField.YEAR)} AH"
    } catch (e: Exception) { "Not available on this phone" }
}

@Composable
fun FaithLive(kind: String, acc: Color, ink: Color, big: Boolean = false) {
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30000); tick = System.currentTimeMillis() } }
    var method by remember { mutableStateOf(0) }
    val zone = ZoneOffset.ofHours(3); val now = Instant.ofEpochMilli(tick).atZone(zone); val day = now.toLocalDate()
    fun chips(items: List<Pair<String, String>>, on: String?) = @Composable {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((a, b) in items) Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).background(if (a == on) acc.copy(alpha = .22f) else ink.copy(alpha = .06f)).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(a, style = t(9, 600, ink.copy(alpha = .65f)), maxLines = 1); Text(b, style = t(12, 700, ink), maxLines = 1) }
        }
    }
    when (kind) {
        "prayer" -> {
            val tt = Faith.prayer(day, method); val nowMs = tick
            val nx = tt.firstOrNull { it.first != "Sunrise" && it.second != null && ms2(day, it.second!!) > nowMs }
            val head = if (nx != null) "${nx.first} in ${Faith.left(ms2(day, nx.second!!) - nowMs)}" else "Fajr (tomorrow) in ${Faith.left(ms2(day.plusDays(1), Faith.prayer(day.plusDays(1), method)[0].second ?: 5.0) - nowMs)}"
            Text(head, style = t(16, 800, ink), maxLines = 1)
            chips(tt.map { it.first to Faith.clock(it.second) }, nx?.first)()
            Text("Method: ${Faith.METHODS[method].first} · tap to change", style = t(10, 500, acc), modifier = Modifier.clickable { method = (method + 1) % Faith.METHODS.size })
        }
        "hijri" -> { Text(Faith.hijri(day), style = t(18, 800, ink), maxLines = 1); Text("Expected date. Ramadan and Eid are confirmed by moon sighting.", style = t(11, 500, ink.copy(alpha = .65f)), maxLines = 2) }
        "season-west", "season-orth" -> {
            val y = day.year; var s = Faith.season(day); val line: String
            if (kind == "season-orth") { val p = Faith.easterO(y); line = "Pascha this year: ${p.dayOfMonth} ${p.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)}."; s = (if (!day.isBefore(p.minusDays(48)) && day.isBefore(p)) "Great Lent" else if (!day.isBefore(p) && !day.isAfter(p.plusDays(39))) "Paschaltide" else "Ordinary time") to Color(0xFFA87A1A) }
            else { val e = Faith.easterW(y); line = "Easter this year: ${e.dayOfMonth} ${e.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)}." }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.size(12.dp).clip(CircleShape).background(s.second)); Text(s.first, style = t(18, 800, ink)) }
            Text(line, style = t(11, 500, ink.copy(alpha = .65f)), maxLines = 2)
        }
        "sabbath", "sabbath-jew" -> {
            val jew = kind == "sabbath-jew"; val dow = day.dayOfWeek.value % 7
            var fri = day.plusDays(((5 - dow + 7) % 7).toLong()); if (dow == 6) fri = day.minusDays(1)
            val sat = fri.plusDays(1); val sf = sunOf(fri); val ss = sunOf(sat)
            val start = ms2(fri, sf) - if (jew) 18 * 60000 else 0; val end = ms2(sat, ss); val inS = tick in start until end
            Text(if (inS) "Sabbath now · ends in ${Faith.left(end - tick)}" else "Begins in ${Faith.left(start - tick)}", style = t(16, 800, ink), maxLines = 2)
            chips(listOf((if (jew) "Candles" else "Begins") to Faith.clock(sf - if (jew) .3 else 0.0), "Ends" to Faith.clock(ss)), null)()
        }
    }
}
private fun ms2(d: LocalDate, h: Double) = d.atStartOfDay(ZoneOffset.ofHours(3)).toInstant().toEpochMilli() + (h * 3600000).toLong()
private fun sunOf(d: LocalDate): Double = Faith.prayer(d, 0)[4].second ?: 18.5

/** Next prayer, live, on the Islam billboard: a glass strip that carries the countdown and all five times, so the page spends no scroll space on it. */
@Composable
fun PrayerStrip(acc: Color, modifier: Modifier = Modifier) {
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(15000); tick = System.currentTimeMillis() } }
    val zone = ZoneOffset.ofHours(3); val day = Instant.ofEpochMilli(tick).atZone(zone).toLocalDate()
    val tt = Faith.prayer(day, 0).filter { it.first != "Sunrise" }
    val nx = tt.firstOrNull { it.second != null && ms2(day, it.second!!) > tick }
    val name = nx?.first ?: "Fajr"
    val left = if (nx != null) Faith.left(ms2(day, nx.second!!) - tick) else Faith.left(ms2(day.plusDays(1), Faith.prayer(day.plusDays(1), 0)[0].second ?: 5.0) - tick)
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "pp").animateFloat(.35f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100), androidx.compose.animation.core.RepeatMode.Reverse), label = "pd")
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(Color(0xAA06110D)).androidx_border(shape).padding(14.dp, 10.dp, 14.dp, 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(acc.copy(alpha = pulse)))
            Text("NEXT PRAYER  ·  " + Faith.hijri(day), style = t(10, 800, Color.White.copy(alpha = .72f), 1.0), modifier = Modifier.padding(start = 8.dp), maxLines = 1)
        }
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
            Text(name, style = t(22, 900, Color.White), maxLines = 1)
            Text("in $left", style = t(22, 900, acc.copy(red = (acc.red + .5f).coerceAtMost(1f), green = (acc.green + .5f).coerceAtMost(1f), blue = (acc.blue + .5f).coerceAtMost(1f))), modifier = Modifier.padding(start = 8.dp), maxLines = 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for ((n, h) in tt) { val on = n == nx?.first
                Column(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).background(if (on) acc.copy(alpha = .55f) else Color.White.copy(alpha = .08f)).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(n, style = t(9, 700, Color.White.copy(alpha = .8f)), maxLines = 1); Text(Faith.clock(h), style = t(11, 800, Color.White), maxLines = 1) } }
        }
    }
}
private fun Modifier.androidx_border(shape: androidx.compose.ui.graphics.Shape) = this.then(Modifier.border(1.dp, Color.White.copy(alpha = .18f), shape))
