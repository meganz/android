package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import mega.privacy.android.feature.officeviewer.ooxml.OoxmlPackage
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.model.Align
import mega.privacy.android.feature.officeviewer.ooxml.model.Bullet
import mega.privacy.android.feature.officeviewer.ooxml.model.LineSpacing
import mega.privacy.android.feature.officeviewer.ooxml.model.LinkTarget
import mega.privacy.android.feature.officeviewer.ooxml.model.NumberFormat
import mega.privacy.android.feature.officeviewer.ooxml.model.Paragraph
import mega.privacy.android.feature.officeviewer.ooxml.model.ParagraphStyle
import mega.privacy.android.feature.officeviewer.ooxml.model.RunStyle
import mega.privacy.android.feature.officeviewer.ooxml.model.TextRun
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteFloatOrNull
import java.util.Locale

/**
 * Reads DrawingML properties (fills, lines, geometry, transforms, text) of shapes that live in
 * [part]. Relationship ids (pictures, links) resolve against [part].
 *
 * @param slideIndexOf Returns the index of a slide part in the slide list, so that a link can
 * target another slide. Null when the file has no slides.
 */
internal class DrawingParser(
    val pkg: OoxmlPackage,
    val part: String,
    val theme: Theme,
    val colors: ColorResolver,
    val slideIndexOf: ((part: String) -> Int?)? = null,
) {

    fun withPart(newPart: String) = DrawingParser(pkg, newPart, theme, colors, slideIndexOf)

    /** The target of the `a:hlinkClick` in [rPr]: an address outside the file, or another slide. */
    private fun linkOf(rPr: XmlNode?): LinkTarget? {
        val click = rPr?.child("hlinkClick") ?: return null
        val relationship = pkg.relationship(part, click.attr("r:id")) ?: return null
        if (relationship.isExternal) return LinkTarget.Url(relationship.target)
        return slideIndexOf?.invoke(pkg.resolve(part, relationship.target))?.let { LinkTarget.Slide(it) }
    }

    fun xfrm(node: XmlNode?): Xfrm? {
        if (node == null) return null
        val off = node.child("off") ?: return null
        val ext = node.child("ext") ?: return null
        return Xfrm(
            box = Box(emuToPt(off.longAttr("x")), emuToPt(off.longAttr("y")), emuToPt(ext.longAttr("cx")), emuToPt(ext.longAttr("cy"))),
            rotDeg = (node.longAttr("rot") ?: 0L) / 60000f,
            flipH = isTrue(node.attr("flipH")),
            flipV = isTrue(node.attr("flipV")),
        )
    }

    fun childBox(xfrm: XmlNode?): Box? {
        val off = xfrm?.child("chOff") ?: return null
        val ext = xfrm.child("chExt") ?: return null
        return Box(emuToPt(off.longAttr("x")), emuToPt(off.longAttr("y")), emuToPt(ext.longAttr("cx")), emuToPt(ext.longAttr("cy")))
    }

    /** The fill set directly in [props] (an spPr, bgPr or tcPr), or null when it sets none. */
    fun directFill(props: XmlNode?, phClr: Int? = null, groupFill: Fill? = null): Fill? {
        props ?: return null
        for (c in props.children) {
            fillFromNode(c, phClr, groupFill)?.let { return it }
        }
        return null
    }

    /** [source] is the part that the relationship id of a picture fill resolves against. */
    fun fillFromNode(c: XmlNode, phClr: Int? = null, groupFill: Fill? = null, source: String? = part): Fill? = when (c.name) {
        "noFill" -> Fill.None
        "solidFill" -> colors.resolve(c, phClr)?.let { Fill.Solid(it) } ?: Fill.None
        "gradFill" -> gradient(c, phClr)
        "blipFill" -> pictureFill(c, source) ?: Fill.None
        "pattFill" -> colors.resolve(c.child("fgClr"), phClr)?.let { Fill.Solid(it) } ?: Fill.None
        "grpFill" -> groupFill ?: Fill.None
        else -> null
    }

    /** A gradient without colours sets no fill, so the fill of the shape's style shows, as in PowerPoint. */
    private fun gradient(node: XmlNode, phClr: Int?): Fill? {
        val stops = node.child("gsLst")?.children("gs").orEmpty().mapNotNull { gs ->
            val color = colors.resolve(gs, phClr) ?: return@mapNotNull null
            GradientStop(((gs.intAttr("pos") ?: 0) / 100000f).coerceIn(0f, 1f), color)
        }.sortedBy { it.pos }
        if (stops.isEmpty()) return null
        if (stops.size == 1) return Fill.Solid(stops[0].color)
        val lin = node.child("lin")
        return Fill.Gradient(stops, (lin?.longAttr("ang") ?: 5400000L) / 60000f, isRadial = node.child("path") != null)
    }

    fun pictureFill(blipFill: XmlNode, source: String? = part): Fill.Picture? {
        val blip = blipFill.child("blip") ?: return null
        val target = pkg.target(source ?: return null, blip.attr("r:embed")) ?: return null
        val src = blipFill.child("srcRect")
        // A negative crop value adds space around the picture. A crop that removes the full width
        // or height leaves no picture to draw, so the picture is drawn without a crop.
        val crop = src?.let {
            floatArrayOf(
                ((it.intAttr("l") ?: 0) / 100000f).coerceIn(-1f, 1f),
                ((it.intAttr("t") ?: 0) / 100000f).coerceIn(-1f, 1f),
                ((it.intAttr("r") ?: 0) / 100000f).coerceIn(-1f, 1f),
                ((it.intAttr("b") ?: 0) / 100000f).coerceIn(-1f, 1f),
            )
        }?.takeIf { arr -> arr.any { it != 0f } && arr[0] + arr[2] < 1f && arr[1] + arr[3] < 1f }
        val alpha = blip.child("alphaModFix")?.intAttr("amt")?.let { (it / 100000f).coerceIn(0f, 1f) } ?: 1f
        return Fill.Picture(target, crop, tile = blipFill.child("tile") != null, alpha = alpha)
    }

    /** `p:style/a:fillRef`: an entry of the theme's fill style list, coloured by the reference. */
    fun styleFill(style: XmlNode?): Fill? {
        val ref = style?.child("fillRef") ?: return null
        return styleMatrixFill(ref.intAttr("idx") ?: return null, colors.resolve(ref))
    }

    fun backgroundFill(bg: XmlNode?): Fill? {
        bg ?: return null
        bg.child("bgPr")?.let { return directFill(it) }
        val ref = bg.child("bgRef") ?: return null
        return styleMatrixFill(ref.intAttr("idx") ?: return null, colors.resolve(ref))
    }

    /**
     * The fill at [idx] of the theme's style matrix: 1 to 999 select a fill style, 1001 and up a
     * background fill style, and 0 and 1000 select no fill (ECMA-376 20.1.4.2.10).
     */
    private fun styleMatrixFill(idx: Int, color: Int?): Fill? {
        if (idx == 0 || idx == 1000) return Fill.None
        val node = if (idx > 1000) theme.bgFillStyles.getOrNull(idx - 1001) else theme.fillStyles.getOrNull(idx - 1)
        return node?.let { fillFromNode(it, phClr = color, source = theme.part) } ?: color?.let { Fill.Solid(it) }
    }

    /**
     * The outline from `spPr/a:ln`, completed by the style's `lnRef`. Returns null for no line,
     * and [inherited] when neither sets anything.
     */
    fun stroke(spPr: XmlNode?, style: XmlNode?, inherited: Stroke? = null): Stroke? {
        val ln = spPr?.child("ln")
        val ref = style?.child("lnRef")
        val refIdx = ref?.intAttr("idx") ?: 0
        // Index 0 selects no line style, so the colour of the reference does not apply either.
        val refColor = if (refIdx > 0) ref?.let { colors.resolve(it) } else null
        val themeLine = if (refIdx > 0) theme.lineStyles.getOrNull(refIdx - 1) else null
        if (ln == null && themeLine == null) return inherited
        val fillNode = ln?.children?.firstOrNull { it.name in LINE_FILLS }
            ?: themeLine?.children?.firstOrNull { it.name in LINE_FILLS }
        val color = when (fillNode?.name) {
            null -> refColor ?: inherited?.color ?: return null
            "noFill" -> return null
            "solidFill" -> colors.resolve(fillNode, refColor) ?: return null
            "gradFill" -> colors.resolve(fillNode.child("gsLst")?.children?.firstOrNull(), refColor) ?: return null
            else -> refColor ?: return null
        }
        val widthEmu = ln?.longAttr("w") ?: themeLine?.longAttr("w") ?: 9525L
        return Stroke(
            widthPt = widthEmu.coerceIn(0L, MAX_LINE_WIDTH_EMU) / EMU_PER_PT,
            color = color,
            dash = (ln?.child("prstDash") ?: themeLine?.child("prstDash"))?.attr("val"),
            headEnd = ln?.child("headEnd")?.attr("type")?.takeIf { it != "none" },
            tailEnd = ln?.child("tailEnd")?.attr("type")?.takeIf { it != "none" },
            isDouble = ln?.attr("cmpd") == "dbl",
        )
    }

    fun geometry(spPr: XmlNode?): Geometry? {
        spPr ?: return null
        spPr.child("prstGeom")?.let { pg ->
            val adj = pg.child("avLst")?.children("gd").orEmpty().associate { gd ->
                (gd.attr("name") ?: "") to (gd.attr("fmla")?.removePrefix("val ")?.trim()?.toFiniteFloatOrNull() ?: 0f)
            }
            return Geometry(pg.attr("prst") ?: "rect", adj)
        }
        spPr.child("custGeom")?.let { return Geometry("custom", def = ShapeDef.parse(it)) }
        return null
    }

    /**
     * @param lstStyles inherited list styles, most specific first (shape's own lstStyle excluded)
     * @param bodyPrs inherited bodyPr elements, most specific first (shape's own excluded)
     * @param fontRefColor the colour from the shape style's fontRef
     */
    fun textFrame(
        txBody: XmlNode?,
        lstStyles: List<XmlNode>,
        bodyPrs: List<XmlNode> = emptyList(),
        fontRefColor: Int? = null,
        fontRefFont: String? = null,
        defaultSizePt: Float = 18f,
    ): TextFrame? = txBody?.let { textFrameOf(it, lstStyles, bodyPrs, fontRefColor, fontRefFont, defaultSizePt) }

    /** As [textFrame], for a text body that exists. */
    fun textFrameOf(
        txBody: XmlNode,
        lstStyles: List<XmlNode>,
        bodyPrs: List<XmlNode> = emptyList(),
        fontRefColor: Int? = null,
        fontRefFont: String? = null,
        defaultSizePt: Float = 18f,
    ): TextFrame {
        val chainBody = listOfNotNull(txBody.child("bodyPr")) + bodyPrs
        fun bodyAttr(n: String) = chainBody.firstNotNullOfOrNull { it.attr(n) }
        // The first `bodyPr` in `chainBody` that has an autofit element decides, so a `noAutofit` on the
        // slide shape stops the `normAutofit` that it inherits from the layout.
        val autofit = chainBody.firstNotNullOfOrNull { body -> body.children.firstOrNull { it.name in AUTOFIT_ELEMENTS } }?.takeIf { it.name == "normAutofit" }
        val fontScale = ((autofit?.intAttr("fontScale") ?: 100000) / 100000f).coerceIn(MIN_FONT_SCALE, 1f)
        val lnReduction = ((autofit?.intAttr("lnSpcReduction") ?: 0) / 100000f).coerceIn(0f, 1f)
        // The colour and font of the `fontRef` in the shape style rank below the shape's own `lstStyle`
        // and above the inherited list styles.
        val fontRefStyle = if (fontRefColor != null || fontRefFont != null) {
            val defRPr = XmlNode("defRPr", emptyMap())
            fontRefColor?.let { argb ->
                val color = XmlNode("srgbClr", mapOf("val" to String.format(Locale.ROOT, "%06X", argb and 0xFFFFFF)))
                val alpha = argb ushr 24
                if (alpha != 0xFF) color.children.add(XmlNode("alpha", mapOf("val" to (alpha * 100000 / 0xFF).toString())))
                defRPr.children.add(XmlNode("solidFill", emptyMap()).also { it.children.add(color) })
            }
            fontRefFont?.let { defRPr.children.add(XmlNode("latin", mapOf("typeface" to it))) }
            XmlNode("lstStyle", emptyMap()).also { lst -> for (l in 1..9) lst.children.add(XmlNode("lvl${l}pPr", emptyMap()).also { it.children.add(defRPr) }) }
        } else {
            null
        }
        val styles = listOfNotNull(txBody.child("lstStyle"), fontRefStyle) + lstStyles
        val counters = IntArray(10)
        // One numbering type for each level, so that a numbered sub-item does not restart the numbers of its parent level.
        val autoTypes = arrayOfNulls<String>(10)
        val paragraphs = txBody.children("p").map { p ->
            val lvl = (p.child("pPr")?.intAttr("lvl") ?: 0).coerceIn(0, 8)
            val pChain = listOfNotNull(p.child("pPr")) + styles.mapNotNull { it.child("lvl${lvl + 1}pPr") }
            val autoNum = bulletNode(pChain)?.takeIf { it.name == "buAutoNum" }
            // An empty numbered paragraph shows no number and does not change the counters, so the
            // next paragraph continues the list.
            if (autoNum != null && hasText(p)) {
                val type = autoNum.attr("type") ?: "arabicPeriod"
                if (autoTypes[lvl] != type) counters[lvl] = 0
                for (i in lvl + 1 until counters.size) {
                    counters[i] = 0
                    autoTypes[i] = null
                }
                if (counters[lvl] == 0) counters[lvl] = (autoNum.intAttr("startAt") ?: 1) - 1
                counters[lvl]++
                autoTypes[lvl] = type
            } else if (autoNum == null) {
                for (i in lvl until counters.size) {
                    counters[i] = 0
                    autoTypes[i] = null
                }
            }
            paragraph(p, pChain, fontScale, lnReduction, fontRefColor, fontRefFont, defaultSizePt, counters[lvl])
        }
        val vert = when (bodyAttr("vert")) {
            "vert", "eaVert", "wordArtVertRtl" -> 90
            "vert270" -> 270
            else -> 0
        }
        return TextFrame(
            paragraphs = paragraphs,
            insetL = emuToPt(length(bodyAttr("lIns"), 91440L)),
            insetT = emuToPt(length(bodyAttr("tIns"), 45720L)),
            insetR = emuToPt(length(bodyAttr("rIns"), 91440L)),
            insetB = emuToPt(length(bodyAttr("bIns"), 45720L)),
            anchor = when (bodyAttr("anchor")) {
                "ctr" -> Anchor.Middle
                "b" -> Anchor.Bottom
                else -> Anchor.Top
            },
            wrap = bodyAttr("wrap") != "none",
            vertRot = vert,
            anchorCenter = isTrue(bodyAttr("anchorCtr")),
            shrinkOnOverflow = autofit != null && autofit.attr("fontScale") == null,
        )
    }

    private fun bulletNode(pChain: List<XmlNode>): XmlNode? {
        for (pPr in pChain) {
            pPr.children.firstOrNull { it.name == "buNone" || it.name == "buChar" || it.name == "buAutoNum" || it.name == "buBlip" }
                ?.let { return it }
        }
        return null
    }

    private fun paragraph(
        p: XmlNode,
        pChain: List<XmlNode>,
        fontScale: Float,
        lnReduction: Float,
        fontRefColor: Int?,
        fontRefFont: String?,
        defaultSizePt: Float,
        autoNumber: Int,
    ): Paragraph {
        fun pAttr(n: String) = pChain.firstNotNullOfOrNull { it.attr(n) }
        fun pChild(n: String) = pChain.firstNotNullOfOrNull { it.child(n) }

        // buClr and buClrTx are one choice: the first entry in `pChain` that sets either one decides.
        // The same rule applies to the size and the font of the bullet.
        fun pChoice(explicit: String, vararg others: String) =
            pChain.firstNotNullOfOrNull { pPr -> pPr.children.firstOrNull { it.name == explicit || it.name in others } }?.takeIf { it.name == explicit }
        val defRPrs = pChain.mapNotNull { it.child("defRPr") }

        val runs = ArrayList<TextRun>()
        for (c in p.children) {
            when (c.name) {
                "r", "fld" -> {
                    val text = c.child("t")?.text ?: ""
                    val rPrChain = listOfNotNull(c.child("rPr")) + defRPrs
                    val style = runStyle(rPrChain, fontScale, fontRefColor, fontRefFont, defaultSizePt)
                    runs.add(TextRun(if (style.caps) text.uppercase() else text, style, link = linkOf(c.child("rPr"))))
                }
                "br" -> {
                    val rPrChain = listOfNotNull(c.child("rPr")) + defRPrs
                    runs.add(TextRun("\n", runStyle(rPrChain, fontScale, fontRefColor, fontRefFont, defaultSizePt)))
                }
            }
        }
        val endStyle = runStyle(listOfNotNull(p.child("endParaRPr")) + defRPrs, fontScale, fontRefColor, fontRefFont, defaultSizePt)
        val firstStyle = runs.firstOrNull { it.text.isNotBlank() }?.style ?: endStyle

        val bullet = bulletNode(pChain)?.let { node ->
            if (runs.none { it.text.isNotBlank() }) return@let null
            val buFont = pChoice("buFont", "buFontTx")?.attr("typeface")
            val buColor = pChoice("buClr", "buClrTx")?.let { colors.resolve(it) } ?: firstStyle.color
            val sizePct = pChoice("buSzPct", "buSzTx", "buSzPts")?.intAttr("val")?.let { (it / 100000f).coerceIn(MIN_BULLET_SCALE, MAX_BULLET_SCALE) } ?: 1f
            val sizePts = pChoice("buSzPts", "buSzTx", "buSzPct")?.intAttr("val")?.let { (it / 100f).coerceIn(MIN_TEXT_SIZE_PT, MAX_TEXT_SIZE_PT) }
            val style = firstStyle.copy(
                color = buColor,
                sizePt = sizePts ?: (firstStyle.sizePt * sizePct),
                font = buFont?.let { theme.font(it) } ?: firstStyle.font,
                bold = false, italic = false, underline = false,
            )
            when (node.name) {
                "buChar" -> Bullet(NumberFormat.bulletChar(node.attr("char") ?: "•", buFont), style)
                "buAutoNum" -> Bullet(autoNumText(node.attr("type") ?: "arabicPeriod", autoNumber), style.copy(font = firstStyle.font))
                "buBlip" -> Bullet("•", style)
                else -> null
            }
        }

        val sizeForSpacing = firstStyle.sizePt
        fun spacing(n: String): Float {
            val node = pChild(n) ?: return 0f
            node.child("spcPts")?.intAttr("val")?.let { return it.coerceIn(0, MAX_SPACING_POINTS) / 100f }
            node.child("spcPct")?.intAttr("val")?.let { return it.coerceIn(0, MAX_SPACING_PERCENT) / 100000f * sizeForSpacing * 1.2f }
            return 0f
        }
        val lnSpc = pChild("lnSpc")
        val exactSpacing = lnSpc?.child("spcPts")?.intAttr("val")
        val relativeSpacing = lnSpc?.child("spcPct")
        val lineSpacing = when {
            exactSpacing != null -> LineSpacing.Exact(exactSpacing.coerceIn(0, MAX_SPACING_POINTS) / 100f)
            relativeSpacing != null -> LineSpacing.Multiple(((relativeSpacing.intAttr("val") ?: 100000).coerceIn(0, MAX_SPACING_PERCENT) / 100000f - lnReduction).coerceAtLeast(0.5f))
            else -> LineSpacing.Multiple((1f - lnReduction).coerceAtLeast(0.5f))
        }
        val tabs = pChild("tabLst")?.children("tab").orEmpty().take(MAX_TAB_STOPS).mapNotNull { tab -> tab.longAttr("pos")?.let { emuToPt(it.coerceIn(0L, MAX_LENGTH_EMU)) } }
        val rtl = isTrue(pAttr("rtl"))
        return Paragraph(
            runs = runs,
            style = ParagraphStyle(
                align = when (pAttr("algn")) {
                    "ctr" -> Align.Center
                    "r" -> Align.Right
                    "just", "dist" -> Align.Justify
                    else -> Align.Left
                },
                // In an `rtl` paragraph, `marL` is the margin at the start of the line, which is the right
                // side, so `marL` and `marR` swap.
                marginLeftPt = emuToPt(length(pAttr(if (rtl) "marR" else "marL"), 0L)),
                indentPt = emuToPt(pAttr("indent")?.toLongOrNull()?.coerceIn(-MAX_LENGTH_EMU, MAX_LENGTH_EMU)),
                marginRightPt = emuToPt(length(pAttr(if (rtl) "marL" else "marR"), 0L)),
                spaceBeforePt = spacing("spcBef"),
                spaceAfterPt = spacing("spcAft"),
                lineSpacing = lineSpacing,
                bullet = bullet,
                defaultTabPt = emuToPt(pAttr("defTabSz")?.toLongOrNull()?.takeIf { it > 0 }?.coerceAtMost(MAX_LENGTH_EMU) ?: DEFAULT_TAB_EMU),
                tabStopsPt = tabs,
                rtl = rtl,
            ),
            endSizePt = endStyle.sizePt,
            endFont = endStyle.font,
        )
    }

    private fun autoNumText(type: String, n: Int): String {
        val kind = listOf("arabic", "romanUc", "romanLc", "alphaUc", "alphaLc").firstOrNull { type.startsWith(it) } ?: "arabic"
        val num = NumberFormat.format(n, kind)
        return when {
            type.endsWith("ParenBoth") -> "($num)"
            type.endsWith("ParenR") -> "$num)"
            type.endsWith("Period") -> "$num."
            type.endsWith("Minus") -> "- $num -"
            else -> num
        }
    }

    fun runStyle(
        rPrChain: List<XmlNode>,
        fontScale: Float = 1f,
        fontRefColor: Int? = null,
        fontRefFont: String? = null,
        defaultSizePt: Float = 18f,
    ): RunStyle {
        fun a(n: String) = rPrChain.firstNotNullOfOrNull { it.attr(n) }
        val fillNode = rPrChain.firstNotNullOfOrNull { r -> r.children.firstOrNull { it.name == "solidFill" || it.name == "gradFill" || it.name == "noFill" } }
        val color = when (fillNode?.name) {
            "solidFill" -> colors.resolve(fillNode)
            "gradFill" -> colors.resolve(fillNode.child("gsLst")?.children?.firstOrNull())
            "noFill" -> 0
            else -> null
        } ?: fontRefColor ?: colors.scheme("tx1") ?: 0xFF000000.toInt()
        val latin = rPrChain.firstNotNullOfOrNull { it.child("latin")?.attr("typeface") }
            ?: rPrChain.firstNotNullOfOrNull { it.child("ea")?.attr("typeface") }
        val font = theme.font(latin) ?: fontRefFont ?: theme.minorFont
        val size = (a("sz")?.toIntOrNull()?.let { (it / 100f).coerceIn(MIN_TEXT_SIZE_PT, MAX_TEXT_SIZE_PT) } ?: defaultSizePt) * fontScale
        fun flag(n: String) = isTrue(a(n))
        return RunStyle(
            sizePt = size,
            bold = flag("b"),
            italic = flag("i"),
            underline = a("u").let { it != null && it != "none" },
            strike = a("strike").let { it != null && it != "noStrike" },
            color = color,
            font = font,
            highlight = rPrChain.firstNotNullOfOrNull { it.child("highlight") }?.let { colors.resolve(it) },
            baseline = a("baseline")?.toIntOrNull()?.let { if (it > 0) 1 else if (it < 0) -1 else 0 } ?: 0,
            caps = a("cap") == "all",
        )
    }

    companion object {
        /** True for a shape that its file marks as hidden (`cNvPr hidden="1"`); Office does not show it. */
        fun isHidden(node: XmlNode): Boolean {
            val props = node.child("cNvPr") ?: node.children.firstOrNull { it.name.startsWith("nv") }?.child("cNvPr") ?: return false
            return isTrue(props.attr("hidden"))
        }

        /** True for the xsd:boolean values "1" and "true". */
        private fun isTrue(value: String?) = value == "1" || value == "true"

        /** A length in EMU from the file, kept between 0 and [MAX_LENGTH_EMU], or [default] when there is none. */
        private fun length(value: String?, default: Long) = value?.toLongOrNull()?.coerceIn(0L, MAX_LENGTH_EMU) ?: default

        private fun hasText(p: XmlNode) = p.children.any { (it.name == "r" || it.name == "fld") && it.child("t")?.text?.isNotBlank() == true }

        private val AUTOFIT_ELEMENTS = setOf("normAutofit", "noAutofit", "spAutoFit")
        private val LINE_FILLS = setOf("noFill", "solidFill", "gradFill", "pattFill")

        // The limits of ECMA-376 (ST_LineWidth, ST_TextFontSize, ST_TextBulletSizePercent,
        // ST_TextFontScalePercent, ST_TextSpacingPoint, ST_TextSpacingPercent, ST_TextMargin).
        // A value outside them can only come from a damaged or hostile file. A very large font size
        // makes the text layout allocate a large amount of memory for each glyph, and a margin larger
        // than the shape gives the text layout a negative width.
        private const val MAX_LINE_WIDTH_EMU = 20_116_800L
        private const val MAX_LENGTH_EMU = 51_206_400L
        private const val DEFAULT_TAB_EMU = 914_400L
        private const val MAX_TAB_STOPS = 32
        private const val MAX_SPACING_POINTS = 158_400
        private const val MAX_SPACING_PERCENT = 13_200_000
        private const val MIN_TEXT_SIZE_PT = 1f
        private const val MAX_TEXT_SIZE_PT = 4000f
        private const val MIN_BULLET_SCALE = 0.25f
        private const val MAX_BULLET_SCALE = 4f
        private const val MIN_FONT_SCALE = 0.01f
    }
}
