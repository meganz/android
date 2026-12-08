package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerMoreOption

/**
 * The sheet behind the more options button of the control strip.
 *
 * @param options The rows to show, in order. The caller decides which ones apply to the video
 * being played.
 * @param onOptionClick Invoked with the row that was tapped. The caller dismisses the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoPlayerMoreOptionsBottomSheet(
    options: List<VideoPlayerMoreOption>,
    onOptionClick: (VideoPlayerMoreOption) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val scope = rememberCoroutineScope()
    MegaModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        bottomSheetBackground = MegaModalBottomSheetBackground.PageBackground,
        modifier = modifier.testTag(VIDEO_PLAYER_MORE_OPTIONS_SHEET_TEST_TAG),
    ) {
        VideoPlayerMoreOptionsContent(
            options = options,
            onOptionClick = { option ->
                // Slides the sheet away before reporting the tap, as the live player does. Dropped
                // from the composition straight away, it would vanish without its animation.
                scope.launch { sheetState.hide() }.invokeOnCompletion { cause ->
                    if (cause == null && !sheetState.isVisible) onOptionClick(option)
                }
            },
        )
    }
}

/**
 * The rows themselves, apart from the sheet that holds them.
 *
 * Separate because a modal sheet draws in a window of its own, which a screenshot test cannot
 * capture; this composable renders the same rows in the tree.
 */
@Composable
internal fun VideoPlayerMoreOptionsContent(
    options: List<VideoPlayerMoreOption>,
    onOptionClick: (VideoPlayerMoreOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        options.forEach { option ->
            // The tile the live player builds this sheet from, so the rows match it.
            NodeActionListTile(
                text = stringResource(option.labelRes),
                icon = rememberVectorPainter(option.icon),
                onActionClicked = { onOptionClick(option) },
                modifier = Modifier.testTag(option.testTag),
            )
        }
    }
}

/** Test tag for the video player's more options sheet. */
const val VIDEO_PLAYER_MORE_OPTIONS_SHEET_TEST_TAG = "video_player:more_options_sheet"
