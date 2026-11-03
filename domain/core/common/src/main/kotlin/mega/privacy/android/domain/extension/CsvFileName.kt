package mega.privacy.android.domain.extension

/** Delimiter-separated file extensions the text editor shows as a table. */
private val CSV_EXTENSIONS = setOf("csv", "tsv")

/**
 * Returns true when [fileName] has a CSV extension (`.csv` / `.tsv`), case-insensitive.
 * Single source of truth for CSV detection.
 */
fun isCsvFileName(fileName: String): Boolean =
    fileName.contains('.') && fileName.substringAfterLast('.', "").lowercase() in CSV_EXTENSIONS
