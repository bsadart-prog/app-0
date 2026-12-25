package africa.wano.nativeapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** The one back button of the app: a round chevron, no word. */
@Composable
internal fun BackDot(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalWano.current
    Box(modifier.size(40.dp).clip(CircleShape).background(c.surface2).clickable { onClick() }, contentAlignment = Alignment.Center) { Text("‹", style = t(24, 700, c.text)) }
}
