package mega.privacy.android.feature.mediaplayer.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import mega.android.core.ui.components.toolbar.TransparentTopBar
import mega.android.core.ui.model.menu.MenuActionString
import mega.privacy.android.core.R as coreR
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

internal data object AudioPlayerMoreActionsMenuAction : MenuActionString(
    icon = IconPack.Medium.Thin.Outline.MoreVertical,
    descriptionRes = coreR.string.label_more,
    testTag = AUDIO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG,
)

internal data object AudioPlayerSaveToMegaMenuAction : MenuActionString(
    icon = IconPack.Medium.Thin.Outline.CloudUpload,
    descriptionRes = sharedR.string.node_option_save_to_mega,
    testTag = AUDIO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG,
)

/**
 * Bar across the top of the audio player.
 *
 * A file that another app sent has no node, so it has no node actions. For that file the caller
 * gives [onSaveToMegaClicked] and no [onMoreActionsClicked], and the bar shows "Save to MEGA".
 */
@Composable
internal fun AudioPlayerTopBar(
    onBackPressed: () -> Unit,
    onMoreActionsClicked: (() -> Unit)? = null,
    title: String = "",
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onSaveToMegaClicked: (() -> Unit)? = null,
) {
    val backIcon: Painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.ChevronDown)
    TransparentTopBar(
        title = title,
        subtitle = subtitle,
        modifier = modifier.testTag(AUDIO_PLAYER_TOP_BAR_TEST_TAG),
        navigationIcon = backIcon,
        onNavigationIconClicked = onBackPressed,
        actions = listOfNotNull(
            AudioPlayerSaveToMegaMenuAction.takeIf { onSaveToMegaClicked != null },
            AudioPlayerMoreActionsMenuAction.takeIf { onMoreActionsClicked != null },
        ),
        onActionPressed = { action ->
            when (action) {
                AudioPlayerSaveToMegaMenuAction -> onSaveToMegaClicked?.invoke()
                else -> onMoreActionsClicked?.invoke()
            }
        },
    )
}

/**
 * Test tag for audio player top bar
 */
const val AUDIO_PLAYER_TOP_BAR_TEST_TAG = "audio_player:top_bar"

/**
 * Test tag for the more actions button in the audio player top bar
 */
const val AUDIO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG = "audio_player:more_actions_button"

/**
 * Test tag for the "Save to MEGA" button in the audio player top bar
 */
const val AUDIO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG = "audio_player:save_to_mega_button"
