package mega.privacy.android.navigation.destination

import android.os.Parcelable
import androidx.navigation3.runtime.NavKey
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey
import mega.privacy.android.navigation.settings.arguments.TargetPreference

/**
 * Settings destination that a caller outside the single activity can open, so it must be
 * [Parcelable] to be sent in an intent.
 */
interface SettingsNavKey : NavKey, Parcelable

@Serializable
data class LegacySettingsNavKey(
    val targetPreference: TargetPreference?,
) : NoNodeNavKey

/**
 * Preference key of the switch that auto-accepts contact requests received through the user's
 * QR code, shared by the settings screen that hosts it and the screens that navigate to it.
 */
const val QR_CODE_AUTO_ACCEPT_PREFERENCE_KEY = "settings_qrcode_autoaccept"

/**
 * Settings target that opens the security section at the QR code auto-accept switch.
 */
val qrCodeSettingsTargetPreference = TargetPreference(
    preferenceId = QR_CODE_AUTO_ACCEPT_PREFERENCE_KEY,
    requiresNavigation = false,
    rootKey = "security",
)

@Serializable
data object CookieSettingsNavKey : NavKey

/**
 * Camera uploads settings
 *
 * @property showDisableCameraUploadsPrompt True if the screen must show the prompt to disable
 * camera uploads when it opens, because the user selected the disable action of the camera
 * uploads notification
 */
@Serializable
@Parcelize
data class SettingsCameraUploadsNavKey(
    val showDisableCameraUploadsPrompt: Boolean = false,
) : SettingsNavKey

@Serializable
@Parcelize
data object SyncSettingsNavKey : NavKey, Parcelable

@Serializable
data object PasscodeSettingsNavKey : NoNodeNavKey

@Serializable
data object TransfersSettingsNavKey : NavKey

@Serializable
data object SortingAndViewModeSettingsNavKey : NavKey

@Serializable
@Parcelize
data object SettingsHomeNavKey : SettingsNavKey, NoNodeNavKey

@Serializable
@Parcelize
data object AppearanceSettingsNavKey : SettingsNavKey, NoNodeNavKey

@Serializable
@Parcelize
data object FileManagementSettingsNavKey : SettingsNavKey, NoNodeNavKey

@Serializable
@Parcelize
data object SecuritySettingsNavKey : SettingsNavKey, NoNodeNavKey

@Serializable
@Parcelize
data object AdvancedSettingsNavKey : SettingsNavKey, NoNodeNavKey

/**
 * Storage page, which shows what MEGA stores on the device and lets the user clear it item by item.
 * The feature of the Storage page registers its destination; the Data and storage settings only
 * navigate to it, so that the two feature modules do not depend on each other.
 */
@Serializable
@Parcelize
data object DeviceStorageNavKey : SettingsNavKey, NoNodeNavKey

@Serializable
@Parcelize
data object HelpAndFeedbackSettingsNavKey : SettingsNavKey, NoNodeNavKey

@Serializable
@Parcelize
data object AboutSettingsNavKey : SettingsNavKey, NoNodeNavKey
