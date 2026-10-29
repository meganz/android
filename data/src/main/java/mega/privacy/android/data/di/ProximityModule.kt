package mega.privacy.android.data.di

import android.content.Context
import android.hardware.SensorManager
import android.os.PowerManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.call.ProximityScreenOffFacade
import mega.privacy.android.data.facade.call.ProximitySensorFacade
import mega.privacy.android.data.gateway.call.ProximityScreenOffGateway
import mega.privacy.android.data.gateway.call.ProximitySensorGateway
import mega.privacy.android.data.repository.call.ProximityRepositoryImpl
import mega.privacy.android.domain.repository.ProximityRepository
import javax.inject.Singleton

/**
 * Provides the proximity implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ProximityModule {

    @Binds
    @Singleton
    abstract fun bindProximityRepository(implementation: ProximityRepositoryImpl): ProximityRepository

    companion object {

        /**
         * Provides the [ProximitySensorGateway]. The [SensorManager] is not bound, so that it
         * cannot conflict with other [SensorManager] bindings.
         */
        @Provides
        fun provideProximitySensorGateway(
            @ApplicationContext context: Context,
        ): ProximitySensorGateway =
            ProximitySensorFacade(context.getSystemService(SensorManager::class.java))

        /**
         * Provides the [ProximityScreenOffGateway]. The [PowerManager] is not bound, so that it
         * cannot conflict with other [PowerManager] bindings.
         */
        @Provides
        fun provideProximityScreenOffGateway(
            @ApplicationContext context: Context,
        ): ProximityScreenOffGateway =
            ProximityScreenOffFacade(context.getSystemService(PowerManager::class.java))
    }
}
