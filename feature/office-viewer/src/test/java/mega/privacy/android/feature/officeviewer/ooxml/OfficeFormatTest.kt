package mega.privacy.android.feature.officeviewer.ooxml

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

internal class OfficeFormatTest {

    @ParameterizedTest(name = "{0} is {1}")
    @MethodSource("fileNames")
    fun `test that ofFileName gives the format of the extension`(name: String, expected: OfficeFormat?) {
        assertThat(OfficeFormat.ofFileName(name)).isEqualTo(expected)
    }

    private companion object {
        @JvmStatic
        fun fileNames(): Stream<Arguments> = Stream.of(
            Arguments.of("report.docx", OfficeFormat.Document),
            Arguments.of("Report.DOCM", OfficeFormat.Document),
            Arguments.of("deck.pptx", OfficeFormat.Presentation),
            Arguments.of("deck.pptm", OfficeFormat.Presentation),
            Arguments.of("show.ppsx", OfficeFormat.Presentation),
            Arguments.of("book.xlsx", OfficeFormat.Workbook),
            Arguments.of("book.xlsm", OfficeFormat.Workbook),
            Arguments.of("old.doc", null),
            Arguments.of("notes.txt", null),
            Arguments.of("docx", null),
        )
    }
}
