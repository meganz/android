package mega.privacy.android.app

import android.os.SystemClock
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
 * Full-app instrumented journey for the remaining account Menu rows on a cold start with no
 * connection: Storage, Contacts, Achievements and Device centre.
 *
 * Enabling a row is not enough on its own, because Storage, Contacts and Achievements open
 * legacy activities that return early from `onCreate` when the root node is missing and start a
 * session refresh that cannot complete without a connection. The journey therefore asserts which
 * activity is on screen, because the failure is not a crash or an error message but
 * `MegaActivityInternal`, the activity alias that `refreshSession` starts.
 *
 * The device must be attached over USB; airplane mode drops a wireless adb connection.
 */
@HiltAndroidTest
class OfflineAccountMenuRowsTest : BottomNavigationTestBase() {

    @Inject
    lateinit var updatePersistedFeatureFlagsUseCase: UpdatePersistedFeatureFlagsUseCase

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = true)
        // `OfflineModeMenusPhase1` keeps the rows enabled without a connection.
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
    fun storageOpensWithoutAConnection() {
        openRowFromMenu(sharedR.string.account_cancel_account_screen_plan_storage, "storage")

        assertTopActivity(MY_ACCOUNT_ACTIVITY)
    }

    @Test
    fun contactsOpensWithoutAConnection() {
        openRowFromMenu(sharedR.string.general_section_contacts, "contacts")

        assertTopActivity(CONTACTS_ACTIVITY)
    }

    @Test
    fun achievementsOpensWithoutAConnection() {
        openRowFromMenu(sharedR.string.general_section_achievements, "achievements")

        assertTopActivity(ACHIEVEMENTS_ACTIVITY)
    }

    @Test
    fun deviceCentreOpensWithoutAConnection() {
        openRowFromMenu(sharedR.string.general_section_device_centre, "device-centre")

        // Device centre is a Compose destination, so it renders inside the activity the journey
        // started in. The journey asserts the screen and not the activity, because the top
        // activity stays the same.
        awaitObject(
            By.res(DEVICE_CENTRE_NO_NETWORK_STATE_TAG),
            LOAD_TIMEOUT,
            "device-centre-no-network-state",
        )
    }

    /**
     * Opens the Menu, asserts the row is usable without a connection and taps it.
     */
    private fun openRowFromMenu(labelRes: Int, name: String) {
        launchApp()

        // The start destination is whichever navigation bar item the account has, so the journey
        // waits for the bar itself rather than for one section of it.
        awaitObject(By.res(NAVIGATION_BAR_TAG), LAUNCH_TIMEOUT, "navigation-bar")

        openMenu()
        val rowSelector = menuAccountRow(targetContext.getString(labelRes))
        scrollMenuPast(rowSelector, "$name-menu-row")

        val row = awaitObject(rowSelector, LOAD_TIMEOUT, "$name-menu-row")
        // A usable row is matched by its click state, not by `isEnabled`. The row renders its
        // disabled state as a text and icon colour and by leaving the click modifier off, so the
        // accessibility node reports that it is enabled in both states.
        assertThat(row.isClickable).isTrue()

        row.click()
    }

    private fun assertTopActivity(expected: String) {
        assertThat(awaitTopActivity(expected)).contains("$expected ")
    }

    /**
     * Polls the resumed activity until it is [expected], so the assertion does not race the
     * activity start, and returns the last line it read when [expected] does not appear. The
     * name is matched with its trailing space, because `MegaActivity` is a prefix of
     * `MegaActivityInternal`, the activity alias that `refreshSession` starts and that this
     * journey guards against.
     */
    private fun awaitTopActivity(expected: String): String {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        var current = ""
        while (SystemClock.uptimeMillis() < deadline) {
            current = device.executeShellCommand("dumpsys activity activities")
                .lineSequence()
                .firstOrNull { it.contains("topResumedActivity") }
                ?.trim()
                .orEmpty()
            if (current.contains("$expected ")) return current
            SystemClock.sleep(ACTIVITY_POLL_MS)
        }
        return current
    }

    /**
     * Scrolls the Menu until the row that matches [selector] is fully above the navigation bar.
     * If a row is only half rendered under the bar, the tap lands on the bar and not on the row.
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
        const val ACTIVITY_POLL_MS = 250L

        const val MY_ACCOUNT_ACTIVITY = "mega.privacy.android.app/.myAccount.MyAccountActivity"
        const val CONTACTS_ACTIVITY = "mega.privacy.android.app/.contacts.ContactsActivity"
        const val ACHIEVEMENTS_ACTIVITY =
            "mega.privacy.android.app/.presentation.achievements.AchievementsFeatureActivity"

        /** Test tag of the no-connection state of the Device centre screen. */
        const val DEVICE_CENTRE_NO_NETWORK_STATE_TAG = "device_center_content:no_network_state"
    }
}
