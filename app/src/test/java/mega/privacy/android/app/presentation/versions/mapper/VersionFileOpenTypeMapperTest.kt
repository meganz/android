package mega.privacy.android.app.presentation.versions.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenType
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.GifFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.RawFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.UrlFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VersionFileOpenTypeMapperTest {
    private val underTest = VersionFileOpenTypeMapper()

    @ParameterizedTest(name = "{0} of {1} bytes opens as {2}")
    @MethodSource("provideParameters")
    fun `test that invoke returns the viewer of the file type`(
        fileTypeInfo: FileTypeInfo,
        size: Long,
        expected: VersionFileOpenType,
    ) {
        assertThat(underTest(fileTypeInfo, size)).isEqualTo(expected)
    }

    private fun provideParameters() = listOf(
        Arguments.of(StaticImageFileTypeInfo("image/jpeg", "jpg"), SIZE, VersionFileOpenType.Image),
        Arguments.of(GifFileTypeInfo("image/gif", "gif"), SIZE, VersionFileOpenType.Image),
        Arguments.of(RawFileTypeInfo("image/x-canon-cr2", "cr2"), SIZE, VersionFileOpenType.Image),
        Arguments.of(SvgFileTypeInfo("image/svg+xml", "svg"), SIZE, VersionFileOpenType.Image),
        Arguments.of(
            VideoFileTypeInfo("video/mp4", "mp4", 10.seconds),
            SIZE,
            VersionFileOpenType.Media,
        ),
        Arguments.of(
            VideoFileTypeInfo("video/x-ms-wmv", "wmv", 10.seconds),
            SIZE,
            VersionFileOpenType.Media,
        ),
        Arguments.of(
            AudioFileTypeInfo("audio/mpeg", "mp3", 10.seconds),
            SIZE,
            VersionFileOpenType.Media,
        ),
        Arguments.of(UrlFileTypeInfo, SIZE, VersionFileOpenType.Url),
        Arguments.of(PdfFileTypeInfo, SIZE, VersionFileOpenType.Pdf),
        Arguments.of(TextFileTypeInfo("text/plain", "txt"), SIZE, VersionFileOpenType.Text),
        Arguments.of(
            TextFileTypeInfo("text/plain", "txt"),
            MAX_TEXT_SIZE,
            VersionFileOpenType.Text,
        ),
        Arguments.of(
            TextFileTypeInfo("text/plain", "txt"),
            MAX_TEXT_SIZE + 1,
            VersionFileOpenType.Unsupported,
        ),
        Arguments.of(TextFileTypeInfo("text/csv", "csv"), SIZE, VersionFileOpenType.Text),
        Arguments.of(UnMappedFileTypeInfo(""), SIZE, VersionFileOpenType.Text),
        Arguments.of(UnMappedFileTypeInfo(""), MAX_TEXT_SIZE + 1, VersionFileOpenType.Unsupported),
        Arguments.of(
            ZipFileTypeInfo("application/zip", "zip"),
            SIZE,
            VersionFileOpenType.Unsupported,
        ),
        Arguments.of(
            UnknownFileTypeInfo("application/msword", "doc"),
            SIZE,
            VersionFileOpenType.Unsupported,
        ),
    )

    private companion object {
        const val SIZE = 1024L
        const val MAX_TEXT_SIZE = TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE.toLong()
    }
}
