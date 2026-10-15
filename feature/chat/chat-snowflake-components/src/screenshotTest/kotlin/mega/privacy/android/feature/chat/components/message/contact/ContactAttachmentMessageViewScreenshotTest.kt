package mega.privacy.android.feature.chat.components.message.contact

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * Screenshot tests for [ContactAttachmentMessageView], covering own and other messages with the
 * contact status and with the verified badge.
 */
class ContactAttachmentMessageViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageViewMine() {
        ContactMessage(isMine = true, isVerified = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageViewOther() {
        ContactMessage(isMine = false, isVerified = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageViewVerifiedMine() {
        ContactMessage(isMine = true, isVerified = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageViewVerifiedOther() {
        ContactMessage(isMine = false, isVerified = true)
    }

    @Composable
    private fun ContactMessage(isMine: Boolean, isVerified: Boolean) {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.padding(12.dp)) {
                ContactAttachmentMessageView(
                    isMine = isMine,
                    userName = "John Doe",
                    email = "john.doe@mega.co.nz",
                    status = ContactItemStatus.Online,
                    avatar = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    color = DSTokens.colors.background.inverse,
                                    shape = CircleShape,
                                ),
                        )
                    },
                    isVerified = isVerified,
                )
            }
        }
    }
}
