package mega.privacy.android.app

import androidx.test.uiautomator.By
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.UpdatePersistedFeatureFlagsUseCase
import org.junit.After
import org.junit.Test
import javax.inject.Inject

/**
 * Full-app instrumented test for AND-25458 — a cold start with no connection.
 *
 * This is the state the navigation changes exist for. The device is in airplane mode before the
 * app starts, and the SDK reports no root node, which is what it does in production when it
 * cannot reach the server. Before this branch the Drive tab was disabled, and reaching Cloud
 * Drive without a root node sent the user to the login screen.
 *
 * The device must be attached over USB; airplane mode drops a wireless adb connection.
 */
@HiltAndroidTest
class CloudDriveOfflineColdStartTest : BottomNavigationTestBase() {

    @Inject
    lateinit var updatePersistedFeatureFlagsUseCase: UpdatePersistedFeatureFlagsUseCase

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = true)
        // The Drive row is kept enabled without a connection by its own flag.
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = true)
        flagSeeder.seed(ApiFeatures.NodeListPagination, enabled = false)
        runBlocking {
            setCustomiseNavigationTooltipShownUseCase()
            // A real user has run the app online at least once, which persists the flag snapshot.
            // Persist it here too, because a remote flag cannot be resolved without a connection
            // and is served from the persisted snapshot instead.
            updatePersistedFeatureFlagsUseCase()
        }

        // Without a connection the SDK never completes fetch nodes, so it holds no root node.
        fakeMegaApi.stub(MegaApiGateway::getRootNode) { null }

        // The app must already be offline when it starts, which is what this journey shows.
        setAirplaneMode(true)
    }

    @After
    fun restoreConnectivity() {
        setAirplaneMode(false)
    }

    @Test
    fun cloudDriveOpensFromAColdStartWithoutAConnection() {
        launchApp()

        // The app starts on Home, which reports the missing connection.
        awaitObject(By.res(HOME_PROMPT_TAG), LAUNCH_TIMEOUT, "home-no-connection-prompt")
        Thread.sleep(HOLD_MS)

        // The Drive tab stays enabled without a connection, and opening it reaches Cloud Drive
        // rather than the login screen, because its destinations survive a missing root node.
        val driveTab = awaitObject(By.res(DRIVE_NAV_ITEM_TAG), LOAD_TIMEOUT, "drive-nav-item")
        assertThat(driveTab.isEnabled).isTrue()
        clickAndAwait(By.res(DRIVE_NAV_ITEM_TAG), By.res(CLOUD_DRIVE_PROMPT_TAG), "drive-nav-item")

        // Cloud Drive settles on its empty layout instead of a skeleton that never resolves,
        // because the SDK has nothing cached to show.
        awaitObject(By.res(EMPTY_VIEW_TAG), LOAD_TIMEOUT, "cloud-drive-empty-view")
        assertNotPresent(By.res(DRIVE_SYNCS_FAB_TAG), "add-content-fab-while-offline")
        Thread.sleep(FINAL_HOLD_MS)
    }

    private companion object {
        const val HOLD_MS = 2_000L
        const val FINAL_HOLD_MS = 2_500L

        /** Mirrors HOME_NO_CONNECTION_PROMPT_TAG of the Home screen. */
        const val HOME_PROMPT_TAG = "home_screen:no_connection_prompt"

        /** Mirrors NO_CONNECTION_PROMPT_TAG of TopBarWithNoConnectionPrompt. */
        const val CLOUD_DRIVE_PROMPT_TAG = "cloud_drive:no_connection_prompt"

        /** Mirrors EMPTY_VIEW_TAG of CloudDriveEmptyView. */
        const val EMPTY_VIEW_TAG = "cloud_drive_empty_view:empty_state"

        /** Mirrors DRIVE_SYNCS_FAB_TAG of the Drive screen. */
        const val DRIVE_SYNCS_FAB_TAG = "drive_syncs_screen:add_content_fab"
    }
}
