package mega.privacy.android.feature.pdfviewer.presentation.components

/**
 * Decides when the page that the screen requests must move the PDF view. The view update block
 * also runs again by itself with the page of the last composition, which is behind the view while
 * the view scrolls. So only a page that changed since the last request moves the view.
 */
internal class PageRequestTracker(private var lastRequestedPage: Int) {

    /**
     * @return The page index that the view must show, or null when the view stays where it is
     */
    fun pageToShow(requestedPage: Int, viewPage: Int): Int? {
        val isNewRequest = requestedPage != lastRequestedPage
        lastRequestedPage = requestedPage
        return requestedPage.takeIf { isNewRequest && it != viewPage }
    }
}
