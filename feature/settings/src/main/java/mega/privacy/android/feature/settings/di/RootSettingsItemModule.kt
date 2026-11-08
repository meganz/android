package mega.privacy.android.feature.settings.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.settings.presentation.security.SecuritySettingsItem
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Contributes the rows that `:feature:settings` owns to the "Features" section of the settings
 * landing screen.
 */
@Module
@InstallIn(SingletonComponent::class)
object RootSettingsItemModule {

    @Provides
    @IntoSet
    @RootSettings
    fun provideSecuritySettingsItem(): SettingsItem = SecuritySettingsItem
}
