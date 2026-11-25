package mega.privacy.android.feature.settings.presentation.helpandfeedback

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettings
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the Help and feedback settings screen.
 *
 * @param items Items that features contribute to the Help and feedback settings screen
 * @param settingsSectionUiStateMapper Groups the items into the sections of the screen
 */
@HiltViewModel
class HelpAndFeedbackSettingsViewModel @Inject constructor(
    @HelpAndFeedbackSettings items: Set<@JvmSuppressWildcards SettingsItem>,
    settingsSectionUiStateMapper: SettingsSectionUiStateMapper,
) : SettingsItemListViewModel(
    items = items,
    sections = HelpAndFeedbackSettingsSection.entries,
    settingsSectionUiStateMapper = settingsSectionUiStateMapper,
)
