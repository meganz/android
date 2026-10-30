package mega.privacy.android.feature.chat.room.view.row

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.request.ErrorResult
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.chat.messages.meta.GiphyMessage
import mega.privacy.android.feature.chat.components.message.giphy.GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG
import mega.privacy.android.feature.chat.components.message.giphy.GIPHY_MESSAGE_PLACEHOLDER_LOADING_TAG
import mega.privacy.android.feature.chat.components.message.giphy.GIPHY_MESSAGE_PLACEHOLDER_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoilApi::class)
@RunWith(AndroidJUnit4::class)
class GiphyMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onGiphyClick = mock<(String, String?) -> Unit>()
    private val onLongClick = mock<(ChatMessageItem) -> Unit>()
    private val onSelectionChanged = mock<(ChatMessageItem, Boolean) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()
    private val requestedUrls = mutableListOf<Any?>()

    private val successHandler = AsyncImagePreviewHandler { request ->
        requestedUrls.add(request.data)
        Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888).asImage()
    }

    private val loadingHandler = AsyncImagePreviewHandler { _, request ->
        requestedUrls.add(request.data)
        AsyncImagePainter.State.Loading(null)
    }

    private val errorHandler = AsyncImagePreviewHandler { _, request ->
        requestedUrls.add(request.data)
        AsyncImagePainter.State.Error(
            painter = null,
            result = ErrorResult(image = null, request = request, throwable = Exception()),
        )
    }

    @Test
    fun `test that the row loads the giphy from the MEGA giphy endpoint when the giphy is small`() {
        setRow(giphyMessage(), previewHandler = successHandler)

        assertThat(requestedUrls).containsExactly(ENDPOINT_URL)
        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_IMAGE_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a tap invokes onGiphyClick with the endpoint URL when the giphy plays`() {
        setRow(giphyMessage(), previewHandler = successHandler)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performClick()

        verify(onGiphyClick).invoke(ENDPOINT_URL, TITLE)
    }

    @Test
    fun `test that the row shows the spinner while the giphy loads`() {
        setRow(giphyMessage(), previewHandler = loadingHandler)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_LOADING_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that the row shows the GIF icon and does not load when the giphy is large`() {
        setRow(giphyMessage(webpSize = LARGE_SIZE), previewHandler = successHandler)

        assertThat(requestedUrls).isEmpty()
        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that the first tap plays the giphy when the giphy is large`() {
        setRow(giphyMessage(webpSize = LARGE_SIZE), previewHandler = successHandler)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performClick()
        composeRule.waitForIdle()

        verify(onGiphyClick, never()).invoke(any(), any())
        assertThat(requestedUrls).containsExactly(ENDPOINT_URL)
        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_IMAGE_TAG, useUnmergedTree = true)
            .assertExists()

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performClick()

        verify(onGiphyClick).invoke(ENDPOINT_URL, TITLE)
    }

    @Test
    fun `test that the row shows the GIF icon and a tap does not open the giphy when the giphy fails to load`() {
        setRow(giphyMessage(), previewHandler = errorHandler)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG, useUnmergedTree = true)
            .assertExists()

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performClick()
        composeRule.waitForIdle()

        verify(onGiphyClick, never()).invoke(any(), any())
        assertThat(requestedUrls).containsExactly(ENDPOINT_URL, ENDPOINT_URL)
    }

    @Test
    fun `test that the row does not load the giphy and ignores a tap when the source is on another host`() {
        setRow(
            giphyMessage(webpSrc = "https://evil.example.com/abc.webp"),
            previewHandler = successHandler,
        )

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performClick()
        composeRule.waitForIdle()

        assertThat(requestedUrls).isEmpty()
        verify(onGiphyClick, never()).invoke(any(), any())
        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that a long press invokes onLongClick with the item`() {
        val item = setRow(giphyMessage(), previewHandler = successHandler)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performTouchInput { longClick() }

        verify(onLongClick).invoke(item)
    }

    @Test
    fun `test that a tap invokes onNotSentClick when the message was not sent`() {
        val item = setRow(
            giphyMessage(status = ChatMessageStatus.SERVER_REJECTED, isMine = true),
            previewHandler = successHandler,
        )

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG).performClick()

        verify(onNotSentClick).invoke(item)
        verify(onGiphyClick, never()).invoke(any(), any())
    }

    @Test
    fun `test that a tap selects the row when the chat room is in select mode`() {
        val item = setRow(giphyMessage(), previewHandler = successHandler, isSelectMode = true)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_ROW_TAG, useUnmergedTree = true).performClick()

        verify(onSelectionChanged).invoke(item, true)
        verify(onGiphyClick, never()).invoke(any(), any())
    }

    private fun setRow(
        message: GiphyMessage,
        previewHandler: AsyncImagePreviewHandler,
        isSelectMode: Boolean = false,
    ): ChatMessageItem.UserMessageItem {
        val item = ChatMessageItem.UserMessageItem(
            message = message,
            reactions = persistentListOf(),
            showsForwardIcon = true,
        )
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(
                    LocalInspectionMode provides true,
                    LocalAsyncImagePreviewHandler provides previewHandler,
                ) {
                    GiphyMessageRow(
                        item = item,
                        message = message,
                        isSelectMode = isSelectMode,
                        isSelected = false,
                        senderAvatar = null,
                        callbacks = ChatMessageRowCallbacks(
                            onLongClick = onLongClick,
                            onSelectionChanged = onSelectionChanged,
                            onForwardClick = {},
                            onNotSentClick = onNotSentClick,
                            onReactionClick = { _, _ -> },
                            onReactionLongClick = { _, _ -> },
                            onMoreReactionsClick = {},
                        ),
                        onGiphyClick = onGiphyClick,
                    )
                }
            }
        }
        return item
    }

    private fun giphyMessage(
        webpSrc: String = GIPHY_SRC,
        webpSize: Int = 1024,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
        isMine: Boolean = false,
    ) = GiphyMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = isMine,
        userHandle = 3L,
        reactions = emptyList(),
        status = status,
        content = null,
        rowId = 4L,
        chatGifInfo = Giphy(
            mp4Src = null,
            webpSrc = webpSrc,
            title = TITLE,
            mp4Size = 0,
            webpSize = webpSize,
            width = 200,
            height = 150,
        ),
    )

    private companion object {
        const val GIPHY_SRC = "giphy://media/abc/200.webp"
        const val ENDPOINT_URL = "https://giphy.mega.nz/media/abc/200.webp"
        const val TITLE = "Cat"
        const val LARGE_SIZE = 5 * 1024 * 1024
    }
}
