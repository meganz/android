package mega.privacy.android.app

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.UpdatePersistedFeatureFlagsUseCase
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Test
import javax.inject.Inject

/**
 * Full-app instrumented journey for AND-25723 — Settings on a cold start with no connection.
 *
 * Before this branch the Settings row of the Menu was disabled, and starting the activity in that
 * state did nothing visible: `SettingsActivity` returned out of `onCreate` because the root node
 * was missing, and the session refresh it asked for cannot complete without a connection, so the
 * user was left on the screen they came from.
 *
 * What Settings shows is read from the local preferences, so it does not need the root node.
 *
 * The device must be attached over USB; airplane mode drops a wireless adb connection.
 */
@HiltAndroidTest
class SettingsOfflineColdStartTest : BottomNavigationTestBase() {

    @Inject
    lateinit var updatePersistedFeatureFlagsUseCase: UpdatePersistedFeatureFlagsUseCase

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = true)
        // The Settings row is kept enabled without a connection by its own flag.
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = true)
        runBlocking {
            setCustomiseNavigationTooltipShownUseCase()
            // A real user has run the app online at least once, which persists the flag snapshot.
            // Persist it here too, because a remote flag cannot be resolved without a connection
            // and is served from the persisted snapshot instead.
            updatePersistedFeatureFlagsUseCase()
        }

        // Without a connection the SDK never completes fetch nodes, so it holds no root node.
        fakeMegaApi.stub(MegaApiGateway::getRootNode) { null }

        setAirplaneMode(true)
    }

    @After
    fun restoreConnectivity() {
        setAirplaneMode(false)
    }

    @Test
    fun settingsOpensFromAColdStartWithoutAConnection() {
        launchApp()

        // The start destination is whichever navigation bar item the account has, so the journey
        // waits for the bar itself rather than for one section of it.
        awaitObject(By.res(NAVIGATION_BAR_TAG), LAUNCH_TIMEOUT, "navigation-bar")

        openMenu()
        val settingsRow = menuAccountRow(targetContext.getString(sharedR.string.general_settings))
        scrollMenuPast(settingsRow, "settings-menu-row")

        // The row stays enabled without a connection, because it declares the Offline Mode Menus
        // flag.
        val row = awaitObject(settingsRow, LOAD_TIMEOUT, "settings-menu-row")
        assertThat(row.isEnabled).isTrue()
        assertThat(row.isClickable).isTrue()

        // Settings renders instead of asking for a session refresh that cannot complete.
        clickAndAwait(settingsRow, By.res(SETTINGS_TOOLBAR_ID), "settings-menu-row")
    }

    /**
     * Scrolls the Menu until [selector] is fully above the navigation bar. A row that is only
     * half rendered under the bar takes a tap on the bar instead of on itself.
     */
    private fun scrollMenuPast(selector: BySelector, name: String) {
        val barTop = navigationBarBounds().top
        repeat(ROW_SCROLL_ATTEMPTS) {
            scrollMenuUntil(selector, name)
            val row = device.findObject(selector) ?: return@repeat
            if (row.visibleBounds.bottom <= barTop) return
            device.findObject(By.scrollable(true))?.scroll(Direction.DOWN, ROW_SCROLL_PERCENT)
            device.waitForIdle()
        }
        awaitObject(selector, LOAD_TIMEOUT, name)
    }

    private companion object {
        const val ROW_SCROLL_ATTEMPTS = 5
        const val ROW_SCROLL_PERCENT = 0.2f

        /** The toolbar of the legacy Settings screen, which is an XML view, not a Compose tag. */
        const val SETTINGS_TOOLBAR_ID = "mega.privacy.android.app:id/settings_toolbar"
    }
}
