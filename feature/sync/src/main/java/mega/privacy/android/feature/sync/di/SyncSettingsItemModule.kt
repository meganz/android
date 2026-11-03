package mega.privacy.android.feature.sync.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.sync.ui.settings.SyncSettingsItem
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Contributes the Sync row to the "Features" section of the settings landing screen.
 */
@Module
@InstallIn(SingletonComponent::class)
object SyncSettingsItemModule {

    @Provides
    @IntoSet
    @RootSettings
    fun provideSyncSettingsItem(): SettingsItem = SyncSettingsItem
}
