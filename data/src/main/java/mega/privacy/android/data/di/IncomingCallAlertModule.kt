package mega.privacy.android.data.di

import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.call.IncomingCallAlertModeFacade
import mega.privacy.android.data.facade.call.IncomingCallRingtoneFacade
import mega.privacy.android.data.facade.call.IncomingCallSilenceTriggerFacade
import mega.privacy.android.data.facade.call.IncomingCallVibrationFacade
import mega.privacy.android.data.gateway.call.IncomingCallAlertModeGateway
import mega.privacy.android.data.gateway.call.IncomingCallRingtoneGateway
import mega.privacy.android.data.gateway.call.IncomingCallSilenceTriggerGateway
import mega.privacy.android.data.gateway.call.IncomingCallVibrationGateway
import mega.privacy.android.data.repository.call.IncomingCallAlertRepositoryImpl
import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import javax.inject.Singleton

/**
 * Provides the incoming call alert implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class IncomingCallAlertModule {

    @Binds
    @Singleton
    abstract fun bindIncomingCallAlertRepository(
        implementation: IncomingCallAlertRepositoryImpl,
    ): IncomingCallAlertRepository

    @Binds
    abstract fun bindIncomingCallAlertModeGateway(
        implementation: IncomingCallAlertModeFacade,
    ): IncomingCallAlertModeGateway

    @Binds
    @Singleton
    abstract fun bindIncomingCallRingtoneGateway(
        implementation: IncomingCallRingtoneFacade,
    ): IncomingCallRingtoneGateway

    @Binds
    abstract fun bindIncomingCallSilenceTriggerGateway(
        implementation: IncomingCallSilenceTriggerFacade,
    ): IncomingCallSilenceTriggerGateway

    companion object {

        /**
         * Provides the [IncomingCallVibrationGateway] with the default vibrator. This is the only
         * place that selects between [VibratorManager] on API 31 and higher and the older
         * [Vibrator] service. The [Vibrator] is not bound, so that it cannot conflict with other
         * [Vibrator] bindings.
         */
        @Provides
        fun provideIncomingCallVibrationGateway(
            @ApplicationContext context: Context,
        ): IncomingCallVibrationGateway = IncomingCallVibrationFacade(
            context = context,
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            }
        )
    }
}
