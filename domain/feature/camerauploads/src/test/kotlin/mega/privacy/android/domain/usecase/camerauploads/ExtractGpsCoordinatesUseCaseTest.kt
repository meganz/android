package mega.privacy.android.domain.usecase.camerauploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.CameraUploadsRecordType
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecord
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecordUploadStatus
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.GetGPSCoordinatesUseCase
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExtractGpsCoordinatesUseCaseTest {
    private lateinit var underTest: ExtractGpsCoordinatesUseCase

    private val getGPSCoordinatesUseCase = mock<GetGPSCoordinatesUseCase>()
    private val areLocationTagsEnabledUseCase = mock<AreLocationTagsEnabledUseCase>()

    private val record = CameraUploadsRecord(
        mediaId = 1L,
        fileName = "fileName",
        filePath = "filePath",
        timestamp = 0L,
        folderType = CameraUploadFolderType.Primary,
        type = CameraUploadsRecordType.TYPE_VIDEO,
        uploadStatus = CameraUploadsRecordUploadStatus.PENDING,
        originalFingerprint = "originalFingerprint",
        generatedFingerprint = "generatedFingerprint",
        tempFilePath = "tempFilePath",
    )

    @BeforeAll
    fun setUp() {
        underTest = ExtractGpsCoordinatesUseCase(
            getGPSCoordinatesUseCase = getGPSCoordinatesUseCase,
            areLocationTagsEnabledUseCase = areLocationTagsEnabledUseCase,
        )
    }

    @BeforeEach
    fun resetMocks(): Unit = runBlocking {
        reset(
            getGPSCoordinatesUseCase,
            areLocationTagsEnabledUseCase,
        )
        whenever(areLocationTagsEnabledUseCase()).thenReturn(true)
    }

    @Test
    fun `test that invoke does not extract the gps coordinates of a photo when location tags are disabled`() =
        runTest {
            whenever(areLocationTagsEnabledUseCase()).thenReturn(false)
            val photo = record.copy(type = CameraUploadsRecordType.TYPE_PHOTO, existingNodeId = null)

            val actual = underTest(listOf(photo))

            assertThat(actual[0].latitude).isNull()
            assertThat(actual[0].longitude).isNull()
            verifyNoInteractions(getGPSCoordinatesUseCase)
        }

    @Test
    fun `test that invoke extracts the gps coordinates of a photo when location tags are enabled`() =
        runTest {
            val photo = record.copy(type = CameraUploadsRecordType.TYPE_PHOTO, existingNodeId = null)
            whenever(getGPSCoordinatesUseCase(UriPath(photo.filePath), false))
                .thenReturn(Pair(1.0, 2.0))

            val actual = underTest(listOf(photo))

            assertThat(actual[0].latitude).isEqualTo(1.0)
            assertThat(actual[0].longitude).isEqualTo(2.0)
        }

    @Test
    fun `test that invoke extracts the gps coordinates of a video when location tags are disabled`() =
        runTest {
            whenever(areLocationTagsEnabledUseCase()).thenReturn(false)
            val video = record.copy(type = CameraUploadsRecordType.TYPE_VIDEO, existingNodeId = null)
            whenever(getGPSCoordinatesUseCase(UriPath(video.filePath), true))
                .thenReturn(Pair(1.0, 2.0))

            val actual = underTest(listOf(video))

            assertThat(actual[0].latitude).isEqualTo(1.0)
            assertThat(actual[0].longitude).isEqualTo(2.0)
        }

    @ParameterizedTest(name = "when existence of a Node is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that the gps coordinates are set to the record when the record has an existingNodeId`(
        hasExistingNodeId: Boolean
    ) = runTest {
        val expected = Pair(0.0, 0.0)
        val record1 = record.copy(
            existingNodeId = if (hasExistingNodeId) mock() else null
        )
        val list = listOf(record1)
        whenever(
            getGPSCoordinatesUseCase(
                UriPath(record.filePath),
                record.type == CameraUploadsRecordType.TYPE_VIDEO
            )
        ).thenReturn(expected)

        if (hasExistingNodeId) {
            verifyNoInteractions(getGPSCoordinatesUseCase)
        } else {
            assertThat(underTest(list)[0].latitude).isEqualTo(expected.first)
            assertThat(underTest(list)[0].longitude).isEqualTo(expected.second)
        }
    }

    @Test
    fun `test that the size of the result returned is equals to the size of the list entered in parameter`() =
        runTest {
            val expected = 5
            val list = List(expected) { index ->
                record.copy(
                    mediaId = index.toLong(),
                    filePath = "filePath/$index",
                    existingNodeId = null,
                )
            }
            for (i in 0..<expected) {
                whenever(
                    getGPSCoordinatesUseCase(
                        UriPath(list[i].filePath),
                        list[i].type == CameraUploadsRecordType.TYPE_VIDEO,
                    )
                ).thenReturn(Pair(0.0, 0.0))
            }
            assertThat(underTest(list).size).isEqualTo(expected)
        }

    @Test
    fun `test that an error thrown when retrieving the coordinates is caught silently`() =
        runTest {
            val expected = 5
            val list = List(expected) { index ->
                record.copy(
                    mediaId = index.toLong(),
                    filePath = "filePath/$index",
                    existingNodeId = null,
                )
            }
            for (i in 0..<expected) {
                val stub = whenever(
                    getGPSCoordinatesUseCase(
                        UriPath(list[i].filePath),
                        list[i].type == CameraUploadsRecordType.TYPE_VIDEO,
                    )
                )
                if (i == 0)
                    stub.thenThrow(RuntimeException::class.java)
                else
                    stub.thenReturn(mock())
            }
            assertThat(underTest(list).size).isEqualTo(expected)
        }
}
