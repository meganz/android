package mega.privacy.android.feature.sync.ui.progress.item

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.thumbnailpreview.GetThumbnailUseCase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.wheneverBlocking
import java.io.File
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncTransferThumbnailViewModelTest {

    private val getThumbnailUseCase = mock<GetThumbnailUseCase>()

    private lateinit var underTest: SyncTransferThumbnailViewModel

    @BeforeEach
    fun setUp() {
        reset(getThumbnailUseCase)
        underTest = SyncTransferThumbnailViewModel(getThumbnailUseCase)
    }

    @Test
    fun `test that thumbnail emits the thumbnail file of the node`() = runTest {
        val file = File("thumbnail.jpg")
        wheneverBlocking { getThumbnailUseCase(NODE_HANDLE, true) } doReturn file

        assertThat(underTest.thumbnail(NODE_HANDLE).value).isEqualTo(file)
    }

    @Test
    fun `test that thumbnail emits null when the thumbnail cannot be loaded`() = runTest {
        wheneverBlocking { getThumbnailUseCase(NODE_HANDLE, true) } doThrow RuntimeException()

        val thumbnail = underTest.thumbnail(NODE_HANDLE)
        advanceUntilIdle()

        assertThat(thumbnail.value).isNull()
        verify(getThumbnailUseCase, times(4)).invoke(NODE_HANDLE, true)
    }

    @Test
    fun `test that thumbnail emits the file when it is found on a later attempt`() = runTest {
        val file = File("thumbnail.jpg")
        wheneverBlocking { getThumbnailUseCase(NODE_HANDLE, true) }.doReturn(null, file)

        val thumbnail = underTest.thumbnail(NODE_HANDLE)
        assertThat(thumbnail.value).isNull()
        advanceTimeBy(3.seconds)
        runCurrent()

        assertThat(thumbnail.value).isEqualTo(file)
        verify(getThumbnailUseCase, times(2)).invoke(NODE_HANDLE, true)
    }

    @Test
    fun `test that thumbnail loads a node once when it is asked for again`() = runTest {
        wheneverBlocking { getThumbnailUseCase(NODE_HANDLE, true) } doReturn File("thumbnail.jpg")

        val first = underTest.thumbnail(NODE_HANDLE)
        val second = underTest.thumbnail(NODE_HANDLE)

        assertThat(second).isSameInstanceAs(first)
        verify(getThumbnailUseCase, times(1)).invoke(NODE_HANDLE, true)
    }

    @Test
    fun `test that thumbnail does not load when the node is not known`() = runTest {
        wheneverBlocking { getThumbnailUseCase(any(), any()) } doReturn File("thumbnail.jpg")

        assertThat(underTest.thumbnail(SyncTransferEntry.NO_HANDLE).value).isNull()
        verifyNoInteractions(getThumbnailUseCase)
    }

    private companion object {
        const val NODE_HANDLE = 42L
    }
}
