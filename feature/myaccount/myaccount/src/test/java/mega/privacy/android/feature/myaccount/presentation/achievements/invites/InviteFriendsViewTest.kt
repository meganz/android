package mega.privacy.android.feature.myaccount.presentation.achievements.invites

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.model.InviteFriendsUIState
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteConfirmationDialog
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsView
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.DESCRIPTION
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.DIALOG_CONTAINER
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.FOOTER
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.HOW_IT_WORKS_DESCRIPTION
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.HOW_IT_WORKS_TITLE
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.IMAGE_MAIN
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.INVITE_CONTACTS_BUTTON
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.view.InviteFriendsViewTestTags.TOOLBAR
import mega.privacy.android.feature.myaccount.presentation.achievements.util.toUnitString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1280dp-xhdpi")
class InviteFriendsViewTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val oneHundredMbInBytes = 104857600L

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun setInviteFriendsView(
        durationInDays: Int = 365,
        sentInvitesCount: Int? = null,
        onInviteClick: () -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            AndroidTheme(isDark = false) {
                InviteFriendsView(
                    uiState = InviteFriendsUIState(oneHundredMbInBytes, durationInDays),
                    sentInvitesCount = sentInvitesCount,
                    onInviteClick = onInviteClick,
                    onConfirmationDismiss = {},
                    onBack = onBack,
                )
            }
        }
    }

    @Test
    fun `test that toolbar should render with correct title`() {
        setInviteFriendsView()

        composeTestRule.onNodeWithTag(TOOLBAR)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText(context.getString(sharedR.string.title_referral_bonuses))))
    }

    @Test
    fun `test that back arrow click invokes onBack`() {
        var backClicked = false
        setInviteFriendsView(onBack = { backClicked = true })

        composeTestRule.onNodeWithContentDescription(BACK_BUTTON_CONTENT_DESCRIPTION).performClick()

        assertThat(backClicked).isTrue()
    }

    @Test
    fun `test that invite friends view should render correctly on first load`() {
        val durationInDays = 365
        val formattedSize = oneHundredMbInBytes.toUnitString(context)
        val expectedDescription =
            context.getString(
                sharedR.string.figures_storage_referrals_achievements_text,
                formattedSize,
                durationInDays
            )

        setInviteFriendsView(durationInDays = durationInDays)

        composeTestRule.onNodeWithTag(IMAGE_MAIN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DESCRIPTION)
            .assertIsDisplayed()
            .assert(hasText(expectedDescription))
        composeTestRule.onNodeWithTag(INVITE_CONTACTS_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HOW_IT_WORKS_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HOW_IT_WORKS_DESCRIPTION).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FOOTER).assertIsDisplayed()
    }

    @Test
    fun `test that invite friends view should render correctly on first load when valid duration is permanent`() {
        val durationInDays = 0
        val formattedSize = oneHundredMbInBytes.toUnitString(context)
        val expectedDescription =
            context.getString(
                sharedR.string.figures_storage_referrals_achievements_text_permanent,
                formattedSize
            )

        setInviteFriendsView(durationInDays = durationInDays)

        composeTestRule.onNodeWithTag(IMAGE_MAIN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DESCRIPTION)
            .assertIsDisplayed()
            .assert(hasText(expectedDescription))
        composeTestRule.onNodeWithTag(INVITE_CONTACTS_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HOW_IT_WORKS_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HOW_IT_WORKS_DESCRIPTION).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FOOTER).assertIsDisplayed()
    }

    @Test
    fun `test that invite contacts button click invokes onInviteClick`() {
        var clicked = false
        setInviteFriendsView(onInviteClick = { clicked = true })

        composeTestRule.onNodeWithTag(INVITE_CONTACTS_BUTTON).performClick()

        assertThat(clicked).isTrue()
    }

    @Test
    fun `test that confirmation dialog is shown when sent invites count is not null`() {
        setInviteFriendsView(sentInvitesCount = 1)

        composeTestRule.onNodeWithTag(DIALOG_CONTAINER).assertIsDisplayed()
    }

    @Test
    fun `test that invite confirmation dialog should render with correct view`() {
        val description = sharedR.string.invite_sent_text
        composeTestRule.setContent {
            AndroidTheme(isDark = false) {
                InviteConfirmationDialog(
                    isDialogVisible = true,
                    description = description,
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText(context.getString(sharedR.string.subtitle_confirmation_invite_friends))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(description)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_close))
            .assertIsDisplayed()
    }

    @Test
    fun `test that invite confirmation dialog close button invokes onDismiss`() {
        var dismissed = false
        composeTestRule.setContent {
            AndroidTheme(isDark = false) {
                InviteConfirmationDialog(
                    isDialogVisible = true,
                    description = sharedR.string.invite_sent_text,
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_close))
            .performClick()

        assertThat(dismissed).isTrue()
    }

    companion object {
        private const val BACK_BUTTON_CONTENT_DESCRIPTION = "Navigation Icon"
    }
}
