package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.chat.ChatGeolocation
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.feature.chat.components.message.location.LOCATION_MESSAGE_VIEW_GEOLOCATION_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class LocationMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val uriHandler = mock<UriHandler>()
    private val snackbarHostState = SnackbarHostState()
    private val onLongClick = mock<(ChatMessageItem) -> Unit>()
    private val onSelectionChanged = mock<(ChatMessageItem, Boolean) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()

    @Test
    fun `test that the row shows the formatted coordinates`() {
        setRow(locationMessage())

        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_GEOLOCATION_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithText("41°8'50''N 8°37'4''W", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `test that a tap opens the location as a geo URI`() {
        setRow(locationMessage())

        clickMessage()

        verify(uriHandler).openUri("geo:41.1472,-8.6179?q=41.1472,-8.6179")
    }

    @Test
    fun `test that a tap opens a geo URI without an exponent when a coordinate is small`() {
        setRow(locationMessage(latitude = 0.00001f, longitude = 0f))

        clickMessage()

        verify(uriHandler).openUri("geo:0.00001,0?q=0.00001,0")
    }

    @Test
    fun `test that a tap shows a snackbar when no app can open the location`() {
        whenever(uriHandler.openUri(any())).doThrow(IllegalArgumentException())
        setRow(locationMessage())

        clickMessage()

        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(NO_LOCATION_APP_TEXT)
    }

    @Test
    fun `test that a tap invokes onNotSentClick when the message was not sent`() {
        val item = setRow(locationMessage(status = ChatMessageStatus.SERVER_REJECTED))

        clickMessage()

        verify(onNotSentClick).invoke(item)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a tap selects the row when the chat room is in select mode`() {
        val item = setRow(locationMessage(), isSelectMode = true)

        clickMessage()

        verify(onSelectionChanged).invoke(item, true)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that a long press invokes onLongClick with the item`() {
        val item = setRow(locationMessage())

        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_GEOLOCATION_TAG, useUnmergedTree = true)
            .performTouchInput { longClick() }

        verify(onLongClick).invoke(item)
        verifyNoInteractions(uriHandler)
    }

    @Test
    fun `test that formatGeolocation uses N and E when the coordinates are positive`() {
        assertThat(formatGeolocation(latitude = 51.5f, longitude = 0.25f))
            .isEqualTo("51°30'0''N 0°15'0''E")
    }

    @Test
    fun `test that formatGeolocation uses S and W when the coordinates are negative`() {
        assertThat(formatGeolocation(latitude = -33.8688f, longitude = -151.2093f))
            .isEqualTo("33°52'8''S 151°12'33''W")
    }

    @Test
    fun `test that formatGeolocation adds a minute when the seconds round to 60`() {
        assertThat(formatGeolocation(latitude = 10.99999f, longitude = 0f))
            .isEqualTo("11°0'0''N 0°0'0''E")
    }

    private fun clickMessage() {
        composeRule.onNodeWithTag(LOCATION_MESSAGE_VIEW_GEOLOCATION_TAG, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
    }

    private fun setRow(
        message: LocationMessage,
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
                    LocalUriHandler provides uriHandler,
                    LocalSnackBarHostState provides snackbarHostState,
                ) {
                    LocationMessageRow(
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
                        noLocationAppText = NO_LOCATION_APP_TEXT,
                    )
                }
            }
        }
        return item
    }

    private fun locationMessage(
        latitude: Float = 41.1472f,
        longitude: Float = -8.6179f,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
    ) = LocationMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = true,
        userHandle = 3L,
        reactions = emptyList(),
        status = status,
        content = null,
        rowId = 4L,
        chatGeolocationInfo = ChatGeolocation(
            longitude = longitude,
            latitude = latitude,
            image = null,
        ),
        isEdited = false,
    )

    private companion object {
        const val NO_LOCATION_APP_TEXT = "No app"
    }
}
