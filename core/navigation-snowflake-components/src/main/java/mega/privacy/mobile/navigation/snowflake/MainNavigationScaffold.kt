package mega.privacy.mobile.navigation.snowflake

import android.content.res.Configuration
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuite
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFirst
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.extensions.composeLet
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.DefaultIconBadge
import mega.privacy.android.navigation.contract.DefaultNumberBadge
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.NavigationUiController
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.state.LocalBottomNavigationVisible
import mega.privacy.android.navigation.contract.state.LocalNavigationRailVisible
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.navigation.snowflake.item.MainNavigationIcon
import mega.privacy.mobile.navigation.snowflake.model.NavigationAnimationConfig
import mega.privacy.mobile.navigation.snowflake.model.NavigationItem

/**
 * Material Design inspired animation configuration
 */
val DefaultNavigationAnimationConfig = NavigationAnimationConfig(
    durationMillis = 300,
    easing = FastOutSlowInEasing,
)

@Composable
fun MainNavigationScaffold(
    modifier: Modifier = Modifier,
    mainNavItems: ImmutableList<NavigationItem>,
    onDestinationClick: (MainNavItemNavKey) -> Unit,
    isSelected: (NavKey) -> Boolean,
    animationConfig: NavigationAnimationConfig = DefaultNavigationAnimationConfig,
    mainNavItemIcon: @Composable (ImageVector, String, Modifier) -> Unit = { icon, label, modifier ->
        MainNavigationIcon(
            icon = icon,
            label = label,
            modifier = modifier
        )
    },
    navContent: @Composable (NavigationUiController) -> Unit,
    availableSlots: Int = 5,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val navSuiteType = if (isLandscape) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    }

    val orderedItems = orderNavigationItems(items = mainNavItems, availableSlots = availableSlots)
    var isNavigationVisible by rememberSaveable { mutableStateOf(true) }
    val navUiController = remember {
        NavigationUiController { isNavigationVisible = it }
    }

    MegaNavigationSuiteScaffoldLayout(
        modifier = modifier,
        navigationSuite = {
            MegaNavigationSuite(
                navSuiteType = navSuiteType,
                orderedItems = orderedItems,
                mainNavItemIcon = mainNavItemIcon,
                isSelected = isSelected,
                onDestinationClick = onDestinationClick,
            )
        },
        layoutType = navSuiteType,
        isNavigationVisible = isNavigationVisible,
        animationConfig = animationConfig,
        content = {
            CompositionLocalProvider(
                LocalBottomNavigationVisible provides isNavigationVisible,
                LocalNavigationRailVisible provides (navSuiteType == NavigationSuiteType.NavigationRail)
            ) {
                Box(
                    modifier = if (isNavigationVisible) {
                        // we need to consume the displayCutout and other insets depending on MegaNavigationSuite orientation, otherwise it will be applied again to the top app bar or other components
                        Modifier.consumeWindowInsets(
                            insets = ScaffoldDefaults.contentWindowInsets.only(
                                sides = if (navSuiteType == NavigationSuiteType.NavigationRail) {
                                    WindowInsetsSides.Start
                                } else {
                                    WindowInsetsSides.Bottom
                                }
                            )
                        )
                    } else {
                        Modifier
                    }
                ) {
                    navContent(navUiController)
                }
            }
        }
    )
}

@Composable
private fun MegaNavigationSuite(
    navSuiteType: NavigationSuiteType,
    orderedItems: List<NavigationItem>,
    mainNavItemIcon: @Composable ((ImageVector, String, Modifier) -> Unit),
    isSelected: (NavKey) -> Boolean,
    onDestinationClick: (MainNavItemNavKey) -> Unit,
) {
    val scaffoldColors = NavigationScaffoldColors.scaffoldColors()
    val itemColors = NavigationScaffoldColors.itemColors()
    val borderColor = DSTokens.colors.border.subtle
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    NavigationSuite(
        layoutType = navSuiteType,
        colors = scaffoldColors,
        modifier = Modifier
            .testTag(if (navSuiteType == NavigationSuiteType.NavigationBar) MAIN_NAVIGATION_BAR_TEST_TAG else MAIN_NAVIGATION_RAIL_TEST_TAG)
            .then(
                if (navSuiteType == NavigationSuiteType.NavigationBar) Modifier
                else Modifier.padding(top = 14.dp) // to align it to the toolbar title
            )
            .drawWithContent {
                drawContent()
                val strokeWidth = 1.dp.toPx()
                val delta = strokeWidth / 2f
                if (navSuiteType == NavigationSuiteType.NavigationBar) {
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, delta),
                        end = Offset(size.width, delta),
                        strokeWidth = strokeWidth
                    )
                } else {
                    drawLine(
                        color = borderColor,
                        start = Offset(size.width - delta, 0f),
                        end = Offset(size.width - delta, size.height),
                        strokeWidth = strokeWidth
                    )
                }
            }
            .then(
                if (navSuiteType == NavigationSuiteType.NavigationBar) {
                    Modifier
                } else {
                    // The rail does not scroll by itself, so it clips the last items when they are
                    // taller than a landscape screen. The background and the border are applied
                    // before the scroll so that they fill the full height. The vertical insets are
                    // applied before the scroll so that the items do not scroll under the status bar.
                    Modifier
                        .fillMaxHeight()
                        .background(scaffoldColors.navigationRailContainerColor)
                        .windowInsetsPadding(
                            NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Vertical)
                        )
                        .verticalScroll(rememberScrollState())
                }
            )
    ) {
        orderedItems.forEach { navItem ->
            val selected = isSelected(navItem.destination)
            item(
                modifier = Modifier.testTag(navItem.testTag),
                icon = {
                    mainNavItemIcon(
                        navItem.getIcon(selected),
                        stringResource(navItem.label),
                        Modifier
                            .size(24.dp)
                            .testTag("${navItem.testTag}:icon"),
                    )
                },
                badge = navItem.badge?.composeLet { badge ->
                    NavigationBadge(
                        navigationBadge = badge,
                        small = true,
                        modifier = when (badge) {
                            is MainNavItemBadge.IconBadge -> Modifier.offset(18.dp, (-6).dp)
                            else -> Modifier.offset(12.dp)
                        }.testTag("${navItem.testTag}:badge")
                    )
                },
                label = {
                    val isPortraitBar =
                        isPortrait && navSuiteType == NavigationSuiteType.NavigationBar
                    val density = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(
                            density = density.density,
                            fontScale = density.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE),
                        )
                    ) {
                        Text(
                            text = stringResource(navItem.label),
                            // In the portrait navigation bar, every label reserves two lines so that the icons stay
                            // aligned when one label wraps.
                            minLines = if (isPortraitBar) 2 else 1,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = LocalTextStyle.current.copy(hyphens = Hyphens.Auto),
                            modifier = Modifier
                                .let { modifier ->
                                    if (isPortraitBar) {
                                        modifier
                                            .widthIn(max = 80.dp)
                                            .padding(horizontal = 4.dp)
                                    } else {
                                        modifier
                                    }
                                }
                                .testTag("${navItem.testTag}:label")
                        )
                    }
                },
                selected = selected,
                onClick = {
                    navItem.analyticsEventIdentifier?.let { Analytics.tracker.trackEvent(it) }
                    onDestinationClick(navItem.destination)
                },
                colors = itemColors,
                enabled = navItem.isEnabled,
            )
        }
    }
}


/**
 * Caps the navigation items to the available slots
 * - Items keep their incoming order and take the first available slots
 * - The [PreferredSlot.First] item is pinned to the first slot
 * - The [PreferredSlot.Last] item is pinned to the final slot
 */
private fun orderNavigationItems(
    items: ImmutableList<NavigationItem>,
    availableSlots: Int,
): List<NavigationItem> {
    val (pinnedItems, orderedItems) = items.partition { it.preferredSlot.isPinned }
    val firstItem = pinnedItems.firstOrNull { it.preferredSlot is PreferredSlot.First }
    val lastItem = pinnedItems.firstOrNull { it.preferredSlot is PreferredSlot.Last }
    val orderedSlots = availableSlots - listOfNotNull(firstItem, lastItem).size

    return listOfNotNull(firstItem) + orderedItems.take(orderedSlots) + listOfNotNull(lastItem)
}


@Composable
private fun MegaNavigationSuiteScaffoldLayout(
    navigationSuite: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    layoutType: NavigationSuiteType =
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(WindowAdaptiveInfoDefault),
    isNavigationVisible: Boolean,
    animationConfig: NavigationAnimationConfig,
    content: @Composable () -> Unit = {},
) {
    // Animate the navigation visibility using animateFloatAsState
    val navigationVisibility by animateFloatAsState(
        targetValue = if (isNavigationVisible) 1f else 0f,
        animationSpec = animationConfig.createAnimationSpec(),
        label = "navigation_visibility"
    )
    Layout(
        modifier = modifier,
        content = {
            // Wrap the navigation suite and content composables each in a Box to not propagate the
            // parent's (Surface) min constraints to its children (see b/312664933).
            Box(
                Modifier.layoutId(NavigationSuiteLayoutIdTag)
            ) { navigationSuite() }
            Box(
                Modifier.layoutId(ContentLayoutIdTag)
            ) { content() }
        }
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val isNavigationBar = layoutType == NavigationSuiteType.NavigationBar
        val layoutHeight = constraints.maxHeight
        val layoutWidth = constraints.maxWidth

        // Find the navigation suite composable through its layoutId tag
        val navigationPlaceable =
            measurables
                .fastFirst { it.layoutId == NavigationSuiteLayoutIdTag }
                .measure(looseConstraints)

        // Calculate animated navigation dimensions
        val animatedNavigationHeight =
            (navigationPlaceable.height * navigationVisibility).toInt()
        val animatedNavigationWidth =
            (navigationPlaceable.width * navigationVisibility).toInt()

        // Find the content composable through its layoutId tag
        val contentPlaceable =
            measurables
                .fastFirst { it.layoutId == ContentLayoutIdTag }
                .measure(
                    if (isNavigationBar) {
                        constraints.copy(
                            minHeight = layoutHeight - animatedNavigationHeight,
                            maxHeight = layoutHeight - animatedNavigationHeight
                        )
                    } else {
                        constraints.copy(
                            minWidth = layoutWidth - animatedNavigationWidth,
                            maxWidth = layoutWidth - animatedNavigationWidth
                        )
                    }
                )

        layout(layoutWidth, layoutHeight) {
            if (isNavigationBar) {
                // Place content above the navigation component.
                contentPlaceable.placeRelative(0, 0)
                // Place the navigation component at the bottom of the screen with animated position.
                if (animatedNavigationHeight > 0) {
                    val navigationY = layoutHeight - animatedNavigationHeight
                    navigationPlaceable.placeRelative(0, navigationY)
                }
            } else {
                // Place the navigation component at the start of the screen with animated position.
                val navigationX = -navigationPlaceable.width + animatedNavigationWidth
                navigationPlaceable.placeRelative(navigationX, 0)
                // Place content to the side of the navigation component.
                contentPlaceable.placeRelative(animatedNavigationWidth, 0)
            }
        }
    }
}

private const val NavigationSuiteLayoutIdTag = "navigationSuite"
private const val ContentLayoutIdTag = "content"

internal val WindowAdaptiveInfoDefault
    @Composable get() = currentWindowAdaptiveInfo()

/**
 * The maximum font scale of the navigation labels. A larger scale does not fit five labels in the bar.
 */
private const val MAX_LABEL_FONT_SCALE = 1.5f

internal const val MAIN_NAVIGATION_BAR_TEST_TAG = "main_navigation:navigation_bar"
internal const val MAIN_NAVIGATION_RAIL_TEST_TAG = "main_navigation:navigation_rail"


@CombinedThemePreviews
@Composable
private fun MainNavigationScaffoldPreview(modifier: Modifier = Modifier) {
    AndroidThemeForPreviews {
        var selectedIndex by remember { mutableIntStateOf(0) }
        val lastBadge by remember {
            derivedStateOf {
                when (selectedIndex) {
                    0, 3 -> DefaultIconBadge(IconPack.Medium.Thin.Solid.Phone01)
                    1 -> DefaultNumberBadge(1)
                    else -> null
                }
            }
        }

        MainNavigationScaffold(
            modifier = modifier,
            mainNavItems = listOf(
                IconPack.Medium.Thin.Outline.Home to IconPack.Medium.Thin.Solid.Home,
                IconPack.Medium.Thin.Outline.Folder to IconPack.Medium.Thin.Solid.Folder,
                IconPack.Medium.Thin.Outline.Image01 to IconPack.Medium.Thin.Solid.Image01,
                IconPack.Medium.Thin.Outline.Menu01 to IconPack.Medium.Thin.Solid.Menu01,
            ).mapIndexed { index, icons ->
                NavigationItem(
                    destination = MainNavItemNavKeyForPreview(index),
                    icon = icons.first,
                    selectedIcon = icons.second,
                    label = sharedR.string.general_menu,
                    preferredSlot = PreferredSlot.Ordered(index),
                    analyticsEventIdentifier = null,
                    isEnabled = true,
                    badge = when (index) {
                        2 -> DefaultNumberBadge(1)
                        3 -> lastBadge
                        else -> null
                    }
                )
            }.toImmutableList(), onDestinationClick = {
                selectedIndex = (it as? MainNavItemNavKeyForPreview)?.index ?: 1
            }, isSelected = { selectedIndex == (it as? MainNavItemNavKeyForPreview)?.index },
            navContent = {}
        )
    }
}

private data class MainNavItemNavKeyForPreview(val index: Int) : MainNavItemNavKey
