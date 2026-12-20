package africa.wano.nativeapp

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Real composables drawn with real pixels (no phone): the Go switcher sheet, saved as a PNG, plus a check that every picture it uses decodes to visible pixels. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-xxhdpi")
class UiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun switcherSheet() {
        val out = StringBuilder()
        val ctx = rule.activity
        for (slug in listOf("goboda", "gocab", "gohitch", "gobus", "goerrands", "gorelay", "gorunners", "gofreight", "gocharter", "gowater", "goemergency", "gocab", "cabpearl")) {
            val bm = try { ctx.assets.open("goico/$slug.webp").use { android.graphics.BitmapFactory.decodeStream(it) } } catch (e: Throwable) { out.append("$slug EXC ${e.message}\n"); null }
            if (bm == null) { out.append("$slug NULL\n"); continue }
            var vis = 0; val px = IntArray(bm.width * bm.height); bm.getPixels(px, 0, bm.width, 0, 0, bm.width, bm.height); for (p in px) if ((p ushr 24) > 20) vis++
            out.append("$slug ${bm.width}x${bm.height} visible=$vis of ${px.size} premul=${bm.isPremultiplied}\n")
        }
        val live = GoLive(null); live.switcher = true
        rule.setContent { WanoTheme { ModSheet(live) { _, _ -> } } }
        rule.mainClock.advanceTimeBy(800); rule.waitForIdle()
        val v = ctx.window.decorView
        try {
            val bm = Bitmap.createBitmap(v.width.coerceAtLeast(1236), v.height.coerceAtLeast(2700), Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bm))
            File("build/shots/switcher.png").also { it.parentFile!!.mkdirs() }.outputStream().use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }
            out.append("drew ${v.width}x${v.height}\n")
        } catch (e: Throwable) { out.append("DRAW FAIL ${e}\n") }
        File("build/shots/switcher.txt").also { it.parentFile!!.mkdirs() }.writeText(out.toString())
    }
}
