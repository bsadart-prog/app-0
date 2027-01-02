package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

private fun ugx(v: Double): String = "UGX " + NumberFormat.getIntegerInstance(Locale.US).format(Math.round(v))
private fun num(s: String): Double = s.replace(",", "").trim().toDoubleOrNull() ?: 0.0

/**
 * The tools a customer needs right on a category's landing, worked out on the phone: no other screen.
 * What a business sells decides the set: shops get a basket total and a price-per-unit comparison,
 * food businesses get a per-head estimate, service businesses get a quote with deposit and a list of what to ask.
 */
@Composable
fun InlineTools(verb: String, cat: String, tint: Color, modifier: Modifier = Modifier, start: Int = 0) {
    val c = LocalWano.current
    val tools = when (verb) { "order" -> listOf("Per head", "Price per unit"); "book" -> listOf("Quote", "Ask before you book"); else -> listOf("Basket", "Price per unit") }
    var on by remember(cat, verb, start) { mutableIntStateOf(start % tools.size) }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, tint.copy(alpha = .4f), RoundedCornerShape(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tools for $cat", style = t(16, 800, c.text))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tools.forEachIndexed { i, n -> Text(n, style = t(13, 700, if (i == on) Color.White else c.text), modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == on) tint else c.surface2).clickable { on = i }.padding(14.dp, 8.dp)) }
        }
        when (tools[on]) {
            "Basket" -> Basket(tint)
            "Per head" -> PerHead(tint)
            "Quote" -> Quote(tint)
            "Price per unit" -> PerUnit(tint)
            else -> Asks(cat, tint)
        }
    }
}

@Composable private fun Num(label: String, v: String, tint: Color, modifier: Modifier = Modifier, on: (String) -> Unit) {
    val c = LocalWano.current
    Column(modifier) {
        Text(label, style = t(11, 700, c.muted, .6))
        Box(Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(12.dp, 11.dp)) {
            if (v.isEmpty()) Text("0", style = t(15, 500, c.muted))
            BasicTextField(v, { on(it.filter { ch -> ch.isDigit() || ch == '.' }) }, singleLine = true, textStyle = t(15, 700, c.text), cursorBrush = SolidColor(tint), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        }
    }
}
@Composable private fun Result(label: String, value: String, tint: Color, note: String = "") {
    val c = LocalWano.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = .16f)).border(1.dp, tint.copy(alpha = .5f), RoundedCornerShape(16.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = t(11, 700, c.muted, .6)); Text(value, style = t(24, 800, c.text)); if (note.isNotBlank()) Text(note, style = t(12, 500, c.muted))
    }
}

@Composable private fun Basket(tint: Color) {
    val p = remember { mutableStateListOf("", "", "") }; val q = remember { mutableStateListOf("1", "1", "1") }; var fee by remember { mutableStateOf("") }
    for (i in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Num("Item ${i + 1} price", p[i], tint, Modifier.weight(2f)) { p[i] = it }; Num("Qty", q[i], tint, Modifier.weight(1f)) { q[i] = it } }
    Num("Delivery fee (if any)", fee, tint) { fee = it }
    val sub = (0..2).sumOf { num(p[it]) * num(q[it]) }
    Result("Total", ugx(sub + num(fee)), tint, "Items " + ugx(sub) + " + delivery " + ugx(num(fee)))
}
@Composable private fun PerHead(tint: Color) {
    var g by remember { mutableStateOf("") }; var h by remember { mutableStateOf("") }; var fee by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Num("Guests", g, tint, Modifier.weight(1f)) { g = it }; Num("Cost per head", h, tint, Modifier.weight(1f)) { h = it } }
    Num("Delivery or service fee", fee, tint) { fee = it }
    val tot = num(g) * num(h) + num(fee)
    Result("Estimate", ugx(tot), tint, if (num(g) > 0) "About " + ugx(tot / num(g)) + " each with the fee shared" else "")
}
@Composable private fun Quote(tint: Color) {
    var hrs by remember { mutableStateOf("") }; var rate by remember { mutableStateOf("") }; var dep by remember { mutableStateOf("30") }; var mat by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Num("Hours or days", hrs, tint, Modifier.weight(1f)) { hrs = it }; Num("Rate each", rate, tint, Modifier.weight(1f)) { rate = it } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Num("Materials", mat, tint, Modifier.weight(1f)) { mat = it }; Num("Deposit %", dep, tint, Modifier.weight(1f)) { dep = it } }
    val tot = num(hrs) * num(rate) + num(mat)
    Result("Quote", ugx(tot), tint, "Deposit " + ugx(tot * num(dep) / 100.0) + " · balance " + ugx(tot - tot * num(dep) / 100.0))
}
@Composable private fun PerUnit(tint: Color) {
    val c = LocalWano.current
    var p1 by remember { mutableStateOf("") }; var s1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }; var s2 by remember { mutableStateOf("") }
    Text("Same product, two offers. Put the size in the same unit (litres, kg, pieces).", style = t(12, 500, c.muted))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Num("A: price", p1, tint, Modifier.weight(1f)) { p1 = it }; Num("A: size", s1, tint, Modifier.weight(1f)) { s1 = it } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Num("B: price", p2, tint, Modifier.weight(1f)) { p2 = it }; Num("B: size", s2, tint, Modifier.weight(1f)) { s2 = it } }
    val a = if (num(s1) > 0) num(p1) / num(s1) else 0.0; val b = if (num(s2) > 0) num(p2) / num(s2) else 0.0
    if (a > 0 && b > 0) Result(if (a <= b) "A is cheaper" else "B is cheaper", ugx(minOf(a, b)) + " per unit", tint, "You save " + ugx(Math.abs(a - b)) + " on every unit")
    else Result("Cheaper offer", "Enter both offers", tint)
}
@Composable private fun Asks(cat: String, tint: Color) {
    val c = LocalWano.current
    val items = listOf("What exactly is included in the price?", "When can you start, and how long will it take?", "How much deposit, and is it refundable?", "Can I see past work or a licence?", "What happens if something goes wrong?")
    val done = remember(cat) { mutableStateListOf(false, false, false, false, false) }
    items.forEachIndexed { i, s -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { done[i] = !done[i] }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(22.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (done[i]) tint else Color.Transparent).border(1.5.dp, tint, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) { if (done[i]) Text("✓", style = t(13, 800, Color.White)) }
        Text(s, style = t(14, 500, if (done[i]) c.muted else c.text)) } }
}
