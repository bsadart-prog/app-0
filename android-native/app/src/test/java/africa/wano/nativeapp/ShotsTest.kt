package africa.wano.nativeapp

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws compiled screens with the app's own renderer straight into a bitmap (no window, no phone) and saves PNGs, so what the phone will show can be looked at and compared with the web before it ships. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ShotsTest {
    private fun shot(name: String, res: String, dark: Boolean, top: Float) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val sp = SpecParser.parse(javaClass.classLoader!!.getResource(res)!!.readText())
        val dens = Density(3f, 1f)
        val tm = TextMeasurer(createFontFamilyResolver(ctx), dens, LayoutDirection.Ltr)
        val cx = Cx(tm, 3f, mutableStateMapOf(), mutableStateMapOf()).also { it.pageW = sp.w; it.light = !dark }
        val w = (412 * 3); val h = (900 * 3)
        val img = ImageBitmap(w, h)
        CanvasDrawScope().draw(dens, LayoutDirection.Ltr, Canvas(img), Size(w.toFloat(), h.toFloat())) {
            val s = size.width / sp.w
            withTransform({ scale(s, s, Offset.Zero); translate(0f, -top) }) { drawRect(sp.bg, size = Size(sp.w, sp.h)); drawNode(sp.root, 0f, 1f, cx, false) }
        }
        val f = File("build/shots/$name.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { img.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun groceriesTop() = shot("groceries-0", "groceries.dark.json", true, 0f)
    @Test fun groceriesMid() = shot("groceries-800", "groceries.dark.json", true, 800f)
}
