package mega.privacy.android.feature.mediaplayer.presentation

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerLaunchSourceHolder
import mega.privacy.android.navigation.destination.ExternalAudioPlayerNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.EXTERNAL_FILE_ADAPTER
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalAudioPlayerViewModelTest {

    private val launchSourceHolder = mock<AudioPlayerLaunchSourceHolder>()
    private val copyUri = mock<Uri>()

    private lateinit var savedStateHandle: SavedStateHandle

    @BeforeEach
    fun setUp() {
        reset(launchSourceHolder)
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

    private companion object {
        const val COPY_PATH = "/cache/external_content/abc/song.mp3"
        const val FILE_NAME = "song.mp3"
        const val MIME_TYPE = "audio/mpeg"
        val KEY = ExternalAudioPlayerNavKey(
            localFilePath = COPY_PATH,
            fileName = FILE_NAME,
            mimeType = MIME_TYPE,
        )
    }
}
