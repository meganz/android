package mega.privacy.android.feature.texteditor.presentation

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.texteditor.components.csv.CSV_GRID_MAX_COLUMNS
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.csv.CsvParser
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import org.junit.jupiter.api.Test

class CsvDisplayTest {

    private fun csv(
        columns: Int = 2,
        editMode: CsvEditMode = CsvEditMode.Table,
        isTooLargeToEdit: Boolean = false,
    ) = FormatState.Csv(
        document = CsvDocumentState(
            CsvParser().apply { feed(listOf(List(columns) { "c$it" }.joinToString(","))) }.finish()
        ),
        editMode = editMode,
        isTooLargeToEdit = isTooLargeToEdit,
    )

    @Test
    fun `test that csvDisplay shows the editable table and the mode switch in Edit mode`() {
        val display = csvDisplay(csv(), isEditable = true)

        assertThat(display.showGrid).isTrue()
        assertThat(display.showModeSwitch).isTrue()
        assertThat(display.showTooLargeToEditBanner).isFalse()
    }

    @Test
    fun `test that csvDisplay shows the plain text when the user chose it in Edit mode`() {
        val display = csvDisplay(csv(editMode = CsvEditMode.PlainText), isEditable = true)

        assertThat(display.showGrid).isFalse()
        assertThat(display.showModeSwitch).isTrue()
    }

    @Test
    fun `test that csvDisplay shows the plain text and a banner in Edit mode when the table is too large to edit`() {
        val display = csvDisplay(csv(isTooLargeToEdit = true), isEditable = true)

        assertThat(display.showGrid).isFalse()
        assertThat(display.showModeSwitch).isFalse()
        assertThat(display.showTooLargeToEditBanner).isTrue()
    }

    @Test
    fun `test that csvDisplay shows the table in View mode when the table is too large to edit`() {
        val display = csvDisplay(csv(isTooLargeToEdit = true), isEditable = false)

        assertThat(display.showGrid).isTrue()
        assertThat(display.showTooLargeToEditBanner).isFalse()
    }

    @Test
    fun `test that csvDisplay shows only the too many columns banner when both limits apply`() {
        val display = csvDisplay(
            csv(columns = CSV_GRID_MAX_COLUMNS + 1, isTooLargeToEdit = true),
            isEditable = true,
        )

        assertThat(display.showGrid).isFalse()
        assertThat(display.showModeSwitch).isFalse()
        assertThat(display.showTooManyColumnsBanner).isTrue()
        assertThat(display.showTooLargeToEditBanner).isFalse()
    }

    @Test
    fun `test that csvDisplay shows nothing of the table for a file that is not CSV`() {
        val display = csvDisplay(format = null, isEditable = true)

        assertThat(display.showGrid).isFalse()
        assertThat(display.showModeSwitch).isFalse()
        assertThat(display.showTooManyColumnsBanner).isFalse()
    }
}
