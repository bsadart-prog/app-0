package africa.wano.nativeapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/* ---------------------------------------------------------------------------------------------------------------------------------
 * The Trivia hub's own pages, native. Trivia is one room with three levels; its rules come from the Chatrooms deliberation (ID gate, alias
 * or real name, session moderators, promotion). Nothing here makes up a topic: topics are opened by the room's moderators. Where a step
 * needs the moderator console or the server, the page says so and keeps what you type on this phone.
 * ------------------------------------------------------------------------------------------------------------------------------ */

private fun tvPrefs(ctx: android.content.Context) = ctx.getSharedPreferences("wano_chats", 0)

private data class TvSkin(val title: String, val sub: String, val a: Color, val b: Color)
private val TV = mapOf(
    "topics" to TvSkin("Topics", "Opened by the moderators of each session", Color(0xFFC84678), Color(0xFF4A1230)),
    "levels" to TvSkin("Levels and promotion", "How a street chat becomes a national conversation", Color(0xFF3C82BE), Color(0xFF10304F)),
    "mod" to TvSkin("Moderate a session", "Volunteer, learn the job, practise it", Color(0xFF288C64), Color(0xFF0B3626)),
    "safety" to TvSkin("Safety and reports", "Report, block, appeal, stay safe", Color(0xFFC83C3C), Color(0xFF4A1010)),
    "name" to TvSkin("My name here", "Your name or an alias, and who can see what", Color(0xFF785AC8), Color(0xFF2A1D52)),
    "me" to TvSkin("My space", "Your settings, bookmarks and data", Color(0xFF5A6E82), Color(0xFF1F2A36)),
)

@Composable
internal fun TriviaPage(slug: String, onBack: () -> Unit, onChats: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val sk = TV[slug] ?: return
    BackHandler { onBack() }
    val pf = remember { tvPrefs(ctx) }
    @Composable fun card(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(sk.a.copy(alpha = .13f), c.surface))).border(1.dp, Brush.linearGradient(listOf(sk.a.copy(alpha = .5f), c.line)), RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    @Composable fun h(s: String) = Text(s, style = t(16, 900, c.text))
    @Composable fun p(s: String) = Text(s, style = t(13, 500, c.muted))
    @Composable fun bullet(k: String, v: String) = Column { Text(k, style = t(14, 800, c.text)); Text(v, style = t(12, 500, c.muted)) }
    @Composable fun btn(label: String, filled: Boolean = true, on: () -> Unit) = Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).then(if (filled) Modifier.background(Brush.linearGradient(listOf(sk.a, sk.b))) else Modifier.border(1.dp, sk.a.copy(alpha = .7f), RoundedCornerShape(14.dp))).clickable { on() }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) { Text(label, style = t(14, 900, if (filled) Color.White else sk.a)) }
    @Composable fun field(v: String, hint: String, on: (String) -> Unit) = Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp)) {
        if (v.isEmpty()) Text(hint, style = t(14, 500, c.muted)); BasicTextField(v, on, singleLine = true, textStyle = t(14, 600, c.text), cursorBrush = SolidColor(c.text), modifier = Modifier.fillMaxWidth()) }
    @Composable fun chip(label: String, on: Boolean, tap: () -> Unit) = Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Brush.linearGradient(listOf(sk.a, sk.b)) else Brush.linearGradient(listOf(c.surface2, c.surface2))).clickable { tap() }.padding(14.dp, 9.dp)) { Text(label, style = t(13, 800, if (on) Color.White else c.text)) }

    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp, 0.dp, 26.dp, 26.dp)).background(Brush.linearGradient(listOf(sk.a, sk.b)))) {
            Row(Modifier.statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .30f)).clickable { onBack() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 800, Color.White)) }
                Column(Modifier.padding(start = 12.dp)) { Text(sk.title, style = t(21, 900, Color.White), maxLines = 1); Text(sk.sub, style = t(11, 500, Color.White.copy(alpha = .88f)), maxLines = 2) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 12.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (slug) {
                "topics" -> {
                    card { h("No topic is open right now"); p("A topic starts when a session moderator opens it inside the room. Moderators can also pin a topic, close a thread, and start a new one."); btn("Go to the Trivia room") { onChats() } }
                    card { h("When a topic heats up"); p("The room asks: \"This topic is heating up. Promote to Regional?\" Members vote, and the result is shown to everyone.") }
                }
                "levels" -> {
                    var lvl by remember { mutableStateOf(pf.getString("level", "local") ?: "local") }
                    card { h("The three levels"); bullet("Local", "About 5 km around you. Your street talking to your street."); bullet("Regional", "Your district."); bullet("National", "All of Uganda. Earned by a topic, not the starting point.") }
                    card { h("How a topic gets promoted"); p("When a local topic heats up the room is asked to promote it. Members vote. If it passes, it moves up one level.") }
                    card { h("My default level"); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("local" to "Local", "regional" to "Regional", "national" to "National").forEach { (k, n) -> chip(n, lvl == k) { lvl = k; pf.edit().putString("level", k).apply() } } }; p("Saved on this phone. The room opens at this level.") }
                }
                "mod" -> {
                    card { h("How moderating works"); p("There are no permanent moderators. You ask for a session, finish the course, get moderator rights for that session, and are rated afterwards. That keeps any one person from owning a room.") }
                    card { h("What a moderator can do"); listOf("Mute or warn a member", "Remove a message or a thread", "Ban a member for the session", "Pin a topic, close a thread, open a new topic", "Invite or remove people from the room", "Read the session log", "Escalate to WANO admin").forEach { p("•  $it") }; p("A permanent ban is only requested; WANO admin decides it.") }
                    var note by remember { mutableStateOf(pf.getString("mod_note", "") ?: "") }; var saved by remember { mutableStateOf(false) }
                    card { h("Apply to moderate"); field(note, "Why you, and which level you know best") { note = it.take(200); saved = false }; btn("Save my application") { pf.edit().putString("mod_note", note).apply(); saved = true }
                        p(if (saved) "Saved on this phone." else "Applications, the course and the practice console open with the moderator console. It is not switched on, so nothing is sent from here.") }
                }
                "safety" -> {
                    var blocked by remember { mutableStateOf(pf.getStringSet("blocked", emptySet()) ?: emptySet()) }; var nm by remember { mutableStateOf("") }
                    card { h("Report"); p("Inside a room, press and hold a message, then Report. The moderators and WANO admin see it. Reports are not shown to the person you reported.") }
                    card { h("People I blocked"); p("You will not see their messages on this phone.")
                        blocked.sorted().forEach { b -> Row(verticalAlignment = Alignment.CenterVertically) { Text(b, style = t(14, 700, c.text), modifier = Modifier.weight(1f)); Text("Unblock", style = t(13, 800, sk.a), modifier = Modifier.clickable { val s = blocked - b; pf.edit().putStringSet("blocked", s).apply(); blocked = s }.padding(8.dp)) } }
                        field(nm, "Name to block, as shown in the room") { nm = it.take(30) }; btn("Block", false) { if (nm.isNotBlank()) { val s = blocked + nm.trim(); pf.edit().putStringSet("blocked", s).apply(); blocked = s; nm = "" } } }
                    card { h("Appeal a decision"); p("If you were banned or moderated unfairly, appeals go to WANO admin. The appeal form opens with the moderator console; it is not switched on yet.") }
                    card { h("Room rules"); p("Only registered members, verified by NIN, can enter a room. An alias cannot be one already in use, a prohibited word, or close to a real public figure. Moderators can see who is behind an alias.") }
                }
                "name" -> {
                    var alias by remember { mutableStateOf(pf.getString("alias", "") ?: "") }; var useAlias by remember { mutableStateOf(pf.getBoolean("use_alias", false)) }; var saved by remember { mutableStateOf(false) }
                    card { h("In Trivia"); p("You choose, each time: your real name from your verified NIN, or an alias."); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chip("Real name", !useAlias) { useAlias = false; saved = false }; chip("Alias", useAlias) { useAlias = true; saved = false } }
                        if (useAlias) { field(alias, "Your alias") { alias = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' }.take(20); saved = false } }
                        btn("Save") { pf.edit().putString("alias", alias).putBoolean("use_alias", useAlias).apply(); saved = true }
                        p(if (saved) "Saved on this phone. Whether an alias is free is checked when you enter a room." else "Moderators can see the NIN behind an alias. That keeps the room accountable.") }
                    card { h("In Faith and Sports rooms"); p("Others see your first name and the first letter of your second name, for example Aisha N. This is fixed there. It cannot be an alias.") }
                    card { h("Someone is using my name"); p("Report it from Safety and reports. The report form opens with the moderator console; it is not switched on yet.") }
                }
                "me" -> {
                    card { h("My data on this phone"); p("Your level, alias choice, blocked names, drafts and the rooms you added are kept here, not on a server.")
                        btn("Share a copy of my data", false) { val all = pf.all.entries.joinToString("\n") { it.key + " = " + it.value }; ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, all), "My WANO chat data")) } }
                    var gone by remember { mutableStateOf(false) }
                    card { h("Delete my chat data"); p("Removes everything above from this phone."); btn(if (gone) "Deleted" else "Delete it now", false) { pf.edit().clear().apply(); gone = true } }
                }
            }
        }
    }
}
