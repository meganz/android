package mega.privacy.android.app.di

import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import mega.privacy.android.data.wrapper.CameraUploadsNotificationManagerWrapper
import mega.privacy.android.data.wrapper.CookieEnabledCheckWrapper
import org.mockito.kotlin.mock

@TestInstallIn(
    replaces = [UtilWrapperModule::class],
    components = [SingletonComponent::class]
)
@Module
object TestUtilWrapperModule {

    @Provides
    fun provideNotificationHelper() = mock<CameraUploadsNotificationManagerWrapper>()

    @Provides
    fun provideCookieEnabledCheckWrapper() = mock<CookieEnabledCheckWrapper>()
}
