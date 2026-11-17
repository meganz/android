package mega.privacy.android.feature.chat.room.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class ChatRoomSelectionAppBarTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onActionClick = mock<(MessageAction) -> Unit>()
    private val onClose = mock<() -> Unit>()
    private val texts = previewChatMessageActionTexts()

    @Test
    fun `test that the title is the number of selected messages when messages are selected`() {
        setAppBar(selectedCount = 3)

        composeRule.onNodeWithText("3").assertExists()
    }

    @Test
    fun `test that the title asks to select messages when no message is selected`() {
        setAppBar(selectedCount = 0)

        composeRule.onNodeWithText(texts.selectMessagesTitle).assertExists()
    }

    @Test
    fun `test that onActionClick is called with the action when an action is clicked`() {
        setAppBar(actions = persistentListOf(MessageAction.Copy, MessageAction.Delete))

        composeRule.onNodeWithTag(selectionActionTag(MessageAction.Delete), useUnmergedTree = true)
            .performClick()

        verify(onActionClick).invoke(MessageAction.Delete)
    }

    @Test
    fun `test that the actions that are not available in the toolbar do not show`() {
        setAppBar(
            actions = persistentListOf(
                MessageAction.OpenWith,
                MessageAction.ContactInfo,
                MessageAction.Select,
                MessageAction.AvailableOffline,
                MessageAction.Forward,
            )
        )

        composeRule.onNodeWithTag(selectionActionTag(MessageAction.Forward), useUnmergedTree = true)
            .assertExists()
        listOf(
            MessageAction.OpenWith,
            MessageAction.ContactInfo,
            MessageAction.Select,
            MessageAction.AvailableOffline,
        ).forEach {
            composeRule.onNodeWithTag(selectionActionTag(it), useUnmergedTree = true)
                .assertDoesNotExist()
        }
    }

    @Test
    fun `test that an action shows the caller label when the label is an app module text`() {
        setAppBar(actions = persistentListOf(MessageAction.Retry))

        composeRule.onNodeWithContentDescription(texts.retry).assertExists()
    }

    @Test
    fun `test that an action shows the shared label when the label is a shared text`() {
        setAppBar(actions = persistentListOf(MessageAction.Forward))

        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(sharedR.string.forward_menu_item)
        ).assertExists()
    }

    @Test
    fun `test that onClose is called when close is clicked`() {
        setAppBar()

        composeRule.onNodeWithContentDescription("Navigation Icon", useUnmergedTree = true)
            .performClick()

        verify(onClose).invoke()
    }

    private fun setAppBar(
        selectedCount: Int = 1,
        actions: ImmutableList<MessageAction> = persistentListOf(MessageAction.Copy),
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                ChatRoomSelectionAppBar(
                    selectedCount = selectedCount,
                    actions = actions,
                    texts = texts,
                    onActionClick = onActionClick,
                    onClose = onClose,
                )
            }
        }
    }
}
