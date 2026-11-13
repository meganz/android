package mega.privacy.android.app.presentation.settings

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.BaseActivity
import mega.privacy.android.app.presentation.offlinemode.OfflineModeDestinationViewModel
import mega.privacy.android.app.presentation.settings.mapper.SettingsNavKeysMapper
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.LegacySettingsNavKey

/**
 * Registers the [LegacySettingsNavKey] destination. Behind [ApiFeatures.SettingsComposeUI] it
 * either replaces itself on the back stack with the Compose settings keys (flag on), or launches
 * the legacy [SettingsActivity] and pops itself (flag off).
 *
 * The flag-on branch replaces the key instead of composing the Compose screens here, so that the
 * back stack holds the keys of the screens that are shown, and each screen keeps its own entry
 * metadata.
 */
fun EntryProviderScope<NavKey>.legacySettingsScreen(
    navigationHandler: NavigationHandler,
    settingsNavKeysMapper: SettingsNavKeysMapper,
) {
    entry<LegacySettingsNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        FeatureFlagGate(
            feature = ApiFeatures.SettingsComposeUI,
            disabled = {
                val context = LocalContext.current
                val viewModel = hiltViewModel<OfflineModeDestinationViewModel>()
                LaunchedEffect(Unit) {
                    val intent = SettingsActivity.getIntent(
                        context = context,
                        targetPreference = key.targetPreference,
                    ).putExtra(BaseActivity.EXTRA_OFFLINE_MODE, viewModel.isOfflineMode())
                    context.startActivity(intent)

                    // Immediately pop this destination from the back stack
                    navigationHandler.back()
                }
            },
            enabled = {
                LaunchedEffect(Unit) {
                    navigationHandler.navigateAndClearTo(
                        destination = settingsNavKeysMapper(key.targetPreference),
                        newParent = key,
                        inclusive = true,
                    )
                }
            },
        )
    }
}

/**
 * Registers the legacy settings entry point.
 */
class SettingFeatureDestination(
    private val settingsNavKeysMapper: SettingsNavKeysMapper,
) : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, _ ->
            legacySettingsScreen(
                navigationHandler = navigationHandler,
                settingsNavKeysMapper = settingsNavKeysMapper,
            )
        }
}
