package mega.privacy.android.core.sharedcomponents.selection

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * The teardrop text selection handle: a circle with the corner squared off on the side that
 * anchors the text. It only draws; the caller places it and handles the drag.
 *
 * @param isStart true for the handle at the selection start, which squares its top-right corner;
 * false squares the top-left corner. The corner does not mirror in right-to-left layouts.
 */
@Composable
fun SelectionHandle(
    isStart: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(SelectionHandleVisualSize)) {
        val radius = size.width / 2f
        val path = Path().apply {
            addOval(Rect(0f, 0f, size.width, size.height))
            if (isStart) {
                addRect(Rect(radius, 0f, size.width, radius))
            } else {
                addRect(Rect(0f, 0f, radius, radius))
            }
        }
        drawPath(path, color)
    }
}

@CombinedThemePreviews
@Composable
private fun SelectionHandlePreview() {
    AndroidThemeForPreviews {
        val color = LocalTextSelectionColors.current.handleColor
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectionHandle(isStart = true, color = color)
            SelectionHandle(isStart = false, color = color)
        }
    }
}

/**
 * The drawn size of [SelectionHandle].
 */
val SelectionHandleVisualSize = 22.dp

/**
 * The minimum touch target for a draggable [SelectionHandle].
 */
val SelectionHandleTouchTarget = 44.dp
