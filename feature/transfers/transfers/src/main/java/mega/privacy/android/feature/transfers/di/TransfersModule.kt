package mega.privacy.android.feature.transfers.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.transfers.navigation.TransfersFeatureDestination
import mega.privacy.android.feature.transfers.presentation.settings.TransfersSettingsItem
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.settings.AdvancedSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

@Module
@InstallIn(SingletonComponent::class)
class TransfersModule {

    @Provides
    @IntoSet
    fun provideTransfersFeatureDestination(): FeatureDestination = TransfersFeatureDestination()

    @Provides
    @IntoSet
    @AdvancedSettings
    fun provideTransfersSettingsItem(): SettingsItem = TransfersSettingsItem
}
