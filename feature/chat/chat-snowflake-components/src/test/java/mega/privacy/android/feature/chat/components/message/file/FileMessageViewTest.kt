package mega.privacy.android.feature.chat.components.message.file

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.request.ErrorResult
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoilApi::class)
@RunWith(AndroidJUnit4::class)
class FileMessageViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that file name and size are shown when there is no preview`() {
        initComposeRuleContent()

        composeRule.onNodeWithText("my pdf.pdf").assertExists()
        composeRule.onNodeWithText("30 MB").assertExists()
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PREVIEW_IMAGE_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that overlay and progress are shown when load progress is less than 1`() {
        initComposeRuleContent(loadProgress = 0.5f)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_OVERLAY_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PROGRESS_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that overlay and progress are not shown when load progress is null`() {
        initComposeRuleContent(loadProgress = null)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_OVERLAY_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PROGRESS_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that overlay and progress are not shown when load progress is complete`() {
        initComposeRuleContent(loadProgress = 1f)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_OVERLAY_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that paused transfers warning is shown when showPausedTransfersWarning is true`() {
        initComposeRuleContent(showPausedTransfersWarning = true)

        composeRule.onNodeWithTag(
            FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG,
            useUnmergedTree = true,
        ).assertExists()
        composeRule.onNodeWithText(sharedR.string.manual_resume_alert).assertExists()
    }

    @Test
    fun `test that paused transfers warning is not shown when showPausedTransfersWarning is false`() {
        initComposeRuleContent(showPausedTransfersWarning = false)

        composeRule.onNodeWithTag(
            FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG,
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    @Test
    fun `test that file name and size are shown when the preview fails to load`() {
        initPreviewContent(previewHandler = errorHandler)

        assertNoPreviewContentIsShown()
    }

    @Test
    fun `test that file name and size are shown while the preview loads`() {
        initPreviewContent(previewHandler = loadingHandler)

        assertNoPreviewContentIsShown()
    }

    @Test
    fun `test that the preview image is shown when the preview loads`() {
        initPreviewContent(previewHandler = successHandler)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PREVIEW_IMAGE_TAG, useUnmergedTree = true)
            .assertExists()
            .assertContentDescriptionEquals(
                fromId(sharedR.string.chat_file_message_preview_content_description)
            )
        composeRule.onNodeWithText("my pdf.pdf").assertDoesNotExist()
    }

    @Test
    fun `test that the play overlay is shown when the preview loads and duration is set`() {
        initPreviewContent(previewHandler = successHandler, duration = "01:34")

        composeRule.onNodeWithTag(PLAY_PREVIEW_OVERLAY_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("01:34", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(PLAY_PREVIEW_OVERLAY_ICON_TAG, useUnmergedTree = true)
            .assertContentDescriptionEquals(
                fromId(sharedR.string.chat_file_message_play_video_content_description)
            )
    }

    @Test
    fun `test that aspectRatio returns width divided by height`() {
        assertThat(Size(400f, 200f).aspectRatio()).isEqualTo(2f)
    }

    @Test
    fun `test that aspectRatio returns 1 when height is zero`() {
        assertThat(Size(400f, 0f).aspectRatio()).isEqualTo(1f)
    }

    @Test
    fun `test that aspectRatio returns 1 when size is unspecified`() {
        assertThat(Size.Unspecified.aspectRatio()).isEqualTo(1f)
    }

    private fun initComposeRuleContent(
        loadProgress: Float? = null,
        showPausedTransfersWarning: Boolean = false,
    ) {
        composeRule.setContent {
            FileMessageView(
                isMine = true,
                fileTypeResId = iconPackR.drawable.ic_pdf_medium_solid,
                preview = null,
                duration = null,
                loadProgress = loadProgress,
                fileName = "my pdf.pdf",
                fileSize = "30 MB",
                showPausedTransfersWarning = showPausedTransfersWarning,
            )
        }
    }

    private fun assertNoPreviewContentIsShown() {
        composeRule.onNodeWithText("my pdf.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("30 MB").assertIsDisplayed()
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PREVIEW_IMAGE_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    /**
     * Coil uses [LocalAsyncImagePreviewHandler] only in inspection mode, so the content enables
     * it. The handler then gives the preview state without a real image load.
     */
    private fun initPreviewContent(
        previewHandler: AsyncImagePreviewHandler,
        duration: String? = null,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides previewHandler,
            ) {
                FileMessageView(
                    isMine = true,
                    fileTypeResId = iconPackR.drawable.ic_pdf_medium_solid,
                    preview = PREVIEW_MODEL,
                    duration = duration,
                    fileName = "my pdf.pdf",
                    fileSize = "30 MB",
                )
            }
        }
    }

    private val successHandler = AsyncImagePreviewHandler {
        Bitmap.createBitmap(60, 40, Bitmap.Config.ARGB_8888).asImage()
    }

    private val loadingHandler = AsyncImagePreviewHandler { _, _ ->
        AsyncImagePainter.State.Loading(null)
    }

    private val errorHandler = AsyncImagePreviewHandler { _, request ->
        AsyncImagePainter.State.Error(
            painter = null,
            result = ErrorResult(image = null, request = request, throwable = Exception()),
        )
    }

    private companion object {
        const val PREVIEW_MODEL = "file:///preview.jpg"
    }
}
