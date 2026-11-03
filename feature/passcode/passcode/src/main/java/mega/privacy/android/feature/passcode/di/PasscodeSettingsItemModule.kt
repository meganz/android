package mega.privacy.android.feature.passcode.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.passcode.presentation.settings.PasscodeSettingsItem
import mega.privacy.android.navigation.contract.settings.SecuritySettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Contributes the Passcode lock item to the Security settings screen.
 */
@Module
@InstallIn(SingletonComponent::class)
object PasscodeSettingsItemModule {

    @Provides
    @IntoSet
    @SecuritySettings
    fun providePasscodeSettingsItem(): SettingsItem = PasscodeSettingsItem
}
