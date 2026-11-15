package mega.privacy.android.app.presentation.achievements.referral

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidTest
import mega.privacy.android.app.R
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.hasTextColor
import mega.privacy.android.app.presentation.achievements.referral.model.ReferralBonusesUIState
import mega.privacy.android.app.presentation.achievements.referral.view.ReferralBonusView
import mega.privacy.android.app.presentation.achievements.referral.view.TestTags
import mega.privacy.android.app.utils.Util
import mega.privacy.android.domain.entity.achievement.ReferralBonusAchievements
import mega.privacy.android.domain.entity.contacts.ContactData
import mega.privacy.android.domain.entity.contacts.ContactItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.shared.original.core.ui.theme.grey_500
import mega.privacy.android.shared.original.core.ui.theme.red_800
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.time.Duration.Companion.days

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ReferralBonusViewTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val oneHundredMbInBytes = 104857600L
    private val name = "Qwerty Uiop"
    private val email = "qwerty@uiop.com"
    private val expirationInDays = Random.nextInt(from = 1, until = 200).toLong()

    @Test
    fun `test that toolbar should render with correct title`() {
        val achievements = listOf(createReferralBonusAchievements("Qwerty Uiop", null))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        composeTestRule.onNodeWithTag(TestTags.TOOLBAR)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText(fromId(R.string.title_referral_bonuses))))
    }

    @Test
    fun `test that on first load should render with correct state`() {
        val achievements = listOf(createReferralBonusAchievements("Qwerty Uiop", "Avatar URI"))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        achievements.forEachIndexed { index, _ ->
            composeTestRule.onNodeWithTag(TestTags.AVATAR_IMAGE + index).assertIsDisplayed()
            composeTestRule.onNodeWithTag(TestTags.TEXT_AVATAR + index).assertDoesNotExist()
            composeTestRule.onNodeWithTag(TestTags.TITLE + index).assertWithText(name)
            composeTestRule.onNodeWithTag(TestTags.STORAGE + index)
                .assertWithText(
                    Util.getSizeString(
                        oneHundredMbInBytes,
                        ApplicationProvider.getApplicationContext()
                    )
                )
            composeTestRule.onNodeWithTag(TestTags.TRANSFER + index)
                .assertWithText(
                    Util.getSizeString(
                        oneHundredMbInBytes,
                        ApplicationProvider.getApplicationContext()
                    )
                )
            val expectedText = context.getString(R.string.general_num_days_left, expirationInDays)
            composeTestRule.onNodeWithTag(TestTags.DAYS_LEFT + index)
                .assertWithText(expectedText)
        }
    }

    @Test
    fun `test that text avatar should be visible when avatar uri is null`() {
        val achievements = listOf(createReferralBonusAchievements("Qwerty Uiop", null))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        achievements.forEachIndexed { index, _ ->
            composeTestRule.onNodeWithTag(TestTags.TEXT_AVATAR + index).assertIsDisplayed()
            composeTestRule.onNodeWithTag(TestTags.AVATAR_IMAGE + index).assertDoesNotExist()
        }
    }

    @Test
    fun `test that title should be replaced with email when referred name is null`() {
        val achievements = listOf(createReferralBonusAchievements(null, null))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        achievements.forEachIndexed { index, _ ->
            composeTestRule.onNodeWithTag(TestTags.TITLE + index).assertWithText(email)
        }
    }

    @Test
    fun `test that days left text shows Expired when isExpired is true`() {
        val achievements = listOf(
            createReferralBonusAchievements(name, null, expirationInDays = -3L, isExpired = true),
            createReferralBonusAchievements(name, null, expirationInDays = 0L, isExpired = true),
        )

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        achievements.forEachIndexed { index, _ ->
            composeTestRule.onNodeWithTag(TestTags.DAYS_LEFT + index)
                .assertWithText(fromId(R.string.expired_label))
        }
    }

    @Test
    fun `test that days left text shows the number of days when isExpired is false`() {
        val daysLeft = 30L
        val achievements =
            listOf(createReferralBonusAchievements(name, null, expirationInDays = daysLeft))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        composeTestRule.onNodeWithTag(TestTags.DAYS_LEFT + 0)
            .assertWithText(fromId(R.string.general_num_days_left, daysLeft))
    }

    @Test
    fun `test that days left text shows 0 days left when isExpired is false and expirationInDays is 0`() {
        val achievements = listOf(
            createReferralBonusAchievements(name, null, expirationInDays = 0L, isExpired = false)
        )

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        composeTestRule.onNodeWithTag(TestTags.DAYS_LEFT + 0)
            .assertWithText(fromId(R.string.general_num_days_left, 0L))
    }

    @Test
    fun `test that days left text is red when 15 days or less are left`() {
        val achievements =
            listOf(createReferralBonusAchievements(name, null, expirationInDays = 15L))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        composeTestRule.onNodeWithTag(TestTags.DAYS_LEFT + 0).assert(hasTextColor(red_800))
    }

    @Test
    fun `test that days left text is grey when more than 15 days are left`() {
        val achievements =
            listOf(createReferralBonusAchievements(name, null, expirationInDays = 16L))

        composeTestRule.setContent {
            ReferralBonusView(uiState = ReferralBonusesUIState(awardedInviteAchievements = achievements))
        }

        composeTestRule.onNodeWithTag(TestTags.DAYS_LEFT + 0).assert(hasTextColor(grey_500))
    }

    private fun createReferralBonusAchievements(
        name: String?,
        avatar: String?,
        expirationInDays: Long = this.expirationInDays,
        isExpired: Boolean = false,
    ): ReferralBonusAchievements {
        return ReferralBonusAchievements(
            contact = ContactItem(
                handle = 1L,
                email = email,
                contactData = ContactData(
                    fullName = name, alias = "KG", avatarUri = avatar,
                    userVisibility = UserVisibility.Unknown,
                ),
                defaultAvatarColor = null,
                visibility = UserVisibility.Visible,
                timestamp = 0,
                areCredentialsVerified = true,
                status = UserChatStatus.Online,
                chatroomId = null,
            ),
            expirationInDays = expirationInDays,
            isExpired = isExpired,
            awardId = 1,
            expirationTimestampInSeconds = System.currentTimeMillis() / 1000 +
                    expirationInDays.days.inWholeSeconds,
            rewardedStorageInBytes = oneHundredMbInBytes,
            rewardedTransferInBytes = oneHundredMbInBytes,
            referredEmails = listOf(email)
        )
    }

    private fun SemanticsNodeInteraction.assertWithText(text: String) {
        this.assertIsDisplayed().assert(hasText(text))
    }
}