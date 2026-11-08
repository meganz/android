package mega.privacy.android.app.presentation.imagepreview.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.GifFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.RawFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExternalImageFileTypeMapperTest {

    private val underTest = ExternalImageFileTypeMapper()

    @ParameterizedTest(name = "{0} returns {1}")
    @MethodSource("provideParameters")
    fun `test that invoke returns the file type value of the file type info`(
        fileTypeInfo: FileTypeInfo,
        expected: String,
    ) {
        assertThat(underTest(fileTypeInfo)).isEqualTo(expected)
    }

    private fun provideParameters() = listOf(
        Arguments.of(StaticImageFileTypeInfo("image/jpeg", "jpg"), "jpeg"),
        Arguments.of(StaticImageFileTypeInfo("image/jpeg", "jpeg"), "jpeg"),
        Arguments.of(StaticImageFileTypeInfo("IMAGE/JPEG", "JPG"), "jpeg"),
        Arguments.of(StaticImageFileTypeInfo("image/png", "png"), "png"),
        Arguments.of(StaticImageFileTypeInfo("image/heic", "heic"), "heic"),
        Arguments.of(StaticImageFileTypeInfo("image/heif", "heif"), "heic"),
        Arguments.of(StaticImageFileTypeInfo("image/webp", "webp"), "webp"),
        Arguments.of(GifFileTypeInfo("image/gif", "gif"), "gif"),
        Arguments.of(StaticImageFileTypeInfo("image/bmp", "bmp"), "other"),
        Arguments.of(RawFileTypeInfo("image/x-canon-cr2", "cr2"), "other"),
        Arguments.of(SvgFileTypeInfo("image/svg+xml", "svg"), "other"),
        Arguments.of(PdfFileTypeInfo, "other"),
    )
}
