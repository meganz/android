package mega.privacy.android.app

import androidx.test.uiautomator.By
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import org.junit.Test

/**
 * Journey 4 — Home is always the start screen: with a saved navigation preference that puts Chat
 * first and does not contain Home, a fresh launch lands on Home, and the bar shows Home first
 * followed by the saved items.
 *
 * The preference is seeded through [setNavigationItemsPreferenceUseCase] rather than the UI so
 * this journey only measures the launch behaviour; the UI path that produces a preference is
 * covered end to end by [CustomiseNavigationJourneyTest].
 */
@HiltAndroidTest
class CustomiseNavigationStartScreenTest : BottomNavigationTestBase() {

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.CustomisableBottomNavigation, enabled = true)
        runBlocking {
            setCustomiseNavigationTooltipShownUseCase()
            setNavigationItemsPreferenceUseCase(
                NavigationItemsPreference(listOf(CHAT_ID, DRIVE_ID)),
            )
        }
    }

    @Test
    fun landingScreenIsHomeWhenChatIsSavedFirst() {
        launchApp()

        awaitObject(
            By.res(HOME_NAV_ITEM_TAG).selected(true),
            LAUNCH_TIMEOUT,
            "home-nav-item-selected",
        )
        assertBarOrder(
            HOME_NAV_ITEM_TAG,
            CHAT_NAV_ITEM_TAG,
            DRIVE_NAV_ITEM_TAG,
            MENU_NAV_ITEM_TAG,
        )
    }
}
