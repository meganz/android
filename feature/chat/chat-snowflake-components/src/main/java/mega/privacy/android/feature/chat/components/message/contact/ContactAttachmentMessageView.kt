package mega.privacy.android.feature.chat.components.message.contact

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.contact.component.ContactStatusDot
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.icon.pack.IconPack

/**
 * Chat message for a contact attachment: the avatar, the name and the email of the contact.
 *
 * @param isMine True when the message was sent by the current user.
 * @param userName Name of the contact.
 * @param email Email of the contact.
 * @param status Status of the contact. [ContactItemStatus.Unknown] shows no status.
 * @param avatar Avatar of the contact. It must be 40 dp.
 * @param modifier [Modifier]
 * @param isVerified True when the credentials of the contact are verified. A verified badge then
 * shows in place of the status.
 * @param verifiedContentDescription Content description of the verified badge, or null to not
 * announce it.
 */
@Composable
fun ContactAttachmentMessageView(
    isMine: Boolean,
    userName: String,
    email: String,
    status: ContactItemStatus,
    avatar: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    isVerified: Boolean = false,
    verifiedContentDescription: String? = null,
) {
    ChatBubble(isMine = isMine, modifier = modifier) {
        ContactMessageContentView(
            userName = userName,
            email = email,
            status = status,
            avatar = avatar,
            isVerified = isVerified,
            verifiedContentDescription = verifiedContentDescription,
        )
    }
}

/**
 * Content of a contact message: the avatar, the name and the email of the contact.
 *
 * The text uses the current content colour, so that the content can show in a [ChatBubble] or
 * in the sub content of a [ChatBubble], for example in a contact link preview.
 *
 * @param userName Name of the contact.
 * @param email Email of the contact.
 * @param status Status of the contact. [ContactItemStatus.Unknown] shows no status.
 * @param avatar Avatar of the contact. It must be 40 dp.
 * @param modifier [Modifier]
 * @param isVerified True when the credentials of the contact are verified. A verified badge then
 * shows in place of the status.
 * @param verifiedContentDescription Content description of the verified badge, or null to not
 * announce it.
 */
@Composable
fun ContactMessageContentView(
    userName: String,
    email: String,
    status: ContactItemStatus,
    avatar: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    isVerified: Boolean = false,
    verifiedContentDescription: String? = null,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        ContactAvatar(
            status = status,
            avatar = avatar,
            isVerified = isVerified,
            verifiedContentDescription = verifiedContentDescription,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = userName,
                style = AppTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(CONTACT_MESSAGE_CONTENT_VIEW_USER_NAME_TAG),
            )
            Text(
                text = email,
                style = AppTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(CONTACT_MESSAGE_CONTENT_VIEW_EMAIL_TAG),
            )
        }
    }
}

@Composable
private fun ContactAvatar(
    status: ContactItemStatus,
    avatar: @Composable BoxScope.() -> Unit,
    isVerified: Boolean,
    verifiedContentDescription: String?,
) {
    Box {
        Box(
            modifier = Modifier
                .padding(top = if (isVerified) 5.dp else 0.dp, end = if (isVerified) 5.dp else 0.dp)
                .size(40.dp),
        ) {
            avatar()
            if (!isVerified && status != ContactItemStatus.Unknown) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag(CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG),
                ) {
                    ContactStatusDot(status = status)
                }
            }
        }
        if (isVerified) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .border(1.dp, DSTokens.colors.background.pageBackground, CircleShape)
                    .background(color = DSTokens.colors.indicator.blue, shape = CircleShape)
                    .testTag(CONTACT_MESSAGE_CONTENT_VIEW_VERIFIED_TAG),
                contentAlignment = Alignment.Center,
            ) {
                MegaIcon(
                    imageVector = IconPack.Small.Thin.Outline.Check,
                    tint = IconColor.OnColor,
                    contentDescription = verifiedContentDescription,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@CombinedThemePreviews
@Composable
private fun ContactAttachmentMessageViewPreview(
    @PreviewParameter(BooleanProvider::class) isVerified: Boolean,
) {
    AndroidThemeForPreviews {
        ContactAttachmentMessageView(
            isMine = isVerified,
            userName = "User Name",
            email = "user@mega.co.nz",
            status = ContactItemStatus.Online,
            avatar = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(color = DSTokens.colors.background.inverse, shape = CircleShape),
                )
            },
            isVerified = isVerified,
        )
    }
}

/**
 * Test tag for the contact name in a contact message.
 */
const val CONTACT_MESSAGE_CONTENT_VIEW_USER_NAME_TAG = "chat_contact_message_content_view:user_name"

/**
 * Test tag for the contact email in a contact message.
 */
const val CONTACT_MESSAGE_CONTENT_VIEW_EMAIL_TAG = "chat_contact_message_content_view:email"

/**
 * Test tag for the contact status in a contact message.
 */
const val CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG = "chat_contact_message_content_view:status"

/**
 * Test tag for the verified badge in a contact message.
 */
const val CONTACT_MESSAGE_CONTENT_VIEW_VERIFIED_TAG = "chat_contact_message_content_view:verified"
