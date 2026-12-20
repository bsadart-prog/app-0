package africa.wano.nativeapp

import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.SideEffect
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Real composables drawn with real pixels (no phone): the Go switcher sheet as the person sees it, saved as a PNG. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-xxhdpi")
class UiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun switcherSheet() {
        val live = GoLive(null); live.switcher = true
        rule.setContent { WanoTheme { ModSheet(live) { _, _ -> } } }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        val bm = rule.onRoot().captureToImage().asAndroidBitmap()
        val f = File("build/shots/switcher.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
