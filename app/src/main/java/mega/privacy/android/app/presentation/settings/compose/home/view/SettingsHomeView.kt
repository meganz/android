package mega.privacy.android.app.presentation.settings.compose.home.view

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.MegaOutlinedButton
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.settings.compose.home.model.SettingsHomeState
import mega.privacy.android.navigation.contract.NavOptions
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.mobile.analytics.event.SettingsScreenEvent
import kotlin.reflect.KClass

@Composable
internal fun SettingsHomeView(
    state: SettingsHomeState,
    onBackPressed: () -> Unit,
) {
    LaunchedEffect(Unit) {
        Analytics.tracker.trackEvent(SettingsScreenEvent)
    }

    ListContent(
        state = state,
        onBackPressed = onBackPressed,
    )
}

@Composable
private fun ListContent(
    state: SettingsHomeState,
    onBackPressed: () -> Unit,
) {
    var pageTitle by remember { mutableIntStateOf(R.string.action_settings) }

    MegaScaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars),
        topBar = {
            MegaTopAppBar(
                title = stringResource(pageTitle),
                navigationType = AppBarNavigationType.Back(onBackPressed),
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            item {
                MegaText(text = "My Account", textColor = TextColor.Primary)
            }
            when (state) {
                is SettingsHomeState.Data -> myAccountSettingsEntryView(
                    data = state.myAccountState,
                )

                is SettingsHomeState.Loading -> myAccountSettingsEntryLoadingView()
            }

            item {
                MegaText(text = "Features", textColor = TextColor.Primary)
            }

            items(items = state.rootItems, key = { it.key }) {
                it.Content(
                    navigationHandler = NoOpNavigationHandler,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                MegaOutlinedButton(
                    modifier = Modifier
                        .fillMaxWidth(),
                    text = "Log out",
                    onClick = {}
                )
            }
        }
    }
}

/**
 * This screen is hosted outside the Navigation 3 back stack, so it has no [NavigationHandler] to
 * give to the items.
 */
private object NoOpNavigationHandler : NavigationHandler {
    override fun back() {}
    override fun remove(navKey: NavKey) {}
    override fun removeAll(navKeyClass: KClass<out NavKey>) {}
    override fun navigate(destination: NavKey, navOptions: NavOptions?) {}
    override fun navigate(destinations: List<NavKey>, navOptions: NavOptions?) {}
    override fun backTo(destination: NavKey, inclusive: Boolean) {}
    override fun navigateAndClearBackStack(destination: NavKey, navOptions: NavOptions?) {}
    override fun navigateAndClearTo(
        destination: List<NavKey>,
        newParent: NavKey,
        inclusive: Boolean,
        navOptions: NavOptions?,
    ) {
    }

    override fun <T> returnResult(key: String, value: T) {}
    override fun clearResult(key: String) {}
    override fun <T> monitorResult(key: String): Flow<T?> = emptyFlow()
    override fun <T> takeResult(key: String): T? = null
    override fun clearAllResults() {}
}

@Composable
@Preview
private fun SettingsHomeViewPreview() {
    AndroidThemeForPreviews {
        SettingsHomeView(
            state = SettingsHomeState.Loading(
                rootItems = persistentListOf(),
            ),
            onBackPressed = {},
        )
    }
}
