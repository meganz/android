package mega.privacy.android.feature.mediaplayer.presentation

import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.feature.mediaplayer.presentation.mapper.ExternalAudioFileTypeMapper
import mega.privacy.android.feature.mediaplayer.presentation.model.ExternalAudioSaveRequest
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.core.event.identifier.GeneralEventIdentifier
import mega.privacy.mobile.analytics.event.ExternalAudioSaveToCloudDriveTappedEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalAudioSaveViewModelTest {

    private val getFileUriUseCase = mock<GetFileUriUseCase>()
    private val isUserLoggedInUseCase = mock<IsUserLoggedInUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val externalAudioUploadStartedTracker = mock<ExternalAudioUploadStartedTracker>()

    @TempDir
    lateinit var tempDir: File

    private lateinit var underTest: ExternalAudioSaveViewModel

    @BeforeEach
    fun setUp() {
        reset(
            getFileUriUseCase,
            isUserLoggedInUseCase,
            snackbarEventQueue,
            externalAudioUploadStartedTracker,
        )
        underTest = ExternalAudioSaveViewModel(
            getFileUriUseCase = getFileUriUseCase,
            isUserLoggedInUseCase = isUserLoggedInUseCase,
            snackbarEventQueue = snackbarEventQueue,
            externalAudioUploadStartedTracker = externalAudioUploadStartedTracker,
            externalAudioFileTypeMapper = ExternalAudioFileTypeMapper(),
        )
    }

    private fun createCopy() = File(tempDir, "song.mp3").apply { writeText("audio") }

    @Test
    fun `test that onSaveToMegaClick sends the provider uri of the copy when it exists`() =
        runTest {
            val copy = createCopy()
            whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
            whenever(isUserLoggedInUseCase()).thenReturn(true)

            underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
            advanceUntilIdle()

            val event = underTest.saveEvent.value as StateEventWithContentTriggered
            assertThat(event.content)
                .isEqualTo(ExternalAudioSaveRequest(copyUri = COPY_URI, isLoggedIn = true))
        }

    @Test
    fun `test that onSaveToMegaClick sends a logged out request when the user is logged out`() =
        runTest {
            val copy = createCopy()
            whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
            whenever(isUserLoggedInUseCase()).thenReturn(false)

            underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
            advanceUntilIdle()

            val event = underTest.saveEvent.value as StateEventWithContentTriggered
            assertThat(event.content.isLoggedIn).isFalse()
        }

    @Test
    fun `test that onSaveToMegaClick shows an error when the copy is missing`() = runTest {
        underTest.onSaveToMegaClick(File(tempDir, "missing.mp3").absolutePath, AUTHORITY)
        advanceUntilIdle()

        assertThat(underTest.saveEvent.value).isEqualTo(consumed())
        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        verifyNoInteractions(getFileUriUseCase)
    }

    @Test
    fun `test that onSaveToMegaClick shows an error when the provider uri cannot be created`() =
        runTest {
            val copy = createCopy()
            whenever(getFileUriUseCase(any(), any())).thenThrow(IllegalArgumentException())

            underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
            advanceUntilIdle()

            assertThat(underTest.saveEvent.value).isEqualTo(consumed())
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onSaveEventConsumed consumes the save event`() = runTest {
        val copy = createCopy()
        whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
        advanceUntilIdle()

        underTest.onSaveEventConsumed()

        assertThat(underTest.saveEvent.value).isEqualTo(consumed())
    }

    @Test
    fun `test that onSaveToMegaClick tracks the tapped event with the current logged in state`() =
        runTest {
            val copy = createCopy()
            whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
            whenever(isUserLoggedInUseCase()).thenReturn(false)

            underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
            advanceUntilIdle()

            assertThat(trackedInfo<ExternalAudioSaveToCloudDriveTappedEvent>())
                .containsExactly(mapOf("fileType" to "mp3", "isLoggedIn" to false))
        }

    @Test
    fun `test that onSaveToMegaClick uses one logged in state for the tapped event and the save request`() =
        runTest {
            val copy = createCopy()
            whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
            whenever(isUserLoggedInUseCase()).thenReturn(false, true)

            underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
            advanceUntilIdle()

            val event = underTest.saveEvent.value as StateEventWithContentTriggered
            assertThat(event.content.isLoggedIn).isFalse()
            assertThat(trackedInfo<ExternalAudioSaveToCloudDriveTappedEvent>().single()["isLoggedIn"])
                .isEqualTo(false)
        }

    @Test
    fun `test that onSaveToMegaClick starts the upload started tracking of the copy`() =
        runTest {
            val copy = createCopy()
            whenever(getFileUriUseCase(copy, AUTHORITY)).thenReturn(COPY_URI)
            whenever(isUserLoggedInUseCase()).thenReturn(false)

            underTest.onSaveToMegaClick(copy.absolutePath, AUTHORITY)
            advanceUntilIdle()

            verify(externalAudioUploadStartedTracker).track(copy.absolutePath, COPY_URI, "mp3")
        }

    @Test
    fun `test that onSaveToMegaClick does not start the upload started tracking when the copy is missing`() =
        runTest {
            underTest.onSaveToMegaClick(File(tempDir, "missing.mp3").absolutePath, AUTHORITY)
            advanceUntilIdle()

            verifyNoInteractions(externalAudioUploadStartedTracker)
        }

    private inline fun <reified T : GeneralEventIdentifier> trackedInfo() =
        analyticsExtension.events.filterIsInstance<T>().map { it.info }

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val AUTHORITY = "mega.privacy.android.app.providers.fileprovider"
        private const val COPY_URI = "content://mega.privacy.android.app.providers.fileprovider/song.mp3"
    }
}
