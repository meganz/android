package mega.privacy.android.feature.pdfviewer.presentation

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.mobile.analytics.core.event.identifier.GeneralEventIdentifier
import mega.privacy.mobile.analytics.event.ExternalPdfOpenedEvent
import mega.privacy.mobile.analytics.event.ExternalPdfSaveToCloudDriveTappedEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalPdfAnalyticsViewModelTest {

    private val isUserLoggedInUseCase = mock<IsUserLoggedInUseCase>()
    private val externalPdfUploadStartedTracker = mock<ExternalPdfUploadStartedTracker>()

    private lateinit var savedStateHandle: SavedStateHandle

    @BeforeEach
    fun setUp() = runTest {
        reset(isUserLoggedInUseCase, externalPdfUploadStartedTracker)
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        savedStateHandle = SavedStateHandle()
    }

    private fun createViewModel() = ExternalPdfAnalyticsViewModel(
        savedStateHandle = savedStateHandle,
        isUserLoggedInUseCase = isUserLoggedInUseCase,
        externalPdfUploadStartedTracker = externalPdfUploadStartedTracker,
    )

    @Test
    fun `test that init tracks the opened event with the logged in state`() = runTest {
        whenever(isUserLoggedInUseCase()).thenReturn(false)

        createViewModel()

        assertThat(trackedInfo<ExternalPdfOpenedEvent>())
            .containsExactly(mapOf("isLoggedIn" to false))
    }

    @Test
    fun `test that init does not track the opened event again when the open was tracked`() {
        createViewModel()

        createViewModel()

        assertThat(trackedInfo<ExternalPdfOpenedEvent>()).hasSize(1)
    }

    @Test
    fun `test that init tracks the opened event as logged out when the logged in state cannot be read`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenThrow(RuntimeException())

            createViewModel()

            assertThat(trackedInfo<ExternalPdfOpenedEvent>())
                .containsExactly(mapOf("isLoggedIn" to false))
        }

    @Test
    fun `test that onSaveToMegaClick tracks the tap and monitors the upload when the user is logged in`() {
        val underTest = createViewModel()

        underTest.onSaveToMegaClick(contentUri = CONTENT_URI, isLoggedIn = true)

        assertThat(trackedInfo<ExternalPdfSaveToCloudDriveTappedEvent>())
            .containsExactly(mapOf("isLoggedIn" to true))
        verify(externalPdfUploadStartedTracker).track(CONTENT_URI)
    }

    @Test
    fun `test that onSaveToMegaClick tracks the tap and does not monitor the upload when the user is logged out`() {
        val underTest = createViewModel()

        underTest.onSaveToMegaClick(contentUri = CONTENT_URI, isLoggedIn = false)

        assertThat(trackedInfo<ExternalPdfSaveToCloudDriveTappedEvent>())
            .containsExactly(mapOf("isLoggedIn" to false))
        verify(externalPdfUploadStartedTracker, never()).track(any())
    }

    @Test
    fun `test that onSaveToMegaClick does not monitor the upload when the uri is missing`() {
        val underTest = createViewModel()

        underTest.onSaveToMegaClick(contentUri = null, isLoggedIn = true)

        assertThat(trackedInfo<ExternalPdfSaveToCloudDriveTappedEvent>()).hasSize(1)
        verify(externalPdfUploadStartedTracker, never()).track(any())
    }

    private inline fun <reified T : GeneralEventIdentifier> trackedInfo() =
        analyticsExtension.events.filterIsInstance<T>().map { it.info }

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val CONTENT_URI = "content://com.android.providers.downloads/document/42"
    }
}
