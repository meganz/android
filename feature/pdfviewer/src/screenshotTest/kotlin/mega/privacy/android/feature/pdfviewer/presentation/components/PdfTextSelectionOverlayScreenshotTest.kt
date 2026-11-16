package mega.privacy.android.feature.pdfviewer.presentation.components

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.feature.pdfviewer.components.PdfPageTextSelectionColors
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The PDF view does not render in layoutlib, so a white page with black text stands in for it.
 * The highlight is drawn with the same colour as on a PDF page. The text toolbar is a system
 * window and is not part of these goldens. The light and dark goldens are identical, because the
 * page stays white and the selection uses the light theme's colours in both themes.
 */
class PdfTextSelectionOverlayScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PdfTextSelectionOverlayBothHandles() {
        AndroidThemeForPreviews {
            SelectionOnPage(showStartHandle = true)
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PdfTextSelectionOverlayStartAboveScreen() {
        AndroidThemeForPreviews {
            SelectionOnPage(showStartHandle = false)
        }
    }

    /**
     * The confirmation after Copy on Android 12L and lower. Copying clears the selection, so the
     * page shows no highlight.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PdfTextCopiedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(sharedR.string.pdf_viewer_text_copied_snackbar),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color.White)
                        .padding(start = 24.dp, top = 32.dp)
                ) {
                    Text(text = "The quick brown fox jumps over", color = Color.Black, fontSize = 16.sp)
                    Text(text = "the lazy dog. Pack my box", color = Color.Black, fontSize = 16.sp)
                }
            }
        }
    }

    @Composable
    private fun SelectionOnPage(showStartHandle: Boolean) {
        val (start, end) = with(LocalDensity.current) {
            Offset(24.dp.toPx(), 52.dp.toPx()) to Offset(184.dp.toPx(), 76.dp.toPx())
        }
        Box(
            modifier = Modifier
                .size(width = 320.dp, height = 140.dp)
                .background(Color.White)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = 24.dp, y = 32.dp)
                    .size(width = 272.dp, height = 20.dp)
                    .background(PdfPageTextSelectionColors.backgroundColor)
            )
            Box(
                modifier = Modifier
                    .offset(x = 24.dp, y = 56.dp)
                    .size(width = 160.dp, height = 20.dp)
                    .background(PdfPageTextSelectionColors.backgroundColor)
            )
            Column(modifier = Modifier.padding(start = 24.dp, top = 32.dp)) {
                Text(text = "The quick brown fox jumps over", color = Color.Black, fontSize = 16.sp)
                Text(text = "the lazy dog. Pack my box", color = Color.Black, fontSize = 16.sp)
            }
            PdfTextSelectionOverlay(
                selection = PdfTextSelection(
                    start = PdfTextPosition(0, 0),
                    end = PdfTextPosition(0, 55),
                    pageRects = mapOf(0 to listOf(RectF())),
                    startAnchor = PointF(),
                    endAnchor = PointF(),
                    pagesStart = PdfTextPosition(0, 0),
                    pagesEnd = PdfTextPosition(0, 55),
                ),
                geometry = {
                    PdfSelectionGeometry(start = start.takeIf { showStartHandle }, end = end)
                },
                toolbarBounds = { null },
                scrollTicks = { 0 },
                onHandleMoved = { _, _, _ -> },
                onCopyRequested = {},
                onSelectAllRequested = {},
                autoScroller = remember {
                    object : SelectionAutoScroller {
                        override fun onStart() = Unit
                        override fun scrollBy(dy: Float) = 0f
                        override fun onStop() = Unit
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
