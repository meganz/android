package mega.privacy.android.feature.texteditor.components.csv

/** Test helpers that feed text to the parser the way the text editor's loaders do. */
internal object CsvFixtures {

    /** Every fixture under `src/test/resources/csv`; each must round-trip unchanged. */
    val all = listOf(
        "simple.csv",
        "comma_in_quotes.csv",
        "escaped_quotes.csv",
        "newlines.csv",
        "quotes_and_newlines.csv",
        "header_only.csv",
        "utf8.csv",
        "json.csv",
        "semicolon_with_sep_hint.csv",
        "ragged.csv",
        "stray_quotes.csv",
        "unclosed_quote.csv",
        "whitespace.csv",
        "tab.tsv",
        "sample_people.csv",
    )

    fun load(name: String): String =
        checkNotNull(javaClass.getResourceAsStream("/csv/$name")) { "missing fixture $name" }
            .bufferedReader()
            .use { it.readText() }

    /** Lines as the file reader produces them: terminators stripped, no trailing empty line. */
    fun readerLines(text: String): List<String> = text.reader().readLines()

    /** Lines as the streaming loader produces them: split on `\n` only, `\r` kept. */
    fun streamingLines(text: String): List<String> = text.split("\n")

    /** Parses [lines] in chunks of [chunkSize], like the editor feeds streamed chunks. */
    fun parse(
        lines: List<String>,
        chunkSize: Int = Int.MAX_VALUE,
        maxQuotedFieldLines: Int = CsvParser.DEFAULT_MAX_QUOTED_FIELD_LINES,
    ): CsvParseResult {
        val parser = CsvParser(maxQuotedFieldLines)
        if (lines.isEmpty()) parser.feed(lines) else lines.chunked(chunkSize).forEach { parser.feed(it) }
        return parser.finish()
    }

    fun parse(text: String, chunkSize: Int = Int.MAX_VALUE): CsvParseResult =
        parse(readerLines(text), chunkSize)

    fun CsvDocument.allCells(): List<List<String>> = rows.indices.map { cellsOf(it) }
}
