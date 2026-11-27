package mega.privacy.android.feature.texteditor.components.markdown.rich

/**
 * One top-level Markdown construct: the blocks it parsed into, and the source range it holds in
 * the document. A list is one group, because its items only keep their markers and indentation
 * while they are written back together.
 */
data class RichSourceGroup(
    val blocks: List<RichBlock>,
    val start: Int,
    val end: Int,
)

/**
 * A parsed document together with the Markdown it came from. [MarkdownSourcePatcher] uses the
 * groups to write back only the constructs the user changed, so every other byte of the file,
 * including the blank lines between blocks, stays exactly as the user wrote it.
 */
data class RichSourcedDocument(
    val source: String,
    val document: RichDocument,
    val groups: List<RichSourceGroup> = emptyList(),
)
