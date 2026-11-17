package mega.privacy.android.domain.usecase.node.batchrename

/**
 * Splits [name] into the base name and the extension with its dot.
 * A leading dot is part of the base name, so that ".config" has no extension.
 * A folder name has no extension.
 */
internal fun splitBatchRenameName(name: String, isFolder: Boolean): Pair<String, String> {
    val dotIndex = name.lastIndexOf('.')
    return if (isFolder || dotIndex <= 0) {
        name to ""
    } else {
        name.substring(0, dotIndex) to name.substring(dotIndex)
    }
}
