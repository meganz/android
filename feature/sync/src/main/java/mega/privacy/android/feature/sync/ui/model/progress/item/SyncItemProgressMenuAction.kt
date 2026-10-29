package mega.privacy.android.feature.sync.ui.model.progress.item

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import mega.android.core.ui.model.menu.MenuActionString
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.ui.progress.item.SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG
import mega.privacy.android.feature.sync.ui.progress.item.SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG
import mega.privacy.android.icon.pack.IconPack

/**
 * The Pause and Resume icon of the top bar. Disabled while the screen has no data, so that a tap
 * cannot act on a guessed state.
 */
internal sealed class SyncItemProgressMenuAction(
    icon: ImageVector,
    @StringRes descriptionRes: Int,
    testTag: String,
    override val enabled: Boolean,
) : MenuActionString(icon, descriptionRes, testTag) {

    class Pause(enabled: Boolean) : SyncItemProgressMenuAction(
        icon = IconPack.Medium.Thin.Outline.Pause,
        descriptionRes = R.string.sync_card_pause_sync,
        testTag = SYNC_ITEM_PROGRESS_PAUSE_ACTION_TAG,
        enabled = enabled,
    )

    class Resume(enabled: Boolean) : SyncItemProgressMenuAction(
        icon = IconPack.Medium.Thin.Outline.Play,
        descriptionRes = R.string.sync_card_run_sync,
        testTag = SYNC_ITEM_PROGRESS_RESUME_ACTION_TAG,
        enabled = enabled,
    )
}
