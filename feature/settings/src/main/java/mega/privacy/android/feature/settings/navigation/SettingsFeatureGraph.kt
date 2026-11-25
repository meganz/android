package mega.privacy.android.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.settings.presentation.about.AboutSettingsViewModel
import mega.privacy.android.feature.settings.presentation.advanced.AdvancedSettingsViewModel
import mega.privacy.android.feature.settings.presentation.appearance.AppearanceSettingsViewModel
import mega.privacy.android.feature.settings.presentation.filemanagement.FileManagementSettingsViewModel
import mega.privacy.android.feature.settings.presentation.helpandfeedback.HelpAndFeedbackSettingsViewModel
import mega.privacy.android.feature.settings.presentation.home.settingsHomeScreen
import mega.privacy.android.feature.settings.presentation.list.settingsItemListScreen
import mega.privacy.android.feature.settings.presentation.security.SecuritySettingsViewModel
import mega.privacy.android.feature.settings.presentation.sortingAndViewModeSettingsDestination
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.AboutSettingsNavKey
import mega.privacy.android.navigation.destination.AdvancedSettingsNavKey
import mega.privacy.android.navigation.destination.AppearanceSettingsNavKey
import mega.privacy.android.navigation.destination.FileManagementSettingsNavKey
import mega.privacy.android.navigation.destination.HelpAndFeedbackSettingsNavKey
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR

class SettingsFeatureGraph : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, _ ->
            settingsHomeScreen(navigationHandler = navigationHandler)
            settingsItemListScreen<AppearanceSettingsNavKey, AppearanceSettingsViewModel>(
                titleId = sharedR.string.settings_appearance,
                navigationHandler = navigationHandler,
            )
            settingsItemListScreen<FileManagementSettingsNavKey, FileManagementSettingsViewModel>(
                titleId = sharedR.string.settings_files_and_media_title,
                navigationHandler = navigationHandler,
            )
            settingsItemListScreen<SecuritySettingsNavKey, SecuritySettingsViewModel>(
                titleId = sharedR.string.settings_security_and_privacy_title,
                navigationHandler = navigationHandler,
            )
            settingsItemListScreen<AdvancedSettingsNavKey, AdvancedSettingsViewModel>(
                titleId = sharedR.string.settings_data_and_storage_title,
                navigationHandler = navigationHandler,
            )
            settingsItemListScreen<HelpAndFeedbackSettingsNavKey, HelpAndFeedbackSettingsViewModel>(
                titleId = sharedR.string.settings_help_and_feedback_title,
                navigationHandler = navigationHandler,
            )
            settingsItemListScreen<AboutSettingsNavKey, AboutSettingsViewModel>(
                titleId = sharedR.string.settings_section_about,
                navigationHandler = navigationHandler,
            )
            sortingAndViewModeSettingsDestination(onNavigateBack = navigationHandler::remove)
        }
}
