package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.CopyExternalContentToCacheUseCase
import mega.privacy.android.domain.usecase.file.DeleteExternalContentCopyUseCase
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.ExternalVideoSaveRequest
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.ExternalVideoPlayerNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalVideoPlayerViewModelTest {

    private val launchSourceHolder = mock<VideoPlayerLaunchSourceHolder>()
    private val copyExternalContentToCacheUseCase = mock<CopyExternalContentToCacheUseCase>()
    private val getFileUriUseCase = mock<GetFileUriUseCase>()
    private val deleteExternalContentCopyUseCase = mock<DeleteExternalContentCopyUseCase>()
    private val isUserLoggedInUseCase = mock<IsUserLoggedInUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val parsedUri = mock<Uri>()

    @TempDir
    lateinit var tempDir: File

    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var underTest: ExternalVideoPlayerViewModel

    @BeforeEach
    fun setUp() {
        reset(
            launchSourceHolder,
            copyExternalContentToCacheUseCase,
            getFileUriUseCase,
            deleteExternalContentCopyUseCase,
            isUserLoggedInUseCase,
            snackbarEventQueue,
        )
        savedStateHandle = SavedStateHandle()
    }

    private fun TestScope.initViewModel() {
        Mockito.mockStatic(Uri::class.java).use {
            whenever(Uri.parse(CONTENT_URI)).thenReturn(parsedUri)
            underTest = ExternalVideoPlayerViewModel(
                savedStateHandle = savedStateHandle,
                launchSourceHolder = launchSourceHolder,
                copyExternalContentToCacheUseCase = copyExternalContentToCacheUseCase,
                getFileUriUseCase = getFileUriUseCase,
                deleteExternalContentCopyUseCase = deleteExternalContentCopyUseCase,
                isUserLoggedInUseCase = isUserLoggedInUseCase,
                snackbarEventQueue = snackbarEventQueue,
                applicationScope = this,
                key = KEY,
                fileProviderAuthority = AUTHORITY,
            )
        }
    }

    private fun clearViewModel() {
        ViewModelStore().apply { put("underTest", underTest) }.clear()
    }

    private suspend fun stubCopy(): File {
        val copy = File(tempDir, FILE_NAME).apply { writeText("video") }
        whenever(copyExternalContentToCacheUseCase(UriPath(CONTENT_URI), FILE_NAME))
            .thenReturn(copy)
        whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
        return copy
    }

    @Test
    fun `test that init stores a single external launch for the uri that the other app sent`() =
        runTest {
            initViewModel()

            val captor = argumentCaptor<VideoPlayerLaunchSource>()
            verify(launchSourceHolder).put(eq(underTest.uiState.value.launchId), captor.capture())
            val source = captor.firstValue
            assertThat(source.contentUri).isSameInstanceAs(parsedUri)
            assertThat(source.fileName).isEqualTo(FILE_NAME)
            assertThat(source.sourceType).isEqualTo(VideoPlayerLaunchSourceType.External)
            assertThat(source.isPlaylist).isFalse()
        }

    @Test
    fun `test that init does not copy the video`() = runTest {
        initViewModel()
        advanceUntilIdle()

        verifyNoInteractions(copyExternalContentToCacheUseCase)
    }

    @Test
    fun `test that init reuses the saved launch id when the view model is created again`() =
        runTest {
            savedStateHandle["external_video_launch_id"] = SAVED_LAUNCH_ID

            initViewModel()

            assertThat(underTest.uiState.value.launchId).isEqualTo(SAVED_LAUNCH_ID)
            verify(launchSourceHolder).put(eq(SAVED_LAUNCH_ID), any())
        }

    @Test
    fun `test that onSaveToMegaClick sends the uri of the copy when the copy succeeds`() =
        runTest {
            stubCopy()
            whenever(isUserLoggedInUseCase()).thenReturn(true)
            initViewModel()

            underTest.onSaveToMegaClick()
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.isPreparingSave).isFalse()
            assertThat((state.saveEvent as StateEventWithContentTriggered).content)
                .isEqualTo(ExternalVideoSaveRequest(copyUri = COPY_URI, isLoggedIn = true))
        }

    @Test
    fun `test that onSaveToMegaClick sends logged out when the user is not logged in`() =
        runTest {
            stubCopy()
            whenever(isUserLoggedInUseCase()).thenReturn(false)
            initViewModel()

            underTest.onSaveToMegaClick()
            advanceUntilIdle()

            val event = underTest.uiState.value.saveEvent as StateEventWithContentTriggered
            assertThat(event.content.isLoggedIn).isFalse()
        }

    @Test
    fun `test that onSaveToMegaClick shows preparing while the copy is in progress`() = runTest {
        val copyResult = CompletableDeferred<File?>()
        whenever(copyExternalContentToCacheUseCase(UriPath(CONTENT_URI), FILE_NAME))
            .doSuspendableAnswer { copyResult.await() }
        initViewModel()

        underTest.onSaveToMegaClick()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isPreparingSave).isTrue()
        copyResult.complete(null)
    }

    @Test
    fun `test that onSaveToMegaClick reuses the copy when the user saves again`() = runTest {
        stubCopy()
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        initViewModel()

        underTest.onSaveToMegaClick()
        advanceUntilIdle()
        underTest.onSaveEventConsumed()
        underTest.onSaveToMegaClick()
        advanceUntilIdle()

        verify(copyExternalContentToCacheUseCase, times(1)).invoke(any(), any())
        assertThat(underTest.uiState.value.saveEvent)
            .isInstanceOf(StateEventWithContentTriggered::class.java)
    }

    @Test
    fun `test that onSaveToMegaClick shows an error and sends no event when the copy fails`() =
        runTest {
            whenever(copyExternalContentToCacheUseCase(UriPath(CONTENT_URI), FILE_NAME))
                .thenReturn(null)
            initViewModel()

            underTest.onSaveToMegaClick()
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.isPreparingSave).isFalse()
            assertThat(state.saveEvent).isEqualTo(consumed())
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onCancelSave stops preparing and shows no error`() = runTest {
        val copyResult = CompletableDeferred<File?>()
        whenever(copyExternalContentToCacheUseCase(UriPath(CONTENT_URI), FILE_NAME))
            .doSuspendableAnswer { copyResult.await() }
        initViewModel()
        underTest.onSaveToMegaClick()
        advanceUntilIdle()

        underTest.onCancelSave()
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.isPreparingSave).isFalse()
        assertThat(state.saveEvent).isEqualTo(consumed())
        verifyNoInteractions(snackbarEventQueue)
    }

    @Test
    fun `test that onSaveToMegaClick waits for the cancelled copy before it copies again`() =
        runTest {
            val cancelledCopyEnd = CompletableDeferred<Unit>()
            whenever(copyExternalContentToCacheUseCase(UriPath(CONTENT_URI), FILE_NAME))
                .doSuspendableAnswer {
                    // The real copy does not stop at once when it is cancelled.
                    withContext(NonCancellable) { cancelledCopyEnd.await() }
                    null
                }
            initViewModel()
            underTest.onSaveToMegaClick()
            advanceUntilIdle()
            underTest.onCancelSave()
            advanceUntilIdle()

            underTest.onSaveToMegaClick()
            advanceUntilIdle()
            verify(copyExternalContentToCacheUseCase, times(1)).invoke(any(), any())

            cancelledCopyEnd.complete(Unit)
            advanceUntilIdle()
            verify(copyExternalContentToCacheUseCase, times(2)).invoke(any(), any())
        }

    @Test
    fun `test that onSaveEventConsumed consumes the save event`() = runTest {
        stubCopy()
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        initViewModel()
        underTest.onSaveToMegaClick()
        advanceUntilIdle()

        underTest.onSaveEventConsumed()

        assertThat(underTest.uiState.value.saveEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onCleared deletes the copy when no upload was requested`() = runTest {
        val copy = File(tempDir, FILE_NAME).apply { writeText("video") }
        savedStateHandle["external_video_copy_path"] = copy.absolutePath
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        verify(deleteExternalContentCopyUseCase).invoke(copy.absolutePath)
    }

    @Test
    fun `test that onCleared keeps the copy when an upload was requested`() = runTest {
        stubCopy()
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        initViewModel()
        underTest.onSaveToMegaClick()
        advanceUntilIdle()

        clearViewModel()
        advanceUntilIdle()

        verifyNoInteractions(deleteExternalContentCopyUseCase)
    }

    @Test
    fun `test that onCleared deletes nothing when the video was not copied`() = runTest {
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        verifyNoInteractions(deleteExternalContentCopyUseCase)
    }

    private companion object {
        const val CONTENT_URI = "content://com.example.files/document/42"
        const val FILE_NAME = "clip.mp4"
        const val COPY_URI = "content://mega.privacy.android.app.providers.fileprovider/copy"
        const val AUTHORITY = "mega.privacy.android.app.providers.fileprovider"
        const val SAVED_LAUNCH_ID = "saved-launch-id"
        val KEY = ExternalVideoPlayerNavKey(
            contentUri = CONTENT_URI,
            fileName = FILE_NAME,
            mimeType = "video/mp4",
        )
    }
}
