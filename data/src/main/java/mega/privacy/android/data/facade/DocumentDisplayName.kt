package mega.privacy.android.data.facade

/**
 * A document provider is given the name without its extension and puts the extension back from the
 * mime type. A name that is all extension, like ".keep", leaves nothing to give it, and a provider
 * handed an empty display name creates a document called "(invalid)".
 */
internal fun documentDisplayName(fileName: String): String =
    fileName.substringBeforeLast(".").ifEmpty { fileName }

/**
 * The extension used to rename around a collision. A name that is only a leading dot and a word is
 * a hidden file rather than a file of type "keep", so it has none.
 */
internal fun documentExtension(fileName: String): String =
    if (fileName.substringBeforeLast(".").isEmpty()) "" else fileName.substringAfterLast(".", "")
