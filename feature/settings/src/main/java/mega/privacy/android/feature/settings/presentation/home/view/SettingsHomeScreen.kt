package mega.privacy.android.feature.settings.presentation.home.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.button.MegaOutlinedButton
import mega.android.core.ui.components.list.PrimaryHeaderListItem
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.model.LogoutStep
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Settings landing screen.
 *
 * The screen does not render the rows itself, because each [SettingsItem] owns its row and its
 * navigation. The screen gives each item to [itemContent] in the order of the UI state.
 *
 * @param uiState UI state of the screen
 * @param itemContent Renders one [SettingsItem] with the given modifier
 * @param onLogoutClick Called when the user selects "Log out"
 * @param onLogoutEventConsumed Called when the logout event is consumed
 * @param onNavigateToTestPassword Opens the password test before the logout
 * @param onNavigateToLogoutConfirmation Opens the logout confirmation
 * @param onNavigateBack Closes the screen
 */
@Composable
fun SettingsHomeScreen(
    uiState: SettingsHomeUiState,
    itemContent: @Composable (item: SettingsItem, modifier: Modifier) -> Unit,
    onLogoutClick: () -> Unit,
    onLogoutEventConsumed: () -> Unit,
    onNavigateToTestPassword: () -> Unit,
    onNavigateToLogoutConfirmation: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EventEffect(
        event = uiState.logoutEvent,
        onConsumed = onLogoutEventConsumed,
    ) { step ->
        when (step) {
            LogoutStep.TestPassword -> onNavigateToTestPassword()
            LogoutStep.ConfirmLogout -> onNavigateToLogoutConfirmation()
        }
    }

    MegaScaffold(
        modifier = modifier
            .testTag(SETTINGS_HOME_SCREEN_TAG)
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.general_settings),
                navigationType = AppBarNavigationType.Back(onNavigateBack),
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .testTag(SETTINGS_HOME_LIST_TAG)
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            uiState.myAccountItem?.let { myAccountItem ->
                item(key = SETTINGS_HOME_MY_ACCOUNT_HEADER_TAG) {
                    PrimaryHeaderListItem(
                        modifier = Modifier.testTag(SETTINGS_HOME_MY_ACCOUNT_HEADER_TAG),
                        text = stringResource(sharedR.string.section_my_account),
                        enableClick = false,
                    )
                }
                item(key = myAccountItem.key) {
                    itemContent(myAccountItem, Modifier.fillMaxWidth())
                }
            }

            if (uiState.featureItems.isNotEmpty()) {
                item(key = SETTINGS_HOME_FEATURES_HEADER_TAG) {
                    PrimaryHeaderListItem(
                        modifier = Modifier.testTag(SETTINGS_HOME_FEATURES_HEADER_TAG),
                        text = stringResource(sharedR.string.settings_section_features),
                        enableClick = false,
                    )
                }
            }

            items(items = uiState.featureItems, key = { it.key }) { item ->
                itemContent(item, Modifier.fillMaxWidth())
            }

            if (uiState.moreItems.isNotEmpty()) {
                item(key = SETTINGS_HOME_MORE_HEADER_TAG) {
                    PrimaryHeaderListItem(
                        modifier = Modifier.testTag(SETTINGS_HOME_MORE_HEADER_TAG),
                        text = stringResource(sharedR.string.settings_section_more),
                        enableClick = false,
                    )
                }
            }

            items(items = uiState.moreItems, key = { it.key }) { item ->
                itemContent(item, Modifier.fillMaxWidth())
            }

            item(key = SETTINGS_HOME_LOGOUT_BUTTON_TAG) {
                MegaOutlinedButton(
                    modifier = Modifier
                        .testTag(SETTINGS_HOME_LOGOUT_BUTTON_TAG)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    text = stringResource(sharedR.string.action_logout),
                    onClick = onLogoutClick,
                )
            }
        }
    }
}

internal const val SETTINGS_HOME_SCREEN_TAG = "settings_home_screen"
internal const val SETTINGS_HOME_LIST_TAG = "$SETTINGS_HOME_SCREEN_TAG:list"
internal const val SETTINGS_HOME_MY_ACCOUNT_HEADER_TAG =
    "$SETTINGS_HOME_SCREEN_TAG:my_account_header"
internal const val SETTINGS_HOME_FEATURES_HEADER_TAG = "$SETTINGS_HOME_SCREEN_TAG:features_header"
internal const val SETTINGS_HOME_MORE_HEADER_TAG = "$SETTINGS_HOME_SCREEN_TAG:more_header"
internal const val SETTINGS_HOME_LOGOUT_BUTTON_TAG = "$SETTINGS_HOME_SCREEN_TAG:logout_button"

@CombinedThemePreviews
@Composable
private fun SettingsHomeScreenPreview() {
    AndroidThemeForPreviews {
        SettingsHomeScreen(
            uiState = SettingsHomeUiState(
                myAccountItem = previewMyAccountItem,
                featureItems = previewFeatureItems.toImmutableList(),
                moreItems = previewMoreItems.toImmutableList(),
                logoutEvent = consumed(),
            ),
            itemContent = previewItemContent,
            onLogoutClick = {},
            onLogoutEventConsumed = {},
            onNavigateToTestPassword = {},
            onNavigateToLogoutConfirmation = {},
            onNavigateBack = {},
        )
    }
}
