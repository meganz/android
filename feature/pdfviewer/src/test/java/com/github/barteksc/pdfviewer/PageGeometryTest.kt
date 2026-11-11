package com.github.barteksc.pdfviewer

import android.graphics.PointF
import android.graphics.RectF
import android.view.MotionEvent
import com.github.barteksc.pdfviewer.listener.Callbacks
import com.github.barteksc.pdfviewer.listener.OnLongPressListener
import com.github.barteksc.pdfviewer.util.FitPolicy
import com.google.common.truth.Truth.assertThat
import com.shockwave.pdfium.PdfDocument
import com.shockwave.pdfium.PdfiumCore
import com.shockwave.pdfium.util.Size
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PageGeometryTest {

    @Test
    fun `test that page origin is centred horizontally for a narrower page in vertical mode`() {
        val file = verticalFile()

        assertThat(PDFView.pageOriginX(file, 1, 1f, true)).isEqualTo(200f)
        assertThat(PDFView.pageOriginY(file, 1, 1f, true)).isEqualTo(1010f)
        assertThat(PDFView.pageOriginX(file, 1, 2f, true)).isEqualTo(400f)
        assertThat(PDFView.pageOriginY(file, 1, 2f, true)).isEqualTo(2020f)
    }

    @Test
    fun `test that page origin is centred vertically for a shorter page in horizontal mode`() {
        val file = horizontalFile()

        assertThat(PDFView.pageOriginX(file, 1, 1f, false)).isEqualTo(1010f)
        assertThat(PDFView.pageOriginY(file, 1, 1f, false)).isEqualTo(200f)
    }

    @Test
    fun `test that page origin equals the page offset for the widest page`() {
        val file = verticalFile()

        assertThat(PDFView.pageOriginX(file, 0, 1f, true)).isEqualTo(0f)
        assertThat(PDFView.pageOriginY(file, 0, 1f, true)).isEqualTo(0f)
        assertThat(PDFView.pageOriginX(file, 2, 1f, true)).isEqualTo(0f)
        assertThat(PDFView.pageOriginY(file, 2, 1f, true)).isEqualTo(1520f)
    }

    @Test
    fun `test that a view point in the gap between pages maps to no page`() {
        val file = verticalFile()

        assertThat(PDFView.pageAtViewPoint(file, 300f, 999f, 0f, 0f, 1f, true)).isEqualTo(0)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 1000f, 0f, 0f, 1f, true)).isEqualTo(-1)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 1005f, 0f, 0f, 1f, true)).isEqualTo(-1)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 1010f, 0f, 0f, 1f, true)).isEqualTo(1)
        assertThat(PDFView.pageAtViewPoint(horizontalFile(), 1005f, 300f, 0f, 0f, 1f, false))
            .isEqualTo(-1)
        assertThat(PDFView.pageAtViewPoint(horizontalFile(), 1010f, 300f, 0f, 0f, 1f, false))
            .isEqualTo(1)
    }

    @Test
    fun `test that a view point in the side margin of a narrower page maps to no page`() {
        val file = verticalFile()

        assertThat(PDFView.pageAtViewPoint(file, 100f, 1100f, 0f, 0f, 1f, true)).isEqualTo(-1)
        assertThat(PDFView.pageAtViewPoint(file, 650f, 1100f, 0f, 0f, 1f, true)).isEqualTo(-1)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 1100f, 0f, 0f, 1f, true)).isEqualTo(1)
        assertThat(PDFView.pageAtViewPoint(horizontalFile(), 1100f, 100f, 0f, 0f, 1f, false))
            .isEqualTo(-1)
        assertThat(PDFView.pageAtViewPoint(horizontalFile(), 1100f, 300f, 0f, 0f, 1f, false))
            .isEqualTo(1)
    }

    @Test
    fun `test that a view point maps to the page under it after scrolling`() {
        val file = verticalFile()

        assertThat(PDFView.pageAtViewPoint(file, 300f, 50f, 0f, 0f, 1f, true)).isEqualTo(0)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 50f, 0f, -1010f, 1f, true)).isEqualTo(1)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 50f, 0f, -1520f, 1f, true)).isEqualTo(2)
        assertThat(PDFView.pageAtViewPoint(horizontalFile(), 50f, 300f, -1010f, 0f, 1f, false))
            .isEqualTo(1)
    }

    @Test
    fun `test that a view point maps to the page under it after zooming`() {
        val file = verticalFile()

        assertThat(PDFView.pageAtViewPoint(file, 300f, 1100f, 0f, 0f, 1f, true)).isEqualTo(1)
        assertThat(PDFView.pageAtViewPoint(file, 300f, 1100f, 0f, 0f, 2f, true)).isEqualTo(0)
        assertThat(PDFView.pageAtViewPoint(file, 500f, 2100f, 0f, 0f, 2f, true)).isEqualTo(1)
    }

    @Test
    fun `test that a view point maps to rounded device coordinates on the document page`() {
        val document = mock<PdfDocument>()
        val core = pdfiumCore(document, listOf(Size(800, 1000), Size(400, 500)))
        val point = mock<PointF>()
        whenever(core.mapDeviceCoordsToPage(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(point)
        val file = spy(PdfFile(core, document, FitPolicy.WIDTH, Size(800, 2000), intArrayOf(1, 0), true, 10))
        doReturn(false).whenever(file).pageHasError(any())

        // User page 0 is document page 1 (400x500), so it is centred: origin x = 200 * 1.5.
        val result = PDFView.viewPointToPage(file, 312.6f, 23.4f, 0f, -10f, 1.5f, true)

        assertThat(result?.page).isEqualTo(0)
        verify(core).mapDeviceCoordsToPage(document, 1, 0, 0, 600, 750, 0, 13, 33)
    }

    @Test
    fun `test that a page rect maps to view coordinates at the page origin plus the scroll offset`() {
        val document = mock<PdfDocument>()
        val core = pdfiumCore(document, listOf(Size(800, 1000), Size(400, 500)))
        val pdfRect = mock<RectF>()
        val deviceRect = mock<RectF>()
        whenever(core.mapRectToDevice(document, 1, 0, 0, 800, 1000, 0, pdfRect)).thenReturn(deviceRect)
        val file = spy(PdfFile(core, document, FitPolicy.WIDTH, Size(800, 2000), null, true, 10))
        doReturn(false).whenever(file).pageHasError(any())

        val result = PDFView.pageRectToView(file, 1, pdfRect, 5f, -2000f, 2f, true)

        assertThat(result).isSameInstanceAs(deviceRect)
        verify(deviceRect).offset(400f + 5f, 2020f - 2000f)
    }

    @Test
    fun `test that a view point maps to no page when the page is not open`() {
        val document = mock<PdfDocument>()
        val core = pdfiumCore(document, listOf(Size(800, 1000)))
        whenever(core.mapDeviceCoordsToPage(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(mock())
        whenever(core.mapRectToDevice(any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(mock())
        val file = spy(PdfFile(core, document, FitPolicy.WIDTH, Size(800, 2000), null, true, 10))
        doReturn(true).whenever(file).pageHasError(any())

        assertThat(PDFView.viewPointToPage(file, 300f, 50f, 0f, 0f, 1f, true)).isNull()
        assertThat(PDFView.pageRectToView(file, 0, mock(), 0f, 0f, 1f, true)).isNull()
        verify(core, never()).mapDeviceCoordsToPage(any(), any(), any(), any(), any(), any(), any(), any(), any())
        verify(core, never()).mapRectToDevice(any(), any(), any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `test that long press is delivered to the listener when not scaling`() {
        val listener = mock<OnLongPressListener>()
        val event = mock<MotionEvent>()
        val underTest = DragPinchManager(loadedPdfView(listener), mock())

        underTest.onLongPress(event)

        verify(listener).onLongPress(event)
    }

    @Test
    fun `test that long press is ignored while scaling`() {
        val listener = mock<OnLongPressListener>()
        val underTest = DragPinchManager(loadedPdfView(listener), mock())

        underTest.onScaleBegin(mock())
        underTest.onLongPress(mock())

        verify(listener, never()).onLongPress(any())
    }

    @Test
    fun `test that long press is ignored after a double tap`() {
        val listener = mock<OnLongPressListener>()
        val pdfView = loadedPdfView(listener)
        whenever(pdfView.isDoubletapEnabled).thenReturn(true)
        val underTest = DragPinchManager(pdfView, mock())

        underTest.onDoubleTap(mock())
        underTest.onLongPress(mock())

        verify(listener, never()).onLongPress(any())
    }

    @Test
    fun `test that long press is delivered again after the touch that follows a double tap`() {
        val listener = mock<OnLongPressListener>()
        val event = mock<MotionEvent>()
        val pdfView = loadedPdfView(listener)
        whenever(pdfView.isDoubletapEnabled).thenReturn(true)
        val underTest = DragPinchManager(pdfView, mock()).apply { enable() }
        whenever(event.actionMasked).thenReturn(MotionEvent.ACTION_DOWN)

        underTest.onDoubleTap(mock())
        underTest.onTouch(mock(), event)
        underTest.onLongPress(event)

        verify(listener).onLongPress(event)
    }

    @Test
    fun `test that long press is ignored when the view is recycled`() {
        val listener = mock<OnLongPressListener>()
        val pdfView = loadedPdfView(listener)
        whenever(pdfView.isRecycled).thenReturn(true)
        val underTest = DragPinchManager(pdfView, mock())

        underTest.onLongPress(mock())

        verify(listener, never()).onLongPress(any())
    }

    private fun loadedPdfView(listener: OnLongPressListener): PDFView = mock<PDFView>().also {
        whenever(it.isRecycled).thenReturn(false)
        it.pdfFile = verticalFile()
        it.callbacks = Callbacks().apply { setOnLongPress(listener) }
    }

    /**
     * Vertical scroll, 10 px spacing, view width 800 px: pages 800x1000, 400x500 and 800x1000,
     * so page 1 is centred with a 200 px margin on each side.
     */
    private fun verticalFile() = pdfFile(
        pages = listOf(Size(800, 1000), Size(400, 500), Size(800, 1000)),
        fitPolicy = FitPolicy.WIDTH,
        viewSize = Size(800, 2000),
        isVertical = true,
    )

    /**
     * Horizontal scroll, 10 px spacing, view height 800 px: pages 1000x800, 500x400 and 1000x800,
     * so page 1 is centred with a 200 px margin above and below.
     */
    private fun horizontalFile() = pdfFile(
        pages = listOf(Size(1000, 800), Size(500, 400), Size(1000, 800)),
        fitPolicy = FitPolicy.HEIGHT,
        viewSize = Size(2000, 800),
        isVertical = false,
    )

    private fun pdfFile(
        pages: List<Size>,
        fitPolicy: FitPolicy,
        viewSize: Size,
        isVertical: Boolean,
    ): PdfFile {
        val document = mock<PdfDocument>()
        return PdfFile(pdfiumCore(document, pages), document, fitPolicy, viewSize, null, isVertical, 10)
    }

    private fun pdfiumCore(document: PdfDocument, pages: List<Size>) = mock<PdfiumCore> {
        on { getPageCount(document) }.thenReturn(pages.size)
        pages.forEachIndexed { index, size ->
            on { getPageSize(document, index) }.thenReturn(size)
        }
    }
}
