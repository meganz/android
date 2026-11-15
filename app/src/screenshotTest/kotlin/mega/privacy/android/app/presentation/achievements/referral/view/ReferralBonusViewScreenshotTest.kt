package mega.privacy.android.app.presentation.achievements.referral.view

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.privacy.android.app.presentation.achievements.referral.model.ReferralBonusesUIState
import mega.privacy.android.domain.entity.achievement.ReferralBonusAchievements
import mega.privacy.android.domain.entity.contacts.ContactData
import mega.privacy.android.domain.entity.contacts.ContactItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Screenshot test for the legacy referral bonuses screen. The rows show a bonus with more than
 * 15 days left (grey), a bonus in its last day (0 days left, red, not expired) and an expired
 * bonus ("Expired", red).
 */
class ReferralBonusViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ReferralBonusList() {
        OriginalTheme(isDark = isSystemInDarkTheme()) {
            ReferralBonusView(
                uiState = ReferralBonusesUIState(
                    awardedInviteAchievements = listOf(
                        referral(email = "alice@example.com", expirationInDays = 30L, isExpired = false),
                        referral(email = "carol@example.com", expirationInDays = 0L, isExpired = false),
                        referral(email = "bob@example.com", expirationInDays = -2L, isExpired = true),
                    )
                ),
            )
        }
    }

    private fun referral(
        email: String,
        expirationInDays: Long,
        isExpired: Boolean,
    ) = ReferralBonusAchievements(
        contact = ContactItem(
            handle = email.hashCode().toLong(),
            email = email,
            contactData = ContactData(
                fullName = email.substringBefore('@').replaceFirstChar { it.uppercase() },
                alias = null,
                avatarUri = null,
                userVisibility = UserVisibility.Visible,
            ),
            defaultAvatarColor = "#4285F4",
            visibility = UserVisibility.Visible,
            timestamp = 1231231,
            areCredentialsVerified = true,
            status = UserChatStatus.Online,
            lastSeen = null,
            chatroomId = null,
        ),
        expirationInDays = expirationInDays,
        isExpired = isExpired,
        awardId = email.hashCode(),
        expirationTimestampInSeconds = REFERENCE_TIME_IN_SECONDS + expirationInDays * SECONDS_PER_DAY,
        rewardedStorageInBytes = 51283102,
        rewardedTransferInBytes = 12381273,
        referredEmails = listOf(email),
    )

    private companion object {
        const val REFERENCE_TIME_IN_SECONDS = 1_800_000_000L
        const val SECONDS_PER_DAY = 86_400L
    }
}
