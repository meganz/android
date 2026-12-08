package mega.privacy.android.feature.chat.sharedfiles.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.components.sheets.SheetActionHeader
import mega.android.core.ui.components.toggle.Toggle
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesAvailableActions
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Modal bottom sheet with the actions for the file of one message.
 *
 * The sheet hides itself before an action callback runs, so that a screen opened by the action
 * does not show the sheet on top of it.
 *
 * @param message The message whose file the actions apply to.
 * @param availableActions Actions the chat allows on its shared files.
 * @param canRemove Whether the current user can remove the message.
 * @param onDismiss Called when the sheet is closed, with or without an action.
 * @param onImport Called when the user picks "Add to Cloud drive".
 * @param onDownload Called when the user picks "Download".
 * @param onAvailableOfflineChange Called with the new value of the "Available offline" switch.
 * @param onForward Called when the user picks "Forward".
 * @param onRemove Called when the user picks "Remove".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharedFileOptionsBottomSheet(
    message: SharedFileMessage,
    availableActions: SharedFilesAvailableActions,
    canRemove: Boolean,
    onDismiss: () -> Unit,
    onImport: () -> Unit,
    onDownload: () -> Unit,
    onAvailableOfflineChange: (Boolean) -> Unit,
    onForward: () -> Unit,
    onRemove: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val coroutineScope = rememberCoroutineScope()

    val close = { action: () -> Unit ->
        coroutineScope
            .launch { sheetState.hide() }
            .invokeOnCompletion {
                onDismiss()
                action()
            }
        Unit
    }

    MegaModalBottomSheet(
        modifier = Modifier.testTag(SHARED_FILE_OPTIONS_SHEET_TAG),
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        SharedFileOptionsSheetContent(
            message = message,
            availableActions = availableActions,
            canRemove = canRemove,
            onImport = { close(onImport) },
            onDownload = { close(onDownload) },
            onAvailableOfflineChange = { checked -> close { onAvailableOfflineChange(checked) } },
            onForward = { close(onForward) },
            onRemove = { close(onRemove) },
        )
    }
}

/**
 * Stateless content of [SharedFileOptionsBottomSheet]: the file header and the allowed actions.
 */
@Composable
internal fun SharedFileOptionsSheetContent(
    message: SharedFileMessage,
    availableActions: SharedFilesAvailableActions,
    canRemove: Boolean,
    onImport: () -> Unit,
    onDownload: () -> Unit,
    onAvailableOfflineChange: (Boolean) -> Unit,
    onForward: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val file = message.file
    val context = LocalContext.current
    val fileTypeIconMapper = remember { FileTypeIconMapper() }

    Column(modifier = modifier.fillMaxWidth()) {
        SheetActionHeader(
            modifier = Modifier.testTag(SHARED_FILE_OPTIONS_HEADER_TAG),
            title = file.name,
            subtitle = formatFileSize(file.size, context),
            leadingElement = {
                NodeThumbnailView(
                    modifier = Modifier.size(32.dp),
                    layoutType = ThumbnailLayoutType.List,
                    data = message.thumbnailData(),
                    defaultImage = fileTypeIconMapper(file.type.extension),
                    contentDescription = null,
                )
            },
        )
        if (availableActions.canImport) {
            SharedFileOptionItem(
                text = stringResource(sharedR.string.add_to_cloud),
                icon = IconPack.Medium.Thin.Outline.CloudUpload,
                testTag = SHARED_FILE_OPTIONS_IMPORT_TAG,
                onClick = onImport,
            )
        }
        if (availableActions.canDownload) {
            SharedFileOptionItem(
                text = stringResource(sharedR.string.general_save_to_device),
                icon = IconPack.Medium.Thin.Outline.Download,
                testTag = SHARED_FILE_OPTIONS_DOWNLOAD_TAG,
                onClick = onDownload,
            )
        }
        if (availableActions.canSaveOffline) {
            SharedFileOptionItem(
                text = stringResource(sharedR.string.file_properties_available_offline),
                icon = IconPack.Medium.Thin.Outline.ArrowDownCircle,
                testTag = SHARED_FILE_OPTIONS_OFFLINE_TAG,
                onClick = { onAvailableOfflineChange(!file.isAvailableOffline) },
                trailingElement = {
                    Toggle(
                        modifier = Modifier.testTag(SHARED_FILE_OPTIONS_OFFLINE_SWITCH_TAG),
                        isChecked = file.isAvailableOffline,
                        onCheckedChange = onAvailableOfflineChange,
                    )
                },
            )
        }
        if (availableActions.canForward) {
            SharedFileOptionItem(
                text = stringResource(sharedR.string.forward_menu_item),
                icon = IconPack.Medium.Thin.Outline.CornerUpRight,
                testTag = SHARED_FILE_OPTIONS_FORWARD_TAG,
                onClick = onForward,
            )
        }
        if (canRemove) {
            SharedFileOptionItem(
                text = stringResource(sharedR.string.general_remove),
                icon = IconPack.Medium.Thin.Outline.X,
                testTag = SHARED_FILE_OPTIONS_REMOVE_TAG,
                isDestructive = true,
                onClick = onRemove,
            )
        }
    }
}

@Composable
private fun SharedFileOptionItem(
    text: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    trailingElement: (@Composable () -> Unit)? = null,
) {
    FlexibleLineListItem(
        modifier = Modifier.testTag(testTag),
        title = text,
        titleMaxLines = 1,
        titleTextColor = if (isDestructive) TextColor.Brand else TextColor.Primary,
        leadingElement = {
            MegaIcon(
                painter = rememberVectorPainter(icon),
                tint = if (isDestructive) IconColor.Brand else IconColor.Secondary,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        },
        trailingElement = trailingElement,
        onClickListener = onClick,
    )
}

internal const val SHARED_FILE_OPTIONS_SHEET_TAG = "shared_file_options_sheet:sheet"
internal const val SHARED_FILE_OPTIONS_HEADER_TAG = "shared_file_options_sheet:header"
internal const val SHARED_FILE_OPTIONS_IMPORT_TAG = "shared_file_options_sheet:import"
internal const val SHARED_FILE_OPTIONS_DOWNLOAD_TAG = "shared_file_options_sheet:download"
internal const val SHARED_FILE_OPTIONS_OFFLINE_TAG = "shared_file_options_sheet:available_offline"
internal const val SHARED_FILE_OPTIONS_OFFLINE_SWITCH_TAG =
    "shared_file_options_sheet:available_offline_switch"
internal const val SHARED_FILE_OPTIONS_FORWARD_TAG = "shared_file_options_sheet:forward"
internal const val SHARED_FILE_OPTIONS_REMOVE_TAG = "shared_file_options_sheet:remove"

@CombinedThemePreviews
@Composable
private fun SharedFileOptionsSheetContentPreview() {
    AndroidThemeForPreviews {
        SharedFileOptionsSheetContent(
            message = SharedFilesPreviewData.messages.first(),
            availableActions = SharedFilesPreviewData.allActions,
            canRemove = true,
            onImport = {},
            onDownload = {},
            onAvailableOfflineChange = {},
            onForward = {},
            onRemove = {},
        )
    }
}
