package mega.privacy.android.app

import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.test.gateway.FakeMegaApiGateway
import mega.privacy.android.data.test.stub.StubMegaAccountDetails
import mega.privacy.android.data.test.stub.StubMegaNode
import mega.privacy.android.data.test.stub.StubMegaRequest
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import nz.mega.sdk.MegaAccountDetails
import nz.mega.sdk.MegaRequest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import timber.log.Timber
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Full-app instrumented test for the info icon next to "Hide" in the node options bottom sheet.
 *
 * The info icon opens the Hidden Nodes onboarding screen only as an explanation. The user has not
 * hidden anything yet, so when the onboarding screen closes, the same node options sheet must show
 * again. The test signs in with a Pro account, because free accounts see a "Pro only" label instead
 * of the info icon.
 *
 * UI is driven with UiAutomator for the reasons given in [RenameNodeTest]. The `Thread.sleep`
 * holds keep each state on screen long enough for a screen recording of the run.
 */
@HiltAndroidTest
class HiddenNodesInfoReturnsToMenuTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeMegaApi: FakeMegaApiGateway

    @Inject
    lateinit var saveAccountCredentialsUseCase: SaveAccountCredentialsUseCase

    @Inject
    lateinit var getSpecificAccountDetailUseCase: GetSpecificAccountDetailUseCase

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private val targetContext get() = instrumentation.targetContext

    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    private val rootHandle get() = fakeMegaApi.nodeTree.rootNode.handle

    private val hideTitle: BySelector
        get() = By.res(ACTION_TITLE_TAG).text(targetContext.getString(sharedR.string.general_hide_node))

    @Before
    fun setUp() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        hiltRule.inject()
        TestAppBoot.runCoreInitializers()

        fakeMegaApi.stub(MegaApiGateway::getChildren) {
            fakeMegaApi.nodeTree.childrenOf(rootHandle)
        }
        fakeMegaApi.nodeTree.addNode(
            StubMegaNode(
                handle = FILE_HANDLE,
                name = FILE_NAME,
                parentHandle = rootHandle,
                size = 1_024L,
            ),
            parentHandle = rootHandle,
        )

        fakeMegaApi.stubRequest(MegaApiGateway::getSpecificAccountDetails, request = proAccountRequest())
        fakeMegaApi.stubRequest(MegaApiGateway::getAccountDetails, request = proAccountRequest())

        runBlocking {
            saveAccountCredentialsUseCase()
            getSpecificAccountDetailUseCase(storage = true, transfer = true, pro = true)
        }
    }

    @Test
    fun infoContinueReturnsToNodeOptionsSheet() {
        ActivityScenario.launch(MegaActivity::class.java)

        awaitObject(By.res(DRIVE_NAV_ITEM_TAG), LAUNCH_TIMEOUT, "drive-nav-item")
        device.findObject(By.res(DRIVE_NAV_ITEM_TAG)).click()

        awaitObject(By.res(NODE_TITLE_TAG).text(FILE_NAME), LOAD_TIMEOUT, "seeded-file-row")
        awaitObject(By.res(MORE_ICON_TAG), LOAD_TIMEOUT, "node-more-icon")
        Thread.sleep(1_000)
        device.findObject(By.res(MORE_ICON_TAG)).click()

        awaitObject(By.res(SHEET_LIST_TAG), LOAD_TIMEOUT, "node-options-sheet")
        scrollUntilObject(hideTitle, SHEET_LIST_TAG, "hide-action")
        Thread.sleep(1_500)

        // The Hide row and its info icon have no test tag or content description, so the icon is
        // matched as the clickable sibling of the "Hide" title.
        val infoIcon = device.findObject(hideTitle).parent.children.firstOrNull { it.isClickable }
            ?: throw AssertionError("No clickable info icon next to the Hide title")
        infoIcon.click()

        val continueButton = By.text(targetContext.getString(R.string.button_continue))
        awaitObject(
            By.text(targetContext.getString(sharedR.string.hidden_nodes_title_hide_files_folders_feature)),
            LOAD_TIMEOUT,
            "hidden-nodes-onboarding",
        )
        Thread.sleep(2_000)
        awaitObject(continueButton, LOAD_TIMEOUT, "onboarding-continue")
        device.findObject(continueButton).click()

        // Hold before the assertion, so that a recording of a failing run shows the broken state.
        Thread.sleep(2_000)
        awaitObject(By.res(SHEET_LIST_TAG), RETURN_TIMEOUT, "node-options-sheet-after-continue")
        scrollUntilObject(hideTitle, SHEET_LIST_TAG, "hide-action-after-continue")
        Thread.sleep(2_000)
    }

    private fun proAccountRequest() = StubMegaRequest(
        type = MegaRequest.TYPE_ACCOUNT_DETAILS,
        numDetails = DETAILS_FLAG_STORAGE or DETAILS_FLAG_TRANSFER or DETAILS_FLAG_PRO,
        megaAccountDetails = StubMegaAccountDetails(proLevel = MegaAccountDetails.ACCOUNT_TYPE_PROI),
    )

    /**
     * Scrolls the list identified by [containerTag] until [selector] is present, because the
     * bottom sheet composes only the actions that are in its visible area.
     */
    private fun scrollUntilObject(selector: BySelector, containerTag: String, name: String) {
        repeat(MAX_SCROLL_ATTEMPTS) {
            if (device.hasObject(selector)) return
            val container = device.findObject(By.res(containerTag)) ?: return@repeat
            container.setGestureMargin(container.visibleBounds.height() / 4)
            container.scroll(Direction.DOWN, SCROLL_PERCENT)
        }
        awaitObject(selector, LOAD_TIMEOUT, name)
    }

    /**
     * Waits for [selector]; on timeout, writes the window hierarchy to logcat (tag `UiDump`,
     * chunked — it survives the post-test uninstall) before failing.
     */
    private fun awaitObject(selector: BySelector, timeout: Long, name: String) {
        if (device.wait(Until.hasObject(selector), timeout)) return
        val stream = ByteArrayOutputStream()
        device.dumpWindowHierarchy(stream)
        stream.toString("UTF-8").chunked(3000).forEachIndexed { index, chunk ->
            Log.d("UiDump", "[$name#$index] $chunk")
        }
        throw AssertionError(
            "Timed out after ${timeout}ms waiting for $name ($selector); hierarchy in logcat tag UiDump"
        )
    }

    private companion object {
        const val LAUNCH_TIMEOUT = 60_000L
        const val LOAD_TIMEOUT = 30_000L
        const val RETURN_TIMEOUT = 5_000L
        const val MAX_SCROLL_ATTEMPTS = 10
        const val SCROLL_PERCENT = 0.8f

        /** Mirrors the private account-details flag bits of FakeMegaApiGateway. */
        const val DETAILS_FLAG_STORAGE = 0x01
        const val DETAILS_FLAG_TRANSFER = 0x02
        const val DETAILS_FLAG_PRO = 0x04

        const val FILE_HANDLE = 100L
        const val FILE_NAME = "holiday.jpg"

        const val DRIVE_NAV_ITEM_TAG = "main_navigation:navigation_item_DriveSyncNavKey"
        const val NODE_TITLE_TAG = "node_list_view_item:title"
        const val MORE_ICON_TAG = "node_list_view_item:more_icon"
        const val SHEET_LIST_TAG = "node_options_bottom_sheet:lazy_column"
        const val ACTION_TITLE_TAG = "menu_action:text_title"
    }
}
