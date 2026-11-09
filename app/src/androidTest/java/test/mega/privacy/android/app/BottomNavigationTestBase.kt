package mega.privacy.android.app

import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.app.flags.RemoteFeatureFlagSeeder
import mega.privacy.android.data.test.gateway.FakeMegaApiGateway
import mega.privacy.android.domain.usecase.SetHomeConfigurationTooltipShownUseCase
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import mega.privacy.android.domain.usecase.preference.SetCustomiseNavigationTooltipShownUseCase
import mega.privacy.android.domain.usecase.preference.SetNavigationItemsPreferenceUseCase
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Before
import org.junit.Rule
import timber.log.Timber
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Shared plumbing for the bottom-navigation customisation journeys
 * (`ApiFeatures.CustomisableBottomNavigation`), following the established full-app instrumented
 * pattern of [CloudDriveUploadTest] / [TransferManagerTest]: the whole app runs as in production
 * with only the SDK gateways faked, [MegaActivity] is driven with UiAutomator, and Compose test
 * tags are matched as resource ids in the main window. Popup windows (the customise tooltip) do
 * not expose test tags as resource ids and are driven by text instead.
 *
 * Subclasses seed their flag / preference state in [seedFeatureState], which runs before boot and
 * before any activity launch so the first (process-cached) flag resolution already sees the
 * seeded value — see [RemoteFeatureFlagSeeder] for the resolution path.
 */
abstract class BottomNavigationTestBase {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeMegaApi: FakeMegaApiGateway

    @Inject
    lateinit var flagSeeder: RemoteFeatureFlagSeeder

    @Inject
    lateinit var saveAccountCredentialsUseCase: SaveAccountCredentialsUseCase

    @Inject
    lateinit var getSpecificAccountDetailUseCase: GetSpecificAccountDetailUseCase

    @Inject
    lateinit var setNavigationItemsPreferenceUseCase: SetNavigationItemsPreferenceUseCase

    @Inject
    lateinit var setCustomiseNavigationTooltipShownUseCase: SetCustomiseNavigationTooltipShownUseCase

    @Inject
    lateinit var setHomeConfigurationTooltipShownUseCase: SetHomeConfigurationTooltipShownUseCase

    protected val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    protected val targetContext get() = instrumentation.targetContext

    protected val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    protected var scenario: ActivityScenario<MegaActivity>? = null

    @Before
    fun setUp() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        hiltRule.inject()

        instrumentation.uiAutomation.grantRuntimePermission(
            targetContext.packageName,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )

        // Seed flag / preference state before the boot initialisers and before any activity so
        // nothing resolves (and process-caches) the flag ahead of the seeded value.
        seedFeatureState()

        // Boot the test process through the production initialiser units. See CloudDriveUploadTest.
        TestAppBoot.runCoreInitializers()
        fakeMegaApi.clearInvocations()

        // Persist a logged-in session through the app's real credentials path; account details are
        // fetched eagerly because account-detail dependent features wait for a non-empty value.
        runBlocking {
            saveAccountCredentialsUseCase()
            getSpecificAccountDetailUseCase(storage = true, transfer = true, pro = true)

            // The unrelated "Customise Home" onboarding tooltip lands on the same screen and
            // labels its action "Explore" too, so leaving it on makes that text ambiguous and
            // puts a popup over the Home content these journeys drive.
            setHomeConfigurationTooltipShownUseCase()
        }
    }

    /** Per-journey flag / preference seeding, executed before boot and any activity launch. */
    protected abstract fun seedFeatureState()

    @After
    fun tearDown() {
        scenario?.close()
    }

    // region navigation helpers

    protected fun launchApp() {
        scenario = ActivityScenario.launch(MegaActivity::class.java)
    }

    /**
     * Launches [MegaActivity] with [CustomiseNavigationNavKey] as an extra destination — the
     * same intent the Settings screen's "Customise navigation" row fires in production, but
     * without `returnToSettings`, so leaving the screen returns to [MegaActivity] instead of
     * reopening the legacy Settings screen.
     *
     * The row itself cannot be driven in-process: the legacy `SettingsActivity` reads
     * `MegaApiAndroid.rootNode` directly in `BaseActivity.shouldRefreshSessionDueToSDK`
     * (bypassing `MegaApiGateway`, so the fake cannot intercept it) and redirect-loops on the
     * fake-SDK framework. Its row visibility / summary logic is unit-tested in
     * `SettingsViewModelTest`.
     */
    protected fun launchCustomiseNavigationScreen() {
        val intent = MegaActivity.getIntentWithExtraDestinations(
            targetContext,
            listOf(CustomiseNavigationNavKey()),
        )
        scenario = ActivityScenario.launch(intent)
        awaitObject(By.res(CUSTOMISE_SAVE_BUTTON_TAG), LAUNCH_TIMEOUT, "customise-screen")
    }

    /**
     * Toggles a customise-screen navigation item row by clicking the row's Toggle (the only
     * checkable node inside the row); rows themselves are not clickable on that screen.
     *
     * Toggling moves the row between the "Your navigation" and "Available to add" cards, so every
     * toggle reflows the screen underneath the next one. The click is therefore confirmed against
     * the row's checked state and repeated when it did not land, rather than assumed.
     */
    protected fun toggleNavigationItem(id: String) {
        val rowTag = navigationItemRowTag(id)
        val name = "navigation-item-row-$id"
        // A row that is only a few pixels inside the viewport is in the hierarchy without its
        // toggle, so the scroll must continue until the toggle itself is on screen.
        val rowWithToggle = By.res(rowTag).hasDescendant(By.checkable(true))
        scrollTo(rowWithToggle, name)
        val before = awaitToggleState(rowTag)
            ?: throw AssertionError("No checkable toggle inside row $rowTag${describe(name)}")

        repeat(TOGGLE_ATTEMPTS) {
            scrollTo(rowWithToggle, name)
            device.waitForIdle()
            // The previous click can take effect after the row moved out of the viewport, where
            // awaitToggleState cannot read it. Clicking again would toggle the row back.
            if (toggleCheckedState(rowTag) == !before) return
            clickToggle(rowTag)
            if (awaitToggleState(rowTag) { it == !before } != null) return
        }

        throw AssertionError(
            "Toggling $rowTag $TOGGLE_ATTEMPTS times never changed its checked state from " +
                    "$before${describe(name)}",
        )
    }

    /**
     * Reads the checked state of the toggle inside [rowTag], or null when the row is absent or
     * was recreated mid-read.
     *
     * Every read is a fresh lookup and every failure is tolerated: toggling a row moves it
     * between the two cards, which destroys and recreates its node and staleness-invalidates
     * anything captured across that reflow.
     */
    private fun toggleCheckedState(rowTag: String): Boolean? = runCatching {
        device.findObject(By.res(rowTag))?.findObject(By.checkable(true))?.isChecked
    }.getOrNull()

    private fun clickToggle(rowTag: String) {
        runCatching {
            device.findObject(By.res(rowTag))?.findObject(By.checkable(true))?.click()
        }
    }

    /** Polls [toggleCheckedState] for [rowTag] until it satisfies [predicate], else null. */
    private fun awaitToggleState(
        rowTag: String,
        predicate: (Boolean) -> Boolean = { true },
    ): Boolean? {
        val deadline = SystemClock.uptimeMillis() + NAVIGATION_SETTLE_MS
        while (SystemClock.uptimeMillis() < deadline) {
            toggleCheckedState(rowTag)?.takeIf(predicate)?.let { return it }
            Thread.sleep(POLL_INTERVAL_MS)
        }
        return null
    }

    /**
     * Asserts the navigation bar renders exactly [expectedTags] left to right (the pinned Menu
     * item is part of [expectedTags] when asserted).
     */
    protected fun assertBarOrder(vararg expectedTags: String) {
        val lefts = expectedTags.map { tag ->
            awaitObject(By.res(tag), LOAD_TIMEOUT, "bar-item-$tag")
            device.findObject(By.res(tag)).visibleBounds.left
        }
        assertThat(lefts).isInOrder()
    }

    protected fun navigationBarBounds(): Rect {
        awaitObject(By.res(NAVIGATION_BAR_TAG), LOAD_TIMEOUT, "navigation-bar")
        return device.findObject(By.res(NAVIGATION_BAR_TAG)).visibleBounds
    }

    // endregion

    // region Menu helpers

    /** The MegaTopAppBar / MegaSearchTopAppBar back affordance rendered by AppBarNavigationType.Back. */
    protected val backArrow: BySelector get() = By.desc("Navigation Icon")

    /** Opens the pinned Menu section from the navigation bar. */
    protected fun openMenu() {
        clickAndAwait(By.res(MENU_NAV_ITEM_TAG), By.res(MENU_TOOLBAR_TAG), "menu-nav-item")
    }

    /** A Menu account row titled [label], as opposed to the same label elsewhere on screen. */
    protected fun menuAccountRow(label: String): BySelector =
        By.res(MENU_ACCOUNT_ITEM_TAG).hasDescendant(By.text(label))

    /**
     * Scrolls the Menu's account list until [selector] is present. The list is a LazyColumn, so
     * rows below the visible area are not composed and cannot be matched by UiAutomator until
     * they are scrolled into view.
     */
    protected fun scrollMenuUntil(selector: BySelector, name: String) {
        repeat(MAX_MENU_SCROLL_ATTEMPTS) {
            if (device.hasObject(selector)) return
            val list = device.findObject(By.scrollable(true)) ?: return@repeat
            list.setGestureMargin(list.visibleBounds.height() / 4)
            list.scroll(Direction.DOWN, MENU_SCROLL_PERCENT)
        }
        awaitObject(selector, LOAD_TIMEOUT, name)
    }

    // endregion

    // region UiAutomator helpers

    protected fun click(tag: String, name: String) {
        awaitObject(By.res(tag), LOAD_TIMEOUT, name)
        device.findObject(By.res(tag)).click()
    }

    protected fun clickText(text: String, name: String) {
        awaitObject(By.text(text), LOAD_TIMEOUT, name)
        device.findObject(By.text(text)).click()
    }

    /**
     * Clicks [clickSelector] and waits for [expectedSelector] to confirm the resulting screen
     * transition, retrying the click when it does not: a tap injected while the target surface
     * is still animating in can land on stale coordinates and be dropped.
     */
    protected fun clickAndAwait(
        clickSelector: BySelector,
        expectedSelector: BySelector,
        name: String,
        attempts: Int = NAVIGATION_CLICK_ATTEMPTS,
    ) {
        repeat(attempts) {
            awaitObject(clickSelector, LOAD_TIMEOUT, name)
            device.waitForIdle()
            device.findObject(clickSelector)?.click()
            if (device.wait(Until.hasObject(expectedSelector), NAVIGATION_SETTLE_MS)) return
        }
        throw AssertionError(
            "Clicking $name ($clickSelector) $attempts times never showed " +
                    "$expectedSelector${describe(name)}",
        )
    }

    /**
     * Switches the device in or out of airplane mode, confirms the setting applied, then waits
     * for the radios to settle, because the connectivity callback the app listens to fires only
     * after the change reaches the network stack.
     *
     * Connectivity is the one piece of state this harness cannot fake: `DefaultNetworkRepository`
     * reads `ConnectivityManager` directly, with no gateway behind it. A test that uses this must
     * run on a device attached over USB, because airplane mode drops a wireless adb connection.
     */
    protected fun setAirplaneMode(enabled: Boolean) {
        val state = if (enabled) "enable" else "disable"
        device.executeShellCommand("cmd connectivity airplane-mode $state")

        val expected = if (enabled) "1" else "0"
        val deadline = SystemClock.uptimeMillis() + AIRPLANE_SETTLE_MS
        var actual = ""
        while (SystemClock.uptimeMillis() < deadline) {
            actual = device.executeShellCommand("settings get global airplane_mode_on").trim()
            if (actual == expected) break
            Thread.sleep(POLL_INTERVAL_MS)
        }
        assertThat(actual).isEqualTo(expected)
        Thread.sleep(AIRPLANE_SETTLE_MS)
    }

    protected fun awaitObject(selector: BySelector, timeout: Long, name: String): UiObject2 {
        if (!device.wait(Until.hasObject(selector), timeout)) {
            throw AssertionError(
                "Timed out after ${timeout}ms waiting for $name ($selector)${describe(name)}",
            )
        }
        return device.findObject(selector)
    }

    protected fun awaitGone(selector: BySelector, name: String) {
        if (device.wait(Until.gone(selector), LOAD_TIMEOUT)) return
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for $name ($selector) to " +
                    "disappear${describe(name)}",
        )
    }

    /**
     * Asserts [selector] does not appear within [settleMs]. Used for negative assertions (no
     * tooltip, no settings row) once the surrounding screen is confirmed visible.
     */
    protected fun assertNotPresent(selector: BySelector, name: String, settleMs: Long = ABSENCE_SETTLE_MS) {
        if (device.wait(Until.hasObject(selector), settleMs)) {
            throw AssertionError(
                "Expected $name ($selector) to be absent but it appeared${describe(name)}",
            )
        }
    }

    /** Scrolls the current screen down, then back up, until [text] is visible. */
    protected fun scrollToText(text: String, name: String) =
        scrollTo(By.text(text), name)

    /**
     * Scrolls down first, then up, because the target can be above the viewport: on the
     * Customise navigation screen, enabling an item moves its row up into the "Your navigation"
     * card after the screen was scrolled down to reach it.
     */
    private fun scrollTo(selector: BySelector, name: String) {
        listOf(0.7 to 0.3, 0.3 to 0.7).forEach { (fromY, toY) ->
            repeat(MAX_SCROLL_SWIPES) {
                if (device.hasObject(selector)) return
                val width = device.displayWidth
                val height = device.displayHeight
                device.swipe(
                    width / 2,
                    (height * fromY).toInt(),
                    width / 2,
                    (height * toY).toInt(),
                    20,
                )
                device.waitForIdle()
            }
        }
        awaitObject(selector, LOAD_TIMEOUT, name)
    }

    /**
     * Logs the full window hierarchy and returns a compact summary of it — one line per node that
     * carries a resource id or text, with its checked state and visible bounds.
     *
     * The summary is appended to every assertion message because the CI device-test report keeps
     * only the exception, not logcat, which left CI-only failures with nothing to diagnose from.
     */
    private fun dumpHierarchy(name: String): String {
        val stream = ByteArrayOutputStream()
        device.dumpWindowHierarchy(stream)
        val xml = stream.toString("UTF-8")
        xml.chunked(3000).forEachIndexed { index, chunk ->
            Log.d("UiDump", "[$name#$index] $chunk")
        }
        return NODE_PATTERN.findAll(xml)
            .mapNotNull { match ->
                val node = match.value
                val id = node.attribute("resource-id")
                val text = node.attribute("text")
                if (id.isEmpty() && text.isEmpty()) return@mapNotNull null
                "$id|$text|checked=${node.attribute("checked")}|${node.attribute("bounds")}"
            }
            .distinct()
            .joinToString(separator = "\n")
    }

    /** [dumpHierarchy] rendered for an assertion message. */
    private fun describe(name: String) = "; screen was:\n${dumpHierarchy(name)}"

    private fun String.attribute(name: String) =
        Regex("$name=\"([^\"]*)\"").find(this)?.groupValues?.get(1).orEmpty()

    // endregion

    // region fake-gateway verification helpers

    /**
     * Gateway commands (including analytics `sendEvent`) are dispatched from coroutine scopes, so
     * their invocations are not recorded synchronously after the UI action that triggers them.
     * Poll [supplier] until at least one invocation matches, or fail with what was recorded.
     */
    protected fun <T> awaitInvocations(name: String, supplier: () -> List<T>): List<T> {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        while (SystemClock.uptimeMillis() < deadline) {
            val matches = supplier()
            if (matches.isNotEmpty()) return matches
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for an invocation of $name; " +
                    "recorded methods=${fakeMegaApi.invocations.map { it.methodName }}",
        )
    }

    /**
     * Awaits the analytics event [eventName] reaching the (fake) SDK. Analytics flows through a
     * fake-visible seam: `Analytics.tracker` → analytics SDK → `SendUserJourneyEventUseCase` →
     * `StatisticsRepository` → `MegaApiGateway.sendEvent(eventId, message, …)`, where `message`
     * is `"<event name> <event data json>"`.
     */
    protected fun awaitAnalyticsEvent(eventName: String) {
        awaitInvocations("sendEvent($eventName)") {
            fakeMegaApi.invocations.filter {
                it.methodName == "sendEvent" &&
                        (it.arguments.getOrNull(1) as? String)?.startsWith("$eventName ") == true
            }
        }
    }

    // endregion

    // region shared strings

    protected fun tooltipBodyText(): String =
        targetContext.getString(sharedR.string.settings_customise_navigation_tooltip_body)

    // endregion

    protected companion object {
        const val LAUNCH_TIMEOUT = 30_000L
        const val LOAD_TIMEOUT = 15_000L
        const val POLL_INTERVAL_MS = 100L
        const val ABSENCE_SETTLE_MS = 3_000L
        const val NAVIGATION_SETTLE_MS = 5_000L
        const val NAVIGATION_CLICK_ATTEMPTS = 3
        const val TOGGLE_ATTEMPTS = 3
        const val MAX_SCROLL_SWIPES = 5
        const val MAX_MENU_SCROLL_ATTEMPTS = 20
        const val AIRPLANE_SETTLE_MS = 3_000L
        const val MENU_SCROLL_PERCENT = 0.3f

        private val NODE_PATTERN = Regex("<node[^>]*>")

        /** Main navigation bar and per-item tags ("main_navigation:navigation_item_<NavKey>"). */
        const val NAVIGATION_BAR_TAG = "main_navigation:navigation_bar"
        const val HOME_NAV_ITEM_TAG = "main_navigation:navigation_item_Home"
        const val DRIVE_NAV_ITEM_TAG = "main_navigation:navigation_item_DriveSyncNavKey"
        const val MEDIA_NAV_ITEM_TAG = "main_navigation:navigation_item_MediaMainNavKey"
        const val MENU_NAV_ITEM_TAG = "main_navigation:navigation_item_MenuHomeScreen"
        const val CHAT_NAV_ITEM_TAG = "main_navigation:navigation_item_ChatListNavKey"
        const val OFFLINE_NAV_ITEM_TAG = "main_navigation:navigation_item_OfflineNavKey"
        const val FAVOURITES_NAV_ITEM_TAG = "main_navigation:navigation_item_FavouritesNavKey"

        /** Mirrors CustomiseNavigationScreenTestTags. */
        const val CUSTOMISE_SAVE_BUTTON_TAG = "customise_navigation_screen:button_save"
        const val CUSTOMISE_RESET_BUTTON_TAG = "customise_navigation_screen:button_reset"
        const val CUSTOMISE_PREVIEW_BAR_TAG = "customise_navigation_screen:row_preview_bar"
        const val CUSTOMISE_TOO_MANY_ITEMS_WARNING_TAG =
            "customise_navigation_screen:banner_too_many_items"

        /** Mirror MenuHomeScreenUiTestTags. */
        const val MENU_TOOLBAR_TAG = "menu_home_screen:toolbar"
        const val MENU_ACCOUNT_ITEM_TAG = "menu_home_screen:account_item"

        /** Mirror the ChatListScreen and ChatListTopAppBar test tags of the Compose chat list. */
        const val CHAT_LIST_SCREEN_TAG = "chat_list_screen:screen"
        const val CHAT_LIST_TOP_BAR_TAG = "chat_list_top_app_bar:bar"

        /** Mirrors OFFLINE_SCREEN_SEARCH_TOP_APP_BAR_TAG of the Compose offline screen. */
        const val OFFLINE_SEARCH_TOP_APP_BAR_TAG = "offline_screen:search_top_app_bar"

        /** Navigation item ids as persisted in NavigationItemsPreference. */
        const val HOME_ID = "home"
        const val DRIVE_ID = "drive"
        const val MEDIA_ID = "media"
        const val CHAT_ID = "chat"
        const val OFFLINE_ID = "offline"
        const val FAVOURITES_ID = "favourites"

        fun navigationItemRowTag(id: String) = "customise_navigation_screen:item_$id"
    }
}
