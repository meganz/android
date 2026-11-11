package mega.privacy.android.feature.texteditor.components.rtf

import java.nio.charset.Charset

/**
 * The code pages an RTF file can name, and the glyph tables of the symbol fonts that word
 * processors use for list bullets.
 *
 * Each code page has a list of charset names that are tried in order, because the JVM and
 * Android do not register the same names. A code page with no charset on the device resolves
 * to null, and the caller then keeps the charset it had.
 */
internal object RtfCharsets {

    /** The charset of `\ansi`, and the last fallback. */
    val Default: Charset by lazy { resolve(WINDOWS_1252) ?: Charsets.ISO_8859_1 }

    private val fontCharsets: Map<Int, Charset> by lazy { resolveAll(FONT_CHARSETS) }
    private val codePages: Map<Int, Charset> by lazy { resolveAll(CODE_PAGES) }
    private val multiByteCharsets: Set<Charset> by lazy {
        (fontCharsets.values + codePages.values).filterTo(HashSet()) { charset ->
            runCatching { charset.newEncoder().maxBytesPerChar() > 1f }.getOrDefault(false)
        }
    }

    /** The charset of a font declared with `\fcharsetN`; null when N names no code page. */
    fun forFontCharset(fontCharset: Int): Charset? = fontCharsets[fontCharset]

    /** The charset of `\ansicpgN` or `\cpgN`; null when N is not a known code page. */
    fun forCodePage(codePage: Int): Charset? = codePages[codePage]

    /** True when a character of [charset] can take more than one byte. */
    fun isMultiByte(charset: Charset): Boolean = charset in multiByteCharsets

    /**
     * The glyph table of the symbol font [fontName], or null when the font is a text font.
     * A symbol font stores glyph indexes and not characters, so its bytes cannot be decoded
     * with a code page. Only the glyphs used as list bullets are mapped.
     */
    fun symbolGlyphs(fontName: String): Map<Int, Char>? = when (fontName.lowercase()) {
        "symbol" -> SYMBOL_GLYPHS
        "wingdings" -> WINGDINGS_GLYPHS
        else -> null
    }

    private fun resolveAll(table: Map<Int, List<String>>): Map<Int, Charset> =
        table.mapNotNull { (key, names) -> resolve(names)?.let { key to it } }.toMap()

    private fun resolve(names: List<String>): Charset? = names.firstNotNullOfOrNull { name ->
        runCatching { Charset.forName(name) }.getOrNull()
    }

    private val WINDOWS_1252 = listOf("windows-1252")
    private val MAC_ROMAN = listOf("x-MacRoman", "MacRoman", "macintosh")
    private val SHIFT_JIS = listOf("windows-31j", "Shift_JIS")
    private val KOREAN = listOf("x-windows-949", "windows-949", "EUC-KR")
    private val JOHAB = listOf("x-Johab", "johab")
    private val SIMPLIFIED_CHINESE = listOf("GBK", "windows-936", "GB2312")
    private val TRADITIONAL_CHINESE = listOf("x-windows-950", "windows-950", "Big5")
    private val THAI = listOf("x-windows-874", "windows-874", "TIS-620")
    private val CP_437 = listOf("IBM437", "cp437")
    private val CP_850 = listOf("IBM850", "cp850")
    private val CENTRAL_EUROPEAN = listOf("windows-1250")
    private val CYRILLIC = listOf("windows-1251")
    private val GREEK = listOf("windows-1253")
    private val TURKISH = listOf("windows-1254")
    private val HEBREW = listOf("windows-1255")
    private val ARABIC = listOf("windows-1256")
    private val BALTIC = listOf("windows-1257")
    private val VIETNAMESE = listOf("windows-1258")

    private val FONT_CHARSETS: Map<Int, List<String>> = mapOf(
        0 to WINDOWS_1252,
        77 to MAC_ROMAN,
        78 to SHIFT_JIS,
        79 to KOREAN,
        80 to SIMPLIFIED_CHINESE,
        81 to TRADITIONAL_CHINESE,
        82 to JOHAB,
        83 to listOf("x-MacHebrew", "MacHebrew"),
        84 to listOf("x-MacArabic", "MacArabic"),
        85 to listOf("x-MacGreek", "MacGreek"),
        86 to listOf("x-MacTurkish", "MacTurkish"),
        87 to listOf("x-MacThai", "MacThai"),
        88 to listOf("x-MacCentralEurope", "MacCentralEurope"),
        89 to listOf("x-MacCyrillic", "MacCyrillic"),
        128 to SHIFT_JIS,
        129 to KOREAN,
        130 to JOHAB,
        134 to SIMPLIFIED_CHINESE,
        136 to TRADITIONAL_CHINESE,
        161 to GREEK,
        162 to TURKISH,
        163 to VIETNAMESE,
        177 to HEBREW,
        178 to ARABIC,
        186 to BALTIC,
        204 to CYRILLIC,
        222 to THAI,
        238 to CENTRAL_EUROPEAN,
        254 to CP_437,
        255 to CP_850,
    )

    private val CODE_PAGES: Map<Int, List<String>> = mapOf(
        437 to CP_437,
        819 to listOf("ISO-8859-1"),
        850 to CP_850,
        852 to listOf("IBM852", "cp852"),
        866 to listOf("IBM866", "cp866"),
        874 to THAI,
        932 to SHIFT_JIS,
        936 to SIMPLIFIED_CHINESE,
        949 to KOREAN,
        950 to TRADITIONAL_CHINESE,
        1250 to CENTRAL_EUROPEAN,
        1251 to CYRILLIC,
        1252 to WINDOWS_1252,
        1253 to GREEK,
        1254 to TURKISH,
        1255 to HEBREW,
        1256 to ARABIC,
        1257 to BALTIC,
        1258 to VIETNAMESE,
        10000 to MAC_ROMAN,
        65001 to listOf("UTF-8"),
    )

    private val SYMBOL_GLYPHS: Map<Int, Char> = mapOf(0xB7 to '\u2022')

    /**
     * The values are the ones of the published Wingdings to Unicode table, except 0xD8: its
     * value there is U+2B9A, which was added in Unicode 7 and which many device fonts do not
     * have, so the older arrowhead U+27A2 of the same shape is used.
     */
    private val WINGDINGS_GLYPHS: Map<Int, Char> = mapOf(
        0x6C to '\u25CF',
        0x6E to '\u25A0',
        0x6F to '\u25A1',
        0x71 to '\u2751',
        0x76 to '\u2756',
        0x9F to '\u2022',
        0xA7 to '\u25AA',
        0xD8 to '\u27A2',
        0xFC to '\u2714',
    )
}
