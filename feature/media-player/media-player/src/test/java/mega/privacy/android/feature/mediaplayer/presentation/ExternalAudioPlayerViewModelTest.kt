package mega.privacy.android.feature.mediaplayer.presentation

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.presentation.mapper.ExternalAudioFileTypeMapper
import mega.privacy.android.navigation.destination.ExternalAudioPlayerNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.EXTERNAL_FILE_ADAPTER
import mega.privacy.mobile.analytics.core.event.identifier.GeneralEventIdentifier
import mega.privacy.mobile.analytics.event.ExternalAudioOpenedEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalAudioPlayerViewModelTest {

    private val launchSourceHolder = mock<AudioPlayerLaunchSourceHolder>()
    private val isUserLoggedInUseCase = mock<IsUserLoggedInUseCase>()
    private val copyUri = mock<Uri>()

    private lateinit var savedStateHandle: SavedStateHandle

    @BeforeEach
    fun setUp() = runTest {
        reset(launchSourceHolder, isUserLoggedInUseCase)
        whenever(isUserLoggedInUseCase()).thenReturn(true)
        savedStateHandle = SavedStateHandle()
    }

    /**
     * Creates the view model, and returns it with the launch intent that it built.
     */
    private fun createViewModel(): Pair<ExternalAudioPlayerViewModel, Intent> =
        Mockito.mockStatic(Uri::class.java).use {
            whenever(Uri.fromFile(File(COPY_PATH))).thenReturn(copyUri)
            Mockito.mockConstruction(Intent::class.java).use { construction ->
                val viewModel = ExternalAudioPlayerViewModel(
                    savedStateHandle = savedStateHandle,
                    launchSourceHolder = launchSourceHolder,
                    isUserLoggedInUseCase = isUserLoggedInUseCase,
                    externalAudioFileTypeMapper = ExternalAudioFileTypeMapper(),
                    key = KEY,
                )
                viewModel to construction.constructed().single()
            }
        }

    @Test
    fun `test that init stores the launch of the copy under the launch id of the state`() {
        val (underTest, intent) = createViewModel()

        verify(launchSourceHolder).put(underTest.uiState.value.launchId, intent)
    }

    @Test
    fun `test that init builds a launch without a node handle for the copy`() {
        val (_, intent) = createViewModel()

        verify(intent).setDataAndType(copyUri, MIME_TYPE)
        verify(intent).putExtra("adapterType", EXTERNAL_FILE_ADAPTER)
        verify(intent).putExtra("FILENAME", FILE_NAME)
        verify(intent).putExtra("IS_PLAYLIST", false)
        verify(intent).putExtra("URL_LOCAL_FILE_PATH", COPY_PATH)
        verify(intent, times(0)).putExtra(eq("HANDLE"), any<Long>())
    }

    @Test
    fun `test that init stores the launch again under the saved launch id`() {
        val (first, _) = createViewModel()
        val launchId = first.uiState.value.launchId

        val (second, intent) = createViewModel()

        assertThat(second.uiState.value.launchId).isEqualTo(launchId)
        verify(launchSourceHolder).put(launchId, intent)
    }

    @Test
    fun `test that init tracks the opened event with the file type and the logged in state`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenReturn(false)

            createViewModel()

            assertThat(trackedInfo<ExternalAudioOpenedEvent>())
                .containsExactly(mapOf("fileType" to "mp3", "isLoggedIn" to false))
        }

    @Test
    fun `test that init does not track the opened event again when the open was tracked`() {
        createViewModel()

        createViewModel()

        assertThat(trackedInfo<ExternalAudioOpenedEvent>()).hasSize(1)
    }

    @Test
    fun `test that init tracks the opened event as logged out when the logged in state cannot be read`() =
        runTest {
            whenever(isUserLoggedInUseCase()).thenThrow(RuntimeException())

            createViewModel()

            assertThat(trackedInfo<ExternalAudioOpenedEvent>())
                .containsExactly(mapOf("fileType" to "mp3", "isLoggedIn" to false))
        }

    private inline fun <reified T : GeneralEventIdentifier> trackedInfo() =
        analyticsExtension.events.filterIsInstance<T>().map { it.info }

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val COPY_PATH = "/cache/external_content/abc/song.mp3"
        private const val FILE_NAME = "song.mp3"
        private const val MIME_TYPE = "audio/mpeg"
        private val KEY = ExternalAudioPlayerNavKey(
            localFilePath = COPY_PATH,
            fileName = FILE_NAME,
            mimeType = MIME_TYPE,
        )
    }
}
