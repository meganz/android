package mega.privacy.android.app.presentation.versions.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.versions.model.VersionItemUiModel
import mega.privacy.android.app.presentation.versions.model.VersionOptionsVisibility
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.model.text

/**
 * Bottom sheet with the options of one version of a file. The layout is the same as the legacy
 * `bottom_sheet_versions_file`: a header with the thumbnail, the name and the subtitle, then the
 * Download, Revert and Delete options.
 *
 * The sheet does not dismiss itself after an option is clicked, so the caller must hide the sheet.
 *
 * @param item The version that the options are for
 * @param visibility The options to show
 * @param onDownloadClicked Called when the Download option is clicked
 * @param onRevertClicked Called when the Revert option is clicked
 * @param onDeleteClicked Called when the Delete option is clicked
 * @param onDismissRequest Called when the user dismisses the sheet
 * @param modifier [Modifier]
 * @param sheetState [SheetState] of the sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionOptionsBottomSheet(
    item: VersionItemUiModel,
    visibility: VersionOptionsVisibility,
    onDownloadClicked: () -> Unit,
    onRevertClicked: () -> Unit,
    onDeleteClicked: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
) {
    MegaModalBottomSheet(
        modifier = modifier,
        sheetState = sheetState,
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        onDismissRequest = onDismissRequest,
    ) {
        VersionOptionsSheetContent(
            item = item,
            visibility = visibility,
            onDownloadClicked = onDownloadClicked,
            onRevertClicked = onRevertClicked,
            onDeleteClicked = onDeleteClicked,
        )
    }
}

/**
 * Content of [VersionOptionsBottomSheet], without the modal sheet, so that screenshot tests can
 * render it
 */
@Composable
internal fun VersionOptionsSheetContent(
    item: VersionItemUiModel,
    visibility: VersionOptionsVisibility,
    onDownloadClicked: () -> Unit,
    onRevertClicked: () -> Unit,
    onDeleteClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        VersionOptionsHeader(item = item)
        SubtleDivider(modifier = Modifier.padding(start = 16.dp))
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            val options = buildList {
                if (visibility.showDownload) add(VersionOption.Download)
                if (visibility.showRevert) add(VersionOption.Revert)
                if (visibility.showDelete) add(VersionOption.Delete)
            }
            options.forEachIndexed { index, option ->
                if (index > 0) {
                    SubtleDivider(modifier = Modifier.padding(start = OPTION_DIVIDER_START_PADDING))
                }
                when (option) {
                    VersionOption.Download -> NodeActionListTile(
                        menuAction = remember { DownloadMenuAction() },
                        onActionClicked = onDownloadClicked,
                    )

                    VersionOption.Revert -> NodeActionListTile(
                        menuAction = RevertVersionMenuAction,
                        onActionClicked = onRevertClicked,
                    )

                    VersionOption.Delete -> NodeActionListTile(
                        modifier = Modifier.testTag(VERSION_OPTIONS_DELETE_TAG),
                        text = stringResource(R.string.delete_button),
                        icon = rememberVectorPainter(IconPack.Medium.Thin.Outline.X),
                        isDestructive = true,
                        onActionClicked = onDeleteClicked,
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionOptionsHeader(item: VersionItemUiModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HEADER_HEIGHT)
            .testTag(VERSION_OPTIONS_HEADER_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NodeThumbnailView(
            modifier = Modifier
                .padding(start = 12.dp)
                .size(THUMBNAIL_SIZE),
            layoutType = ThumbnailLayoutType.List,
            data = item.thumbnailData,
            defaultImage = item.iconRes,
            contentDescription = null,
        )
        Column(modifier = Modifier.padding(end = 16.dp)) {
            MegaText(
                text = item.name,
                textColor = TextColor.Primary,
                style = AppTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            MegaText(
                text = item.subtitle.text(),
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private enum class VersionOption { Download, Revert, Delete }

@CombinedThemePreviews
@Composable
private fun VersionOptionsSheetContentPreview() {
    AndroidThemeForPreviews {
        VersionOptionsSheetContent(
            item = previewVersionItem(isCurrentVersion = false),
            visibility = VersionOptionsVisibility(
                showDownload = true,
                showRevert = true,
                showDelete = true,
            ),
            onDownloadClicked = {},
            onRevertClicked = {},
            onDeleteClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun VersionOptionsSheetContentDownloadOnlyPreview() {
    AndroidThemeForPreviews {
        VersionOptionsSheetContent(
            item = previewVersionItem(isCurrentVersion = true),
            visibility = VersionOptionsVisibility(
                showDownload = true,
                showRevert = false,
                showDelete = false,
            ),
            onDownloadClicked = {},
            onRevertClicked = {},
            onDeleteClicked = {},
        )
    }
}

private val HEADER_HEIGHT = 72.dp
private val THUMBNAIL_SIZE = 48.dp

/**
 * The option dividers start at the option text: start padding (16 dp) + icon (24 dp) + gap (32 dp)
 */
private val OPTION_DIVIDER_START_PADDING = 72.dp

internal const val VERSION_OPTIONS_HEADER_TAG = "version_options_sheet:header"
internal const val VERSION_OPTIONS_DELETE_TAG = "version_options_sheet:delete"
