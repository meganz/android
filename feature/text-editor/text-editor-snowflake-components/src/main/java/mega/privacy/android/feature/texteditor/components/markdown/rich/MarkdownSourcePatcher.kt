package mega.privacy.android.feature.texteditor.components.markdown.rich

import javax.inject.Inject

/**
 * Writes an edited [RichDocument] back into the Markdown it was parsed from, replacing only the
 * constructs that changed.
 *
 * Serializing the whole document instead would rewrite the entire file on every save: bullets,
 * indentation, blank lines, the trailing newline and any syntax the editor does not model, such
 * as Obsidian links, would all come back in the editor's own spelling. Blocks the user did not
 * touch are therefore emitted as the exact bytes they were read from.
 */
class MarkdownSourcePatcher @Inject constructor(
    private val toMarkdown: RichDocumentToMarkdownConverter,
) {

    fun patch(document: RichDocument, origin: RichSourcedDocument): String {
        // A source with no groups is empty or blank, and its whitespace is the whole file: an
        // untouched document must write it back as it is, not as the nothing it parsed into.
        if (origin.groups.isEmpty()) {
            return if (document == origin.document) origin.source else toMarkdown.convert(document)
        }
        val out = StringBuilder(origin.source.length)
        var cursor = 0
        // The source text between two constructs is theirs to keep. It cannot be kept around a
        // construct that was inserted or deleted, because it then separates a different pair of
        // blocks, so those boundaries get a blank line instead.
        var separateWithBlankLine = false
        align(document.blocks, origin.groups).forEach { segment ->
            when (segment) {
                is Segment.Kept -> {
                    val group = origin.groups[segment.group]
                    appendSeparator(out, origin.source, cursor, group.start, separateWithBlankLine)
                    out.append(origin.source, group.start, group.end)
                    cursor = group.end
                    separateWithBlankLine = false
                }

                is Segment.Replaced -> {
                    val replaced = segment.groups
                    if (replaced.isEmpty()) {
                        appendSeparator(out, origin.source, cursor, cursor, synthesize = true)
                        out.append(serialize(segment.blocks, MarkdownStyle.Default))
                        separateWithBlankLine = true
                        return@forEach
                    }
                    if (segment.blocks.isEmpty()) {
                        // A deleted construct takes one neighbouring blank line with it: the one
                        // in front of it, or the one behind it when it opens the document.
                        if (out.isEmpty()) separateWithBlankLine = true
                        cursor = origin.groups[replaced.last].end
                        return@forEach
                    }
                    val from = origin.groups[replaced.first].start
                    appendSeparator(out, origin.source, cursor, from, separateWithBlankLine)
                    out.append(serialize(segment.blocks, styleOf(origin, replaced)))
                    cursor = origin.groups[replaced.last].end
                    separateWithBlankLine = false
                }
            }
        }
        out.append(origin.source, cursor, origin.source.length)
        return out.toString()
    }

    private fun serialize(blocks: List<RichBlock>, style: MarkdownStyle): String =
        toMarkdown.convert(RichDocument(blocks), style)

    /** Writes what separates the text so far from what comes next, or nothing at the start. */
    private fun appendSeparator(
        out: StringBuilder,
        source: String,
        from: Int,
        to: Int,
        synthesize: Boolean,
    ) {
        when {
            !synthesize -> out.append(source, from, to)
            out.isNotEmpty() -> out.append(BlockSeparator)
        }
    }

    /**
     * Pairs the current blocks with the groups they were read from. A group whose blocks are
     * still there, unchanged and in order, is kept; everything else is replaced.
     *
     * After a mismatch the walk looks ahead for the next group that matches again, so an edit
     * in one place does not make the rest of the document dirty. The lookahead is bounded, and
     * giving up only means more of the file is re-serialized, never that it is written wrongly:
     * a kept group is only ever kept because its source still parses to the blocks it replaces.
     */
    private fun align(blocks: List<RichBlock>, groups: List<RichSourceGroup>): List<Segment> {
        val segments = mutableListOf<Segment>()
        var block = 0
        var group = 0
        while (group < groups.size || block < blocks.size) {
            if (group < groups.size && matchesAt(blocks, block, groups[group].blocks)) {
                segments += Segment.Kept(group)
                block += groups[group].blocks.size
                group++
                continue
            }
            val sync = findSync(blocks, block, groups, group)
            val nextGroup = sync?.first ?: groups.size
            val nextBlock = sync?.second ?: blocks.size
            segments += Segment.Replaced(
                groups = group until nextGroup,
                blocks = blocks.subList(block, nextBlock),
            )
            group = nextGroup
            block = nextBlock
        }
        return segments
    }

    /** The nearest later point where the document and the source line up again, or null. */
    private fun findSync(
        blocks: List<RichBlock>,
        block: Int,
        groups: List<RichSourceGroup>,
        group: Int,
    ): Pair<Int, Int>? {
        val lastBlock = minOf(blocks.size, block + Lookahead)
        val lastGroup = minOf(groups.size, group + Lookahead)
        for (nextBlock in block..lastBlock) {
            for (nextGroup in group until lastGroup) {
                if (nextGroup == group && nextBlock == block) continue
                if (matchesAt(blocks, nextBlock, groups[nextGroup].blocks)) {
                    return nextGroup to nextBlock
                }
            }
        }
        return null
    }

    private fun matchesAt(blocks: List<RichBlock>, at: Int, group: List<RichBlock>): Boolean {
        if (at + group.size > blocks.size) return false
        return group.indices.all { blocks[at + it] == group[it] }
    }

    /** The spelling the replaced source used, so a changed block is written back in it. */
    private fun styleOf(origin: RichSourcedDocument, replaced: IntRange): MarkdownStyle {
        if (replaced.isEmpty()) return MarkdownStyle.Default
        val start = origin.groups[replaced.first].start
        val end = origin.groups[replaced.last].end
        return markdownStyleOf(origin.source.substring(start, end))
    }

    private sealed interface Segment {
        /** The group's own source is written back unchanged. */
        data class Kept(val group: Int) : Segment

        /** [blocks] are serialized in place of [groups], which may be empty for an insert. */
        data class Replaced(val groups: IntRange, val blocks: List<RichBlock>) : Segment
    }
}

private const val BlockSeparator = "\n\n"

/** Groups and blocks scanned after a mismatch before the walk gives up and re-serializes. */
private const val Lookahead = 64
