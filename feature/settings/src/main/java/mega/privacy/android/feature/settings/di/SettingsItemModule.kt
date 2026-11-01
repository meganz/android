package mega.privacy.android.feature.settings.di

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import mega.privacy.android.navigation.contract.settings.AboutSettings
import mega.privacy.android.navigation.contract.settings.AdvancedSettings
import mega.privacy.android.navigation.contract.settings.AppearanceSettings
import mega.privacy.android.navigation.contract.settings.FileManagementSettings
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettings
import mega.privacy.android.navigation.contract.settings.MediaSettings
import mega.privacy.android.navigation.contract.settings.MyAccountSettingsItem
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.SecuritySettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Declares the [SettingsItem] set of each settings screen, so that a screen can be injected
 * before any feature contributes an item to it.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsItemModule {

    @Multibinds
    @RootSettings
    abstract fun rootSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @AppearanceSettings
    abstract fun appearanceSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @FileManagementSettings
    abstract fun fileManagementSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @MediaSettings
    abstract fun mediaSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @SecuritySettings
    abstract fun securitySettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @AdvancedSettings
    abstract fun advancedSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @HelpAndFeedbackSettings
    abstract fun helpAndFeedbackSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @Multibinds
    @AboutSettings
    abstract fun aboutSettingsItems(): Set<@JvmSuppressWildcards SettingsItem>

    @BindsOptionalOf
    @MyAccountSettingsItem
    abstract fun myAccountSettingsItem(): SettingsItem
}
