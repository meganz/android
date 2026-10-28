package mega.privacy.android.feature.zipbrowser.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.feature.zipbrowser.menu.ZipBrowserMenuOptionsProvider
import mega.privacy.android.feature.zipbrowser.navigation.ZipBrowserFeatureDestination
import mega.privacy.android.navigation.contract.FeatureDestination

@Module
@InstallIn(SingletonComponent::class)
abstract class ZipBrowserModule {

    @Binds
    @IntoSet
    abstract fun bindZipBrowserMenuOptionsProvider(
        provider: ZipBrowserMenuOptionsProvider,
    ): NodeMenuOptionsProvider

    companion object {
        @Provides
        @IntoSet
        fun provideZipBrowserFeatureDestination(): FeatureDestination =
            ZipBrowserFeatureDestination()
    }
}
