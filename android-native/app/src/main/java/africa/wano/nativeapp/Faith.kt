package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.*

/** Prayer-time maths, ported from the web's faith build (NOAA low-precision sun position). Pure functions, no network. */
object FaithCalc {
    const val KLA_LAT = 0.3476; const val KLA_LON = 32.5825
    class Method(val id: String, val name: String, val fajr: Double, val isha: Double, val ishaMin: Int = 0)
    val methods = listOf(Method("mwl", "Muslim World League", 18.0, 17.0), Method("uq", "Umm al-Qura", 18.5, 0.0, 90), Method("egy", "Egyptian Authority", 19.5, 17.5), Method("khi", "Karachi", 18.0, 18.0))

    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI
    private fun fix24(x: Double): Double { var v = x % 24.0; if (v < 0) v += 24.0; return v }
    private fun fix360(x: Double): Double { var v = x % 360.0; if (v < 0) v += 360.0; return v }

    private fun julian(y: Int, m: Int, d: Int): Double {
        var yy = y; var mm = m
        if (mm <= 2) { yy -= 1; mm += 12 }
        val a = floor(yy / 100.0); val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (yy + 4716)) + floor(30.6001 * (mm + 1)) + d + b - 1524.5
    }

    /** declination (degrees) and equation of time (hours) for a Julian date */
    private fun sun(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fix360(357.529 + 0.98560028 * d); val q = fix360(280.459 + 0.98564736 * d)
        val l = fix360(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = fix24(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0)
        return deg(asin(sin(rad(e)) * sin(rad(l)))) to (q / 15.0 - ra)
    }

    /** Local-time hours (0..24) for Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha. */
    fun times(date: LocalDate, lat: Double, lon: Double, tz: Double, m: Method): DoubleArray {
        val (decl, eqt) = sun(julian(date.year, date.monthValue, date.dayOfMonth) + 0.5 - tz / 24.0 + 0.0)
        val noon = 12 + tz - lon / 15.0 - eqt
        fun ang(a: Double, ccw: Boolean): Double {
            val c = (-sin(rad(a)) - sin(rad(lat)) * sin(rad(decl))) / (cos(rad(lat)) * cos(rad(decl)))
            val t = deg(acos(c.coerceIn(-1.0, 1.0))) / 15.0
            return if (ccw) noon - t else noon + t
        }
        val asrAngle = deg(atan(1.0 / (1.0 + tan(rad(abs(lat - decl))))))
        val asrT = deg(acos(((sin(rad(asrAngle)) - sin(rad(lat)) * sin(rad(decl))) / (cos(rad(lat)) * cos(rad(decl)))).coerceIn(-1.0, 1.0))) / 15.0
        val maghrib = ang(0.833, false)
        val isha = if (m.ishaMin > 0) maghrib + m.ishaMin / 60.0 else ang(m.isha, false)
        return doubleArrayOf(fix24(ang(m.fajr, true)), fix24(ang(0.833, true)), fix24(noon + 2.0 / 60.0), fix24(noon + asrT), fix24(maghrib), fix24(isha))
    }

    fun hm(h: Double): String { val tot = (h * 60).roundToInt(); return "%02d:%02d".format((tot / 60) % 24, tot % 60) }

    /** great-circle bearing from the person to the Kaaba, degrees from true north */
    fun qibla(lat: Double, lon: Double): Double {
        val p1 = rad(lat); val p2 = rad(21.4225); val dl = rad(39.8262 - lon)
        return fix360(deg(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))))
    }

    private val hijriMonths = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Thani", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah")
    fun hijri(d: LocalDate): String = try { val h = java.time.chrono.HijrahDate.from(d); "${h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)} ${hijriMonths[h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1]} ${h.get(java.time.temporal.ChronoField.YEAR)} AH" } catch (e: Exception) { "" }
}

private val NAMES = listOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha")
private fun ugx(v: Double) = "UGX " + java.text.NumberFormat.getIntegerInstance().format(v.roundToLong())
private fun num(s: String): Double = s.replace(",", "").trim().toDoubleOrNull() ?: 0.0

/** The Faith hub's working tools, native: every input is live, nothing is a picture of a calculator. */
@Composable
fun FaithScreen(onBack: () -> Unit, openHub: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(c.surface2).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 600, c.text)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text("Faith", style = t(22, 800, c.text)); Text("Prayer, zakat and giving", style = t(13, 500, c.muted)) }
            Box(Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, c.line, RoundedCornerShape(18.dp)).clickable { openHub() }.padding(14.dp, 8.dp)) { Text("Open hub", style = t(13, 600, c.teal)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Prayer times", "Zakat", "Fitr & Ushr", "Sadaqah").forEachIndexed { i, n ->
                Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if (tab == i) c.teal else c.surface2).clickable { tab = i }.padding(16.dp, 9.dp)) { Text(n, style = t(14, 600, if (tab == i) c.bg else c.text)) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 40.dp).imePadding()) {
            when (tab) { 0 -> PrayerTab(); 1 -> ZakatTab(); 2 -> FitrUshrTab(); else -> SadaqahTab() }
        }
    }
}

@Composable private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(18.dp)).padding(16.dp), content = content)
}

@Composable private fun Field(label: String, value: String, onChange: (String) -> Unit, hint: String = "0") {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(label, style = t(13, 500, c.muted))
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(14.dp, 12.dp)) {
            if (value.isEmpty()) Text(hint, style = t(16, 500, c.muted))
            BasicTextField(value, onChange, singleLine = true, textStyle = t(16, 600, c.text), cursorBrush = SolidColor(c.teal), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable private fun Row2(a: String, b: String, strong: Boolean = false) {
    val c = LocalWano.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(a, style = t(if (strong) 17 else 15, if (strong) 700 else 500, c.text), modifier = Modifier.weight(1f)); Text(b, style = t(if (strong) 18 else 15, if (strong) 800 else 600, if (strong) c.teal else c.text))
    }
}

@Composable private fun Pill(text: String, on: Boolean, click: () -> Unit) {
    val c = LocalWano.current
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) c.teal else c.surface2).clickable { click() }.padding(14.dp, 8.dp)) { Text(text, style = t(13, 600, if (on) c.bg else c.text)) }
}

@Composable internal fun PrayerTab() {
    val c = LocalWano.current; val ctx = LocalContext.current
    val loc = remember { Locate.last(ctx) }
    val lat = loc?.latitude ?: FaithCalc.KLA_LAT; val lon = loc?.longitude ?: FaithCalc.KLA_LON
    val tz = remember { java.util.TimeZone.getDefault().rawOffset / 3_600_000.0 + (if (java.util.TimeZone.getDefault().inDaylightTime(java.util.Date())) 1.0 else 0.0) }
    var mi by remember { mutableIntStateOf(ctx.getSharedPreferences("wano", 0).getInt("faith_method", 0)) }
    var now by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalDateTime.now(); delay(1000) } }
    val today = now.toLocalDate()
    val m = FaithCalc.methods[mi]
    val tm = remember(today, lat, lon, mi) { FaithCalc.times(today, lat, lon, tz, m) }
    val tomorrow = remember(today, lat, lon, mi) { FaithCalc.times(today.plusDays(1), lat, lon, tz, m) }
    val nowH = now.hour + now.minute / 60.0 + now.second / 3600.0
    val order = intArrayOf(0, 2, 3, 4, 5)   // the five prayers (sunrise only marks the end of Fajr)
    val nextIdx = order.firstOrNull { tm[it] > nowH }
    val fri = today.dayOfWeek == java.time.DayOfWeek.FRIDAY
    val pn = NAMES.toMutableList().also { if (fri) it[2] = "Jumu'ah" }
    val nextName = if (nextIdx != null) pn[nextIdx] else "Fajr"
    val nextAt = if (nextIdx != null) tm[nextIdx] else tomorrow[0] + 24.0
    val left = ((nextAt - nowH) * 3600).toInt().coerceAtLeast(0)
    Card {
        Text(FaithCalc.hijri(today), style = t(14, 600, c.teal))
        Text(today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() } + ", " + today.dayOfMonth + " " + today.month.name.lowercase().replaceFirstChar { it.uppercase() }, style = t(13, 500, c.muted))
        Spacer(Modifier.height(10.dp))
        Text("Next: $nextName", style = t(15, 600, c.muted))
        Text("%d:%02d:%02d".format(left / 3600, (left / 60) % 60, left % 60), style = t(40, 800, c.text))
        Text("until ${FaithCalc.hm(nextAt)}", style = t(13, 500, c.muted))
    }
    Card {
        for (i in 0..5) {
            val isNext = nextIdx == i
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).then(if (isNext) Modifier.clip(RoundedCornerShape(10.dp)).background(c.surface2).padding(10.dp, 6.dp) else Modifier), verticalAlignment = Alignment.CenterVertically) {
                Text(pn[i], style = t(16, if (isNext) 700 else 500, if (i == 1) c.muted else c.text), modifier = Modifier.weight(1f))
                Text(FaithCalc.hm(tm[i]), style = t(17, if (isNext) 800 else 600, if (isNext) c.teal else c.text))
            }
        }
    }
    Card {
        Row2("Suhoor ends (Fajr)", FaithCalc.hm(tm[0])); Row2("Iftar (Maghrib)", FaithCalc.hm(tm[4]))
        Row2("Qibla", "%d° from north".format(FaithCalc.qibla(lat, lon).roundToInt()))
        Text(if (loc != null) "Using your phone's last position." else "Using Kampala until your location is known.", style = t(12, 500, c.muted))
    }
    // Friday prayer: the weekly congregational prayer that replaces Dhuhr on Fridays
    val jumDay = if (fri && nowH < tm[2] + 1.5) today else today.plusDays(((5 - today.dayOfWeek.value + 7) % 7).let { if (it == 0) 7 else it }.toLong())
    val jumAt = if (jumDay == today) tm[2] else FaithCalc.times(jumDay, lat, lon, tz, m)[2]
    Card {
        Text("Jumu'ah (Friday prayer)", style = t(15, 700, c.text))
        Row2(if (jumDay == today) "Today" else jumDay.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() } + " " + jumDay.dayOfMonth + " " + jumDay.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3), "from " + FaithCalc.hm(jumAt))
        Text("The khutbah starts each mosque's own Jumu'ah, usually soon after Dhuhr time. Ask your mosque for its exact time. Before going: ghusl, clean clothes, Surat al-Kahf, and come early.", style = t(12, 500, c.muted))
    }
    val night = (tomorrow[0] + 24.0) - tm[4]
    Card {
        Row2("Islamic midnight", FaithCalc.hm(tm[4] + night / 2)); Row2("Last third of the night (Tahajjud)", FaithCalc.hm(tm[4] + night * 2 / 3)); Row2("Duha begins", FaithCalc.hm(tm[1] + 0.33))
    }
    FastingDays()
    Text("Method", style = t(13, 500, c.muted), modifier = Modifier.padding(bottom = 6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FaithCalc.methods.forEachIndexed { i, mm -> Pill(mm.name, mi == i) { mi = i; ctx.getSharedPreferences("wano", 0).edit().putInt("faith_method", i).apply() } }
    }
}

@Composable internal fun ZakatTab() {
    val c = LocalWano.current
    var cash by remember { mutableStateOf("") }; var gold by remember { mutableStateOf("") }; var silver by remember { mutableStateOf("") }
    var trade by remember { mutableStateOf("") }; var recv by remember { mutableStateOf("") }; var debts by remember { mutableStateOf("") }
    var nisab by remember { mutableStateOf("2400000") }; var held by remember { mutableStateOf(true) }
    val total = num(cash) + num(gold) + num(silver) + num(trade) + num(recv); val net = max(0.0, total - num(debts))
    val ns = num(nisab); val due = held && net >= ns && ns > 0
    val zakat = if (due) net * 0.025 else 0.0
    Card {
        Text("Wealth held for a full lunar year", style = t(15, 700, c.text)); Spacer(Modifier.height(10.dp))
        Field("Cash, bank and mobile money (UGX)", cash, { cash = it }); Field("Gold value (UGX)", gold, { gold = it }); Field("Silver value (UGX)", silver, { silver = it })
        Field("Trade goods and shares (UGX)", trade, { trade = it }); Field("Money owed to you that you expect back (UGX)", recv, { recv = it }); Field("Debts you owe now (UGX)", debts, { debts = it })
        Field("Nisab, the minimum (UGX)", nisab, { nisab = it })
        Text("Set the nisab from today's gold or silver price. Ask your scholar which one your community follows.", style = t(12, 500, c.muted))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { Pill("Held a full year", held) { held = !held }; Spacer(Modifier.width(8.dp)); Text(if (held) "yes" else "no", style = t(13, 500, c.muted)) }
    }
    Card {
        Row2("Total", ugx(total)); Row2("Less debts", ugx(num(debts))); Row2("Zakatable wealth", ugx(net))
        Row2(if (due) "Zakat due (2.5%)" else "Zakat due", ugx(zakat), true)
        Text(when { !held -> "Zakat is due once the wealth has been held for a full lunar year."; net < ns -> "Your wealth is under the nisab, so no zakat is due yet."; else -> "Give it to the eight categories: the poor, the needy, zakat workers, hearts being reconciled, freeing captives, those in debt, in the way of Allah, and the traveller." }, style = t(13, 500, c.muted))
    }
}

@Composable internal fun FitrUshrTab() {
    val c = LocalWano.current
    var people by remember { mutableStateOf("") }; var price by remember { mutableStateOf("") }
    var harvest by remember { mutableStateOf("") }; var perKg by remember { mutableStateOf("") }; var irrigated by remember { mutableStateOf(false) }
    val kg = num(people) * 2.5
    val h = num(harvest); val rate = if (irrigated) 0.05 else 0.10; val ushrDue = h >= 653.0
    Card {
        Text("Zakat al-Fitr", style = t(16, 700, c.text)); Spacer(Modifier.height(10.dp))
        Field("People in your household", people, { people = it }); Field("Price of staple food per kg (UGX)", price, { price = it })
        Row2("Staple to give", "%.1f kg".format(kg)); Row2("Or in money", ugx(kg * num(price)), true)
        Text("2.5 kg per person, paid before the Eid prayer.", style = t(12, 500, c.muted))
    }
    Card {
        Text("Ushr on harvest", style = t(16, 700, c.text)); Spacer(Modifier.height(10.dp))
        Field("Harvest (kg)", harvest, { harvest = it }); Field("Price per kg (UGX, optional)", perKg, { perKg = it })
        Row(verticalAlignment = Alignment.CenterVertically) { Pill("Rain-fed", !irrigated) { irrigated = false }; Spacer(Modifier.width(8.dp)); Pill("Irrigated", irrigated) { irrigated = true } }
        Spacer(Modifier.height(10.dp))
        Row2("Rate", if (irrigated) "5%" else "10%"); Row2("Ushr due", if (ushrDue) "%.1f kg".format(h * rate) else "0 kg", true)
        if (ushrDue && num(perKg) > 0) Row2("Worth about", ugx(h * rate * num(perKg)))
        Text(if (ushrDue || h == 0.0) "Due once the harvest reaches 653 kg." else "Under 653 kg, so no ushr is due.", style = t(12, 500, c.muted))
    }
}

@Composable internal fun SadaqahTab() {
    val c = LocalWano.current; val ctx = LocalContext.current
    val sp = remember { ctx.getSharedPreferences("wano", 0) }
    fun load(): List<Triple<Long, Double, String>> = try { val a = JSONArray(sp.getString("sadaqah", "[]")); (0 until a.length()).map { val o = a.getJSONObject(it); Triple(o.getLong("t"), o.getDouble("a"), o.optString("n")) } } catch (e: Exception) { emptyList() }
    var items by remember { mutableStateOf(load()) }
    var amt by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    fun save(l: List<Triple<Long, Double, String>>) { items = l; val a = JSONArray(); l.forEach { a.put(JSONObject().put("t", it.first).put("a", it.second).put("n", it.third)) }; sp.edit().putString("sadaqah", a.toString()).apply() }
    val month = java.time.YearMonth.now()
    fun inMonth(t: Long) = java.time.YearMonth.from(java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault())) == month
    Card {
        Text("Record a gift", style = t(16, 700, c.text)); Spacer(Modifier.height(10.dp))
        Field("Amount (UGX)", amt, { amt = it })
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Text("Note (who or what for, optional)", style = t(13, 500, c.muted)); Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(14.dp, 12.dp)) { BasicTextField(note, { note = it }, singleLine = true, textStyle = t(16, 500, c.text), cursorBrush = SolidColor(c.teal), modifier = Modifier.fillMaxWidth()) }
        }
        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(c.teal).clickable { val v = num(amt); if (v > 0) { save(listOf(Triple(System.currentTimeMillis(), v, note.trim())) + items); amt = ""; note = "" } }.padding(22.dp, 11.dp)) { Text("Save", style = t(15, 700, c.bg)) }
    }
    Card { Row2("This month", ugx(items.filter { inMonth(it.first) }.sumOf { it.second })); Row2("All time", ugx(items.sumOf { it.second }), true) }
    items.forEachIndexed { i, it ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ugx(it.second), style = t(16, 700, c.text))
                Text(java.time.Instant.ofEpochMilli(it.first).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() + (if (it.third.isNotEmpty()) "  ·  " + it.third else ""), style = t(12, 500, c.muted))
            }
            Text("Remove", style = t(13, 600, c.accent), modifier = Modifier.clickable { save(items.filterIndexed { j, _ -> j != i }) }.padding(8.dp))
        }
    }
    if (items.isEmpty()) Text("Nothing recorded yet. Gifts stay on this phone.", style = t(13, 500, c.muted))
}


/** Fasting days from the Hijri calendar on the phone: what is obligatory, what is sunnah, and the days on which fasting is not allowed. */
@Composable internal fun FastingDays() {
    val c = LocalWano.current; val ctx = LocalContext.current
    val today = remember { LocalDate.now() }
    fun hj(d: LocalDate): Pair<Int, Int> = try { val h = java.time.chrono.HijrahDate.from(d); h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) to h.get(java.time.temporal.ChronoField.DAY_OF_MONTH) } catch (e: Exception) { 0 to 0 }
    // kind: 0 obligatory, 1 sunnah, 2 not allowed
    fun info(d: LocalDate): Triple<Int, String, String>? {
        val (mo, dy) = hj(d); val dow = d.dayOfWeek.value
        return when {
            mo == 10 && dy == 1 -> Triple(2, "Eid al-Fitr", "Fasting is forbidden today")
            mo == 12 && dy == 10 -> Triple(2, "Eid al-Adha", "Fasting is forbidden today")
            mo == 12 && dy in 11..13 -> Triple(2, "Days of Tashriq", "Days of eating and remembrance; fasting is not allowed")
            mo == 9 -> Triple(0, "Ramadan", "Obligatory for every adult Muslim who is well and not travelling")
            mo == 12 && dy == 9 -> Triple(1, "Day of Arafah", "Strongly recommended, unless you are at Arafah on Hajj")
            mo == 12 && dy in 1..8 -> Triple(1, "First days of Dhul Hijjah", "Good deeds are most loved in these days, and fasting is one of them")
            mo == 1 && dy == 10 -> Triple(1, "Ashura", "Recommended; fast the 9th or the 11th with it")
            mo == 1 && dy == 9 -> Triple(1, "Tasu'a", "The 9th of Muharram, fasted with Ashura")
            dy in 13..15 -> Triple(1, "White day", "The three white days of the month, 13th, 14th and 15th")
            mo == 10 -> Triple(1, "Shawwal", "Six days of Shawwal after Ramadan, together or spread out")
            dow == 1 -> Triple(1, "Monday", "The Prophet (peace be upon him) used to fast on Mondays")
            dow == 4 -> Triple(1, "Thursday", "The Prophet (peace be upon him) used to fast on Thursdays")
            else -> null
        }
    }
    val upcoming = remember(today) { (0..20).mapNotNull { k -> val d = today.plusDays(k.toLong()); info(d)?.let { Triple(d, it.first, it) } }.take(8) }
    val ramadanIn = remember(today) { (1..420).firstOrNull { k -> hj(today.plusDays(k.toLong())).let { it.first == 9 && it.second == 1 } } }
    val inRamadan = hj(today).first == 9
    var qada by remember { mutableIntStateOf(ctx.getSharedPreferences("wano", 0).getInt("faith_qada", 0)) }
    fun setQ(v: Int) { qada = v.coerceIn(0, 60); ctx.getSharedPreferences("wano", 0).edit().putInt("faith_qada", qada).apply() }
    val red = Color(0xFFE2625B); val grn = Color(0xFF3FB984)
    Card {
        Text("Fasting days", style = t(15, 700, c.text))
        val now = info(today)
        Text(if (now == null) "Today: no set fast" else "Today: " + now.second + (if (now.first == 1) " (sunnah)" else if (now.first == 0) " (obligatory)" else " (not allowed)"), style = t(13, 600, c.teal), modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        if (inRamadan) Text("It is Ramadan now. Suhoor ends at Fajr and you break your fast at Maghrib; the times are above.", style = t(12, 500, c.muted), modifier = Modifier.padding(bottom = 8.dp))
        else if (ramadanIn != null) Text("Ramadan begins in about $ramadanIn days (" + today.plusDays(ramadanIn.toLong()).let { it.dayOfMonth.toString() + " " + it.month.name.lowercase().replaceFirstChar { x -> x.uppercase() } } + "), subject to the moon.", style = t(12, 500, c.muted), modifier = Modifier.padding(bottom = 8.dp))
        for ((d, kind, inf) in upcoming) {
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(62.dp)) { Text(d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = t(11, 600, c.muted)); Text(d.dayOfMonth.toString() + " " + d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = t(14, 700, c.text)) }
                Column(Modifier.weight(1f)) { Text(inf.second, style = t(14, 600, c.text), maxLines = 1); Text(inf.third, style = t(11, 500, c.muted), maxLines = 2) }
                Text(when (kind) { 0 -> "Obligatory"; 1 -> "Sunnah"; else -> "Not allowed" }, style = t(11, 800, when (kind) { 0 -> red; 1 -> grn; else -> c.muted }))
            }
        }
        Text("Dates come from the Hijri calendar on your phone and can differ by a day from your local moon sighting. Ask your mosque to confirm Ramadan and the two Eids.", style = t(11, 500, c.muted), modifier = Modifier.padding(top = 6.dp))
    }
    Card {
        Text("Missed Ramadan days to make up", style = t(15, 700, c.text))
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(21.dp)).background(c.surface2).clickable { setQ(qada - 1) }, contentAlignment = Alignment.Center) { Text("-", style = t(22, 700, c.text)) }
            Text(qada.toString(), style = t(28, 800, c.text))
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(21.dp)).background(c.teal).clickable { setQ(qada + 1) }, contentAlignment = Alignment.Center) { Text("+", style = t(22, 700, c.bg)) }
            Text("Tap + for each missed day, - when you make one up.", style = t(11, 500, c.muted), modifier = Modifier.weight(1f))
        }
    }
}
