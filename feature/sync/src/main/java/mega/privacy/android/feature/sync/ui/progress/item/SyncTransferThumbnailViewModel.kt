package mega.privacy.android.feature.sync.ui.progress.item

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import mega.privacy.android.domain.usecase.thumbnailpreview.GetThumbnailUseCase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Loads the thumbnails of the cloud nodes of sync transfers, once per node, as the Transfers
 * screen does for its completed rows.
 */
@HiltViewModel
internal class SyncTransferThumbnailViewModel @Inject constructor(
    private val getThumbnailUseCase: GetThumbnailUseCase,
) : ViewModel() {

    private val thumbnails = ConcurrentHashMap<Long, MutableStateFlow<File?>>()

    /**
     * The thumbnail file of [nodeHandle], or null while it loads, when the node has none, or when
     * the node is not known. The same instance is returned for the same node, so that a
     * recomposition does not restart its collection.
     */
    fun thumbnail(nodeHandle: Long): StateFlow<File?> {
        if (nodeHandle == SyncTransferEntry.NO_HANDLE) return NO_THUMBNAIL
        return thumbnails.computeIfAbsent(nodeHandle) { handle ->
            MutableStateFlow<File?>(null).also { flow -> load(handle, flow) }
        }
    }

    /**
     * Tries again when no thumbnail is found, because a node that has just finished uploading
     * gets its thumbnail some seconds after the upload completes.
     */
    private fun load(nodeHandle: Long, flow: MutableStateFlow<File?>) {
        viewModelScope.launch {
            repeat(MAX_ATTEMPTS) { attempt ->
                val thumbnail = runCatching { getThumbnailUseCase(nodeHandle, allowThrow = true) }
                    .onFailure { Timber.w(it, "No thumbnail for a sync transfer node") }
                    .getOrNull()
                if (thumbnail != null) {
                    flow.value = thumbnail
                    return@launch
                }
                if (attempt < MAX_ATTEMPTS - 1) delay(RETRY_DELAY)
            }
        }
    }

    private companion object {
        val NO_THUMBNAIL: StateFlow<File?> = MutableStateFlow(null)
        const val MAX_ATTEMPTS = 4
        val RETRY_DELAY = 3.seconds
    }
}
