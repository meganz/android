package mega.privacy.android.app.presentation.settings.mapper

import mega.privacy.android.app.presentation.settings.model.cameraUploadsTargetPreference
import mega.privacy.android.app.presentation.settings.model.customiseNavigationTargetPreference
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.SettingsNavKey
import mega.privacy.android.navigation.destination.qrCodeSettingsTargetPreference
import mega.privacy.android.navigation.settings.arguments.TargetPreference
import javax.inject.Inject

/**
 * Maps a [TargetPreference] of the legacy settings screen to the back stack of the Compose
 * settings.
 *
 * The landing screen is always the first key, so that back from the target screen opens the
 * landing screen, as back from a legacy preference screen opens the legacy settings list.
 * A target that has no Compose screen yet opens the landing screen only.
 */
class SettingsNavKeysMapper @Inject constructor() {

    /**
     * Invoke
     *
     * @param targetPreference The preference to open, or null to open the landing screen
     * @return The keys to add to the back stack, from the bottom to the top
     */
    operator fun invoke(targetPreference: TargetPreference?): List<SettingsNavKey> =
        listOfNotNull(SettingsHomeNavKey, targetPreference?.let(::getTargetNavKey))

    private fun getTargetNavKey(targetPreference: TargetPreference): SettingsNavKey? =
        when (targetPreference) {
            cameraUploadsTargetPreference -> SettingsCameraUploadsNavKey()
            customiseNavigationTargetPreference -> CustomiseNavigationNavKey()
            qrCodeSettingsTargetPreference -> SecuritySettingsNavKey
            else -> null
        }
}
