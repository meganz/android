package mega.privacy.android.feature.texteditor.components.markdown

/**
 * Length of the YAML front matter block that starts [source], including its closing delimiter
 * but not the newline after it; 0 when the document has none.
 *
 * Front matter is not CommonMark, so the parser reads `---` as a thematic break and the key
 * lines under it as a setext heading. Both the reader and the editor must know the real extent
 * of the block, the reader to leave the metadata out and the editor to keep its bytes.
 *
 * The rules below are deliberately strict, because a document that merely STARTS with a
 * thematic break and holds another one later must not be read as metadata: that would hide
 * real content. The block must therefore open with a key or a comment on the line right after
 * the delimiter, every line until the closing delimiter must look like YAML, and at least one
 * of them must be a top-level key.
 */
internal fun frontMatterLength(source: String): Int {
    if (!source.startsWith(FrontMatterDelimiter)) return 0
    var lineStart = 0
    var lineNumber = 0
    var hasKey = false
    while (true) {
        val newline = source.indexOf('\n', lineStart)
        val lineEnd = if (newline == -1) source.length else newline
        val line = source.substring(lineStart, lineEnd)
        val trimmed = line.trimEnd()
        when {
            lineNumber == 0 -> if (trimmed != FrontMatterDelimiter) return 0

            trimmed == FrontMatterDelimiter || trimmed == FrontMatterEndDelimiter ->
                return if (hasKey) lineEnd else 0

            // Metadata opens with a key or a comment. A document that merely starts with a
            // thematic break has prose or a blank line here instead, and must not be hidden.
            lineNumber == 1 && !isComment(trimmed) && !YamlKey.matches(trimmed) -> return 0

            trimmed.isEmpty() || isComment(trimmed) || line.first().isWhitespace() -> Unit

            YamlKey.matches(trimmed) -> hasKey = true

            trimmed == "-" || trimmed.startsWith("- ") -> Unit

            else -> return 0
        }
        if (newline == -1) return 0
        lineStart = newline + 1
        lineNumber++
    }
}

private fun isComment(trimmed: String): Boolean = trimmed.startsWith("#")

private const val FrontMatterDelimiter = "---"
private const val FrontMatterEndDelimiter = "..."

/** A top-level YAML key: a name, then a colon that ends the line or is followed by a space. */
private val YamlKey = Regex("""^[^\s:#][^:]*:(\s.*)?$""")
