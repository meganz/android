package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.invalid.UnrecognizableInvalidMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InvalidMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setRow(reason: InvalidMessageReason) {
        composeRule.setContent {
            InvalidMessageRow(
                item = ChatMessageItem.InvalidMessageItem(
                    message = UnrecognizableInvalidMessage(
                        chatId = 1L,
                        msgId = 2L,
                        time = 0L,
                        isDeletable = false,
                        isEditable = false,
                        isMine = false,
                        userHandle = 3L,
                        reactions = emptyList(),
                        status = ChatMessageStatus.SEEN,
                        content = null,
                    ),
                    reactions = persistentListOf(),
                    reason = reason,
                ),
                isSelectMode = false,
                isSelected = false,
                senderAvatar = null,
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = {},
                    onSelectionChanged = { _, _ -> },
                    onForwardClick = {},
                    onNotSentClick = {},
                    onReactionClick = { _, _ -> },
                    onReactionLongClick = { _, _ -> },
                    onMoreReactionsClick = {},
                ),
            )
        }
    }

    @Test
    fun `test that the row shows the invalid signature text when the signature is invalid`() {
        setRow(InvalidMessageReason.SignatureInvalid)

        composeRule.onNodeWithText(sharedR.string.error_message_invalid_signature)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the invalid format text when the format is invalid`() {
        setRow(InvalidMessageReason.FormatInvalid)

        composeRule.onNodeWithText(sharedR.string.error_message_invalid_format)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the invalid metadata text when the metadata is invalid`() {
        setRow(InvalidMessageReason.MetaInvalid)

        composeRule.onNodeWithText(sharedR.string.error_meta_message_invalid)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the unrecognisable text when the message is not recognised`() {
        setRow(InvalidMessageReason.Unrecognised)

        composeRule.onNodeWithText(sharedR.string.error_message_unrecognizable)
            .assertIsDisplayed()
    }
}
