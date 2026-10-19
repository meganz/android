package mega.privacy.android.feature.chat.components.message.location

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertTextEquals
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
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoilApi::class)
@RunWith(AndroidJUnit4::class)
class LocationMessageViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that title and geolocation are shown when the message shows`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(sharedR.string.title_geolocation_message).assertExists()
        composeRule.onNodeWithText(GEOLOCATION).assertExists()
    }

    @Test
    fun `test that edited indicator is appended to the title when the message is edited`() {
        initComposeRuleContent(isEdited = true)
        val title = fromId(sharedR.string.title_geolocation_message)
        val edited = fromId(sharedR.string.edited_message_text)

        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_TITLE_TAG, useUnmergedTree = true)
            .assertTextEquals("$title $edited")
    }

    @Test
    fun `test that title has no edited indicator when the message is not edited`() {
        initComposeRuleContent(isEdited = false)

        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_TITLE_TAG, useUnmergedTree = true)
            .assertTextEquals(fromId(sharedR.string.title_geolocation_message))
    }

    @Test
    fun `test that map placeholder is shown when there is no map preview`() {
        initComposeRuleContent()

        assertPlaceholderIsShown()
    }

    @Test
    fun `test that map placeholder is shown while the map preview loads`() {
        initPreviewContent(previewHandler = loadingHandler)

        assertPlaceholderIsShown()
    }

    @Test
    fun `test that map placeholder is shown when the map preview fails to load`() {
        initPreviewContent(previewHandler = errorHandler)

        assertPlaceholderIsShown()
    }

    @Test
    fun `test that map image is shown instead of the placeholder when the map preview loads`() {
        initPreviewContent(previewHandler = successHandler)

        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_MAP_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_MAP_PLACEHOLDER_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun assertPlaceholderIsShown() {
        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_MAP_PLACEHOLDER_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_MAP_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun initComposeRuleContent(isEdited: Boolean = false) {
        composeRule.setContent {
            LocationMessageView(
                isMine = true,
                geolocation = GEOLOCATION,
                mapPreview = null,
                isEdited = isEdited,
            )
        }
    }

    /**
     * Coil uses [LocalAsyncImagePreviewHandler] only in inspection mode, so the content enables
     * it. The handler then gives the map state without a real image load.
     */
    private fun initPreviewContent(previewHandler: AsyncImagePreviewHandler) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides previewHandler,
            ) {
                LocationMessageView(
                    isMine = false,
                    geolocation = GEOLOCATION,
                    mapPreview = MAP_MODEL,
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
        const val GEOLOCATION = "41°8'50'' N 8°37'4'' W"
        const val MAP_MODEL = "file:///map.png"
    }
}
