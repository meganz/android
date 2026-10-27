package mega.privacy.android.app

import androidx.test.uiautomator.By
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.test.stub.StubMegaNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Test

/**
 * Full-app instrumented test for AND-25458 — Cloud Drive stays usable without a connection.
 *
 * The journey is one continuous take for the MR clip: the Drive tab online, the connection
 * dropping, a file that is not saved for offline use, and the connection returning.
 *
 * Connectivity is the one piece of state this harness cannot fake. `DefaultNetworkRepository`
 * reads `ConnectivityManager` directly, with no gateway behind it, so the test switches the
 * device into airplane mode through the shell and restores it in [restoreConnectivity]. The
 * device must therefore be attached over USB; airplane mode drops a wireless adb connection.
 *
 * The SDK gateway is faked and stays in process, so the seeded nodes remain available while the
 * device is offline. That is what the feature shows: Cloud Drive keeps the content the SDK still
 * holds instead of waiting for a server it cannot reach.
 */
@HiltAndroidTest
class CloudDriveOfflineModeTest : BottomNavigationTestBase() {

    private val fileNotAvailableOffline
        get() = targetContext.getString(sharedR.string.file_not_available_offline_message)

    private val noInternetConnection
        get() = targetContext.getString(sharedR.string.sync_no_network_state)

    private val rootHandle get() = fakeMegaApi.nodeTree.rootNode.handle

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = true)
        // The Drive row is kept enabled without a connection by its own flag.
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = true)
        // Pin the chunk-loading Cloud Drive stack, so the journey covers one known stack.
        flagSeeder.seed(ApiFeatures.NodeListPagination, enabled = false)
        runBlocking { setCustomiseNavigationTooltipShownUseCase() }

        fakeMegaApi.nodeTree.addNode(
            StubMegaNode(handle = FOLDER_HANDLE, name = FOLDER_NAME, parentHandle = rootHandle, isFolder = true),
            parentHandle = rootHandle,
        )
        fakeMegaApi.nodeTree.addNode(
            StubMegaNode(handle = FILE_HANDLE, name = FILE_NAME, parentHandle = rootHandle, size = FILE_BYTES),
            parentHandle = rootHandle,
        )
        fakeMegaApi.stub(MegaApiGateway::getChildren) { fakeMegaApi.nodeTree.childrenOf(rootHandle) }
    }

    @After
    fun restoreConnectivity() {
        setAirplaneMode(false)
    }

    @Test
    fun cloudDriveKeepsItsContentAndBlocksUnsavedFilesWhenTheConnectionDrops() {
        launchApp()

        // Online: the Drive tab lists the seeded content, with the add-content FAB and no prompt.
        awaitObject(By.res(DRIVE_NAV_ITEM_TAG), LAUNCH_TIMEOUT, "drive-nav-item")
        clickAndAwait(By.res(DRIVE_NAV_ITEM_TAG), By.text(FILE_NAME), "drive-nav-item")
        awaitObject(By.res(DRIVE_SYNCS_FAB_TAG), LOAD_TIMEOUT, "add-content-fab")
        assertNotPresent(By.res(CLOUD_DRIVE_PROMPT_TAG), "cloud-drive-prompt-while-online")

        // The connection drops. Cloud Drive keeps the user and the content the SDK still holds,
        // under its prompt and without the FAB.
        setAirplaneMode(true)
        awaitObject(By.res(CLOUD_DRIVE_PROMPT_TAG), LOAD_TIMEOUT, "cloud-drive-no-connection-prompt")
        awaitGone(By.res(DRIVE_SYNCS_FAB_TAG), "add-content-fab")
        awaitObject(By.text(FILE_NAME), LOAD_TIMEOUT, "file-row-while-offline")
        awaitObject(By.text(FOLDER_NAME), LOAD_TIMEOUT, "folder-row-while-offline")
        assertNotPresent(By.res(HOME_APP_BAR_TAG), "home-app-bar-while-offline")
        Thread.sleep(HOLD_MS)

        // A file that is not saved for offline use cannot be opened; the app reports it and stays
        // on the list.
        device.findObject(By.text(FILE_NAME)).click()
        awaitObject(By.text(fileNotAvailableOffline), LOAD_TIMEOUT, "file-not-available-snackbar")
        assertThat(device.hasObject(By.text(FILE_NAME))).isTrue()
        Thread.sleep(HOLD_MS)

        // The connection returns: the prompt goes and the FAB comes back.
        setAirplaneMode(false)
        awaitGone(By.res(CLOUD_DRIVE_PROMPT_TAG), "cloud-drive-prompt")
        awaitObject(By.res(DRIVE_SYNCS_FAB_TAG), LOAD_TIMEOUT, "add-content-fab")
        Thread.sleep(FINAL_HOLD_MS)
    }

    private companion object {
        const val FOLDER_HANDLE = 101L
        const val FILE_HANDLE = 102L
        const val FOLDER_NAME = "Documents"
        const val FILE_NAME = "report.pdf"
        const val FILE_BYTES = 2_400_000L

        /** Holds a state long enough for a viewer of the recording to read it. */
        const val HOLD_MS = 2_000L
        const val FINAL_HOLD_MS = 2_000L

        /** Mirrors DRIVE_SYNCS_FAB_TAG of the Drive screen. */
        const val DRIVE_SYNCS_FAB_TAG = "drive_syncs_screen:add_content_fab"

        /** Mirrors NO_CONNECTION_PROMPT_TAG of TopBarWithNoConnectionPrompt. */
        const val CLOUD_DRIVE_PROMPT_TAG = "cloud_drive:no_connection_prompt"

        /** The Home app bar, to prove the app did not unwind out of Cloud Drive. */
        const val HOME_APP_BAR_TAG = "home_screen:main_app_bar"
    }
}
