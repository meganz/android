package mega.privacy.android.domain.extension

/**
 * Returns true when [fileName] has the RTF extension (`.rtf`), case-insensitive.
 * Single source of truth for RTF detection.
 */
fun isRtfFileName(fileName: String): Boolean =
    fileName.contains('.') && fileName.substringAfterLast('.', "").lowercase() == RTF_EXTENSION

private const val RTF_EXTENSION = "rtf"
