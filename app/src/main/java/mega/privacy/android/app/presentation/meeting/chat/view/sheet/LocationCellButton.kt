package mega.privacy.android.app.presentation.meeting.chat.view.sheet

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.locationbutton.compose.LocationButton
import androidx.core.locationbutton.compose.LocationButtonTextType
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.extensions.body4

/**
 * Attach panel cell that is the system location button, drawn like the other attach panel cells.
 *
 * Google Play policy requires the location button for a one-time location share when the app
 * targets API 37 or higher, and only a tap on the system-rendered button can show the precise
 * location dialog.
 *
 * @param itemName Label below the button.
 * @param onPermissionResult Called with true when the user grants precise location.
 */
@Composable
internal fun LocationCellButton(
    itemName: String,
    onPermissionResult: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.size(width = 64.dp, height = 66.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(
        modifier = Modifier.size(CELL_SIZE),
        contentAlignment = Alignment.Center,
    ) {
        // The system adds a clickable padding of 4 dp on each side, so the button is larger than
        // the cell to keep the visible circle at the cell size.
        LocationButton(
            modifier = Modifier
                .requiredSize(CELL_SIZE + CLICKABLE_PADDING * 2)
                .testTag(TEST_TAG_LOCATION_CELL_BUTTON),
            // The system button needs an opaque colour, so the translucent token is blended with
            // the sheet background first.
            backgroundColor = DSTokens.colors.button.secondary
                .compositeOver(DSTokens.colors.background.surface1),
            iconTint = DSTokens.colors.icon.primary,
            textType = LocationButtonTextType.None,
            cornerRadius = CELL_SIZE / 2,
            pressedCornerRadius = CELL_SIZE / 2,
            clickablePadding = PaddingValues(CLICKABLE_PADDING),
            onPermissionResult = onPermissionResult,
        )
    }
    Text(
        text = itemName,
        style = MaterialTheme.typography.body4,
        modifier = Modifier.padding(top = 2.dp),
        color = DSTokens.colors.text.primary,
    )
}

@CombinedThemePreviews
@Composable
private fun LocationCellButtonPreview() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        LocationCellButton(itemName = "Location", onPermissionResult = {})
    }
}

private val CELL_SIZE = 48.dp
private val CLICKABLE_PADDING = 4.dp

internal const val TEST_TAG_LOCATION_CELL_BUTTON = "chat_view:attach_panel:location_cell_button"
