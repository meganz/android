package mega.privacy.android.feature.chat.components.message.text.format

/**
 * Enum class defining all the possible format types for a text.
 */
enum class FormatType {
    /**
     * Bold.
     */
    Bold,

    /**
     * Italic.
     */
    Italic,

    /**
     * Strikethrough.
     */
    Strikethrough,

    /**
     * Single-line quote, shown in a monospace font.
     */
    Quote,

    /**
     * Multi-line quote, shown in a monospace font.
     */
    MultiQuote,

    /**
     * Link. Links are detected by the caller, for example URLs, emails or phone numbers.
     */
    Link
}
