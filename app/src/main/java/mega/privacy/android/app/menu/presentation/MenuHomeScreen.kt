package mega.privacy.android.app.menu.presentation

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.badge.NotificationBadge
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.button.SecondaryFilledButton
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.components.list.SecondaryHeaderListItem
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.extensions.LaunchedOncePerAppEffect
import mega.android.core.ui.modifiers.shimmerEffect
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.extensions.launchUrl
import mega.privacy.android.app.menu.navigation.CurrentPlanItem
import mega.privacy.android.app.menu.navigation.RubbishBinItem
import mega.privacy.android.app.menu.navigation.StorageItem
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
import mega.privacy.android.feature.auth.presentation.accountswitch.view.RemoveAccountDialog
import mega.privacy.android.feature.auth.presentation.accountswitch.view.SwitchAccountBottomSheet
import mega.privacy.android.feature.payment.components.OfferBanner
import mega.privacy.android.feature.payment.components.rememberOfferExpired
import mega.privacy.android.shared.account.presentation.widget.view.Avatar
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.NavDrawerItem
import mega.privacy.android.navigation.destination.MyAccountNavKey
import mega.privacy.android.navigation.destination.NotificationsNavKey
import mega.privacy.android.navigation.destination.SubscriptionOfferNavKey
import mega.privacy.android.navigation.destination.LogoutConfirmationDialogM3NavKey
import mega.privacy.android.navigation.destination.TestPasswordNavKey
import mega.privacy.android.navigation.payment.SubscriptionOfferSource
import mega.privacy.android.shared.original.core.ui.utils.composeLet
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.thirdpartylib.twemoji.EmojiUtilsShortcodes
import mega.privacy.mobile.analytics.event.LogoutButtonPressedEvent
import mega.privacy.mobile.analytics.event.MenuSubscriptionOfferBannerDismissButtonPressedEvent
import mega.privacy.mobile.analytics.event.MenuSubscriptionOfferBannerDisplayedEvent
import mega.privacy.mobile.analytics.event.MenuSubscriptionOfferBannerPressedEvent
import mega.privacy.mobile.analytics.event.MyAccountProfileNavigationItemEvent
import mega.privacy.mobile.analytics.event.NotificationsEntryButtonPressedEvent
import mega.privacy.mobile.analytics.event.PrivacySuiteCollapsedEvent
import mega.privacy.mobile.analytics.event.PrivacySuiteExpandedEvent
import mega.privacy.mobile.navigation.snowflake.NavigationBadge

@Composable
fun MenuHomeScreen(
    navigateToFeature: (NavKey) -> Unit,
    viewModel: MenuViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    MenuHomeScreenUi(
        uiState = uiState,
        navigateToFeature = navigateToFeature,
        onLogoutClicked = viewModel::logout,
        onResetTestPasswordScreenEvent = viewModel::resetTestPasswordScreenEvent,
        onResetLogoutConfirmationEvent = viewModel::resetLogoutConfirmationEvent,
        onOfferBannerDismissed = viewModel::dismissOfferBanner,
        onSwitchAccountClicked = viewModel::showSwitchAccountSheet,
        onSwitchAccountSheetDismissed = viewModel::hideSwitchAccountSheet,
        onAccountSelected = viewModel::onAccountSelected,
        onAddNewAccountClicked = viewModel::hideSwitchAccountSheet,
        onRemoveAccountClicked = viewModel::onRemoveAccountClicked,
        onRemoveAccountConfirmed = viewModel::dismissRemoveAccountDialog,
        onRemoveAccountDialogDismissed = viewModel::dismissRemoveAccountDialog,
    )
}

@Composable
fun MenuHomeScreenUi(
    uiState: MenuUiState,
    navigateToFeature: (NavKey) -> Unit,
    onLogoutClicked: () -> Unit,
    onResetTestPasswordScreenEvent: () -> Unit,
    onResetLogoutConfirmationEvent: () -> Unit,
    onOfferBannerDismissed: () -> Unit = {},
    onSwitchAccountClicked: () -> Unit = {},
    onSwitchAccountSheetDismissed: () -> Unit = {},
    onAccountSelected: (handle: String) -> Unit = {},
    onAddNewAccountClicked: () -> Unit = {},
    onRemoveAccountClicked: (handle: String) -> Unit = {},
    onRemoveAccountConfirmed: () -> Unit = {},
    onRemoveAccountDialogDismissed: () -> Unit = {},
) {
    var isPrivacySuiteExpanded by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    EventEffect(
        event = uiState.showTestPasswordScreenEvent,
        onConsumed = onResetTestPasswordScreenEvent
    ) {
        navigateToFeature(TestPasswordNavKey(isLogoutMode = true))
    }

    EventEffect(
        event = uiState.showLogoutConfirmationEvent,
        onConsumed = onResetLogoutConfirmationEvent
    ) {
        navigateToFeature(LogoutConfirmationDialogM3NavKey)
    }

    val activeOfferBanner = uiState.offerBanner
        ?.takeUnless { rememberOfferExpired(it.validUntil) }

    @OptIn(ExperimentalMaterial3Api::class)
    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            MegaTopAppBar(
                modifier = Modifier
                    .testTag(TOOLBAR),
                title = "",
                trailingIcons = {
                    Box(contentAlignment = Alignment.TopEnd) {
                        IconButton(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(NOTIFICATION_ICON),
                            enabled = uiState.isConnectedToNetwork,
                            onClick = {
                                navigateToFeature(NotificationsNavKey)
                                Analytics.tracker.trackEvent(NotificationsEntryButtonPressedEvent)
                            }
                        ) {
                            MegaIcon(
                                painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Bell),
                                tint = if (uiState.isConnectedToNetwork) IconColor.Secondary else IconColor.Disabled,
                                contentDescription = "Notification Icon",
                            )
                        }
                        if (uiState.unreadNotificationsCount > 0 && uiState.isConnectedToNetwork) {
                            NotificationBadge(
                                uiState.unreadNotificationsCount,
                                modifier = Modifier
                                    .padding(end = 8.dp, top = 4.dp)
                                    .testTag(NOTIFICATION_BADGE),
                            )
                        }
                    }
                },
                navigationType = AppBarNavigationType.None
            )
        },
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth(),
            contentPadding = paddingValues,
        )
        {
            item(key = "${uiState.name} ${uiState.email} ${uiState.lastModifiedTime}") {
                val emojifiedName = remember(uiState.name) {
                    uiState.name?.let { EmojiUtilsShortcodes.emojify(it) }.orEmpty()
                }
                FlexibleLineListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(MY_ACCOUNT_ITEM),
                    title = emojifiedName,
                    subtitle = uiState.email.orEmpty(),
                    leadingElement = {
                        Avatar(
                            modifier = Modifier.testTag(AVATAR),
                            content = uiState.avatarContent ?: TextAvatarContent(
                                avatarText = uiState.name?.trim()?.firstOrNull()?.uppercaseChar()
                                    ?.toString()
                                    ?: "?",
                                backgroundColor = 0,
                                showBorder = false,
                                textSize = 18.sp,
                            )
                        )
                    },
                    enableClick = uiState.isConnectedToNetwork,
                    trailingElement = {
                        MegaIcon(
                            painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.ChevronRight),
                            tint = if (uiState.isConnectedToNetwork) IconColor.Secondary else IconColor.Disabled,
                            contentDescription = "arrow right",
                        )
                    },
                    onClickListener = {
                        navigateToFeature(MyAccountNavKey())
                        Analytics.tracker.trackEvent(MyAccountProfileNavigationItemEvent)
                    }
                )
            }

            activeOfferBanner?.let { offerBanner ->
                item(key = OFFER_BANNER) {
                    // Once per process: the list item recomposes each time it is scrolled back
                    // into view, which would otherwise inflate the impression count.
                    LaunchedOncePerAppEffect(MENU_OFFER_BANNER_IMPRESSION_KEY) {
                        Analytics.tracker.trackEvent(MenuSubscriptionOfferBannerDisplayedEvent)
                    }
                    OfferBanner(
                        title = stringResource(
                            sharedR.string.home_offer_banner_title,
                            offerBanner.campaignName.text,
                            offerBanner.discountPercentage,
                        ),
                        subtitle = stringResource(
                            sharedR.string.home_offer_banner_subtitle,
                            offerBanner.formattedPrice,
                            stringResource(offerBanner.planNameRes),
                        ),
                        validUntil = offerBanner.validUntil,
                        actionButtonText = stringResource(sharedR.string.home_offer_banner_button),
                        onActionClick = {
                            Analytics.tracker.trackEvent(MenuSubscriptionOfferBannerPressedEvent)
                            navigateToFeature(
                                SubscriptionOfferNavKey(SubscriptionOfferSource.MenuBanner)
                            )
                        },
                        onDismissClick = {
                            Analytics.tracker.trackEvent(
                                MenuSubscriptionOfferBannerDismissButtonPressedEvent
                            )
                            onOfferBannerDismissed()
                        },
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag(OFFER_BANNER),
                    )
                }
            }

            items(
                items = uiState.myAccountItems
            ) { item ->
                AccountItem(
                    item = item,
                    enable = uiState.isConnectedToNetwork
                            || item.availableOffline
                            || item.destination::class in uiState.offlineAvailableDestinations,
                    onNavigate = {
                        navigateToFeature(item.destination)
                        item.analyticsEventIdentifier?.let { Analytics.tracker.trackEvent(it) }
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                PrivacySuiteHeader(isExpanded = isPrivacySuiteExpanded, onClick = {
                    coroutineScope.launch {
                        val wasExpanded = isPrivacySuiteExpanded
                        isPrivacySuiteExpanded = !isPrivacySuiteExpanded

                        // Scroll to bottom only when expanding
                        if (wasExpanded) {
                            Analytics.tracker.trackEvent(PrivacySuiteCollapsedEvent)
                        } else {
                            val itemCount = listState.layoutInfo.totalItemsCount
                            if (itemCount > 0) {
                                listState.animateScrollToItem(itemCount - 1)
                            }
                            Analytics.tracker.trackEvent(PrivacySuiteExpandedEvent)
                        }
                    }
                })
                Spacer(modifier = Modifier.height(16.dp))
            }
            item {
                AnimatedVisibility(
                    visible = isPrivacySuiteExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        uiState.privacySuiteItems.values.forEach { item ->
                            PrivacySuiteItem(
                                enabled = uiState.isConnectedToNetwork,
                                item = item,
                                onNavigate = {
                                    item.appPackage?.let { appPackage ->
                                        openInSpecificApp(
                                            context = context,
                                            link = item.link,
                                            packageName = appPackage
                                        )
                                    } ?: context.launchUrl(item.link)
                                    item.analyticsEventIdentifier?.let {
                                        Analytics.tracker.trackEvent(it)
                                    }
                                }
                            )

                        }
                    }
                }
            }

            if (uiState.isSwitchAccountEnabled) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SwitchAccountButton(
                            enabled = uiState.isSwitchAccountButtonEnabled,
                            onClick = onSwitchAccountClicked,
                        )
                    }
                }
            }

            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    LogoutButton(
                        enabled = uiState.isConnectedToNetwork,
                        isLoggingOut = uiState.isLoggingOut,
                    ) {
                        onLogoutClicked()
                        Analytics.tracker.trackEvent(LogoutButtonPressedEvent)
                    }
                }
            }
        }
    }

    if (uiState.isSwitchAccountSheetVisible) {
        @OptIn(ExperimentalMaterial3Api::class)
        SwitchAccountBottomSheet(
            accounts = uiState.registeredAccounts,
            currentAccountHandle = uiState.currentAccountHandle,
            isLoading = uiState.isLoadingRegisteredAccounts,
            switchingAccountHandle = null,
            isRemoveAccountEnabled = true,
            onAccountSelected = onAccountSelected,
            onRemoveAccountClicked = onRemoveAccountClicked,
            onAddNewAccountClicked = onAddNewAccountClicked,
            onDismissSheet = onSwitchAccountSheetDismissed,
        )
    }

    if (uiState.accountHandlePendingRemoval != null) {
        RemoveAccountDialog(
            onRemoveClicked = onRemoveAccountConfirmed,
            onDismiss = onRemoveAccountDialogDismissed,
        )
    }
}

@Composable
private fun SwitchAccountButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    SecondaryFilledButton(
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .testTag(SWITCH_ACCOUNT_BUTTON),
        text = stringResource(sharedR.string.switch_account_menu_button),
        onClick = onClick,
    )
}


@Composable
private fun AccountItem(
    item: NavDrawerItem.Account,
    enable: Boolean,
    onNavigate: () -> Unit,
) {
    val hasActionLabel = item.actionLabel != null
    val subtitle by item.subTitle?.collectAsState(null) ?: remember { mutableStateOf(null) }
    val badge by item.badge?.collectAsState(null) ?: remember { mutableStateOf(null) }
    // A subtitle flow with no value yet, as opposed to a row that has no subtitle at all.
    val isSubtitleLoading = item.subTitle != null && subtitle == null

    val leadingElement: @Composable () -> Unit = {
        MegaIcon(
            painter = rememberVectorPainter(item.icon),
            tint = if (enable) IconColor.Primary else IconColor.Disabled,
            contentDescription = null
        )
    }
    val trailingElement: @Composable () -> Unit = {
        item.actionLabel?.let { actionLabelResId ->
            if (actionLabelResId > 0) {
                PrimaryFilledButton(
                    modifier = Modifier
                        .wrapContentSize(),
                    text = stringResource(id = actionLabelResId),
                    isLoading = false,
                    enabled = enable,
                    onClick = onNavigate,
                )
            }
        } ?: MegaIcon(
            painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.ChevronRight),
            tint = if (enable) IconColor.Secondary else IconColor.Disabled,
            contentDescription = "arrow right",
        )
    }
    val titleTrailingElement = badge?.composeLet { count ->
        NavigationBadge(
            navigationBadge = count,
            small = false,
            modifier = Modifier.testTag(BADGE)
        )
    }

    if (isSubtitleLoading) {
        AccountItemSubtitleLoading(
            title = stringResource(id = item.title),
            enable = enable,
            enableClick = hasActionLabel.not() && enable,
            onClickListener = onNavigate,
            leadingElement = leadingElement,
            trailingElement = trailingElement,
            titleTrailingElement = titleTrailingElement,
        )
    } else {
        FlexibleLineListItem(
            enable = enable,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(ACCOUNT_ITEM),
            title = stringResource(id = item.title),
            subtitle = subtitle,
            leadingElement = { leadingElement() },
            trailingElement = trailingElement,
            enableClick = hasActionLabel.not() && enable,
            onClickListener = onNavigate,
            titleTrailingElement = titleTrailingElement,
        )
    }
}

/** The loaded row's twin, with a placeholder in place of its subtitle. */
@Composable
private fun AccountItemSubtitleLoading(
    title: String,
    enable: Boolean,
    enableClick: Boolean,
    onClickListener: () -> Unit,
    leadingElement: @Composable () -> Unit,
    trailingElement: @Composable () -> Unit,
    titleTrailingElement: (@Composable () -> Unit)?,
) {
    GenericListItem(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LIST_ITEM_MIN_HEIGHT)
            .testTag(ACCOUNT_ITEM),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        enableClick = enableClick,
        onClickListener = onClickListener,
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MegaText(
                    text = title,
                    textColor = if (enable) TextColor.Primary else TextColor.Disabled,
                    style = AppTheme.typography.bodyLarge,
                    overflow = TextOverflow.Ellipsis,
                )
                titleTrailingElement?.invoke()
            }
        },
        subtitle = {
            Box(contentAlignment = Alignment.CenterStart) {
                // Holds the row at its loaded height so the list does not shift.
                MegaText(
                    text = " ",
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium,
                )
                Spacer(
                    modifier = Modifier
                        .width(SUBTITLE_SHIMMER_WIDTH)
                        .height(16.dp)
                        .shimmerEffect()
                        .testTag(ACCOUNT_ITEM_SUBTITLE_SHIMMER)
                )
            }
        },
        leadingElement = {
            Box(
                modifier = Modifier
                    .size(LEADING_ELEMENT_SIZE)
                    .align(Alignment.CenterVertically),
            ) {
                leadingElement()
            }
        },
        trailingElement = trailingElement,
    )
}

@Composable
private fun PrivacySuiteHeader(isExpanded: Boolean, onClick: () -> Unit) {
    SecondaryHeaderListItem(
        modifier = Modifier.testTag(PRIVACY_SUITE_HEADER),
        text = stringResource(sharedR.string.general_mega_privacy_suite),
        secondaryRightIconRes = if (isExpanded) IconPackR.drawable.ic_chevron_up_small_regular_outline else IconPackR.drawable.ic_chevron_down_small_regular_outline,
        onClickListener = onClick
    )
}

@Composable
private fun PrivacySuiteItem(
    enabled: Boolean,
    item: NavDrawerItem.PrivacySuite,
    onNavigate: () -> Unit,
) {
    FlexibleLineListItem(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PRIVACY_SUITE_ITEM),
        title = stringResource(id = item.title),
        subtitle = stringResource(id = item.subTitle),
        leadingElement = {
            MegaIcon(
                painter = rememberVectorPainter(item.icon),
                contentDescription = null
            )
        },
        enable = enabled,
        enableClick = enabled,
        trailingElement = {
            MegaIcon(
                painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.ExternalLink),
                tint = if (enabled) IconColor.Secondary else IconColor.Disabled,
                contentDescription = null,
            )
        },
        onClickListener = onNavigate
    )
}

@Composable
private fun LogoutButton(
    enabled: Boolean,
    isLoggingOut: Boolean,
    onLogoutClicked: () -> Unit,
) {
    SecondaryFilledButton(
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .testTag(LOGOUT_BUTTON),
        text = "Log out",
        onClick = onLogoutClicked,
        isLoading = isLoggingOut
    )
}

@CombinedThemePreviews
@Composable
private fun MenuHomeScreenUiAccountRowsLoadingPreview() {
    fun loadingRow(item: NavDrawerItem.Account, actionLabel: Int? = null) =
        NavDrawerItem.Account(
            destination = item.destination,
            icon = item.icon,
            title = item.title,
            subTitle = MutableStateFlow(null),
            actionLabel = actionLabel,
        )

    AndroidThemeForPreviews {
        MenuHomeScreenUi(
            uiState = MenuUiState(
                name = "John Doe",
                email = "john.doe@example.com",
                myAccountItems = persistentListOf(
                    loadingRow(CurrentPlanItem, actionLabel = 0),
                    loadingRow(StorageItem),
                    loadingRow(RubbishBinItem),
                ),
                analyticsEventIdentifier = null,
            ),
            navigateToFeature = {},
            onLogoutClicked = {},
            onResetTestPasswordScreenEvent = {},
            onResetLogoutConfirmationEvent = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun MenuHomeScreenUiPreview(
    @PreviewParameter(BooleanProvider::class) showBadge: Boolean,
) {
    AndroidThemeForPreviews {
        MenuHomeScreenUi(
            uiState = MenuUiState(
                name = "John Doe",
                email = "john.doe@example.com",
                unreadNotificationsCount = if (showBadge) 2 else 0,
                analyticsEventIdentifier = null,
            ),
            navigateToFeature = {},
            onLogoutClicked = {},
            onResetTestPasswordScreenEvent = {},
            onResetLogoutConfirmationEvent = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun MenuHomeScreenUiSwitchAccountPreview() {
    AndroidThemeForPreviews {
        MenuHomeScreenUi(
            uiState = MenuUiState(
                name = "John Doe",
                email = "john.doe@example.com",
                analyticsEventIdentifier = null,
                isSwitchAccountEnabled = true,
            ),
            navigateToFeature = {},
            onLogoutClicked = {},
            onResetTestPasswordScreenEvent = {},
            onResetLogoutConfirmationEvent = {},
        )
    }
}

private fun openInSpecificApp(context: Context, link: String, packageName: String) {
    runCatching {
        Intent(Intent.ACTION_VIEW, Uri.parse(link)).apply {
            setPackage(packageName)
            context.startActivity(this)
        }
    }.onFailure {
        try {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=$packageName")
                )
            )
        } catch (_: Exception) {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                )
            )
        }
    }
}

internal object MenuHomeScreenUiTestTags {
    private const val MENU_HOME_SCREEN = "menu_home_screen"
    const val TOOLBAR = "$MENU_HOME_SCREEN:toolbar"
    const val MY_ACCOUNT_ITEM = "$MENU_HOME_SCREEN:my_account_item"
    const val NOTIFICATION_ICON = "$MENU_HOME_SCREEN:notification_icon"
    const val NOTIFICATION_BADGE = "$MENU_HOME_SCREEN:notification_badge"
    const val ACCOUNT_ITEM = "$MENU_HOME_SCREEN:account_item"
    const val PRIVACY_SUITE_HEADER = "$MENU_HOME_SCREEN:privacy_suite_header"
    const val PRIVACY_SUITE_ITEM = "$MENU_HOME_SCREEN:privacy_suite_item"
    const val LOGOUT_BUTTON = "$MENU_HOME_SCREEN:logout_button"
    const val SWITCH_ACCOUNT_BUTTON = "$MENU_HOME_SCREEN:switch_account_button"
    const val BADGE = "$MENU_HOME_SCREEN:badge"
    const val AVATAR = "$MENU_HOME_SCREEN:avatar"
    const val OFFER_BANNER = "$MENU_HOME_SCREEN:offer_banner"
    const val ACCOUNT_ITEM_SUBTITLE_SHIMMER = "$ACCOUNT_ITEM:subtitle_shimmer"
}

private const val MENU_OFFER_BANNER_IMPRESSION_KEY = "menu_subscription_offer_banner_impression"

private val LIST_ITEM_MIN_HEIGHT = 60.dp
private val LEADING_ELEMENT_SIZE = 32.dp

private val SUBTITLE_SHIMMER_WIDTH = 100.dp
