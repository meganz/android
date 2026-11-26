package mega.privacy.android.feature.officeviewer.ooxml.model

/** An Office Math (OMML) expression as a tree, for a renderer that lays it out in two dimensions. */
internal sealed interface MathNode {
    /** A run of characters; variables are italic, numbers, operators and function names upright. */
    data class Text(val text: String, val italic: Boolean) : MathNode
    data class Row(val items: List<MathNode>) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode

    /** [base] with a subscript, a superscript or both. When [before] is true, [sub] and [sup] sit in front of [base]. */
    data class Script(val base: MathNode, val sub: MathNode?, val sup: MathNode?, val before: Boolean = false) : MathNode
    data class Radical(val degree: MathNode?, val body: MathNode) : MathNode

    /** A large operator (sum, product, integral) with limits [sub] and [sup]. */
    data class Nary(val symbol: String, val sub: MathNode?, val sup: MathNode?, val body: MathNode, val limitsUnderOver: Boolean) : MathNode

    /** Brackets around [items], which [separator] divides. The brackets grow to the height of the content. */
    data class Delimited(val open: String, val close: String, val separator: String, val items: List<MathNode>) : MathNode

    /** [base] with [below] or [above] centred under or over it (lim, max). */
    data class Limit(val base: MathNode, val below: MathNode?, val above: MathNode?) : MathNode
    data class Accent(val body: MathNode, val mark: String) : MathNode
    data class Bar(val body: MathNode, val over: Boolean) : MathNode
    data class Matrix(val rows: List<List<MathNode>>) : MathNode

    /** Lines of an equation array, one under the other. */
    data class Lines(val rows: List<MathNode>) : MathNode
}
