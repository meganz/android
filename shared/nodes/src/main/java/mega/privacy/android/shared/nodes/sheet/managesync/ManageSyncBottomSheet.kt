package mega.privacy.android.shared.nodes.sheet.managesync

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The options of "Manage" on the root of a sync.
 *
 * @param isExclusionsEnabled True if the Exclusions option shows
 * @param onExclusionsClicked Opens the exclusions of the sync
 * @param onSyncSettingsClicked Opens the sync settings
 */
@Composable
internal fun ManageSyncBottomSheetBody(
    isExclusionsEnabled: Boolean,
    onExclusionsClicked: () -> Unit,
    onSyncSettingsClicked: () -> Unit,
) {
    Column {
        if (isExclusionsEnabled) {
            ManageSyncOptionTile(
                text = stringResource(sharedR.string.sync_exclusions_card_action),
                icon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Filter),
                modifier = Modifier.testTag(TEST_TAG_MANAGE_SYNC_EXCLUSIONS),
                onClick = onExclusionsClicked,
            )
        }
        ManageSyncOptionTile(
            text = stringResource(sharedR.string.sync_progress_menu_sync_settings),
            icon = rememberVectorPainter(IconPack.Medium.Thin.Outline.FolderGear01),
            modifier = Modifier.testTag(TEST_TAG_MANAGE_SYNC_SETTINGS),
            onClick = onSyncSettingsClicked,
        )
    }
}

/**
 * Same layout as the options of the node options sheet, so that the second sheet looks like the
 * first one.
 */
@Composable
private fun ManageSyncOptionTile(
    text: String,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MegaIcon(
            modifier = Modifier
                .padding(end = 32.dp)
                .size(24.dp),
            painter = icon,
            contentDescription = null,
            tint = IconColor.Secondary,
        )
        MegaText(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            text = text,
            textColor = TextColor.Primary,
            style = MaterialTheme.typography.bodyLarge,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ManageSyncBottomSheetBodyPreview() {
    AndroidThemeForPreviews {
        ManageSyncBottomSheetBody(
            isExclusionsEnabled = true,
            onExclusionsClicked = {},
            onSyncSettingsClicked = {},
        )
    }
}

internal const val TEST_TAG_MANAGE_SYNC_EXCLUSIONS = "manage_sync_sheet:exclusions"
internal const val TEST_TAG_MANAGE_SYNC_SETTINGS = "manage_sync_sheet:sync_settings"
