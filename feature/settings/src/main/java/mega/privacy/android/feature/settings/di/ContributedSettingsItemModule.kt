package mega.privacy.android.feature.settings.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.settings.presentation.filemanagement.FileManagementSettingsItem
import mega.privacy.android.feature.settings.presentation.security.SecuritySettingsItem
import mega.privacy.android.navigation.contract.settings.RootSettings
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
    fun provideFileManagementSettingsItem(): SettingsItem = FileManagementSettingsItem

    @Provides
    @IntoSet
    @RootSettings
    fun provideSecuritySettingsItem(): SettingsItem = SecuritySettingsItem
}
