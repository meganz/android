package mega.privacy.android.feature.zipbrowser.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.zipbrowser.navigation.ZipBrowserFeatureDestination
import mega.privacy.android.navigation.contract.FeatureDestination

@Module
@InstallIn(SingletonComponent::class)
class ZipBrowserModule {

    @Provides
    @IntoSet
    fun provideZipBrowserFeatureDestination(): FeatureDestination = ZipBrowserFeatureDestination()
}
