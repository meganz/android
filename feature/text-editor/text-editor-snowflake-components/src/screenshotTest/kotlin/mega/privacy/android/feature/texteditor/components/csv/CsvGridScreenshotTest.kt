package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot test for the CSV table: sticky header, row gutter, measured column widths, an
 * ellipsised long cell, and a short row padded with empty cells. [GridSampleFile] is a
 * realistic 8-column file rendered wide enough to show that no column is cut short.
 */
class CsvGridScreenshotTest {

    private val lines = listOf(
        "name,amount,note",
        "Alice,10,\"A note that is far too long to fit inside one cell of the table\"",
        "Bob,20",
        "Chloé,30,ok",
        "Dai,40,",
    )

    private val sampleFile = listOf(
        "id,first_name,last_name,email,age,city,salary,joined",
        "1,Liam,Williams,liam.williams1@sample.net,49,Riverside,156973.24,2020-04-18",
        "2,Jane,Williams,jane.williams2@example.com,71,Fairview,50435.05,2024-01-27",
        "5,Benjamin,Rodriguez,benjamin.rodriguez5@sample.net,62,Manchester,189641.05,2023-04-19",
        "10,Amelia,Johnson,amelia.johnson10@demo.io,54,Madison,22669.84,2020-03-09",
    )

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GridWithHeader() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.height(280.dp)) {
                CsvGrid(document = rememberDocument(lines), lazyListState = rememberLazyListState())
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GridRtl() {
        AndroidThemeForPreviews {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(modifier = Modifier.height(280.dp)) {
                    CsvGrid(document = rememberDocument(lines), lazyListState = rememberLazyListState())
                }
            }
        }
    }

    @PreviewTest
    @Preview(name = "Wide", widthDp = 1100)
    @Composable
    fun GridSampleFile() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.height(240.dp)) {
                CsvGrid(document = rememberDocument(sampleFile), lazyListState = rememberLazyListState())
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GridEditingCell() {
        AndroidThemeForPreviews {
            val document = rememberDocument(lines)
            remember(document) { document.focusCell(CellRef(row = 2, column = 1)) }
            Box(modifier = Modifier.height(280.dp)) {
                CsvGrid(
                    document = document,
                    lazyListState = rememberLazyListState(),
                    cellEditor = document,
                    columnMenu = { _, _ -> },
                    rowMenu = { _, _ -> },
                    cornerMenu = {},
                    onAddRow = {},
                    onAddColumn = {},
                )
            }
        }
    }

    /** A table without a header row shows the column letters above the rows. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GridWithoutHeader() {
        AndroidThemeForPreviews {
            val document = rememberDocument(lines)
            remember(document) { document.headerRowEnabled = false }
            Box(modifier = Modifier.height(280.dp)) {
                CsvGrid(
                    document = document,
                    lazyListState = rememberLazyListState(),
                    columnMenu = { _, _ -> },
                    rowMenu = { _, _ -> },
                    cornerMenu = {},
                    onAddRow = {},
                    onAddColumn = {},
                )
            }
        }
    }

    /** A narrow table in Edit mode shows Add column after its last column and Add row after its last row. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GridAddButtons() {
        AndroidThemeForPreviews {
            val document = rememberDocument(listOf("name,qty", "Pen,3"))
            Box(modifier = Modifier.height(200.dp)) {
                CsvGrid(
                    document = document,
                    lazyListState = rememberLazyListState(),
                    cellEditor = document,
                    cornerMenu = {},
                    onAddRow = {},
                    onAddColumn = {},
                )
            }
        }
    }

    @Composable
    private fun rememberDocument(lines: List<String>): CsvDocumentState = remember(lines) {
        CsvDocumentState(CsvParser().apply { feed(lines) }.finish())
    }
}
