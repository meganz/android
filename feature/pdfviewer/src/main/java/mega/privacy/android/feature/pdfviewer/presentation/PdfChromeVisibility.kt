package mega.privacy.android.feature.pdfviewer.presentation

import androidx.compose.runtime.saveable.listSaver

/**
 * The chrome that the PDF viewer shows: the app bars, and the system bars. As in Google's PDF
 * viewer, a tap or a fling hides the app bars at once and the system bars after a delay (see
 * [afterSystemBarsDelay]), and showing the chrome shows both at once.
 *
 * @property areAppBarsVisible Whether the top app bar and the bottom toolbar show
 * @property areSystemBarsVisible Whether the status bar and the navigation bar show
 */
internal data class PdfChromeVisibility(
    val areAppBarsVisible: Boolean,
    val areSystemBarsVisible: Boolean,
) {

    /** A tap on the document hides the app bars when they show, and else shows all the chrome. */
    fun afterTap(): PdfChromeVisibility =
        if (areAppBarsVisible) copy(areAppBarsVisible = false) else Shown

    /**
     * A scroll that shows all the chrome, or hides the app bars, see `PdfScrollToHideBehavior`.
     */
    fun afterScroll(visible: Boolean): PdfChromeVisibility =
        if (visible) Shown else copy(areAppBarsVisible = false)

    /** Whether the system bars still show after the app bars hid. */
    val isSystemBarsHidePending: Boolean
        get() = !areAppBarsVisible && areSystemBarsVisible

    /** The delay after the app bars hid has passed, so the system bars hide too. */
    fun afterSystemBarsDelay(): PdfChromeVisibility =
        if (isSystemBarsHidePending) Hidden else this

    companion object {
        val Shown = PdfChromeVisibility(areAppBarsVisible = true, areSystemBarsVisible = true)
        val Hidden = PdfChromeVisibility(areAppBarsVisible = false, areSystemBarsVisible = false)
    }
}

/** Keeps [PdfChromeVisibility] across configuration changes. */
internal val PdfChromeVisibilitySaver = listSaver<PdfChromeVisibility, Boolean>(
    save = { listOf(it.areAppBarsVisible, it.areSystemBarsVisible) },
    restore = { PdfChromeVisibility(areAppBarsVisible = it[0], areSystemBarsVisible = it[1]) },
)
