package africa.wano.nativeapp

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** The pictures WANO already owns for its banners: used on a banner until a pushed picture replaces them. */
object HeroArt {
    fun file(route: String?): String? {
        if (route == null) return null
        return when (route.substringBefore("-C")) {
            "H15", "H19" -> "herocivil"
            "H13" -> if (route == "H13-C01") "herofaith" else null
            "H4" -> "heroagri"
            "H7" -> "herobank"
            "H5" -> "heromobility"
            else -> null
        }
    }
    fun load(ctx: android.content.Context, route: String?): ImageBitmap? {
        val f = file(route) ?: return null
        return try { ctx.assets.open("goico/$f.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (e: Exception) { null }
    }
}
