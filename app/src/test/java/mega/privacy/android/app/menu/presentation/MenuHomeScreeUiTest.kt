package mega.privacy.android.app.menu.presentation

import android.os.Parcelable
import androidx.activity.ComponentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.parcelize.Parcelize
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.ACCOUNT_ITEM
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.ACCOUNT_ITEM_SUBTITLE_SHIMMER
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.AVATAR
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.BADGE
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.LOGOUT_BUTTON
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.MY_ACCOUNT_ITEM
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.NOTIFICATION_BADGE
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.NOTIFICATION_ICON
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.OFFER_BANNER
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.PRIVACY_SUITE_HEADER
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.PRIVACY_SUITE_ITEM
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.SWITCH_ACCOUNT_BUTTON
import mega.privacy.android.app.menu.presentation.MenuHomeScreenUiTestTags.TOOLBAR
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import mega.privacy.android.feature.auth.presentation.accountswitch.view.RemoveAccountDialogTestTags
import mega.privacy.android.feature.payment.components.TEST_TAG_OFFER_BANNER_BUTTON
import mega.privacy.android.feature.payment.components.TEST_TAG_OFFER_BANNER_DISMISS
import mega.privacy.android.navigation.contract.DefaultNumberBadge
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.NavDrawerItem
import mega.privacy.android.navigation.destination.SubscriptionOfferNavKey
import mega.privacy.android.navigation.payment.SubscriptionOfferSource
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.home.presentation.home.widget.banner.model.SubscriptionOfferBannerUiModel
import mega.privacy.mobile.analytics.event.LogoutButtonPressedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class MenuHomeScreeUiTest {

    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeRule)

    @Parcelize
    object TestDestination : Parcelable, NavKey

    val badgeFlow = MutableStateFlow<MainNavItemBadge?>(null)

    val myAccountItems = persistentListOf(
        NavDrawerItem.Account(
            destination = TestDestination,
            icon = Icons.Default.Home,
            title = android.R.string.ok,
            subTitle = MutableStateFlow("Storage"),
            actionLabel = android.R.string.copy
        ),
        NavDrawerItem.Account(
            destination = TestDestination,
            icon = Icons.Default.Settings,
            title = android.R.string.cancel,
            subTitle = MutableStateFlow("Free"),
            actionLabel = null,
            badge = badgeFlow
        )
    )

    val privacySuiteItems = mapOf(
        3 to NavDrawerItem.PrivacySuite(
            destination = TestDestination,
            icon = Icons.Default.Settings,
            title = android.R.string.ok,
            subTitle = android.R.string.cancel,
            link = "https://mega.app",
            appPackage = null
        )
    )

    private fun setupRule(
        uiState: MenuUiState = createDefaultMenuUiState(),
        navigateToFeature: (NavKey) -> Unit = {},
        onLogoutClicked: () -> Unit = {},
        onResetTestPasswordScreenEvent: () -> Unit = {},
        onResetLogoutConfirmationEvent: () -> Unit = {},
        onOfferBannerDismissed: () -> Unit = {},
        onSwitchAccountClicked: () -> Unit = {},
        onRemoveAccountConfirmed: () -> Unit = {},
        onRemoveAccountDialogDismissed: () -> Unit = {},
    ) {
        composeRule.setContent {
            MenuHomeScreenUi(
                uiState = uiState,
                navigateToFeature = navigateToFeature,
                onLogoutClicked = onLogoutClicked,
                onResetTestPasswordScreenEvent = onResetTestPasswordScreenEvent,
                onResetLogoutConfirmationEvent = onResetLogoutConfirmationEvent,
                onOfferBannerDismissed = onOfferBannerDismissed,
                onSwitchAccountClicked = onSwitchAccountClicked,
                onRemoveAccountConfirmed = onRemoveAccountConfirmed,
                onRemoveAccountDialogDismissed = onRemoveAccountDialogDismissed,
            )
        }
    }

    private fun createDefaultMenuUiState(
        notificationCount: Int = 0,
    ) = MenuUiState(
        myAccountItems = myAccountItems,
        privacySuiteItems = privacySuiteItems,
        email = "test@example.com",
        name = "Test User",
        avatarContent = null,
        isConnectedToNetwork = true,
        showTestPasswordScreenEvent = consumed,
        showLogoutConfirmationEvent = consumed,
        unreadNotificationsCount = notificationCount,
    )

    // No account rows and no privacy suite rows, so that the buttons at the end of the lazy list
    // are on the screen and composed.
    private fun shortMenuUiState(isSwitchAccountEnabled: Boolean) =
        createDefaultMenuUiState().copy(
            myAccountItems = persistentListOf(),
            privacySuiteItems = emptyMap(),
            isSwitchAccountEnabled = isSwitchAccountEnabled,
        )

    private val offerBanner = SubscriptionOfferBannerUiModel(
        campaignName = LocalizedText.Literal("Black Friday"),
        discountPercentage = 50,
        formattedPrice = "€4.99",
        planNameRes = sharedR.string.pro1_account,
        validUntil = System.currentTimeMillis() / 1000L + 28L * 24L * 3600L,
        campaignId = 90210L,
    )

    private fun accountItem(subTitle: MutableStateFlow<String?>?) = NavDrawerItem.Account(
        destination = TestDestination,
        icon = Icons.Default.Settings,
        title = android.R.string.ok,
        subTitle = subTitle,
    )

    private fun setupRuleWithAccountItems(
        vararg items: NavDrawerItem.Account,
        navigateToFeature: (NavKey) -> Unit = {},
    ) = setupRule(
        uiState = createDefaultMenuUiState().copy(
            myAccountItems = items.toList().toImmutableList()
        ),
        navigateToFeature = navigateToFeature,
    )

    @Test
    fun `test that the account row subtitle shimmers while it has no value yet`() {
        setupRuleWithAccountItems(accountItem(MutableStateFlow(null)))

        composeRule.onNodeWithTag(ACCOUNT_ITEM_SUBTITLE_SHIMMER, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the account row subtitle replaces the shimmer once the value arrives`() {
        setupRuleWithAccountItems(accountItem(MutableStateFlow("2 MB")))

        composeRule.onNodeWithTag(ACCOUNT_ITEM_SUBTITLE_SHIMMER, useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithText("2 MB").assertIsDisplayed()
    }

    @Test
    fun `test that an account row without a subtitle flow does not shimmer`() {
        setupRuleWithAccountItems(accountItem(subTitle = null))

        composeRule.onNodeWithTag(ACCOUNT_ITEM_SUBTITLE_SHIMMER, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a shimmering account row is exactly as tall as a loaded row with no action button`() {
        setupRuleWithAccountItems(
            accountItem(MutableStateFlow(null)),
            accountItem(MutableStateFlow("2 MB")),
        )

        val rows = composeRule.onAllNodesWithTag(ACCOUNT_ITEM, useUnmergedTree = true)

        assertThat(rows[0].getBoundsInRoot().height).isEqualTo(rows[1].getBoundsInRoot().height)
    }

    @Test
    fun `test that a shimmering account row without an action button still navigates when clicked`() {
        val destinations = mutableListOf<NavKey>()
        setupRuleWithAccountItems(
            accountItem(MutableStateFlow(null)),
            navigateToFeature = { destinations.add(it) },
        )

        composeRule.onNodeWithTag(ACCOUNT_ITEM, useUnmergedTree = true)
            .assertIsEnabled()
            .performClick()

        assertThat(destinations).containsExactly(TestDestination)
    }

    @Test
    fun `test that toolbar is displayed`() {
        setupRule()
        composeRule.onNodeWithTag(TOOLBAR).assertIsDisplayed()
    }

    @Test
    fun `test that offer banner is not displayed when there is no offer`() {
        setupRule()
        composeRule.onNodeWithTag(OFFER_BANNER).assertDoesNotExist()
    }

    @Test
    fun `test that offer banner is displayed when an offer exists`() {
        setupRule(uiState = createDefaultMenuUiState().copy(offerBanner = offerBanner))

        composeRule.onNodeWithTag(OFFER_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("Black Friday · Get 50% off").assertIsDisplayed()
        composeRule.onNodeWithText("€4.99/month for Pro I").assertIsDisplayed()
    }

    @Test
    fun `test that offer banner is not displayed when the offer has expired`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                offerBanner = offerBanner.copy(
                    validUntil = System.currentTimeMillis() / 1000L - 3600L,
                ),
            )
        )

        composeRule.onNodeWithTag(OFFER_BANNER).assertDoesNotExist()
        composeRule.onNodeWithText("Black Friday · Get 50% off").assertDoesNotExist()
    }

    @Test
    fun `test that offer banner button navigates to the subscription offer screen`() {
        val navigateToFeature = mock<(NavKey) -> Unit>()
        setupRule(
            uiState = createDefaultMenuUiState().copy(offerBanner = offerBanner),
            navigateToFeature = navigateToFeature,
        )

        composeRule.onNodeWithTag(TEST_TAG_OFFER_BANNER_BUTTON).performClick()

        verify(navigateToFeature).invoke(
            SubscriptionOfferNavKey(SubscriptionOfferSource.MenuBanner)
        )
    }

    @Test
    fun `test that offer banner dismiss icon invokes the dismiss callback`() {
        val onOfferBannerDismissed = mock<() -> Unit>()
        setupRule(
            uiState = createDefaultMenuUiState().copy(offerBanner = offerBanner),
            onOfferBannerDismissed = onOfferBannerDismissed,
        )

        composeRule.onNodeWithTag(TEST_TAG_OFFER_BANNER_DISMISS).performClick()

        verify(onOfferBannerDismissed).invoke()
    }

    @Test
    fun `test that notification icon is displayed`() {
        setupRule()
        composeRule.onNodeWithTag(NOTIFICATION_ICON).assertIsDisplayed()
    }

    @Test
    fun `test that my account items are displayed`() {
        setupRule()
        composeRule.onNodeWithTag(MY_ACCOUNT_ITEM).assertIsDisplayed()
    }

    @Test
    fun `test that user name is displayed in profile section`() {
        setupRule()
        composeRule.onNodeWithText("Test User").assertIsDisplayed()
    }

    @Test
    fun `test that user email is displayed in profile section`() {
        setupRule()
        composeRule.onNodeWithText("test@example.com").assertIsDisplayed()
    }

    @Test
    fun `test that avatar is displayed in profile section`() {
        setupRule()
        composeRule.onNodeWithTag(AVATAR, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that avatar is displayed when avatarContent is null with name fallback`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                name = "Alice",
                avatarContent = null,
            )
        )
        composeRule.onNodeWithTag(AVATAR, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Alice").assertIsDisplayed()
    }

    @Test
    fun `test that avatar is displayed when avatarContent is provided`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                avatarContent = TextAvatarContent(
                    avatarText = "J",
                    backgroundColor = 0,
                    showBorder = false,
                    textSize = 18.sp,
                ),
            )
        )
        composeRule.onNodeWithTag(AVATAR, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that avatar is displayed when name is null showing fallback initial`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                name = null,
                avatarContent = null,
            )
        )
        composeRule.onNodeWithTag(AVATAR, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that account items are displayed`() {
        setupRule()
        composeRule.onAllNodesWithTag(ACCOUNT_ITEM).assertCountEquals(myAccountItems.size)
    }

    @Test
    fun `test that privacy suite header is displayed`() {
        setupRule()
        composeRule.onNodeWithTag(PRIVACY_SUITE_HEADER).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `test that privacy suite items are displayed when expanded`() {
        setupRule()
        composeRule.onNodeWithTag(PRIVACY_SUITE_HEADER).performScrollTo()
        composeRule.onAllNodesWithTag(PRIVACY_SUITE_ITEM).assertCountEquals(privacySuiteItems.size)
    }

    @Test
    fun `test that UI displays correctly with empty account items`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                myAccountItems = persistentListOf()
            )
        )
        composeRule.onNodeWithTag(TOOLBAR).assertIsDisplayed()
        composeRule.onNodeWithTag(MY_ACCOUNT_ITEM).assertIsDisplayed()
        composeRule.onNodeWithTag(LOGOUT_BUTTON).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `test that UI displays correctly with empty privacy suite items`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                privacySuiteItems = emptyMap()
            )
        )
        composeRule.onNodeWithTag(TOOLBAR).assertIsDisplayed()
        composeRule.onNodeWithTag(MY_ACCOUNT_ITEM).assertIsDisplayed()
        composeRule.onNodeWithTag(PRIVACY_SUITE_HEADER).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(LOGOUT_BUTTON).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "es")
    fun `test that the logout button shows the translated text when the app language is not English`() {
        setupRule(uiState = shortMenuUiState(isSwitchAccountEnabled = false))

        composeRule.onNodeWithTag(LOGOUT_BUTTON)
            .performScrollTo()
            .assertTextEquals(composeRule.activity.getString(sharedR.string.action_logout))
    }

    @Test
    fun `test that the switch account button is not shown when switch account is disabled`() {
        setupRule(uiState = shortMenuUiState(isSwitchAccountEnabled = false))

        composeRule.onNodeWithTag(LOGOUT_BUTTON).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(SWITCH_ACCOUNT_BUTTON).assertDoesNotExist()
    }

    @Test
    fun `test that the switch account button click calls onSwitchAccountClicked`() {
        val onSwitchAccountClicked = mock<() -> Unit>()
        setupRule(
            uiState = shortMenuUiState(isSwitchAccountEnabled = true),
            onSwitchAccountClicked = onSwitchAccountClicked,
        )

        composeRule.onNodeWithTag(SWITCH_ACCOUNT_BUTTON).performScrollTo().performClick()

        verify(onSwitchAccountClicked).invoke()
    }

    @Test
    fun `test that the switch account button is disabled when offline`() {
        setupRule(
            uiState = shortMenuUiState(isSwitchAccountEnabled = true)
                .copy(isConnectedToNetwork = false)
        )

        composeRule.onNodeWithTag(SWITCH_ACCOUNT_BUTTON).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `test that the switch account button is disabled when the email is not loaded`() {
        setupRule(uiState = shortMenuUiState(isSwitchAccountEnabled = true).copy(email = null))

        composeRule.onNodeWithTag(SWITCH_ACCOUNT_BUTTON).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `test that the switch account sheet is shown when it is visible`() {
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                isSwitchAccountEnabled = true,
                isSwitchAccountSheetVisible = true,
            )
        )

        composeRule.onNodeWithTag(SWITCH_ACCOUNT_SHEET_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the remove account dialog is not shown when no account is pending removal`() {
        setupRule()

        composeRule.onNodeWithTag(RemoveAccountDialogTestTags.DIALOG).assertDoesNotExist()
    }

    @Test
    fun `test that a click on remove in the remove account dialog calls onRemoveAccountConfirmed`() {
        val onRemoveAccountConfirmed = mock<() -> Unit>()
        setupRule(
            uiState = createDefaultMenuUiState().copy(accountHandlePendingRemoval = "handle"),
            onRemoveAccountConfirmed = onRemoveAccountConfirmed,
        )

        composeRule.onNodeWithTag(RemoveAccountDialogTestTags.REMOVE_BUTTON).performClick()

        verify(onRemoveAccountConfirmed).invoke()
    }

    @Test
    fun `test that a click on cancel in the remove account dialog calls onRemoveAccountDialogDismissed`() {
        val onRemoveAccountDialogDismissed = mock<() -> Unit>()
        setupRule(
            uiState = createDefaultMenuUiState().copy(accountHandlePendingRemoval = "handle"),
            onRemoveAccountDialogDismissed = onRemoveAccountDialogDismissed,
        )

        composeRule.onNodeWithTag(RemoveAccountDialogTestTags.CANCEL_BUTTON).performClick()

        verify(onRemoveAccountDialogDismissed).invoke()
    }

    @Test
    fun `test that logout button click triggers logout callback`() {
        val onLogoutClicked = mock<() -> Unit>()
        setupRule(
            uiState = createDefaultMenuUiState().copy(
                privacySuiteItems = emptyMap()
            ), onLogoutClicked = onLogoutClicked

        )
        composeRule.onNodeWithTag(LOGOUT_BUTTON).performScrollTo().performClick()
        verify(onLogoutClicked).invoke()
        assertThat(analyticsRule.events).contains(LogoutButtonPressedEvent)
    }

    @Test
    fun `test that test password screen event triggers navigation and reset callback`() {
        val navigateToFeature = mock<(NavKey) -> Unit>()
        val onResetTestPasswordScreenEvent = mock<() -> Unit>()

        setupRule(
            uiState = createDefaultMenuUiState().copy(
                showTestPasswordScreenEvent = triggered
            ),
            navigateToFeature = navigateToFeature,
            onResetTestPasswordScreenEvent = onResetTestPasswordScreenEvent
        )

        // Wait for the event to be processed
        composeRule.waitForIdle()

        verify(navigateToFeature).invoke(any())
        verify(onResetTestPasswordScreenEvent).invoke()
    }

    @Test
    fun `test that consumed test password screen event does not trigger navigation or reset callback`() {
        val navigateToFeature = mock<(NavKey) -> Unit>()
        val onResetTestPasswordScreenEvent = mock<() -> Unit>()

        setupRule(
            uiState = createDefaultMenuUiState().copy(
                showTestPasswordScreenEvent = consumed
            ),
            navigateToFeature = navigateToFeature,
            onResetTestPasswordScreenEvent = onResetTestPasswordScreenEvent
        )

        composeRule.waitForIdle()

        verify(navigateToFeature, never()).invoke(any())
        verify(onResetTestPasswordScreenEvent, never()).invoke()
    }

    @Test
    fun `test that logout confirmation event triggers navigation and reset callback`() {
        val navigateToFeature = mock<(NavKey) -> Unit>()
        val onResetLogoutConfirmationEvent = mock<() -> Unit>()

        setupRule(
            uiState = createDefaultMenuUiState().copy(
                showLogoutConfirmationEvent = triggered
            ),
            navigateToFeature = navigateToFeature,
            onResetLogoutConfirmationEvent = onResetLogoutConfirmationEvent
        )

        // Wait for the event to be processed
        composeRule.waitForIdle()

        verify(navigateToFeature).invoke(any())
        verify(onResetLogoutConfirmationEvent).invoke()
    }

    @Test
    fun `test that consumed logout confirmation event does not trigger navigation or reset callback`() {
        val navigateToFeature = mock<(NavKey) -> Unit>()
        val onResetLogoutConfirmationEvent = mock<() -> Unit>()

        setupRule(
            uiState = createDefaultMenuUiState().copy(
                showLogoutConfirmationEvent = consumed
            ),
            navigateToFeature = navigateToFeature,
            onResetLogoutConfirmationEvent = onResetLogoutConfirmationEvent
        )

        composeRule.waitForIdle()

        verify(navigateToFeature, never()).invoke(any())
        verify(onResetLogoutConfirmationEvent, never()).invoke()
    }

    @Test
    fun `test that item badge is updated when flow is updated`() {
        setupRule()
        composeRule.onNodeWithTag(BADGE, useUnmergedTree = true).assertDoesNotExist()
        badgeFlow.value = DefaultNumberBadge(1)
        composeRule.onNodeWithTag(BADGE, useUnmergedTree = true).assertTextEquals("1")
    }

    @Test
    fun `test that notification badge is shown when notification count is greater than 0`() {
        setupRule(createDefaultMenuUiState(1))
        composeRule.onNodeWithTag(NOTIFICATION_BADGE, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(NOTIFICATION_BADGE, useUnmergedTree = true).assertTextEquals("1")
    }

    @Test
    fun `test that notification badge is not shown when notification count is 0`() {
        setupRule(createDefaultMenuUiState(0))
        composeRule.onNodeWithTag(NOTIFICATION_BADGE, useUnmergedTree = true).assertIsNotDisplayed()
    }

    private companion object {
        // The test tags of the sheet are internal to :feature:auth, so the test repeats the value of
        // `SwitchAccountBottomSheetTestTags.SHEET`.
        const val SWITCH_ACCOUNT_SHEET_TAG = "switch_account_bottom_sheet"
    }
}