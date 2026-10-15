package mega.privacy.android.feature.chat.components.message.richlink

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.request.ErrorResult
import mega.android.core.ui.theme.AndroidTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoilApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RichLinkContentViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that RichLinkContentView shows the title, the description and the host`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(CONTENT_TITLE).assertExists()
        composeRule.onNodeWithText(CONTENT_DESCRIPTION).assertExists()
        composeRule.onNodeWithText(HOST).assertExists()
    }

    @Test
    fun `test that RichLinkContentView does not show the description when it is null`() {
        initComposeRuleContent(contentDescription = null)

        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_DESCRIPTION_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that RichLinkContentView does not show the image and the icon when they are null`() {
        initComposeRuleContent(image = null, icon = null)

        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_IMAGE_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_ICON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that RichLinkContentView shows the image and the icon when they load`() {
        initComposeRuleContent(previewHandler = successHandler)

        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_IMAGE_TAG)
            .assertWidthIsEqualTo(80.dp)
            .assertHeightIsEqualTo(80.dp)
        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_ICON_TAG)
            .assertWidthIsEqualTo(16.dp)
            .assertHeightIsEqualTo(16.dp)
    }

    @Test
    fun `test that RichLinkContentView shows a smaller image when isFullImage is false`() {
        initComposeRuleContent(previewHandler = successHandler, isFullImage = false)

        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_IMAGE_TAG)
            .assertWidthIsEqualTo(48.dp)
            .assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun `test that RichLinkContentView shows the image area when the image loads slowly`() {
        initComposeRuleContent(previewHandler = loadingHandler)

        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_IMAGE_TAG).assertExists()
        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_ICON_TAG).assertExists()
    }

    @Test
    fun `test that RichLinkContentView does not show the image and the icon when they fail to load`() {
        initComposeRuleContent(previewHandler = errorHandler)

        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_IMAGE_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(RICH_LINK_CONTENT_VIEW_ICON_TAG).assertDoesNotExist()
        composeRule.onNodeWithText(CONTENT_TITLE).assertExists()
        composeRule.onNodeWithText(HOST).assertExists()
    }

    /**
     * Coil uses [LocalAsyncImagePreviewHandler] only in inspection mode, so the content enables
     * it. The handler then gives the image state without a real image load.
     */
    private fun initComposeRuleContent(
        contentDescription: String? = CONTENT_DESCRIPTION,
        image: Any? = IMAGE_MODEL,
        icon: Any? = ICON_MODEL,
        isFullImage: Boolean = true,
        previewHandler: AsyncImagePreviewHandler = successHandler,
    ) {
        composeRule.setContent {
            AndroidTheme(isDark = false) {
                CompositionLocalProvider(
                    LocalInspectionMode provides true,
                    LocalAsyncImagePreviewHandler provides previewHandler,
                ) {
                    RichLinkContentView(
                        contentTitle = CONTENT_TITLE,
                        contentDescription = contentDescription,
                        host = HOST,
                        image = image,
                        icon = icon,
                        isFullImage = isFullImage,
                    )
                }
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
        const val CONTENT_TITLE = "Content title"
        const val CONTENT_DESCRIPTION = "Content description"
        const val HOST = "mega.io"
        const val IMAGE_MODEL = "file:///image.jpg"
        const val ICON_MODEL = "file:///icon.png"
    }
}
