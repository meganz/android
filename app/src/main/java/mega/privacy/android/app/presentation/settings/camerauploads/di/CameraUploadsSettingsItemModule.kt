package mega.privacy.android.app.presentation.settings.camerauploads.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.app.presentation.settings.camerauploads.CameraUploadsSettingsItem
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Contributes the Camera uploads row to the "Features" section of the settings landing screen.
 */
@Module
@InstallIn(SingletonComponent::class)
object CameraUploadsSettingsItemModule {

    @Provides
    @IntoSet
    @RootSettings
    fun provideCameraUploadsSettingsItem(): SettingsItem = CameraUploadsSettingsItem
}
