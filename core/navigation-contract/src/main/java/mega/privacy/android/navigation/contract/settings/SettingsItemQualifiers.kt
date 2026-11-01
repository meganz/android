package mega.privacy.android.navigation.contract.settings

import javax.inject.Qualifier

/**
 * Qualifies the [SettingsItem] set of the "Features" section of the settings landing screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class RootSettings

/**
 * Qualifies the [SettingsItem] set of the Appearance settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class AppearanceSettings

/**
 * Qualifies the [SettingsItem] set of the File management settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class FileManagementSettings

/**
 * Qualifies the [SettingsItem] set of the Media settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class MediaSettings

/**
 * Qualifies the [SettingsItem] set of the Security settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class SecuritySettings

/**
 * Qualifies the [SettingsItem] set of the Advanced settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class AdvancedSettings

/**
 * Qualifies the [SettingsItem] set of the Help and feedback settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class HelpAndFeedbackSettings

/**
 * Qualifies the [SettingsItem] set of the About settings screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class AboutSettings

/**
 * Qualifies the single optional [SettingsItem] that shows the My account header on the settings
 * landing screen.
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class MyAccountSettingsItem
