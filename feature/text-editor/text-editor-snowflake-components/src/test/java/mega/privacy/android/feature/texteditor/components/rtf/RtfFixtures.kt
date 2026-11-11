package mega.privacy.android.feature.texteditor.components.rtf

/** Test helpers that feed text to the parser the way the text editor's loaders do. */
internal object RtfFixtures {

    fun load(name: String): String =
        checkNotNull(javaClass.getResourceAsStream("/rtf/$name")) { "missing fixture $name" }
            .bufferedReader()
            .use { it.readText() }

    /** Parses [text] in chunks of [chunkSize] lines, like the editor feeds streamed chunks. */
    fun parse(text: String, chunkSize: Int = Int.MAX_VALUE): RtfParseResult {
        val parser = RtfParser()
        text.split("\n").chunked(chunkSize).forEach { parser.feed(it) }
        return parser.finish()
    }

    fun document(text: String): RtfDocument = parse(text).document

    fun RtfDocument.paragraphs(): List<RtfBlock.Paragraph> = blocks.filterIsInstance<RtfBlock.Paragraph>()

    fun RtfBlock.Paragraph.text(): String = runs.joinToString("") { it.text }

    /** The text of each paragraph of the document. */
    fun RtfDocument.texts(): List<String> = paragraphs().map { it.text() }
}
