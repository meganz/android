package mega.privacy.android.feature.myaccount.presentation.achievements.view

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.palm.composestateevents.consumed
import mega.privacy.android.feature.myaccount.presentation.achievements.model.AchievementsUIState
import mega.privacy.android.navigation.contract.state.LocalTopLevelNavKeyClass
import mega.privacy.android.navigation.destination.AchievementNavKey
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.reflect.KClass

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1280dp-xhdpi")
class AchievementsOverviewViewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that no back button is shown when achievements is the navigation bar destination`() {
        setupComposeContent(topLevelNavKeyClass = AchievementNavKey::class)

        composeTestRule.onNodeWithContentDescription(BACK_BUTTON_CONTENT_DESCRIPTION)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a back button is shown when hosted outside the main navigation display`() {
        setupComposeContent(topLevelNavKeyClass = null)

        composeTestRule.onNodeWithContentDescription(BACK_BUTTON_CONTENT_DESCRIPTION)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a back button is shown when pushed on another navigation bar section`() {
        setupComposeContent(topLevelNavKeyClass = OtherSectionNavKey::class)

        composeTestRule.onNodeWithContentDescription(BACK_BUTTON_CONTENT_DESCRIPTION)
            .assertIsDisplayed()
    }

    private fun setupComposeContent(topLevelNavKeyClass: KClass<out NavKey>?) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalTopLevelNavKeyClass provides topLevelNavKeyClass) {
                OriginalTheme(isDark = false) {
                    AchievementsOverviewView(uiState = uiState)
                }
            }
        }
    }

    private val uiState = AchievementsUIState(
        achievementsOverview = null,
        errorMessage = consumed(),
        currentStorage = null,
        hasReferrals = false,
        areAllRewardsExpired = false,
        referralsStorage = null,
        referralsAwardStorage = 0,
        installAppStorage = null,
        installAppAwardDaysLeft = null,
        installAppAwardStorage = 0,
        hasRegistrationAward = false,
        registrationAwardDaysLeft = null,
        registrationAwardStorage = 0,
        installDesktopStorage = null,
        installDesktopAwardDaysLeft = null,
        installDesktopAwardStorage = 0,
        hasMegaVPNTrial = false,
        hasMegaPassTrial = false,
        megaPassTrialStorage = null,
        megaPassTrialAwardStorage = 0,
        megaVPNTrialStorage = null,
        megaVPNTrialAwardStorage = 0,
        referralsDurationInDays = 0,
        installAppDurationInDays = 0,
        installDesktopDurationInDays = 0,
        megaPassTrialDurationInDays = 0,
        megaVPNTrialDurationInDays = 0,
        megaVPNTrialAwardDaysLeft = null,
        megaPassTrialAwardDaysLeft = null,
    )

    private data object OtherSectionNavKey : NavKey

    private companion object {
        const val BACK_BUTTON_CONTENT_DESCRIPTION = "Back button"
    }
}
