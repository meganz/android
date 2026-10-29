package mega.privacy.android.app

import androidx.test.uiautomator.By
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.UpdatePersistedFeatureFlagsUseCase
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Test
import javax.inject.Inject

/**
 * Full-app instrumented journey for AND-25722 — the Rubbish Bin on a cold start with no
 * connection.
 *
 * This is the state the navigation and offline changes exist for. The device is in airplane mode
 * before the app starts, and the SDK reports no root node, which is what it does in production
 * when it cannot reach the server. Before this branch the Rubbish Bin row of the Menu was
 * disabled, and reaching the section without a root node sent the user to the login screen.
 *
 * [ApiFeatures.RubbishBinPagination] picks between two screens that both need the treatment, so
 * the journey runs once per flag state through the two subclasses. Both branches tag their no
 * connection prompt and their empty layout the same way, so the steps are identical.
 *
 * The device must be attached over USB; airplane mode drops a wireless adb connection.
 */
abstract class RubbishBinOfflineColdStartTestBase : BottomNavigationTestBase() {

    @Inject
    lateinit var updatePersistedFeatureFlagsUseCase: UpdatePersistedFeatureFlagsUseCase

    /** The state of [ApiFeatures.RubbishBinPagination] this journey runs against. */
    protected abstract val isPaginationEnabled: Boolean

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = true)
        // The Rubbish Bin row is kept enabled without a connection by its own flag.
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = true)
        flagSeeder.seed(ApiFeatures.RubbishBinPagination, enabled = isPaginationEnabled)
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
    fun rubbishBinOpensFromAColdStartWithoutAConnection() {
        launchApp()

        // The app starts on Home, which reports the missing connection.
        awaitObject(By.res(HOME_PROMPT_TAG), LAUNCH_TIMEOUT, "home-no-connection-prompt")
        Thread.sleep(HOLD_MS)

        openMenu()
        val rubbishBinRow =
            menuAccountRow(targetContext.getString(sharedR.string.general_section_rubbish_bin))
        // Rubbish bin is the second to last row, so the list is scrolled to the row below it.
        // Stopping at Rubbish bin itself leaves it half rendered under the navigation bar, where
        // a tap lands on the bar instead.
        scrollMenuUntil(
            By.text(targetContext.getString(sharedR.string.general_settings)),
            "settings-menu-row",
        )
        Thread.sleep(HOLD_MS)

        // The row stays enabled without a connection, because it declares the Offline Mode Menus
        // flag.
        val row = awaitObject(rubbishBinRow, LOAD_TIMEOUT, "rubbish-bin-menu-row")
        assertThat(row.isEnabled).isTrue()
        assertThat(row.isClickable).isTrue()

        // Opening it reaches the Rubbish Bin rather than the login screen, because its nav key
        // survives a missing root node.
        clickAndAwait(rubbishBinRow, By.res(RUBBISH_BIN_PROMPT_TAG), "rubbish-bin-menu-row")
        Thread.sleep(HOLD_MS)

        // The screen settles on its empty layout instead of a skeleton that never resolves,
        // because the rubbish bin folder cannot be read without a connection.
        awaitObject(By.res(RUBBISH_BIN_EMPTY_VIEW_TAG), LOAD_TIMEOUT, "rubbish-bin-empty-view")

        // Emptying the rubbish bin needs the server, so the action is not offered.
        assertNotPresent(By.res(RUBBISH_BIN_EMPTY_ACTION_TAG), "empty-bin-action-while-offline")
        Thread.sleep(FINAL_HOLD_MS)
    }

    protected companion object {
        const val HOLD_MS = 2_000L
        const val FINAL_HOLD_MS = 2_500L

        /** Mirrors HOME_NO_CONNECTION_PROMPT_TAG of the Home screen. */
        const val HOME_PROMPT_TAG = "home_screen:no_connection_prompt"

        /** Mirrors NO_CONNECTION_PROMPT_TAG of TopBarWithNoConnectionPrompt. */
        const val RUBBISH_BIN_PROMPT_TAG = "cloud_drive:no_connection_prompt"

        /** Mirrors NODES_EMPTY_VIEW_VISIBLE, which both rubbish bin screens use. */
        const val RUBBISH_BIN_EMPTY_VIEW_TAG = "rubbish_bin_screen:empty_view"

        /** Mirrors the test tag of RubbishBinAppBarAction.Empty. */
        const val RUBBISH_BIN_EMPTY_ACTION_TAG = "rubbish_bin_app_bar:empty_bin"
    }
}
