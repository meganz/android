package mega.privacy.android.feature.myaccount.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.myaccount.navigation.MyAccountFeatureDestination
import mega.privacy.android.feature.myaccount.presentation.settings.MyAccountHeaderSettingsItem
import mega.privacy.android.feature.myaccount.presentation.widget.MyAccountHomeWidget
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.home.HomeWidget
import mega.privacy.android.navigation.contract.settings.MyAccountSettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Dependency injection module for MyAccount feature
 */

@Module
@InstallIn(SingletonComponent::class)
class MyAccountModule {

    @Provides
    @IntoSet
    fun provideMyAccountWidget(widget: MyAccountHomeWidget): HomeWidget = widget

    /**
     * Provide the My Account feature navigation destination.
     */
    @Provides
    @IntoSet
    fun provideMyAccountFeatureDestination(): FeatureDestination = MyAccountFeatureDestination()

    /**
     * Provide the My account header of the settings landing screen.
     */
    @Provides
    @MyAccountSettingsItem
    fun provideMyAccountSettingsItem(): SettingsItem = MyAccountHeaderSettingsItem()
}
