package mega.privacy.android.core.sharedcomponents.layout

import android.content.res.Configuration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Returns the width of the login content on tablets and in phone landscape.
 *
 * @param orientation The value of [Configuration.orientation]. Any value other than
 * [Configuration.ORIENTATION_LANDSCAPE] returns the portrait width.
 */
fun tabletScreenWidth(orientation: Int): Dp {
    return when (orientation) {
        Configuration.ORIENTATION_LANDSCAPE -> TABLET_CONTENT_WIDTH_LANDSCAPE_DP.dp
        Configuration.ORIENTATION_PORTRAIT -> TABLET_CONTENT_WIDTH_PORTRAIT_DP.dp
        else -> TABLET_CONTENT_WIDTH_PORTRAIT_DP.dp
    }
}

private const val TABLET_CONTENT_WIDTH_PORTRAIT_DP = 348
private const val TABLET_CONTENT_WIDTH_LANDSCAPE_DP = 357
