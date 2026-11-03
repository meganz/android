package mega.privacy.android.feature.auth.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.auth.navigation.AuthFeatureGraph
import mega.privacy.android.navigation.contract.FeatureDestination

/**
 * Hilt module that adds the destinations of this module to the navigation graph.
 */
@Module
@InstallIn(SingletonComponent::class)
class AuthModule {

    @Provides
    @IntoSet
    fun provideAuthFeatureDestination(): FeatureDestination = AuthFeatureGraph()
}
