package mega.privacy.android.feature.texteditor.components.markdown.rich

/**
 * The spellings CommonMark leaves open: which bullet starts a list item, how deep a nested item
 * is indented, which character fences a code block, and so on. A block that the user edits is
 * written back in the spelling its own source used, so an edit does not restyle the file.
 */
internal data class MarkdownStyle(
    val bullet: Char = '-',
    val orderedDelimiter: Char = '.',
    val indentWidth: Int = 4,
    val fence: Char = '`',
    val emphasis: String = "*",
    val strong: String = "**",
    val setextHeadings: Boolean = false,
) {
    companion object {
        val Default = MarkdownStyle()
    }
}

/** Reads the spellings [source] uses. Anything it does not show keeps the default. */
internal fun markdownStyleOf(source: String): MarkdownStyle {
    val lines = source.lines()
    val default = MarkdownStyle.Default
    return MarkdownStyle(
        bullet = lines.firstNotNullOfOrNull { bulletOf(it) } ?: default.bullet,
        orderedDelimiter = lines.firstNotNullOfOrNull { orderedDelimiterOf(it) }
            ?: default.orderedDelimiter,
        indentWidth = lines.mapNotNull { markerIndentOf(it) }.minOrNull() ?: default.indentWidth,
        fence = lines.firstNotNullOfOrNull { fenceOf(it) } ?: default.fence,
        emphasis = if (UnderscoreEmphasis.containsMatchIn(source)) "_" else default.emphasis,
        strong = if (source.contains("__")) "__" else default.strong,
        setextHeadings = lines.indices.any { isSetextHeadingUnderline(lines, it) },
    )
}

/** The bullet of a list item line, or null when the line starts no bullet item. */
private fun bulletOf(line: String): Char? {
    val trimmed = line.trimStart()
    val bullet = trimmed.firstOrNull()?.takeIf { it in BulletCharacters } ?: return null
    return bullet.takeIf { endsMarker(trimmed, 1) }
}

/** The delimiter after the number of an ordered item line, or null when there is no item. */
private fun orderedDelimiterOf(line: String): Char? {
    val trimmed = line.trimStart()
    if (trimmed.firstOrNull()?.isDigit() != true) return null
    val delimiter = trimmed.indexOfFirst { !it.isDigit() }.takeIf { it > 0 } ?: return null
    if (trimmed[delimiter] !in OrderedDelimiters || !endsMarker(trimmed, delimiter + 1)) return null
    return trimmed[delimiter]
}

/** How far a nested item line is indented, or null when the line starts no indented item. */
private fun markerIndentOf(line: String): Int? {
    if (bulletOf(line) == null && orderedDelimiterOf(line) == null) return null
    return (line.length - line.trimStart().length).takeIf { it > 0 }
}

private fun fenceOf(line: String): Char? = when {
    line.trimStart().startsWith("```") -> '`'
    line.trimStart().startsWith("~~~") -> '~'
    else -> null
}

/** An underline only makes a heading when it follows the text it underlines. */
private fun isSetextHeadingUnderline(lines: List<String>, index: Int): Boolean {
    if (index == 0 || lines[index - 1].isBlank()) return false
    val trimmed = lines[index].trimStart()
    if (trimmed.isEmpty()) return false
    return trimmed.all { it == '=' } || trimmed.all { it == '-' }
}

private fun endsMarker(trimmed: String, index: Int): Boolean =
    index >= trimmed.length || trimmed[index] == ' ' || trimmed[index] == '\t'

private val BulletCharacters = setOf('-', '+', '*')
private val OrderedDelimiters = setOf('.', ')')

/** An underscore that opens emphasis: at a word boundary, with text right after it. */
private val UnderscoreEmphasis = Regex("""(^|[^\w\\_])_[^\s_]""", RegexOption.MULTILINE)
