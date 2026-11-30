package app.kairo.ui.common

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * A one-line label for buttons, chips and toggles. On narrow phones or with a large system font
 * (Samsung's default is bigger) it shrinks a little instead of wrapping onto a second line, which
 * made buttons grow tall and their shapes look bulky. Never below 10sp; ellipsis as a last resort.
 */
@Composable
fun FitText(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified) {
    val max = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    Text(
        text, modifier, color = color, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = max, stepSize = 0.5.sp),
    )
}
