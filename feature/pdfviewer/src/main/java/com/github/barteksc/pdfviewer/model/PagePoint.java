package com.github.barteksc.pdfviewer.model;

/**
 * A point on a page in PDF coordinates: points, with the origin at the bottom-left of the page.
 */
public final class PagePoint {

    /** Index of the page as PDFView shows it, which differs from the document page when pages are reordered. */
    public final int page;
    public final float x;
    public final float y;

    public PagePoint(int page, float x, float y) {
        this.page = page;
        this.x = x;
        this.y = y;
    }
}
