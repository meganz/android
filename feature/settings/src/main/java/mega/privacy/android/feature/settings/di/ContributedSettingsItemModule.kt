package mega.privacy.android.feature.settings.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.settings.presentation.about.AboutSettingsItem
import mega.privacy.android.feature.settings.presentation.about.CookiePolicySettingsItem
import mega.privacy.android.feature.settings.presentation.about.PrivacyPolicySettingsItem
import mega.privacy.android.feature.settings.presentation.about.SourceCodeSettingsItem
import mega.privacy.android.feature.settings.presentation.about.TermsOfServiceSettingsItem
import mega.privacy.android.feature.settings.presentation.advanced.AdvancedSettingsItem
import mega.privacy.android.feature.settings.presentation.appearance.AppearanceSettingsItem
import mega.privacy.android.feature.settings.presentation.appearance.HideRecentActivitySettingsItem
import mega.privacy.android.feature.settings.presentation.filemanagement.EmptyRubbishBinSettingsItem
import mega.privacy.android.feature.settings.presentation.filemanagement.FileManagementSettingsItem
import mega.privacy.android.feature.settings.presentation.filemanagement.FileVersioningSettingsItem
import mega.privacy.android.feature.settings.presentation.filemanagement.SortingAndViewModeSettingsItem
import mega.privacy.android.feature.settings.presentation.helpandfeedback.HelpAndFeedbackSettingsItem
import mega.privacy.android.feature.settings.presentation.helpandfeedback.HelpCentreSettingsItem
import mega.privacy.android.feature.settings.presentation.helpandfeedback.RateUsSettingsItem
import mega.privacy.android.feature.settings.presentation.security.CookieSettingsItem
import mega.privacy.android.feature.settings.presentation.security.SecuritySettingsItem
import mega.privacy.android.navigation.contract.settings.AboutSettings
import mega.privacy.android.navigation.contract.settings.AppearanceSettings
import mega.privacy.android.navigation.contract.settings.FileManagementSettings
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettings
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.SecuritySettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Contributes the rows that `:feature:settings` owns to the settings screens.
 */
@Module
@InstallIn(SingletonComponent::class)
object ContributedSettingsItemModule {

    @Provides
    @IntoSet
    @RootSettings
    fun provideAppearanceSettingsItem(): SettingsItem = AppearanceSettingsItem

    @Provides
    @IntoSet
    @RootSettings
    fun provideFileManagementSettingsItem(): SettingsItem = FileManagementSettingsItem

    @Provides
    @IntoSet
    @RootSettings
    fun provideSecuritySettingsItem(): SettingsItem = SecuritySettingsItem

    @Provides
    @IntoSet
    @RootSettings
    fun provideAdvancedSettingsItem(): SettingsItem = AdvancedSettingsItem

    @Provides
    @IntoSet
    @RootSettings
    fun provideHelpAndFeedbackSettingsItem(): SettingsItem = HelpAndFeedbackSettingsItem

    @Provides
    @IntoSet
    @RootSettings
    fun provideAboutSettingsItem(): SettingsItem = AboutSettingsItem

    @Provides
    @IntoSet
    @FileManagementSettings
    fun provideSortingAndViewModeSettingsItem(): SettingsItem = SortingAndViewModeSettingsItem

    @Provides
    @IntoSet
    @FileManagementSettings
    fun provideEmptyRubbishBinSettingsItem(): SettingsItem = EmptyRubbishBinSettingsItem

    @Provides
    @IntoSet
    @FileManagementSettings
    fun provideFileVersioningSettingsItem(): SettingsItem = FileVersioningSettingsItem

    @Provides
    @IntoSet
    @SecuritySettings
    fun provideCookieSettingsItem(): SettingsItem = CookieSettingsItem

    @Provides
    @IntoSet
    @HelpAndFeedbackSettings
    fun provideHelpCentreSettingsItem(): SettingsItem = HelpCentreSettingsItem

    @Provides
    @IntoSet
    @HelpAndFeedbackSettings
    fun provideRateUsSettingsItem(): SettingsItem = RateUsSettingsItem

    @Provides
    @IntoSet
    @AboutSettings
    fun providePrivacyPolicySettingsItem(): SettingsItem = PrivacyPolicySettingsItem

    @Provides
    @IntoSet
    @AboutSettings
    fun provideCookiePolicySettingsItem(): SettingsItem = CookiePolicySettingsItem

    @Provides
    @IntoSet
    @AboutSettings
    fun provideTermsOfServiceSettingsItem(): SettingsItem = TermsOfServiceSettingsItem

    @Provides
    @IntoSet
    @AboutSettings
    fun provideSourceCodeSettingsItem(): SettingsItem = SourceCodeSettingsItem

    @Provides
    @IntoSet
    @AppearanceSettings
    fun provideHideRecentActivitySettingsItem(): SettingsItem = HideRecentActivitySettingsItem
}
