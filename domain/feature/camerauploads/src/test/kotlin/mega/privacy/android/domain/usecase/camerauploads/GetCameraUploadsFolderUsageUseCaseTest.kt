package mega.privacy.android.domain.usecase.camerauploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderUsageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeRelationship
import mega.privacy.android.domain.usecase.node.DetermineNodeRelationshipUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetCameraUploadsFolderUsageUseCaseTest {

    private lateinit var underTest: GetCameraUploadsFolderUsageUseCase

    private val isCameraUploadsEnabledUseCase = mock<IsCameraUploadsEnabledUseCase>()
    private val getPrimarySyncHandleUseCase = mock<GetPrimarySyncHandleUseCase>()
    private val isMediaUploadsEnabledUseCase = mock<IsMediaUploadsEnabledUseCase>()
    private val getSecondarySyncHandleUseCase = mock<GetSecondarySyncHandleUseCase>()
    private val determineNodeRelationshipUseCase = mock<DetermineNodeRelationshipUseCase>()

    private val nodeId = NodeId(1L)

    @BeforeAll
    fun setUp() {
        underTest = GetCameraUploadsFolderUsageUseCase(
            isCameraUploadsEnabledUseCase = isCameraUploadsEnabledUseCase,
            getPrimarySyncHandleUseCase = getPrimarySyncHandleUseCase,
            isMediaUploadsEnabledUseCase = isMediaUploadsEnabledUseCase,
            getSecondarySyncHandleUseCase = getSecondarySyncHandleUseCase,
            determineNodeRelationshipUseCase = determineNodeRelationshipUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            isCameraUploadsEnabledUseCase,
            getPrimarySyncHandleUseCase,
            isMediaUploadsEnabledUseCase,
            getSecondarySyncHandleUseCase,
            determineNodeRelationshipUseCase,
        )
    }

    @ParameterizedTest(name = "relationship {0} returns {1}")
    @MethodSource("provideCameraUploadsRelationships")
    fun `test that invoke returns the Camera Uploads usage when Camera Uploads is enabled`(
        relationship: NodeRelationship,
        expected: FolderUsageResult,
    ) = runTest {
        stubCameraUploads(enabled = true, handle = PRIMARY_HANDLE)
        stubMediaUploads(enabled = false)
        whenever(determineNodeRelationshipUseCase(nodeId, NodeId(PRIMARY_HANDLE)))
            .thenReturn(relationship)

        assertThat(underTest(nodeId)).isEqualTo(expected)
    }

    private fun provideCameraUploadsRelationships() = listOf(
        Arguments.of(NodeRelationship.ExactMatch, FolderUsageResult.UsedByCameraUpload),
        Arguments.of(NodeRelationship.TargetIsAncestor, FolderUsageResult.UsedByCameraUploadChild),
        Arguments.of(NodeRelationship.TargetIsDescendant, FolderUsageResult.UsedByCameraUploadParent),
        Arguments.of(NodeRelationship.NoMatch, FolderUsageResult.NotUsed),
    )

    @ParameterizedTest(name = "relationship {0} returns {1}")
    @MethodSource("provideMediaUploadsRelationships")
    fun `test that invoke returns the Media Uploads usage when Media Uploads is enabled`(
        relationship: NodeRelationship,
        expected: FolderUsageResult,
    ) = runTest {
        stubCameraUploads(enabled = false)
        stubMediaUploads(enabled = true, handle = SECONDARY_HANDLE)
        whenever(determineNodeRelationshipUseCase(nodeId, NodeId(SECONDARY_HANDLE)))
            .thenReturn(relationship)

        assertThat(underTest(nodeId)).isEqualTo(expected)
    }

    private fun provideMediaUploadsRelationships() = listOf(
        Arguments.of(NodeRelationship.ExactMatch, FolderUsageResult.UsedByMediaUpload),
        Arguments.of(NodeRelationship.TargetIsAncestor, FolderUsageResult.UsedByMediaUploadChild),
        Arguments.of(NodeRelationship.TargetIsDescendant, FolderUsageResult.UsedByMediaUploadParent),
        Arguments.of(NodeRelationship.NoMatch, FolderUsageResult.NotUsed),
    )

    @Test
    fun `test that invoke returns the Camera Uploads usage before the Media Uploads usage`() =
        runTest {
            stubCameraUploads(enabled = true, handle = PRIMARY_HANDLE)
            stubMediaUploads(enabled = true, handle = SECONDARY_HANDLE)
            whenever(determineNodeRelationshipUseCase(nodeId, NodeId(PRIMARY_HANDLE)))
                .thenReturn(NodeRelationship.ExactMatch)

            assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.UsedByCameraUpload)
            verify(determineNodeRelationshipUseCase, never())
                .invoke(nodeId, NodeId(SECONDARY_HANDLE))
        }

    @Test
    fun `test that invoke returns NotUsed when Camera Uploads and Media Uploads are disabled`() =
        runTest {
            stubCameraUploads(enabled = false)
            stubMediaUploads(enabled = false)

            assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.NotUsed)
            verify(determineNodeRelationshipUseCase, never()).invoke(any(), any())
        }

    @Test
    fun `test that invoke does not check a folder with an invalid handle`() = runTest {
        stubCameraUploads(enabled = true, handle = INVALID_HANDLE)
        stubMediaUploads(enabled = true, handle = INVALID_HANDLE)

        assertThat(underTest(nodeId)).isEqualTo(FolderUsageResult.NotUsed)
        verify(determineNodeRelationshipUseCase, never()).invoke(any(), any())
    }

    private suspend fun stubCameraUploads(enabled: Boolean, handle: Long = INVALID_HANDLE) {
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(enabled)
        whenever(getPrimarySyncHandleUseCase()).thenReturn(handle)
    }

    private suspend fun stubMediaUploads(enabled: Boolean, handle: Long = INVALID_HANDLE) {
        whenever(isMediaUploadsEnabledUseCase()).thenReturn(enabled)
        whenever(getSecondarySyncHandleUseCase()).thenReturn(handle)
    }

    private companion object {
        const val PRIMARY_HANDLE = 10L
        const val SECONDARY_HANDLE = 20L
        const val INVALID_HANDLE = -1L
    }
}
