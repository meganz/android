package mega.privacy.android.shared.nodes.namecollision.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.namecollision.NodeNameCollisionResult
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.shared.nodes.namecollision.DuplicateFileDetail
import mega.privacy.android.shared.nodes.namecollision.DuplicateFileDetails
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DuplicateFileDetailsMapperTest {
    private lateinit var underTest: DuplicateFileDetailsMapper

    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = DuplicateFileDetailsMapper(
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getFileTypeInfoByNameUseCase)
    }

    @Test
    fun `test that invoke returns the existing and the new file when a node file collides`() {
        val collision = nodeCollision()
        val newThumbnail = UriPath("file:///cache/thumbnails/new.jpg")

        val result = underTest(collisionResult(collision, thumbnail = newThumbnail))

        assertThat(result).isEqualTo(
            DuplicateFileDetails(
                existingFile = DuplicateFileDetail(
                    name = EXISTING_NAME,
                    thumbnail = ThumbnailUriRequest(EXISTING_THUMBNAIL),
                    sizeInBytes = EXISTING_FILE_SIZE,
                    lastModifiedInSeconds = EXISTING_FILE_MODIFIED_SECONDS,
                ),
                newFile = DuplicateFileDetail(
                    name = collision.name,
                    thumbnail = ThumbnailUriRequest(newThumbnail),
                    sizeInBytes = collision.size,
                    lastModifiedInSeconds = NEW_FILE_MODIFIED_SECONDS,
                ),
            )
        )
    }

    @Test
    fun `test that invoke converts the new file modified time to seconds when an upload collides`() {
        val collision = uploadCollision("report.pdf")
        whenever(getFileTypeInfoByNameUseCase(collision.name)) doReturn PdfFileTypeInfo

        val newFile = underTest(collisionResult(collision))?.newFile

        assertThat(newFile?.lastModifiedInSeconds).isEqualTo(NEW_FILE_MODIFIED_SECONDS)
        assertThat(newFile?.sizeInBytes).isEqualTo(collision.size)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("mediaUploads")
    fun `test that invoke uses the local file as the new file thumbnail when an image or video upload collides`(
        name: String,
        fileTypeInfo: FileTypeInfo,
    ) {
        val collision = uploadCollision(name)
        whenever(getFileTypeInfoByNameUseCase(name)) doReturn fileTypeInfo

        val result = underTest(collisionResult(collision))

        assertThat(result?.newFile?.thumbnail).isEqualTo(ThumbnailUriRequest(UriPath(UPLOAD_PATH)))
    }

    private fun mediaUploads() = listOf(
        Arguments.of("photo.jpg", StaticImageFileTypeInfo("image/jpeg", "jpg")),
        Arguments.of("clip.mp4", VideoFileTypeInfo("video/mp4", "mp4", 10.seconds)),
    )

    @Test
    fun `test that invoke returns no new file thumbnail when an upload that is not an image or video collides`() {
        val collision = uploadCollision("report.pdf")
        whenever(getFileTypeInfoByNameUseCase(collision.name)) doReturn PdfFileTypeInfo

        val result = underTest(collisionResult(collision))

        assertThat(result).isNotNull()
        assertThat(result?.newFile?.thumbnail).isNull()
    }

    @Test
    fun `test that invoke returns no new file thumbnail when the file type of an upload cannot be resolved`() {
        val collision = uploadCollision("photo.jpg")
        whenever(getFileTypeInfoByNameUseCase(collision.name)) doThrow RuntimeException()

        val result = underTest(collisionResult(collision))

        assertThat(result).isNotNull()
        assertThat(result?.newFile?.thumbnail).isNull()
    }

    @Test
    fun `test that invoke returns null when a folder collides`() {
        val collision = nodeCollision(name = "Photos", isFile = false)

        assertThat(underTest(collisionResult(collision, collisionSize = null))).isNull()
    }

    @Test
    fun `test that invoke returns null when the existing file size is not known`() {
        assertThat(underTest(collisionResult(nodeCollision(), collisionSize = null))).isNull()
    }

    @Test
    fun `test that invoke returns null when the existing file modified time is not known`() {
        assertThat(underTest(collisionResult(nodeCollision(), collisionLastModified = null))).isNull()
    }

    private fun nodeCollision(
        name: String = "report.pdf",
        isFile: Boolean = true,
    ) = NodeNameCollision.Default(
        collisionHandle = COLLISION_HANDLE,
        nodeHandle = 789L,
        name = name,
        size = 1_200_000L,
        childFolderCount = 0,
        childFileCount = 0,
        lastModified = NEW_FILE_MODIFIED_SECONDS,
        parentHandle = PARENT_HANDLE,
        isFile = isFile,
    )

    private fun uploadCollision(name: String) = FileNameCollision(
        collisionHandle = COLLISION_HANDLE,
        name = name,
        size = 3_100_000L,
        lastModified = NEW_FILE_MODIFIED_SECONDS * 1000 + 999,
        parentHandle = PARENT_HANDLE,
        pitagTrigger = PitagTrigger.NotApplicable,
        path = UriPath(UPLOAD_PATH),
    )

    private fun collisionResult(
        collision: NameCollision,
        collisionSize: Long? = EXISTING_FILE_SIZE,
        collisionLastModified: Long? = EXISTING_FILE_MODIFIED_SECONDS,
        thumbnail: UriPath? = null,
    ) = NodeNameCollisionResult(
        nameCollision = collision,
        collisionName = EXISTING_NAME,
        collisionSize = collisionSize,
        collisionLastModified = collisionLastModified,
        collisionThumbnail = EXISTING_THUMBNAIL,
        thumbnail = thumbnail,
    )

    companion object {
        private const val COLLISION_HANDLE = 123L
        private const val PARENT_HANDLE = 456L
        private const val EXISTING_NAME = "report.pdf"
        private const val EXISTING_FILE_SIZE = 2_400_000L
        private const val EXISTING_FILE_MODIFIED_SECONDS = 1_794_000_000L
        private const val NEW_FILE_MODIFIED_SECONDS = 1_795_000_000L
        private const val UPLOAD_PATH = "content://com.android.providers.media.documents/document/42"
        private val EXISTING_THUMBNAIL = UriPath("file:///cache/thumbnails/existing.jpg")
    }
}
