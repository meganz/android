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
 * The account Menu rows without a connection and with [ApiFeatures.OfflineModeMenusPhase1] off,
 * which is the state that [OfflineAccountMenuRowsDemoTest] changes.
 *
 * A row opens without a connection only when its feature is on, so this journey records the
 * rows as a user sees them before the feature is rolled out, and asserts that they stay
 * disabled. It is the counterpart recording for the merge request, and it also guards the off
 * state of the flag: a row that becomes reachable without the flag would fail here.
 *
 * The device must be attached over USB; airplane mode drops a wireless adb connection.
 */
@HiltAndroidTest
class OfflineAccountMenuRowsDisabledDemoTest : BottomNavigationTestBase() {

    @Inject
    lateinit var updatePersistedFeatureFlagsUseCase: UpdatePersistedFeatureFlagsUseCase

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = true)
        // The rows stay disabled while this feature is off, which is the state before the
        // rollout of the account Menu rows.
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = false)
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
    fun accountMenuRowsStayDisabledWithoutTheFeature() {
        launchApp()

        // The start destination is whichever navigation bar item the account has, so the journey
        // waits for the bar itself rather than for one section of it.
        awaitObject(By.res(NAVIGATION_BAR_TAG), LAUNCH_TIMEOUT, "navigation-bar")

        openMenu()
        Thread.sleep(HOLD_MS)

        assertRowDisabled(sharedR.string.general_section_contacts, "contacts")
        assertRowDisabled(sharedR.string.general_section_device_centre, "device-centre")
    }

    /**
     * Scrolls the Menu to the row with [labelRes], holds on it so that a viewer can read it, and
     * asserts that the row cannot be opened.
     */
    private fun assertRowDisabled(labelRes: Int, name: String) {
        val rowSelector = menuAccountRow(targetContext.getString(labelRes))
        scrollMenuPast(rowSelector, "$name-menu-row")
        val row = awaitObject(rowSelector, LOAD_TIMEOUT, "$name-menu-row")

        Thread.sleep(LONG_HOLD_MS)

        // A disabled row is matched by its click state, not by `isEnabled`. The row renders its
        // disabled state as a text and icon colour and by leaving the click modifier off, so the
        // accessibility node stays enabled and only reports that it is not clickable.
        assertThat(row.isClickable).isFalse()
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
    }
}
