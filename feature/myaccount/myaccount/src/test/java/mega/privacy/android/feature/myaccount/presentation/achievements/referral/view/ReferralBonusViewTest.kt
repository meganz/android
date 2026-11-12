package mega.privacy.android.feature.myaccount.presentation.achievements.referral.view

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.components.MegaText
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.hasTextColor
import mega.privacy.android.domain.entity.achievement.ReferralBonusAchievements
import mega.privacy.android.domain.entity.contacts.ContactData
import mega.privacy.android.domain.entity.contacts.ContactItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.feature.myaccount.presentation.achievements.referral.model.ReferralBonusesUIState
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1280dp-xhdpi")
class ReferralBonusViewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that the toolbar shows the referral bonuses title when the screen is shown`() {
        setupComposeContent(listOf(referral(name = NAME)))

        composeTestRule.onNodeWithTag(ReferralBonusViewTestTags.TOOLBAR)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText(fromId(sharedR.string.title_referral_bonuses))))
    }

    @Test
    fun `test that each row shows the name storage transfer and days left when the referral is valid`() {
        setupComposeContent(
            listOf(
                referral(name = NAME, storageInBytes = STORAGE_IN_BYTES, days = 30L),
                referral(name = OTHER_NAME, storageInBytes = OTHER_STORAGE_IN_BYTES, days = 5L),
            )
        )

        assertRow(index = 0, name = NAME, bytes = STORAGE_IN_BYTES, days = 30L)
        assertRow(index = 1, name = OTHER_NAME, bytes = OTHER_STORAGE_IN_BYTES, days = 5L)
    }

    @Test
    fun `test that days left text shows Expired when isExpired is true`() {
        setupComposeContent(
            listOf(
                referral(name = NAME, days = 0L, isExpired = true),
                referral(name = OTHER_NAME, days = -3L, isExpired = true),
            )
        )

        listOf(0, 1).forEach { index ->
            composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.DAYS_LEFT}$index")
                .assertIsDisplayed()
                .assert(hasText(fromId(sharedR.string.expired_label)))
        }
    }

    @Test
    fun `test that days left text shows the number of days when isExpired is false`() {
        setupComposeContent(listOf(referral(name = NAME, days = 1L)))

        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.DAYS_LEFT}0")
            .assertIsDisplayed()
            .assert(hasText(fromId(sharedR.string.general_num_days_left, 1L)))
    }

    @Test
    fun `test that days left text shows 0 days when isExpired is false and expirationInDays is 0`() {
        setupComposeContent(listOf(referral(name = NAME, days = 0L, isExpired = false)))

        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.DAYS_LEFT}0")
            .assertIsDisplayed()
            .assert(hasText(fromId(sharedR.string.general_num_days_left, 0L)))
    }

    @Test
    fun `test that days left text uses the error colour when expirationInDays is 15 or less`() {
        setupComposeContent(
            listOf(
                referral(name = NAME, days = 15L),
                referral(name = OTHER_NAME, days = 0L),
            )
        )

        listOf(0, 1).forEach { index ->
            composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.DAYS_LEFT}$index")
                .assert(hasTextColor(textColorOf(ERROR_REFERENCE_TAG)))
        }
    }

    @Test
    fun `test that days left text uses the secondary colour when expirationInDays is greater than 15`() {
        setupComposeContent(listOf(referral(name = NAME, days = 16L)))

        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.DAYS_LEFT}0")
            .assert(hasTextColor(textColorOf(SECONDARY_REFERENCE_TAG)))
    }

    @Test
    fun `test that the title shows the referred email when the contact has no name`() {
        setupComposeContent(listOf(referral(name = null)))

        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.TITLE}0")
            .assertIsDisplayed()
            .assert(hasText(EMAIL))
    }

    @Test
    fun `test that the text avatar is shown when the contact has no photo`() {
        setupComposeContent(listOf(referral(name = NAME, avatarUri = null)))

        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.TEXT_AVATAR}0")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.AVATAR_IMAGE}0")
            .assertDoesNotExist()
    }

    @Test
    fun `test that the photo avatar is shown when the contact has a photo`() {
        setupComposeContent(listOf(referral(name = NAME, avatarUri = "file:///avatar.jpg")))

        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.AVATAR_IMAGE}0")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.TEXT_AVATAR}0")
            .assertDoesNotExist()
    }

    @Test
    fun `test that the back arrow calls onBack when it is tapped`() {
        var backCount = 0
        setupComposeContent(listOf(referral(name = NAME)), onBack = { backCount++ })

        composeTestRule.onNodeWithContentDescription(BACK_BUTTON_CONTENT_DESCRIPTION)
            .performClick()

        assertThat(backCount).isEqualTo(1)
    }

    private fun assertRow(index: Int, name: String, bytes: Long, days: Long) {
        val expectedSize = formatFileSize(bytes, ApplicationProvider.getApplicationContext())
        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.TITLE}$index")
            .assertIsDisplayed()
            .assert(hasText(name))
        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.STORAGE}$index")
            .assertIsDisplayed()
            .assert(hasText(expectedSize))
        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.TRANSFER}$index")
            .assertIsDisplayed()
            .assert(hasText(expectedSize))
        composeTestRule.onNodeWithTag("${ReferralBonusViewTestTags.DAYS_LEFT}$index")
            .assertIsDisplayed()
            .assert(hasText(fromId(sharedR.string.general_num_days_left, days)))
    }

    /**
     * Reads the colour that core-ui resolves for a reference [MegaText], so that the tests do not
     * depend on the design token values.
     */
    private fun textColorOf(tag: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNodeWithTag(tag).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first().layoutInput.style.color
    }

    private fun setupComposeContent(
        referrals: List<ReferralBonusAchievements>,
        onBack: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            AndroidTheme(isDark = false) {
                Box {
                    ReferralBonusView(
                        uiState = ReferralBonusesUIState(awardedInviteAchievements = referrals),
                        onBack = onBack,
                    )
                    MegaText(
                        modifier = Modifier.testTag(ERROR_REFERENCE_TAG),
                        text = "error",
                        textColor = TextColor.Error,
                    )
                    MegaText(
                        modifier = Modifier.testTag(SECONDARY_REFERENCE_TAG),
                        text = "secondary",
                        textColor = TextColor.Secondary,
                    )
                }
            }
        }
    }

    private fun referral(
        name: String?,
        avatarUri: String? = null,
        storageInBytes: Long = STORAGE_IN_BYTES,
        days: Long = 30L,
        isExpired: Boolean = days <= 0,
    ) = ReferralBonusAchievements(
        contact = ContactItem(
            handle = 1L,
            email = EMAIL,
            contactData = ContactData(
                fullName = name,
                alias = null,
                avatarUri = avatarUri,
                userVisibility = UserVisibility.Visible,
            ),
            defaultAvatarColor = "#4285F4",
            visibility = UserVisibility.Visible,
            timestamp = 0,
            areCredentialsVerified = true,
            status = UserChatStatus.Online,
            chatroomId = null,
        ),
        expirationInDays = days,
        isExpired = isExpired,
        awardId = 1,
        expirationTimestampInSeconds = System.currentTimeMillis() / 1000 + days * SECONDS_PER_DAY,
        rewardedStorageInBytes = storageInBytes,
        rewardedTransferInBytes = storageInBytes,
        referredEmails = listOf(EMAIL),
    )

    private companion object {
        const val NAME = "Qwerty Uiop"
        const val OTHER_NAME = "Asdf Ghjk"
        const val EMAIL = "qwerty@uiop.com"
        const val STORAGE_IN_BYTES = 104857600L
        const val OTHER_STORAGE_IN_BYTES = 524288000L
        const val BACK_BUTTON_CONTENT_DESCRIPTION = "Navigation Icon"
        const val SECONDS_PER_DAY = 86_400L
        const val ERROR_REFERENCE_TAG = "reference:error"
        const val SECONDARY_REFERENCE_TAG = "reference:secondary"
    }
}
