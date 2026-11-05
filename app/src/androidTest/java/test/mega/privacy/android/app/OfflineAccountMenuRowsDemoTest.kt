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
 * One continuous journey over the account Menu rows without a connection, for the screen
 * recording in the merge request.
 *
 * [OfflineAccountMenuRowsTest] asserts the same behaviour as four separate test methods, which is
 * the better shape for CI. The harness runs one method per `am instrument` invocation, so four
 * methods record as four app launches. This journey therefore opens two rows in one launch, and
 * holds on each state long enough for a viewer to read it.
 *
 * On a build without the fix the journey stops at the first [assertThat] on [UiObject2.isEnabled],
 * after the hold that shows the disabled rows. The recording then shows the state that this
 * change repairs.
 *
 * The device must be attached over USB; airplane mode drops a wireless adb connection.
 */
@HiltAndroidTest
class OfflineAccountMenuRowsDemoTest : BottomNavigationTestBase() {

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
    fun accountMenuRowsOpenWithoutAConnection() {
        launchApp()

        // The start destination is whichever navigation bar item the account has, so the journey
        // waits for the bar itself rather than for one section of it.
        awaitObject(By.res(NAVIGATION_BAR_TAG), LAUNCH_TIMEOUT, "navigation-bar")

        openMenu()
        Thread.sleep(HOLD_MS)

        openRow(sharedR.string.general_section_contacts, "contacts")
        // `ContactsActivity` reads the contacts from the local database, so it shows either the
        // cached list or its own "No contacts" empty state.
        Thread.sleep(LONG_HOLD_MS)
        device.pressBack()

        openRow(sharedR.string.general_section_device_centre, "device-centre")
        awaitObject(
            By.res(DEVICE_CENTRE_NO_NETWORK_STATE_TAG),
            LOAD_TIMEOUT,
            "device-centre-no-network-state",
        )
        Thread.sleep(LONG_HOLD_MS)
    }

    /**
     * Scrolls the Menu to the row with [labelRes], holds on it, asserts that it is usable without
     * a connection, and taps it. The hold is before the assertion, so that a build without the
     * fix still records the disabled row before the journey stops.
     */
    private fun openRow(labelRes: Int, name: String) {
        openMenu()
        val rowSelector = menuAccountRow(targetContext.getString(labelRes))
        scrollMenuPast(rowSelector, "$name-menu-row")
        val row = awaitObject(rowSelector, LOAD_TIMEOUT, "$name-menu-row")

        Thread.sleep(HOLD_MS)

        // A usable row is matched by its click state, not by `isEnabled`. The row renders its
        // disabled state as a text and icon colour and by leaving the click modifier off, so the
        // accessibility node reports that it is enabled in both states.
        assertThat(row.isClickable).isTrue()
        row.click()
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

        /** Milliseconds to hold on a state that a viewer must register in the recording. */
        const val HOLD_MS = 1_500L

        /** Milliseconds to hold on a screen whose content a viewer must read. */
        const val LONG_HOLD_MS = 2_500L

        /** Test tag of the no-connection state of the Device centre screen. */
        const val DEVICE_CENTRE_NO_NETWORK_STATE_TAG = "device_center_content:no_network_state"
    }
}
