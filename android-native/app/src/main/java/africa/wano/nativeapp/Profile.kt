package africa.wano.nativeapp

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(headerDp: androidx.compose.ui.unit.Dp, onBiz: () -> Unit = {}, onChange: () -> Unit) {
    val c = LocalWano.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var u by remember { mutableStateOf(Auth.user) }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(top = headerDp + 24.dp, start = 20.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (u != null) {
            val pic = u!!.optString("picture")
            if (pic.startsWith("https:")) AsyncImage(pic, null, Modifier.size(84.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            else Box(Modifier.size(84.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { Text(u!!.optString("name", "?").take(1).uppercase(), style = t(32, 700, c.text)) }
            Text(u!!.optString("name"), style = t(22, 700, c.text))
            Text(u!!.optString("email"), style = t(14, 400, c.muted))
            Text("My businesses", style = t(15, 700, androidx.compose.ui.graphics.Color(0xFF14201A)), modifier = Modifier.clip(RoundedCornerShape(50)).background(c.accent).clickable { onBiz() }.padding(horizontal = 28.dp, vertical = 12.dp))
            Text("Sign out", style = t(15, 700, c.text), modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).clickable { Auth.signOut(ctx); u = null; onChange() }.padding(horizontal = 24.dp, vertical = 12.dp))
        } else {
            Text("Sign in to WANO", style = t(24, 700, c.text))
            Text("Use your Google account to ask for a ride, register as a rider, list things and chat.", style = t(14, 400, c.muted))
            Text(if (busy) "Opening Google..." else "Continue with Google", style = t(16, 700, androidx.compose.ui.graphics.Color(0xFF14201A)),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(androidx.compose.ui.graphics.Color.White).clickable(enabled = !busy) {
                    busy = true; msg = null
                    scope.launch { val r = Auth.signIn(ctx as Activity); busy = false; msg = r; u = Auth.user; if (r == null) onChange() }
                }.padding(horizontal = 28.dp, vertical = 14.dp))
            msg?.let { Text(it, style = t(13, 500, c.accent)) }
        }
    }
}
