package mega.privacy.android.app

import androidx.test.uiautomator.By
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Test

/**
 * Full-app instrumented test — without a connection, the app shows only sections that work
 * offline: if the connection drops while a section that does not work offline is on the Menu
 * stack, the Menu stack goes back to the Menu.
 *
 * Connectivity is the one piece of state this harness cannot fake, so the test switches the device
 * into airplane mode and restores it in [restoreConnectivity]. The device must therefore be
 * attached over USB, because airplane mode drops a wireless adb connection.
 */
@HiltAndroidTest
class OfflineNavigationFallbackTest : BottomNavigationTestBase() {

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.CustomisableBottomNavigation, enabled = true)
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = false)
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = false)
        runBlocking {
            setCustomiseNavigationTooltipShownUseCase()
            // Media is not in the bar, so the Menu shows a Media row that pushes Media on the
            // Menu stack.
            setNavigationItemsPreferenceUseCase(
                NavigationItemsPreference(orderedVisibleItemIds = listOf(HOME_ID, OFFLINE_ID))
            )
        }
    }

    @After
    fun restoreConnectivity() {
        setAirplaneMode(false)
    }

    @Test
    fun aSectionOpenedFromTheMenuGoesBackToTheMenuWhenTheConnectionDrops() {
        launchApp()

        openMenu()
        scrollMenuUntil(By.text(mediaLabel), "media-row")
        clickAndAwait(By.text(mediaLabel), backArrow, "media-row")
        Thread.sleep(HOLD_MS)

        // Media does not work offline, so the Menu stack goes back to the Menu, which does.
        setAirplaneMode(true)
        awaitGone(backArrow, "media-back-arrow")
        awaitObject(By.res(MENU_TOOLBAR_TAG), LOAD_TIMEOUT, "menu-toolbar")
        awaitObject(
            By.res(MENU_NAV_ITEM_TAG).selected(true),
            LOAD_TIMEOUT,
            "menu-nav-item-selected",
        )
        Thread.sleep(FINAL_HOLD_MS)
    }

    private val mediaLabel
        get() = targetContext.getString(sharedR.string.media_feature_title)

    private companion object {
        /**
         * The time in milliseconds that the test waits on a state, so that a viewer of the
         * recording can read the screen.
         */
        const val HOLD_MS = 2_000L
        const val FINAL_HOLD_MS = 2_000L
    }
}
