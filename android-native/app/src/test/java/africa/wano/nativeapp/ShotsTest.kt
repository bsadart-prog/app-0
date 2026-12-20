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
    private fun shot(name: String, res: String, dark: Boolean, top: Float, kit: Int = 0) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val sp = SpecParser.parse(javaClass.classLoader!!.getResource(res)!!.readText())
        val dens = Density(3f, 1f)
        val tm = TextMeasurer(createFontFamilyResolver(ctx), dens, LayoutDirection.Ltr)
        val cx = Cx(tm, 3f, mutableStateMapOf(), mutableStateMapOf()).also { it.pageW = sp.w; it.light = !dark }
        if (kit > 0) findEid(sp.root, "hbKit")?.let { n -> cx.hs[n.id] = (n.ch[kit].x + n.ch[kit].w / 2f - (n.x + n.w / 2f)).coerceIn(0f, maxOf(0f, (n.hs ?: n.w) - n.w)) }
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

    @Test fun groceriesSwiped() = shot("groceries-kit1", "groceries.dark.json", true, 0f, 1)

    /** Where the header taps land: back, the WANO | category pill, the sun. Written out so a failure is visible without a phone. */
    @Test fun headerHits() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val sp = SpecParser.parse(javaClass.classLoader!!.getResource("groceries.dark.json")!!.readText())
        val dens = Density(3f, 1f)
        val tm = TextMeasurer(createFontFamilyResolver(ctx), dens, LayoutDirection.Ltr)
        val cx = Cx(tm, 3f, mutableStateMapOf(), mutableStateMapOf()).also { it.pageW = sp.w }
        val fixed = ArrayList<Node>(); fun fo(n: Node) { if (n.fixed) fixed.add(n) else n.ch.forEach { fo(it) } }; fo(sp.root)
        val out = StringBuilder("fixed nodes: " + fixed.joinToString { "[" + it.x + "," + it.y + "," + it.w + "," + it.h + " fb=" + it.fromBottom + "]" } + "\n")
        for ((nm, p) in listOf("back" to (50f to 31f), "pill" to (209f to 31f), "sun" to (374f to 31f))) {
            val a = fixed.filter { !it.fromBottom }.asReversed().firstNotNullOfOrNull { n -> hit(n, p.first, p.second, 0f, cx, true) }
            out.append(nm + " -> " + (if (a == null) "NULL" else "id=" + a.id + " sheet=" + (a.sheet != null) + " href=" + a.href) + "\n")
        }
        val f = File("build/shots/hits.txt"); f.parentFile!!.mkdirs(); f.writeText(out.toString())
    }

    /** Every screen the probe step downloaded from the public bucket goes through the app's real parser; the verdict is written out. */
    @Test fun liveParse() {
        val out = StringBuilder(); val dir = File("src/test/resources/live"); var n = 0; var bad = 0
        (dir.listFiles() ?: emptyArray()).sortedBy { it.name }.forEach { f ->
            val t = f.readText()
            val r = try { SpecParser.parse(t); null } catch (e: Throwable) { "FAIL " + e.javaClass.simpleName + ": " + e.message?.take(160) }
            n++; if (r != null) { bad++; if (bad <= 40) out.append(f.name + " (" + t.length + " chars, starts " + t.take(60).replace("\n", " ") + ") -> " + r + "\n") }
        }
        val o = File("build/shots/live.txt"); o.parentFile!!.mkdirs(); o.writeText("parsed " + n + " files, " + bad + " failed\n" + out.toString())
    }

    @Test fun groceriesKit2() = shot("groceries-kit2", "groceries.dark.json", true, 0f, 2)
}
