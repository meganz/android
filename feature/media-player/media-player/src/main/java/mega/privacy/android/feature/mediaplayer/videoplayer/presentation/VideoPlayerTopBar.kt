package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.BlurMegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionString
import mega.privacy.android.core.R as coreR
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

internal data object VideoPlayerMoreActionsMenuAction : MenuActionString(
    icon = IconPack.Medium.Thin.Outline.MoreVertical,
    descriptionRes = coreR.string.label_more,
    testTag = VIDEO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG,
)

internal data object VideoPlayerSaveToMegaMenuAction : MenuActionString(
    icon = IconPack.Medium.Thin.Outline.CloudUpload,
    descriptionRes = sharedR.string.node_option_save_to_mega,
    testTag = VIDEO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG,
)

/**
 * Bar across the top of the video player, carrying the name of what is playing and the way out.
 *
 * Blurred rather than filled, as the live player's is: it sits over the picture, and a solid
 * bar would cut a band out of the video.
 *
 * The title is resolved by the caller from the item's metadata, so this draws what it is handed.
 *
 * [onMoreActionsClicked] has no menu behind it yet. The menu is the node actions, which are a
 * piece of work of their own; the button is here so the bar is laid out as it will ship.
 *
 * A video that another app sent has no node, so it has no node actions. For that video the caller
 * gives [onSaveToMegaClicked], and the bar shows "Save to MEGA" instead of the more actions button.
 */
@Composable
internal fun VideoPlayerTopBar(
    title: String,
    onBackPressed: () -> Unit,
    onMoreActionsClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveToMegaClicked: (() -> Unit)? = null,
) {
    BlurMegaTopAppBar(
        modifier = modifier.testTag(VIDEO_PLAYER_TOP_BAR_TEST_TAG),
        title = title,
        navigationType = AppBarNavigationType.Back(onBackPressed),
        actions = listOf(
            if (onSaveToMegaClicked != null) {
                VideoPlayerSaveToMegaMenuAction
            } else {
                VideoPlayerMoreActionsMenuAction
            }
        ),
        onActionPressed = { action ->
            when (action) {
                VideoPlayerSaveToMegaMenuAction -> onSaveToMegaClicked?.invoke()
                else -> onMoreActionsClicked()
            }
        },
    )
}

/**
 * Test tag for the top bar of the revamped video player.
 */
const val VIDEO_PLAYER_TOP_BAR_TEST_TAG = "video_player:top_bar"

/**
 * Test tag for the more actions button in the top bar of the revamped video player.
 */
const val VIDEO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG = "video_player:more_actions_button"

/**
 * Test tag for the "Save to MEGA" button in the top bar of the revamped video player.
 */
const val VIDEO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG = "video_player:save_to_mega_button"
