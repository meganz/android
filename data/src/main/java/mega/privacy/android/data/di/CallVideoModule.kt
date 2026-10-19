package mega.privacy.android.data.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.repository.call.CameraDeviceRepositoryImpl
import mega.privacy.android.domain.repository.CameraDeviceRepository
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import javax.inject.Singleton

/**
 * Provides the call video implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CallVideoModule {

    @Binds
    @Singleton
    abstract fun bindCameraDeviceRepository(
        implementation: CameraDeviceRepositoryImpl,
    ): CameraDeviceRepository

    companion object {

        @Provides
        fun provideCameraEnumerator(@ApplicationContext context: Context): CameraEnumerator =
            Camera2Enumerator(context)
    }
}
