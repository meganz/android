package mega.privacy.android.feature.zipbrowser.presentation.search.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.search.TypeFilterOption
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import kotlin.time.Duration

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipEntryTypeFilterMapperTest {

    private val underTest = ZipEntryTypeFilterMapper()

    @Test
    fun `test that invoke maps a folder to the folder option`() {
        val folder = ZipEntryTypedFolderNode(
            entryPath = "docs",
            archivePath = "/a.zip",
            id = NodeId(1L),
            name = "docs",
            childFolderCount = 0,
            childFileCount = 0,
        )

        assertThat(underTest(folder)).isEqualTo(TypeFilterOption.Folder)
    }

    @ParameterizedTest(name = "{0} maps to {1}")
    @MethodSource("fileTypes")
    fun `test that invoke maps a file to the option of its type`(
        type: FileTypeInfo,
        expected: TypeFilterOption,
    ) {
        assertThat(underTest(file(type))).isEqualTo(expected)
    }

    private fun fileTypes() = listOf(
        Arguments.of(StaticImageFileTypeInfo("image/jpeg", "jpg"), TypeFilterOption.Images),
        Arguments.of(VideoFileTypeInfo("video/mp4", "mp4", Duration.ZERO), TypeFilterOption.Video),
        Arguments.of(AudioFileTypeInfo("audio/mpeg", "mp3", Duration.ZERO), TypeFilterOption.Audio),
        Arguments.of(PdfFileTypeInfo, TypeFilterOption.Pdf),
        Arguments.of(UnMappedFileTypeInfo("docx"), TypeFilterOption.Documents),
        Arguments.of(UnMappedFileTypeInfo("txt"), TypeFilterOption.Documents),
        Arguments.of(UnMappedFileTypeInfo("odt"), TypeFilterOption.Documents),
        Arguments.of(UnMappedFileTypeInfo("pptx"), TypeFilterOption.Presentation),
        Arguments.of(UnMappedFileTypeInfo("key"), TypeFilterOption.Presentation),
        Arguments.of(UnMappedFileTypeInfo("odp"), TypeFilterOption.Presentation),
        Arguments.of(UnMappedFileTypeInfo("xlsx"), TypeFilterOption.Spreadsheet),
        Arguments.of(UnMappedFileTypeInfo("numbers"), TypeFilterOption.Spreadsheet),
        Arguments.of(UnMappedFileTypeInfo("ods"), TypeFilterOption.Spreadsheet),
        Arguments.of(UnMappedFileTypeInfo("csv"), TypeFilterOption.Spreadsheet),
        Arguments.of(UnMappedFileTypeInfo("XLSX"), TypeFilterOption.Spreadsheet),
        Arguments.of(UnMappedFileTypeInfo("zip"), TypeFilterOption.Other),
        Arguments.of(UnMappedFileTypeInfo("bin"), TypeFilterOption.Other),
    )

    private fun file(type: FileTypeInfo) = ZipEntryTypedFileNode(
        entryPath = "a.${type.extension}",
        archivePath = "/a.zip",
        isNestedArchive = false,
        id = NodeId(1L),
        name = "a.${type.extension}",
        size = 1L,
        modificationTime = 0L,
        type = type,
    )
}
