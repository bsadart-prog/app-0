package africa.wano.nativeapp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import coil.compose.AsyncImage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** Shrinks a picked photo to a JPEG under the server's 450 KB cap. */
private fun shrink(ctx: android.content.Context, uri: Uri): ByteArray? = try {
    val bmp0 = ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) } ?: return null
    var side = 1600; var out: ByteArray? = null
    while (side >= 640 && out == null) {
        val k = minOf(1f, side / maxOf(bmp0.width, bmp0.height).toFloat())
        val bmp = if (k < 1f) Bitmap.createScaledBitmap(bmp0, (bmp0.width * k).toInt(), (bmp0.height * k).toInt(), true) else bmp0
        var q = 85
        while (q >= 45) { val bo = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, q, bo); if (bo.size() <= 440 * 1024) { out = bo.toByteArray(); break }; q -= 10 }
        side -= 320
    }
    out
} catch (e: Exception) { null }

/** The owner's picture manager: up to five pictures, sent to WANO for approval; the old set stays live until the new one is approved. */
@Composable
fun HeroManage(bizId: String, accent: Color, onClose: () -> Unit) {
    val c = LocalWano.current; val ctx = LocalContext.current; val sc = rememberCoroutineScope()
    var refs by remember { mutableStateOf<List<String>>(emptyList()) }
    var state by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }; var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    suspend fun load() {
        val (st, tx) = Api.call("GET", "/v1/businesses/mine"); if (st != 200) return
        try { val a = JSONObject(tx).getJSONArray("businesses"); for (i in 0 until a.length()) { val o = a.getJSONObject(i); if (o.optString("id") == bizId) {
            fun l(k: String): List<String> = o.optJSONArray(k)?.let { x -> (0 until x.length()).map { x.optString(it) } } ?: emptyList()
            state = o.optString("heroState"); note = o.optString("heroNote"); refs = if (state == "pending") l("heroPending") else l("hero") } } } catch (e: Exception) { }
    }
    LaunchedEffect(bizId) { load() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && refs.size < 5) sc.launch {
            busy = true; msg = "Uploading…"
            val bytes = withContext(Dispatchers.IO) { shrink(ctx, uri) }
            if (bytes == null) { msg = "That picture could not be read."; busy = false; return@launch }
            val (st, tx) = Api.call("POST", "/v1/media", JSONObject().put("mime", "image/jpeg").put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)))
            if (st == 201) { refs = refs + JSONObject(tx).optString("ref"); state = "draft"; msg = "" } else msg = if (st == 429) "Too many tries. Wait a little." else if (st == 409) "You have reached the picture limit." else "Upload failed. Try again."
            busy = false
        }
    }
    Column(Modifier.fillMaxSize().background(c.bg).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Pictures at the top of your page", style = t(18, 800, c.text), modifier = Modifier.weight(1f)); Text("Close", style = t(14, 700, accent), modifier = Modifier.clickable { onClose() }.padding(8.dp)) }
        Text(when (state) { "pending" -> "A person at WANO is checking these before they show."; "rejected" -> "Taken down: " + note.ifBlank { "Not accepted." } + " New pictures will be checked by a person first."; "approved" -> "Live on your page."; "draft" -> "Not sent yet."; else -> "Up to 5 pictures of your own work, shop or products. They go live straight away. If people report them, WANO checks." }, style = t(13, 500, c.muted))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 5) {
                val r = refs.getOrNull(i); val u = r?.let { Api.mediaUrl(it) }
                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable(enabled = r != null && !busy) { refs = refs.filterIndexed { j, _ -> j != i }; state = "draft" }, contentAlignment = Alignment.Center) {
                    if (u != null) { AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop); Text("×", style = t(18, 800, Color.White), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) }
                    else Text("+", style = t(22, 600, c.muted))
                }
            }
        }
        Text("Tap a picture to remove it.", style = t(11, 500, c.muted))
        if (msg.isNotBlank()) Text(msg, style = t(13, 600, c.text))
        Text(if (refs.size < 5) "Add a picture" else "Five is the limit", style = t(15, 700, c.bg), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (refs.size < 5 && !busy) accent else c.muted).clickable(enabled = refs.size < 5 && !busy) { pick.launch("image/*") }.padding(14.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        val can = state == "draft" && !busy
        Text(if (refs.isEmpty() && state == "draft") "Remove all pictures" else "Publish", style = t(15, 700, c.bg), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (can) c.text else c.muted).clickable(enabled = can) {
            sc.launch { busy = true; val (st, _) = Api.call("PUT", "/v1/businesses/$bizId", JSONObject().put("hero", JSONArray(refs))); msg = if (st == 200) (if (refs.isEmpty()) "Removed." else "Published.") else "Not sent (code $st). Try again."; if (st == 200) load(); busy = false }
        }.padding(14.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text("Pictures must be yours. No other shops' names or phone numbers, no pictures of children's faces, nothing misleading.", style = t(11, 500, c.muted))
    }
}
