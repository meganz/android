package mega.privacy.android.feature.myaccount.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.myaccount.presentation.settings.ChangePasswordSettingsItem
import mega.privacy.android.navigation.contract.settings.SecuritySettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Contributes the account items to the Security and privacy settings screen.
 */
@Module
@InstallIn(SingletonComponent::class)
object MyAccountSettingsItemModule {

    @Provides
    @IntoSet
    @SecuritySettings
    fun provideChangePasswordSettingsItem(): SettingsItem = ChangePasswordSettingsItem
}
