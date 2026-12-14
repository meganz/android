package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.contacts.UserChatStatus

/**
 * Screenshots for [EditProfileHeader] when it is fully expanded, fully expanded with a name that
 * needs two lines, and fully collapsed.
 *
 * The avatar image is not covered, because a preview cannot load an image file. The headers show
 * only the avatar color, as when the user has no avatar image.
 */
class EditProfileHeaderScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfileHeaderExpanded() {
        AndroidThemeForPreviews {
            EditProfileHeader(
                avatarFile = null,
                avatarFileLastModified = 0L,
                avatarColor = Color(0xFF2E7D32),
                name = "Alice Anderson",
                email = "alice@example.com",
                userChatStatus = UserChatStatus.Online,
                collapsedFraction = 0f,
                onNavigateBack = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfileHeaderExpandedLongName() {
        AndroidThemeForPreviews {
            EditProfileHeader(
                avatarFile = null,
                avatarFileLastModified = 0L,
                avatarColor = Color(0xFF1565C0),
                name = "Bob Brown with a very long name that needs more than one line to show",
                email = "bob.brown.with.a.long.email@example.com",
                userChatStatus = UserChatStatus.Away,
                collapsedFraction = 0f,
                onNavigateBack = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfileHeaderCollapsed() {
        AndroidThemeForPreviews {
            EditProfileHeader(
                avatarFile = null,
                avatarFileLastModified = 0L,
                avatarColor = Color(0xFF2E7D32),
                name = "Alice Anderson",
                email = "alice@example.com",
                userChatStatus = UserChatStatus.Online,
                collapsedFraction = 1f,
                onNavigateBack = {},
            )
        }
    }
}
