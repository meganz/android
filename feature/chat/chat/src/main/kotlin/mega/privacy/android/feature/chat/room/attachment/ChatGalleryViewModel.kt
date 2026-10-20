package mega.privacy.android.feature.chat.room.attachment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.chat.FileGalleryItem
import mega.privacy.android.domain.usecase.GetAllGalleryImages
import mega.privacy.android.domain.usecase.GetAllGalleryVideos
import mega.privacy.android.feature.chat.room.attachment.model.ChatGalleryUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * Reads the images and videos of the device for the gallery in the chat room attachment sheet.
 *
 * The gallery is read only on request, because the screen must first get the media permission
 * and the sheet must be visible.
 */
@HiltViewModel
class ChatGalleryViewModel @Inject constructor(
    private val getAllGalleryImages: GetAllGalleryImages,
    private val getAllGalleryVideos: GetAllGalleryVideos,
) : ViewModel() {

    private val loadRequests = Channel<Boolean>(Channel.CONFLATED)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ChatGalleryUiState> by lazy(LazyThreadSafetyMode.NONE) {
        loadRequests.receiveAsFlow()
            .flatMapLatest { shouldLoad -> if (shouldLoad) readGallery() else flowOf(EMPTY) }
            .asUiStateFlow(viewModelScope, EMPTY)
    }

    private fun readGallery(): Flow<ChatGalleryUiState> = flow {
        val items = mutableListOf<FileGalleryItem>()
        emit(ChatGalleryUiState(items = persistentListOf(), isLoading = true))
        merge(getAllGalleryImages(), getAllGalleryVideos())
            .catch { Timber.e(it, "Failed to read the device gallery") }
            .collect { item ->
                val index = items.indexOfFirst { it.dateAdded.orZero() < item.dateAdded.orZero() }
                items.add(if (index >= 0) index else items.size, item)
                emit(ChatGalleryUiState(items = items.toImmutableList(), isLoading = true))
            }
        emit(ChatGalleryUiState(items = items.toImmutableList(), isLoading = false))
    }

    private fun Long?.orZero() = this ?: 0L

    /**
     * Reads the device gallery again from the start, for example after the user changes the
     * media permission.
     */
    fun loadGallery() {
        loadRequests.trySend(true)
    }

    /**
     * Stops reading the device gallery and removes the items, because the sheet is hidden.
     */
    fun clearGallery() {
        loadRequests.trySend(false)
    }

    private companion object {
        val EMPTY = ChatGalleryUiState(items = persistentListOf(), isLoading = false)
    }
}
