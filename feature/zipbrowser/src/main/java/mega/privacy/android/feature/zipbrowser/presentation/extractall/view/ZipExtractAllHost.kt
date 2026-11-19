package mega.privacy.android.feature.zipbrowser.presentation.extractall.view

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import mega.android.core.ui.model.menu.MenuActionWithoutIcon
import mega.privacy.android.core.passcode.rememberPasscodeAwareLauncher
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.zipbrowser.model.ZipExtractAllInfo
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllMessages
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import timber.log.Timber
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Everything Extract all shows around the browser: the options sheet, the device folder picker,
 * the message that the extraction started, and the result when the extraction ends.
 */
@Composable
internal fun ZipExtractAllHost(
    info: ZipExtractAllInfo?,
    showSheet: Boolean,
    onSheetDismissed: () -> Unit,
    isStarted: Boolean,
    isAlreadyRunning: Boolean,
    result: ZipExtractAllResult?,
    onExtractToDevice: (String) -> Unit,
    onExtractToCloudDrive: () -> Unit,
    onStartedHandled: () -> Unit,
    onAlreadyRunningHandled: () -> Unit,
    onResultHandled: (ZipExtractAllResult) -> Unit,
    onViewCloudDriveFolder: (NodeId) -> Unit,
    showMessage: suspend (String) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val devicePicker = rememberPasscodeAwareLauncher(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.onFailure { Timber.w(it, "Could not keep access to the picked folder") }
            onExtractToDevice(uri.toString())
        }
    }

    if (showSheet && info != null) {
        ZipExtractAllSheet(
            info = info,
            onExtractToDevice = { devicePicker.launch(null) },
            onExtractToCloudDrive = onExtractToCloudDrive,
            onDismiss = onSheetDismissed,
        )
    }

    // Marking a message handled changes the key these effects run on, which cancels them, and a
    // snackbar is dismissed with the coroutine showing it; so the message is shown from a scope that
    // outlives the effect.
    LaunchedEffect(isStarted) {
        if (isStarted) {
            onStartedHandled()
            scope.launch {
                showMessage(resources.getString(sharedR.string.zip_browser_extract_all_started))
            }
        }
    }

    LaunchedEffect(isAlreadyRunning) {
        if (isAlreadyRunning) {
            onAlreadyRunningHandled()
            val archiveName = info?.archiveName ?: return@LaunchedEffect
            scope.launch {
                showMessage(
                    resources.getString(
                        sharedR.string.zip_browser_extract_all_progress_title,
                        archiveName,
                    )
                )
            }
        }
    }

    LaunchedEffect(result) {
        val current = result ?: return@LaunchedEffect
        when (val outcome = current.outcome) {
            is ZipExtractAllOutcome.Finished -> if (!outcome.hasFailures) {
                onResultHandled(current)
                scope.launch {
                    showMessage(
                        ZipExtractAllMessages.doneText(resources, current, outcome.succeededCount)
                    )
                }
            }

            is ZipExtractAllOutcome.Stopped -> {
                onResultHandled(current)
                scope.launch {
                    showMessage(ZipExtractAllMessages.stoppedText(resources, outcome.reason))
                }
            }
        }
    }

    val outcome = result?.outcome
    if (outcome is ZipExtractAllOutcome.Finished && outcome.hasFailures) {
        ZipExtractAllFailuresDialog(
            result = result,
            outcome = outcome,
            onViewFiles = {
                when (val destination = result.request.destination) {
                    is ZipExtractAllDestination.CloudDrive -> onViewCloudDriveFolder(destination.folderId)
                    is ZipExtractAllDestination.Device -> if (!context.openDeviceFolder(destination.uri)) {
                        scope.launch {
                            showMessage(
                                resources.getString(
                                    sharedR.string.zip_browser_extract_all_view_files_unavailable
                                )
                            )
                        }
                    }
                }
            },
            onDismiss = { onResultHandled(result) },
        )
    }
}

/**
 * Opens a folder on the device in whatever app handles folders, which not every device has.
 *
 * @return false when nothing could open it
 */
private fun Context.openDeviceFolder(destination: String): Boolean {
    // A plain path cannot be handed to another app, and Extract all only ever picks a tree.
    if (!destination.startsWith(CONTENT_SCHEME)) return false
    val treeUri = destination.toUri()
    val folderUri = runCatching {
        DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
    }.getOrDefault(treeUri)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        startActivity(intent)
        true
    } catch (exception: ActivityNotFoundException) {
        Timber.w(exception, "No app opens the extraction folder")
        false
    } catch (exception: SecurityException) {
        Timber.w(exception, "Not allowed to open the extraction folder")
        false
    }
}

/**
 * The overflow option at the archive root that opens [ZipExtractAllSheet].
 */
internal data object ZipExtractAllMenuAction : MenuActionWithoutIcon(
    descriptionRes = sharedR.string.zip_browser_action_extract_all,
    testTag = ZIP_EXTRACT_ALL_MENU_ACTION_TAG,
)

private const val CONTENT_SCHEME = "content://"
internal const val ZIP_EXTRACT_ALL_MENU_ACTION_TAG = "zip_extract_all:menu_action"
