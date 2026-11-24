package mega.privacy.android.feature.chat.room.attachment

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.chat.message.GetCachedOriginalPathUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPreviewUseCase
import mega.privacy.android.feature.chat.room.attachment.model.NodeAttachmentPreviewUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions
import java.io.File
import kotlin.time.Duration.Companion.seconds

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeAttachmentPreviewViewModelTest {

    private val getCachedOriginalPathUseCase = mock<GetCachedOriginalPathUseCase>()
    private val getPreviewUseCase = mock<GetPreviewUseCase>()

    private val image = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
    private val video = VideoFileTypeInfo(
        mimeType = "video/mp4",
        extension = "mp4",
        duration = 10.seconds,
    )

    @AfterEach
    fun tearDown() {
        reset(getCachedOriginalPathUseCase, getPreviewUseCase)
    }

    private fun createViewModel(message: NodeAttachmentMessage) = NodeAttachmentPreviewViewModel(
        getCachedOriginalPathUseCase = getCachedOriginalPathUseCase,
        getPreviewUseCase = getPreviewUseCase,
        message = message,
    )

    private fun message(file: ChatDefaultFile) = mock<NodeAttachmentMessage> {
        on { fileNode } doReturn file
    }

    private fun file(type: FileTypeInfo, hasPreview: Boolean = true) = mock<ChatDefaultFile> {
        on { id } doReturn NodeId(1L)
        on { this.type } doReturn type
        on { this.hasPreview } doReturn hasPreview
    }

    @Test
    fun `test that uiState emits the cached original path when an image is cached`() = runTest {
        val file = file(image)
        val message = message(file)
        getCachedOriginalPathUseCase.stub {
            on { invoke(message) } doReturn UriPath(ORIGINAL_PATH)
        }

        createViewModel(message).uiState.test {
            assertThat(expectMostRecentItem())
                .isEqualTo(NodeAttachmentPreviewUiState(previewPath = ORIGINAL_PATH))
        }
        verifyNoInteractions(getPreviewUseCase)
    }

    @Test
    fun `test that uiState emits the cached original path when a video is cached`() = runTest {
        val file = file(video)
        val message = message(file)
        getCachedOriginalPathUseCase.stub {
            on { invoke(message) } doReturn UriPath(ORIGINAL_PATH)
        }

        createViewModel(message).uiState.test {
            assertThat(expectMostRecentItem().previewPath).isEqualTo(ORIGINAL_PATH)
        }
    }

    @Test
    fun `test that uiState emits the preview path when an image is not cached`() = runTest {
        val file = file(image)
        val message = message(file)
        getCachedOriginalPathUseCase.stub { on { invoke(message) } doReturn null }
        getPreviewUseCase.stub { onBlocking { invoke(file) } doReturn File(PREVIEW_PATH) }

        createViewModel(message).uiState.test {
            assertThat(expectMostRecentItem().previewPath).isEqualTo(PREVIEW_PATH)
        }
    }

    @Test
    fun `test that uiState emits the preview path without the cache when the file is not media`() =
        runTest {
            val file = file(PdfFileTypeInfo)
            val message = message(file)
            getPreviewUseCase.stub { onBlocking { invoke(file) } doReturn File(PREVIEW_PATH) }

            createViewModel(message).uiState.test {
                assertThat(expectMostRecentItem().previewPath).isEqualTo(PREVIEW_PATH)
            }
            verifyNoInteractions(getCachedOriginalPathUseCase)
        }

    @Test
    fun `test that uiState emits no preview path when the file has no preview`() = runTest {
        val file = file(PdfFileTypeInfo, hasPreview = false)
        val message = message(file)

        createViewModel(message).uiState.test {
            assertThat(expectMostRecentItem().previewPath).isNull()
        }
        verifyNoInteractions(getPreviewUseCase)
    }

    @Test
    fun `test that uiState emits no preview path when the preview fails to load`() = runTest {
        val file = file(PdfFileTypeInfo)
        val message = message(file)
        getPreviewUseCase.stub { onBlocking { invoke(any()) } doThrow RuntimeException() }

        createViewModel(message).uiState.test {
            assertThat(expectMostRecentItem().previewPath).isNull()
        }
    }

    @Test
    fun `test that uiState emits the preview path when the cached original path fails`() =
        runTest {
            val file = file(image)
            val message = message(file)
            getCachedOriginalPathUseCase.stub { on { invoke(any()) } doThrow RuntimeException() }
            getPreviewUseCase.stub { onBlocking { invoke(file) } doReturn File(PREVIEW_PATH) }

            createViewModel(message).uiState.test {
                assertThat(expectMostRecentItem().previewPath).isEqualTo(PREVIEW_PATH)
            }
        }

    private companion object {
        const val ORIGINAL_PATH = "/cache/original.jpg"
        const val PREVIEW_PATH = "/cache/preview.jpg"
    }
}
