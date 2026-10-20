package mega.privacy.android.feature.chat.room.attachment

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.FileGalleryItem
import mega.privacy.android.domain.usecase.GetAllGalleryImages
import mega.privacy.android.domain.usecase.GetAllGalleryVideos
import mega.privacy.android.feature.chat.room.attachment.model.ChatGalleryUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions

@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatGalleryViewModelTest {

    private lateinit var underTest: ChatGalleryViewModel

    private val getAllGalleryImages = mock<GetAllGalleryImages>()
    private val getAllGalleryVideos = mock<GetAllGalleryVideos>()

    @BeforeEach
    fun setUp() {
        underTest = ChatGalleryViewModel(
            getAllGalleryImages = getAllGalleryImages,
            getAllGalleryVideos = getAllGalleryVideos,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getAllGalleryImages, getAllGalleryVideos)
    }

    @Test
    fun `test that uiState does not read the gallery when no load is requested`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(state(emptyList(), false))
            expectNoEvents()
        }
        verifyNoInteractions(getAllGalleryImages, getAllGalleryVideos)
    }

    @Test
    fun `test that loadGallery emits the images and videos newest first when the read completes`() =
        runTest {
            val oldImage = item(id = 1, dateAdded = 10)
            val newImage = item(id = 2, dateAdded = 30)
            val video = item(id = 3, dateAdded = 20)
            getAllGalleryImages.stub { on { invoke() } doReturn flowOf(oldImage, newImage) }
            getAllGalleryVideos.stub { on { invoke() } doReturn flowOf(video) }

            underTest.uiState.test {
                awaitItem()
                underTest.loadGallery()

                val state = awaitLoaded()
                assertThat(state.isLoading).isFalse()
                assertThat(state.items).containsExactly(newImage, video, oldImage).inOrder()
            }
        }

    @Test
    fun `test that loadGallery keeps loading while the gallery is still being read`() = runTest {
        val image = item(id = 1, dateAdded = 10)
        getAllGalleryImages.stub { on { invoke() } doReturn flowOf(image) }
        getAllGalleryVideos.stub { on { invoke() } doReturn flow { awaitCancellation() } }

        underTest.uiState.test {
            awaitItem()
            underTest.loadGallery()

            assertThat(awaitItem()).isEqualTo(state(emptyList(), true))
            assertThat(awaitItem()).isEqualTo(state(listOf(image), true))
            expectNoEvents()
        }
    }

    @Test
    fun `test that loadGallery stops loading when the gallery read fails`() = runTest {
        val image = item(id = 1, dateAdded = 10)
        getAllGalleryImages.stub { on { invoke() } doReturn flowOf(image) }
        getAllGalleryVideos.stub {
            on { invoke() } doReturn flow { throw IllegalStateException("No access") }
        }

        underTest.uiState.test {
            awaitItem()
            underTest.loadGallery()

            val state = awaitLoaded()
            assertThat(state.isLoading).isFalse()
        }
    }

    @Test
    fun `test that clearGallery stops the read and removes the items`() = runTest {
        var isReadCancelled = false
        getAllGalleryImages.stub {
            on { invoke() } doReturn flow<FileGalleryItem> {
                emit(item(id = 1, dateAdded = 10))
                awaitCancellation()
            }.onCompletion { isReadCancelled = true }
        }
        getAllGalleryVideos.stub { on { invoke() } doReturn emptyFlow() }

        underTest.uiState.test {
            awaitItem()
            underTest.loadGallery()
            assertThat(awaitItem().isLoading).isTrue()
            assertThat(awaitItem().items).hasSize(1)

            underTest.clearGallery()

            assertThat(awaitItem()).isEqualTo(state(emptyList(), false))
        }
        assertThat(isReadCancelled).isTrue()
    }

    private suspend fun ReceiveTurbine<ChatGalleryUiState>.awaitLoaded(): ChatGalleryUiState {
        var state = awaitItem()
        while (state.isLoading) state = awaitItem()
        return state
    }

    private fun item(id: Long, dateAdded: Long) = FileGalleryItem(
        id = id,
        isImage = true,
        isTakePicture = false,
        dateAdded = dateAdded,
    )

    private fun state(items: List<FileGalleryItem>, isLoading: Boolean) =
        ChatGalleryUiState(items = items.toImmutableList(), isLoading = isLoading)
}
