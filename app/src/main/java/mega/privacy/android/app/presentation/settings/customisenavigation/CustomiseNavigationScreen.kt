package mega.privacy.android.app.presentation.settings.customisenavigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.palm.composestateevents.consumed
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.button.TextOnlyButton
import mega.android.core.ui.components.card.RoundCard
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.list.MegaReorderableLazyColumn
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toggle.Toggle
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.modifiers.scrolledTopAppBarBackgroundColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.notificationsColor
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.NotificationsColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.presentation.settings.customisenavigation.model.CustomiseNavigationUiState
import mega.privacy.android.app.presentation.settings.customisenavigation.model.NavigationItemUiModel
import mega.privacy.android.app.presentation.settings.customisenavigation.model.addNavigationItem
import mega.privacy.android.app.presentation.settings.customisenavigation.model.isOverMaxNavigationItems
import mega.privacy.android.app.presentation.settings.customisenavigation.model.moveNavigationItem
import mega.privacy.android.app.presentation.settings.customisenavigation.model.removeNavigationItem
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.MaxOrderableMainNavItems
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.CustomiseNavigationItemAddedEvent
import mega.privacy.mobile.analytics.event.CustomiseNavigationItemRemovedEvent
import mega.privacy.mobile.analytics.event.CustomiseNavigationItemsReorderedEvent
import mega.privacy.mobile.analytics.event.CustomiseNavigationResetButtonPressedEvent
import mega.privacy.mobile.analytics.event.CustomiseNavigationSaveButtonPressedEvent

/**
 * Test tags for the Customise navigation settings screen.
 */
internal object CustomiseNavigationScreenTestTags {
    private const val PREFIX = "customise_navigation_screen"
    const val PREVIEW_BAR = "$PREFIX:row_preview_bar"
    const val TOO_MANY_ITEMS_WARNING = "$PREFIX:banner_too_many_items"
    const val YOUR_NAVIGATION_CARD = "$PREFIX:card_your_navigation"
    const val ITEMS_COUNTER = "$PREFIX:text_items_counter"
    const val AVAILABLE_TO_ADD_CARD = "$PREFIX:card_available_to_add"
    const val SAVE_BUTTON = "$PREFIX:button_save"
    const val RESET_BUTTON = "$PREFIX:button_reset"

    fun navigationItemRow(id: String) = "$PREFIX:item_$id"

    fun previewBarItem(id: String) = "$PREFIX:preview_item_$id"
}

/**
 * Screen to customise the order and visibility of the main navigation bar items.
 */
@Composable
internal fun CustomiseNavigationScreen(
    state: CustomiseNavigationUiState,
    onBackPressed: () -> Unit,
    onSave: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        CustomiseNavigationUiState.Loading -> CustomiseNavigationScaffold(
            onBackPressed = onBackPressed,
            modifier = modifier,
        ) {}

        is CustomiseNavigationUiState.Data -> CustomiseNavigationContent(
            data = state,
            onBackPressed = onBackPressed,
            onSave = onSave,
            modifier = modifier,
        )
    }
}

/**
 * @param header Content that is part of the top app bar, below the title. The header must use
 * [scrolledTopAppBarBackgroundColor] so that its background changes to the scrolled top app bar
 * color at the same time as the top app bar when the content scrolls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomiseNavigationScaffold(
    onBackPressed: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = modifier.fillMaxSize(),
        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
        scrollToHideBehavior = null,
        topBar = {
            Column {
                MegaTopAppBar(
                    title = stringResource(sharedR.string.settings_customise_navigation_title),
                    navigationType = AppBarNavigationType.Back(onBackPressed),
                    subtitle = stringResource(sharedR.string.settings_customise_navigation_subtitle),
                )
                header()
            }
        },
        bottomBar = bottomBar,
        content = content,
    )
}

@Composable
private fun CustomiseNavigationContent(
    data: CustomiseNavigationUiState.Data,
    onBackPressed: () -> Unit,
    onSave: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingIds by rememberSaveable(stateSaver = PendingIdsSaver) {
        mutableStateOf(data.baseArrangement.map { it.id })
    }
    val allItems = remember(data.baseArrangement, data.availableItems) {
        data.baseArrangement + data.availableItems
    }
    val pendingItems = remember(pendingIds, allItems) {
        pendingIds.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
    }
    val availableItems = remember(pendingIds, allItems) {
        allItems.filterNot { it.id in pendingIds }
    }
    val baseIds = remember(data.baseArrangement) { data.baseArrangement.map { it.id } }

    CustomiseNavigationScaffold(
        onBackPressed = onBackPressed,
        modifier = modifier,
        header = {
            NavigationPreviewOrWarning(
                items = pendingItems,
                firstItem = data.firstItem,
                menuItem = data.menuItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .scrolledTopAppBarBackgroundColor()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                SubtleDivider(modifier = Modifier.fillMaxWidth())
                CustomiseNavigationFooter(
                    isSaveEnabled = pendingIds != baseIds && !isOverMaxNavigationItems(pendingIds),
                    onSave = {
                        Analytics.tracker.trackEvent(CustomiseNavigationSaveButtonPressedEvent)
                        onSave(pendingIds)
                    },
                    onReset = {
                        Analytics.tracker.trackEvent(CustomiseNavigationResetButtonPressedEvent)
                        pendingIds = data.defaultArrangementIds
                    },
                )
            }
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState()),
        ) {
            var arrangementBeforeDrag by remember { mutableStateOf<List<String>?>(null) }
            YourNavigationCard(
                items = pendingItems,
                firstItem = data.firstItem,
                menuItem = data.menuItem,
                onMove = { from, to -> pendingIds = pendingIds.moveNavigationItem(from, to) },
                onDragStarted = { arrangementBeforeDrag = pendingIds },
                onDragStopped = {
                    if (arrangementBeforeDrag != null && arrangementBeforeDrag != pendingIds) {
                        Analytics.tracker.trackEvent(CustomiseNavigationItemsReorderedEvent)
                    }
                    arrangementBeforeDrag = null
                },
                onItemDisabled = { id ->
                    pendingIds = pendingIds.removeNavigationItem(id)
                    trackItemToggled(id = id, isAdded = false)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (availableItems.isNotEmpty()) {
                AvailableToAddCard(
                    items = availableItems,
                    onItemEnabled = { id ->
                        pendingIds = pendingIds.addNavigationItem(id)
                        trackItemToggled(id = id, isAdded = true)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CustomiseNavigationFooter(
    isSaveEnabled: Boolean,
    onSave: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The scaffold does not inset the bottom bar. The horizontal insets must match the content
    // insets, so that Save aligns with the cards beside a landscape display cutout.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                )
            ),
    ) {
        PrimaryFilledButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON),
            text = stringResource(sharedR.string.general_action_save),
            enabled = isSaveEnabled,
            onClick = onSave,
        )
        TextOnlyButton(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 8.dp)
                .testTag(CustomiseNavigationScreenTestTags.RESET_BUTTON),
            text = stringResource(sharedR.string.home_configuration_screen_menu_reset_to_default),
            onClick = onReset,
        )
    }
}

/**
 * Shows the preview bar, or a warning in its place when [items] cannot be saved because the bar
 * cannot show all of them. The hidden one is still measured and both fill the taller height, so
 * that the cards below do not move when the warning replaces the preview bar.
 */
@Composable
private fun NavigationPreviewOrWarning(
    items: List<NavigationItemUiModel>,
    firstItem: NavigationItemUiModel,
    menuItem: NavigationItemUiModel,
    modifier: Modifier = Modifier,
) {
    val excessItemCount = items.size - MaxOrderableMainNavItems
    val isOverMax = excessItemCount > 0
    Box(modifier = modifier.height(IntrinsicSize.Max)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hiddenIf(isOverMax),
        ) {
            NavigationPreviewBar(
                items = items,
                firstItem = firstItem,
                menuItem = menuItem,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hiddenIf(!isOverMax),
        ) {
            TooManyItemsWarningBanner(
                excessItemCount = excessItemCount.coerceAtLeast(1),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun Modifier.hiddenIf(isHidden: Boolean): Modifier =
    if (isHidden) alpha(0f).clearAndSetSemantics {} else this

/**
 * Uses the layout of the Figma Banners component: 16 dp padding and no end space for a dismiss
 * button. The core-ui InlineWarningBanner has 24 dp padding and always keeps the end space, so
 * its body wraps and the banner is much taller than the preview bar that it replaces.
 */
@Composable
private fun TooManyItemsWarningBanner(
    excessItemCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(
                color = notificationsColor(NotificationsColor.NotificationWarning),
                shape = RoundedCornerShape(8.dp),
            )
            .padding(16.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag(CustomiseNavigationScreenTestTags.TOO_MANY_ITEMS_WARNING),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MegaIcon(
            imageVector = IconPack.Medium.Thin.Outline.AlertCircle,
            tint = SupportColor.Warning,
            modifier = Modifier.size(24.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MegaText(
                text = stringResource(sharedR.string.settings_customise_navigation_too_many_items_title),
                textColor = TextColor.Primary,
                style = AppTheme.typography.titleMedium,
            )
            MegaText(
                text = pluralStringResource(
                    sharedR.plurals.settings_customise_navigation_too_many_items_body,
                    MaxNavigationBarItems,
                    MaxNavigationBarItems,
                    excessItemCount,
                ),
                textColor = TextColor.Primary,
                style = AppTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun NavigationPreviewBar(
    items: List<NavigationItemUiModel>,
    firstItem: NavigationItemUiModel,
    menuItem: NavigationItemUiModel,
    modifier: Modifier = Modifier,
) {
    RoundCard(
        modifier = modifier.testTag(CustomiseNavigationScreenTestTags.PREVIEW_BAR),
        background = SurfaceColor.PageBackground,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavigationPreviewBarSegment(
                item = firstItem,
                modifier = Modifier.weight(1f),
            )
            items.forEach { item ->
                NavigationPreviewBarSegment(
                    item = item,
                    modifier = Modifier.weight(1f),
                )
            }
            NavigationPreviewBarSegment(
                item = menuItem,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NavigationPreviewBarSegment(
    item: NavigationItemUiModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.testTag(CustomiseNavigationScreenTestTags.previewBarItem(item.id)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MegaIcon(
            imageVector = item.icon,
            tint = IconColor.Secondary,
            modifier = Modifier.size(24.dp),
        )
        MegaText(
            text = stringResource(item.label),
            textColor = TextColor.Secondary,
            style = AppTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
private fun YourNavigationCard(
    items: List<NavigationItemUiModel>,
    firstItem: NavigationItemUiModel,
    menuItem: NavigationItemUiModel,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onDragStarted: () -> Unit,
    onDragStopped: () -> Unit,
    onItemDisabled: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    RoundCard(modifier = modifier.testTag(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD)) {
        Column {
            val selectedCount = items.size + PinnedNavigationItemCount
            CardHeader(
                title = stringResource(sharedR.string.settings_customise_navigation_your_navigation),
            ) {
                MegaText(
                    modifier = Modifier.testTag(CustomiseNavigationScreenTestTags.ITEMS_COUNTER),
                    text = stringResource(
                        sharedR.string.settings_customise_navigation_items_counter,
                        selectedCount,
                        MaxNavigationBarItems,
                    ),
                    textColor = if (selectedCount > MaxNavigationBarItems) {
                        TextColor.Warning
                    } else {
                        TextColor.Secondary
                    },
                    style = AppTheme.typography.bodyMedium,
                )
            }
            SubtleDivider()
            PinnedNavigationItemRow(
                item = firstItem,
                subtitle = stringResource(sharedR.string.settings_customise_navigation_start_screen),
            )
            MegaReorderableLazyColumn(
                items = items,
                key = { it.id },
                onMove = { from, to -> onMove(from.index, to.index) },
                onDragStarted = { _, _ -> onDragStarted() },
                onDragStopped = { onDragStopped() },
                modifier = Modifier.height(NavigationItemRowHeight * items.size),
            ) { item ->
                NavigationItemRow(
                    item = item,
                    subtitle = null,
                    isChecked = true,
                    isEnabled = true,
                    showDragHandle = true,
                    onToggled = { onItemDisabled(item.id) },
                )
            }
            PinnedNavigationItemRow(
                item = menuItem,
                subtitle = null,
            )
        }
    }
}

@Composable
private fun PinnedNavigationItemRow(
    item: NavigationItemUiModel,
    subtitle: String?,
) {
    NavigationItemRow(
        item = item,
        subtitle = subtitle,
        isChecked = true,
        isEnabled = false,
        showDragHandle = true,
        onToggled = null,
    )
}

@Composable
private fun AvailableToAddCard(
    items: List<NavigationItemUiModel>,
    onItemEnabled: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    RoundCard(
        modifier = modifier.testTag(CustomiseNavigationScreenTestTags.AVAILABLE_TO_ADD_CARD),
    ) {
        Column {
            CardHeader(
                title = stringResource(sharedR.string.settings_customise_navigation_available_to_add),
            )
            SubtleDivider()
            items.forEach { item ->
                NavigationItemRow(
                    item = item,
                    subtitle = null,
                    isChecked = false,
                    isEnabled = true,
                    showDragHandle = false,
                    onToggled = { onItemEnabled(item.id) },
                )
            }
        }
    }
}

@Composable
private fun CardHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingContent: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MegaText(
            modifier = Modifier.weight(1f),
            text = title,
            textColor = TextColor.Secondary,
            style = AppTheme.typography.bodyMedium,
        )
        trailingContent()
    }
}

@Composable
private fun NavigationItemRow(
    item: NavigationItemUiModel,
    subtitle: String?,
    isChecked: Boolean,
    isEnabled: Boolean,
    showDragHandle: Boolean,
    onToggled: (() -> Unit)?,
) {
    FlexibleLineListItem(
        modifier = Modifier
            .height(NavigationItemRowHeight)
            .testTag(CustomiseNavigationScreenTestTags.navigationItemRow(item.id)),
        title = stringResource(item.title),
        subtitle = subtitle,
        leadingElement = if (showDragHandle) {
            {
                MegaIcon(
                    imageVector = IconPack.Small.Thin.Outline.QueueLine,
                    tint = if (isEnabled) IconColor.Secondary else IconColor.Disabled,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(24.dp),
                )
            }
        } else {
            null
        },
        trailingElement = {
            Toggle(
                isChecked = isChecked,
                onCheckedChange = onToggled?.let { { _ -> it() } },
                isEnabled = isEnabled,
            )
        },
        enableClick = false,
        enable = true,
    )
}

private fun trackItemToggled(id: String, isAdded: Boolean) {
    Analytics.tracker.trackEvent(
        if (isAdded) {
            CustomiseNavigationItemAddedEvent(id)
        } else {
            CustomiseNavigationItemRemovedEvent(id)
        }
    )
}


private val NavigationItemRowHeight = 68.dp

/**
 * The pinned first item and the pinned Menu item.
 */
private const val PinnedNavigationItemCount = 2

private const val MaxNavigationBarItems = MaxOrderableMainNavItems + PinnedNavigationItemCount

/**
 * Saves `pendingIds` as an [ArrayList] because `listSaver` saves nothing for an empty list. When
 * nothing is saved, `rememberSaveable` rebuilds `pendingIds` from `data.baseArrangement`, so the
 * items that the user switched off are shown as selected again.
 */
private val PendingIdsSaver = Saver<List<String>, ArrayList<String>>(
    save = { ids -> ArrayList(ids) },
    restore = { saved -> saved },
)

@CombinedThemePreviews
@Composable
private fun CustomiseNavigationScreenDefaultPreview() {
    AndroidThemeForPreviews {
        CustomiseNavigationScreen(
            state = previewData(
                selected = listOf(previewDrive, previewMedia),
                available = listOf(previewChat, previewShares),
            ),
            onBackPressed = {},
            onSave = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun CustomiseNavigationScreenFullSelectionPreview() {
    AndroidThemeForPreviews {
        CustomiseNavigationScreen(
            state = previewData(
                selected = listOf(previewChat, previewDrive, previewMedia),
                available = listOf(previewShares),
            ),
            onBackPressed = {},
            onSave = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun CustomiseNavigationScreenTooManyItemsPreview() {
    AndroidThemeForPreviews {
        CustomiseNavigationScreen(
            state = previewData(
                selected = listOf(previewDrive, previewMedia, previewChat, previewShares),
                available = emptyList(),
            ),
            onBackPressed = {},
            onSave = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun CustomiseNavigationScreenLoadingPreview() {
    AndroidThemeForPreviews {
        CustomiseNavigationScreen(
            state = CustomiseNavigationUiState.Loading,
            onBackPressed = {},
            onSave = {},
        )
    }
}

private val previewHome = NavigationItemUiModel(
    id = "home",
    label = sharedR.string.general_section_home,
    title = sharedR.string.general_section_home,
    icon = IconPack.Medium.Thin.Outline.Home,
)
private val previewDrive = NavigationItemUiModel(
    id = "drive",
    label = sharedR.string.general_drive,
    title = sharedR.string.general_drive,
    icon = IconPack.Medium.Thin.Outline.Folder,
)
private val previewMedia = NavigationItemUiModel(
    id = "media",
    label = sharedR.string.media_feature_title,
    title = sharedR.string.media_feature_title,
    icon = IconPack.Medium.Thin.Outline.Image01,
)
private val previewChat = NavigationItemUiModel(
    id = "chat",
    label = sharedR.string.general_chat,
    title = sharedR.string.general_chat,
    icon = IconPack.Medium.Thin.Outline.MessageChatCircle,
)
private val previewShares = NavigationItemUiModel(
    id = "shares",
    label = sharedR.string.navigation_label_shared,
    title = sharedR.string.video_section_videos_location_option_shared_items,
    icon = IconPack.Medium.Thin.Outline.FolderUsers,
)
private val previewMenu = NavigationItemUiModel(
    id = "menu",
    label = sharedR.string.general_menu,
    title = sharedR.string.general_menu,
    icon = IconPack.Medium.Thin.Outline.Menu01,
)

private fun previewData(
    selected: List<NavigationItemUiModel>,
    available: List<NavigationItemUiModel>,
) = CustomiseNavigationUiState.Data(
    baseArrangement = selected,
    availableItems = available,
    firstItem = previewHome,
    menuItem = previewMenu,
    defaultArrangementIds = listOf("drive", "media"),
    savedEvent = consumed,
)
