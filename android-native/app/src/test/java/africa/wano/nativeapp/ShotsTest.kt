package africa.wano.nativeapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws compiled screens with the app's own renderer and saves PNGs, so what the phone will show can be looked at (and compared with the web) before it ships. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-xxhdpi")
class ShotsTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, res: String, dark: Boolean, top: Float) {
        val sp = SpecParser.parse(javaClass.classLoader!!.getResource(res)!!.readText())
        rule.setContent {
            CompositionLocalProvider(LocalWano provides (if (dark) DarkColors else LightColors)) {
                val d = LocalDensity.current; val tm = rememberTextMeasurer()
                val imgs = remember { mutableStateMapOf<String, ImageBitmap>() }; val hs = remember { mutableStateMapOf<Int, Float>() }
                val cx = remember { Cx(tm, d.density * d.fontScale, imgs, hs).also { it.pageW = sp.w; it.light = !dark } }
                Canvas(Modifier.size(412.dp, 900.dp)) {
                    val s = size.width / sp.w
                    withTransform({ scale(s, s, Offset.Zero); translate(0f, -top) }) { drawRect(sp.bg, size = Size(sp.w, sp.h)); drawNode(sp.root, 0f, 1f, cx, false) }
                }
            }
        }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val f = File("build/shots/$name.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun groceriesTop() = shot("groceries-0", "groceries.dark.json", true, 0f)
    @Test fun groceriesMid() = shot("groceries-800", "groceries.dark.json", true, 800f)
}
