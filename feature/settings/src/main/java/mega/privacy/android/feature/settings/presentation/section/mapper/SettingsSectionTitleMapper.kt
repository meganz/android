package mega.privacy.android.feature.settings.presentation.section.mapper

import androidx.annotation.StringRes
import mega.privacy.android.navigation.contract.settings.AboutSettingsSection
import mega.privacy.android.navigation.contract.settings.AdvancedSettingsSection
import mega.privacy.android.navigation.contract.settings.AppearanceSettingsSection
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsSection
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsSection
import mega.privacy.android.navigation.contract.settings.MediaSettingsSection
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsSection
import javax.inject.Inject
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Maps a [SettingsSection] to the string resource of its header.
 *
 * The titles are in `:feature:settings` because the contract module has no string resources.
 */
class SettingsSectionTitleMapper @Inject constructor() {

    /**
     * @return The string resource of the header of [section], or null if the section has no header
     */
    @StringRes
    operator fun invoke(section: SettingsSection): Int? = when (section) {
        RootSettingsSection.Account -> sharedR.string.settings_section_header_account
        RootSettingsSection.Features -> sharedR.string.settings_section_features
        RootSettingsSection.General -> sharedR.string.settings_section_header_general
        RootSettingsSection.Support -> sharedR.string.settings_section_header_support
        AppearanceSettingsSection.Theme -> sharedR.string.settings_section_header_theme
        AppearanceSettingsSection.HomeAndNavigation ->
            sharedR.string.settings_section_header_home_and_navigation

        FileManagementSettingsSection.RubbishBin -> sharedR.string.general_section_rubbish_bin
        FileManagementSettingsSection.FileVersions ->
            sharedR.string.settings_section_header_file_versions

        FileManagementSettingsSection.FolderView ->
            sharedR.string.settings_section_header_folder_view

        FileManagementSettingsSection.UnsupportedFiles ->
            sharedR.string.settings_section_header_unsupported_files

        FileManagementSettingsSection.Audio -> sharedR.string.file_type_name_audio
        MediaSettingsSection.Main -> null
        SecuritySettingsSection.SignIn -> sharedR.string.settings_section_header_sign_in
        SecuritySettingsSection.Recovery -> sharedR.string.settings_section_header_recovery
        SecuritySettingsSection.AppLock -> sharedR.string.settings_section_header_app_lock
        SecuritySettingsSection.CookiesAndAds ->
            sharedR.string.settings_section_header_cookies_and_ads

        AdvancedSettingsSection.Storage -> sharedR.string.settings_section_header_storage
        AdvancedSettingsSection.Downloads -> sharedR.string.settings_section_header_downloads
        AdvancedSettingsSection.TransferConnections ->
            sharedR.string.settings_transfer_connections_title

        AdvancedSettingsSection.MobileData -> sharedR.string.settings_section_header_mobile_data
        HelpAndFeedbackSettingsSection.Main -> null
        AboutSettingsSection.Legal -> sharedR.string.settings_section_header_legal
        AboutSettingsSection.Version -> sharedR.string.settings_section_header_version
    }
}
