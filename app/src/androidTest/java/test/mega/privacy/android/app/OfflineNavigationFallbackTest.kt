package mega.privacy.android.app

import androidx.test.uiautomator.By
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Ignore
import org.junit.Test
import javax.inject.Inject

/**
 * Full-app instrumented test — without a connection, the app shows only sections that work
 * offline:
 *
 * 1. When the connection drops on a section that does not work offline, the app goes to the first
 *    navigation bar item that does, instead of to Home.
 * 2. When the app starts without a connection, it opens that item directly.
 * 3. When a section that does not work offline is pushed on the Menu stack, the Menu stack goes
 *    back to the Menu.
 *
 * The customised bar does not contain Home: Shared items, Chat, Favourites and Offline files.
 * With the Offline Mode Menus flag off, Offline files is the first item that is enabled without
 * a connection.
 *
 * The first journey is one continuous take for the MR clip: Shared items online, the connection
 * dropping, Offline files selected with its content, and the connection returning.
 *
 * Connectivity is the one piece of state this harness cannot fake, so the test switches the device
 * into airplane mode and restores it in [restoreConnectivity]. The device must therefore be
 * attached over USB, because airplane mode drops a wireless adb connection. Offline content is
 * seeded through [NodeRepository.saveOfflineNodeInformation], as in [BarResidentOfflineTest].
 */
@HiltAndroidTest
class OfflineNavigationFallbackTest : BottomNavigationTestBase() {

    @Inject
    lateinit var nodeRepository: NodeRepository

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.CustomisableBottomNavigation, enabled = true)
        flagSeeder.seed(ApiFeatures.OfflineModePhase1, enabled = false)
        flagSeeder.seed(ApiFeatures.OfflineModeMenusPhase1, enabled = false)
        runBlocking {
            setCustomiseNavigationTooltipShownUseCase()
            setNavigationItemsPreferenceUseCase(
                NavigationItemsPreference(
                    orderedVisibleItemIds = listOf(SHARES_ID, CHAT_ID, FAVOURITES_ID, OFFLINE_ID),
                )
            )
        }
    }

    @After
    fun restoreConnectivity() {
        setAirplaneMode(false)
    }

    @Ignore(
        "Home is now always the first bar item and is the offline fallback, so a bar without " +
                "Home cannot exist. The scenario must be redesigned."
    )
    @Test
    fun customisedBarWithoutHomeOpensOfflineFilesWhenTheConnectionDrops() {
        seedOfflineFolder()

        launchApp()

        // Online: the customised bar has no Home item, and Shared items is open.
        assertBarOrder(
            SHARES_NAV_ITEM_TAG,
            CHAT_NAV_ITEM_TAG,
            FAVOURITES_NAV_ITEM_TAG,
            OFFLINE_NAV_ITEM_TAG,
            MENU_NAV_ITEM_TAG,
        )
        assertNotPresent(By.res(HOME_NAV_ITEM_TAG), "home-nav-item")
        clickAndAwait(
            By.res(SHARES_NAV_ITEM_TAG),
            By.res(SHARES_APP_BAR_TAG),
            "shares-nav-item",
        )
        Thread.sleep(HOLD_MS)

        // The connection drops. Shared items cannot be used offline, so the app must leave it.
        setAirplaneMode(true)
        Thread.sleep(HOLD_MS)

        // The app goes to Offline files, the first bar item that works offline, and selects it.
        awaitObject(
            By.res(OFFLINE_NAV_ITEM_TAG).selected(true),
            LOAD_TIMEOUT,
            "offline-nav-item-selected",
        )
        awaitObject(By.res(OFFLINE_SEARCH_TOP_APP_BAR_TAG), LOAD_TIMEOUT, "offline-top-bar")
        awaitObject(By.text(FOLDER_NAME), LOAD_TIMEOUT, "offline-folder-row")
        assertNotPresent(By.res(HOME_APP_BAR_TAG), "home-app-bar-while-offline")
        Thread.sleep(HOLD_MS)

        // The connection returns and the user stays on Offline files.
        setAirplaneMode(false)
        awaitObject(
            By.res(OFFLINE_NAV_ITEM_TAG).selected(true),
            LOAD_TIMEOUT,
            "offline-nav-item-selected-after-reconnect",
        )
        Thread.sleep(FINAL_HOLD_MS)
    }

    @Ignore(
        "Home is now always the first bar item and is the offline fallback, so a bar without " +
                "Home cannot exist. The scenario must be redesigned."
    )
    @Test
    fun startingWithoutAConnectionOpensOfflineFilesDirectly() {
        seedOfflineFolder()
        setAirplaneMode(true)

        launchApp()

        // The start destination is Shared items, which does not work offline, so the app opens
        // Offline files and never shows Shared items.
        awaitObject(
            By.res(OFFLINE_NAV_ITEM_TAG).selected(true),
            LAUNCH_TIMEOUT,
            "offline-nav-item-selected",
        )
        awaitObject(By.text(FOLDER_NAME), LOAD_TIMEOUT, "offline-folder-row")
        assertNotPresent(By.res(SHARES_APP_BAR_TAG), "shares-app-bar-while-offline")
        Thread.sleep(FINAL_HOLD_MS)
    }

    @Test
    fun aSectionOpenedFromTheMenuGoesBackToTheMenuWhenTheConnectionDrops() {
        // Media is not in the bar, so the Menu shows it as a row that pushes it on the Menu stack.
        runBlocking {
            setNavigationItemsPreferenceUseCase(
                NavigationItemsPreference(orderedVisibleItemIds = listOf(HOME_ID, OFFLINE_ID))
            )
        }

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

    private fun seedOfflineFolder() = runBlocking {
        nodeRepository.saveOfflineNodeInformation(
            offlineNodeInformation = OtherOfflineNodeInformation(
                id = -1,
                path = "/",
                name = FOLDER_NAME,
                handle = FOLDER_HANDLE,
                isFolder = true,
                lastModifiedTime = null,
                parentId = -1,
            ),
            parentOfflineInformationId = null,
            isOfflineRoot = true,
        )
    }

    private companion object {
        const val FOLDER_NAME = "Offline test folder"
        const val FOLDER_HANDLE = "1000"

        /**
         * The time in milliseconds that the test waits on a state, so that a viewer of the
         * recording can read the screen.
         */
        const val HOLD_MS = 2_000L
        const val FINAL_HOLD_MS = 2_000L

        const val SHARES_ID = "shares"
        const val SHARES_NAV_ITEM_TAG = "main_navigation:navigation_item_SharesNavKey"

        /** Mirrors SHARES_MAIN_APP_BAR_TAG of the Shares screen. */
        const val SHARES_APP_BAR_TAG = "shares_screen:main_app_bar"

        /** The Home app bar, to prove the app did not go to Home. */
        const val HOME_APP_BAR_TAG = "home_screen:main_app_bar"
    }
}
