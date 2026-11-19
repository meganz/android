package mega.privacy.android.app.presentation.versions.model

/**
 * The viewer that opens a version when the user clicks it outside the selection mode
 */
enum class VersionFileOpenType {
    /**
     * Image preview
     */
    Image,

    /**
     * Media player, for a video or an audio file
     */
    Media,

    /**
     * Web browser, for a URL file
     */
    Url,

    /**
     * PDF viewer
     */
    Pdf,

    /**
     * Text editor
     */
    Text,

    /**
     * No viewer. The screen shows the options bottom sheet.
     */
    Unsupported,
}
