package mega.privacy.android.shared.transfers.components

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.transfers.model.UploadFileViewModel
import java.io.IOException

/**
 * Handles the upload flow events for the given [urisEvent].
 *
 * Hosts that need to disable their upload UI while an accepted request is being
 * processed should pass their own [viewModel] instance and observe `isProcessing`
 * from its ui state; it resets to false when processing fails, so the upload can
 * be retried.
 *
 * @param onNameCollisions Invoked with the files that collide with existing nodes so the host can
 * open the name-collision resolution; the non-colliding files are started through [onStartUpload].
 * @param onStorageOverQuota Invoked before the storage over quota warning opens, when files are
 * not attached to chats because the storage is over quota.
 */
@Composable
fun UploadingFiles(
    onNameCollisions: (List<NameCollision>) -> Unit,
    parentNodeId: NodeId,
    urisEvent: StateEventWithContent<List<Uri>>,
    onUrisConsumed: () -> Unit,
    pitagTrigger: PitagTrigger,
    onStartUpload: (TransferTriggerEvent) -> Unit,
    chatIds: List<Long>? = null,
    onStorageOverQuota: () -> Unit = {},
    viewModel: UploadFileViewModel = hiltViewModel(),
) {
    val megaNavigator = rememberMegaNavigator()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resource = LocalResources.current
    val snackbarHostState = LocalSnackBarHostState.current

    EventEffect(
        uiState.nameCollisionEvent,
        onConsumed = viewModel::onConsumeNameCollisionEvent
    ) {
        onNameCollisions(it)
    }

    EventEffect(
        uiState.overQuotaEvent,
        onConsumed = viewModel::onConsumeOverQuotaEvent
    ) {
        megaNavigator.openOverDiskQuotaPaywallWarning(context)
    }

    EventEffect(
        uiState.storageOverQuotaEvent,
        onConsumed = viewModel::onConsumeStorageOverQuotaEvent
    ) {
        onStorageOverQuota()
        megaNavigator.openQuotaWarningUpsell(
            context = context,
            type = QuotaWarningType.Storage,
            trigger = QuotaWarningTrigger.Upload,
        )
    }

    EventEffect(
        uiState.startUploadEvent,
        onConsumed = viewModel::onConsumeStartUploadEvent
    ) {
        onStartUpload(it)
    }

    EventEffect(
        uiState.uploadErrorEvent,
        onConsumed = viewModel::onConsumeUploadErrorEvent
    ) { error ->
        snackbarHostState?.showAutoDurationSnackbar(
            if (error is IOException) {
                resource.getString(sharedR.string.general_transfer_error_not_enough_free_space)
            } else {
                resource.getString(sharedR.string.general_transfer_error_temporary_unavaible)
            }
        )
    }

    EventEffect(
        urisEvent,
        onConsumed = onUrisConsumed,
    ) { uris ->
        if (chatIds.isNullOrEmpty()) {
            viewModel.proceedUris(
                uris = uris,
                parentNodeId = parentNodeId,
                pitagTrigger = pitagTrigger,
            )
        } else {
            viewModel.attachFilesToChat(uris, chatIds, pitagTrigger)
        }
    }
}

@Stable
class UploadUrisEventState internal constructor(
    initialEvent: StateEventWithContent<List<Uri>>,
) {
    var event: StateEventWithContent<List<Uri>> by mutableStateOf(initialEvent)
        private set

    fun trigger(uris: List<Uri>) {
        event = triggered(uris)
    }

    fun consume() {
        event = consumed()
    }
}

@Composable
fun rememberUploadUrisEventState(): UploadUrisEventState {
    return remember { UploadUrisEventState(consumed()) }
}

