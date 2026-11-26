package mega.privacy.android.feature.officeviewer.ooxml.model

/** The number schemes of lists (decimal, roman, letters) and the bullet characters of symbol fonts. */
internal object NumberFormat {

    fun format(n: Int, kind: String): String = when (kind) {
        "decimal", "arabic" -> n.toString()
        "decimalZero" -> if (n in 0..9) "0$n" else n.toString()
        "upperRoman", "romanUc" -> roman(n)
        "lowerRoman", "romanLc" -> roman(n).lowercase()
        "upperLetter", "alphaUc" -> letters(n)
        "lowerLetter", "alphaLc" -> letters(n).lowercase()
        "none" -> ""
        else -> n.toString()
    }

    /** Roman numerals above [MAX_ROMAN_NUMBER] need symbols that do not exist, so larger numbers are written in digits. */
    private fun roman(input: Int): String {
        if (input <= 0 || input > MAX_ROMAN_NUMBER) return input.toString()
        var n = input
        val values = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val symbols = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        val sb = StringBuilder()
        for (i in values.indices) while (n >= values[i]) { sb.append(symbols[i]); n -= values[i] }
        return sb.toString()
    }

    /**
     * Word and PowerPoint repeat the letter: A..Z, AA..ZZ, AAA... The file sets the first number of
     * a list, so a number above [MAX_LETTER_NUMBER] is written in digits, because a large number
     * would otherwise make a bullet of hundreds of letters.
     */
    private fun letters(n: Int): String {
        if (n <= 0 || n > MAX_LETTER_NUMBER) return n.toString()
        val letter = 'A' + (n - 1) % 26
        return letter.toString().repeat((n - 1) / 26 + 1)
    }

    /** Maps symbol-font private-use bullet characters to Unicode that system fonts have. */
    fun bulletChar(text: String, font: String?): String {
        if (text.isEmpty()) return text
        val c = text[0]
        val f = font?.lowercase().orEmpty()
        val mapped = when {
            c == '' || (f.contains("symbol") && c == '·') -> "•"
            c == '' || (f.contains("wingdings") && c == '§') -> "▪"
            c == '' || (f.contains("wingdings") && c == 'Ø') -> "➢"
            c == '' || (f.contains("wingdings") && c == 'ü') -> "✓"
            c == '' || (f.contains("wingdings") && c == 'v') -> "❖"
            c == '' || (f.contains("wingdings") && c == 'n') -> "■"
            c == '' || (f.contains("wingdings") && c == 'q') -> "❏"
            c == '' || (f.contains("wingdings") && c == '¨') -> "◻"
            f.contains("wingdings") && c == 'à' -> "→"
            f.contains("courier") && c == 'o' -> "◦"
            c in ''..'' -> "•"
            else -> null
        }
        return mapped ?: text
    }

    private const val MAX_ROMAN_NUMBER = 3999

    /** 30 repeats of a letter. */
    private const val MAX_LETTER_NUMBER = 780
}
