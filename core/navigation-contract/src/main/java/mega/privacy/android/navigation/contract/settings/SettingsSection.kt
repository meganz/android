package mega.privacy.android.navigation.contract.settings

/**
 * A section of one settings screen. A screen shows its sections in the order of the entries of its
 * enum, and shows each section as a header followed by the items of the section.
 *
 * Each settings screen has one enum that implements this interface, so that the type of
 * [SettingsItem.section] names the screen that the section belongs to.
 */
sealed interface SettingsSection

/**
 * Sections of the settings landing screen, which shows the items bound with [RootSettings].
 */
enum class RootSettingsSection : SettingsSection {
    /**
     * Settings of the account, for example Security.
     */
    Account,

    /**
     * Settings of each app feature, for example Camera uploads and Sync.
     */
    Features,

    /**
     * General settings of the app, for example Appearance and File management.
     */
    General,

    /**
     * Help and information about the app, for example About.
     */
    Support,
}

/**
 * Sections of the Appearance settings screen, which shows the items bound with
 * [AppearanceSettings].
 */
enum class AppearanceSettingsSection : SettingsSection {
    /**
     * Colour theme of the app.
     */
    Theme,

    /**
     * Settings of the Home screen and of the bottom navigation bar.
     */
    HomeAndNavigation,
}

/**
 * Sections of the File management settings screen, which shows the items bound with
 * [FileManagementSettings].
 */
enum class FileManagementSettingsSection : SettingsSection {
    /**
     * Settings of the Rubbish bin.
     */
    RubbishBin,

    /**
     * Settings of the versions of a file.
     */
    FileVersions,

    /**
     * Settings of the folder lists, for example the sorting and view mode.
     */
    FolderView,

    /**
     * Settings of the files that the app cannot open.
     */
    UnsupportedFiles,

    /**
     * Settings of the audio player.
     */
    Audio,
}

/**
 * Sections of the Media settings screen, which shows the items bound with [MediaSettings].
 *
 * The screen has one section without a header.
 */
enum class MediaSettingsSection : SettingsSection {
    /**
     * The only section of the screen.
     */
    Main,
}

/**
 * Sections of the Security settings screen, which shows the items bound with [SecuritySettings].
 */
enum class SecuritySettingsSection : SettingsSection {
    /**
     * Settings of the sign-in, for example Change password and Two-factor authentication.
     */
    SignIn,

    /**
     * Settings of the recovery of the account, for example the recovery key.
     */
    Recovery,

    /**
     * Settings of the lock of the app, for example Passcode lock.
     */
    AppLock,

    /**
     * Settings of the cookies and of the ads personalisation.
     */
    CookiesAndAds,
}

/**
 * Sections of the Advanced settings screen, which shows the items bound with [AdvancedSettings].
 */
enum class AdvancedSettingsSection : SettingsSection {
    /**
     * Settings of the storage on the device.
     */
    Storage,

    /**
     * Settings of the downloads, for example the download location.
     */
    Downloads,

    /**
     * Settings of the number of connections of each transfer.
     */
    TransferConnections,

    /**
     * Settings of the use of mobile data.
     */
    MobileData,
}

/**
 * Sections of the Help and feedback settings screen, which shows the items bound with
 * [HelpAndFeedbackSettings].
 *
 * The screen has one section without a header.
 */
enum class HelpAndFeedbackSettingsSection : SettingsSection {
    /**
     * The only section of the screen.
     */
    Main,
}

/**
 * Sections of the About settings screen, which shows the items bound with [AboutSettings].
 */
enum class AboutSettingsSection : SettingsSection {
    /**
     * Legal documents and settings, for example the Privacy policy.
     */
    Legal,

    /**
     * Versions of the app and of its libraries.
     */
    Version,
}
