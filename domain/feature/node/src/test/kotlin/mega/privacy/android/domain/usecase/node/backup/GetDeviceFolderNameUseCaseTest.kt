package mega.privacy.android.domain.usecase.node.backup

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.backup.GetDeviceNameUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetDeviceFolderNameUseCaseTest {

    private lateinit var underTest: GetDeviceFolderNameUseCase

    private val nodeRepository = mock<NodeRepository>()
    private val getDeviceNameUseCase = mock<GetDeviceNameUseCase>()

    private val nodeId = NodeId(1L)

    @BeforeAll
    fun setUp() {
        underTest = GetDeviceFolderNameUseCase(
            nodeRepository = nodeRepository,
            getDeviceNameUseCase = getDeviceNameUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository, getDeviceNameUseCase)
    }

    @Test
    fun `test that invoke returns the device name when the folder has a device id`() = runTest {
        val deviceFolder = folder(device = DEVICE_ID)
        whenever(nodeRepository.getNodeById(nodeId)).thenReturn(deviceFolder)
        whenever(getDeviceNameUseCase(DEVICE_ID)).thenReturn("OnePlus")

        assertThat(underTest(nodeId)).isEqualTo("OnePlus")
    }

    @ParameterizedTest(name = "device id: \"{0}\"")
    @NullAndEmptySource
    fun `test that invoke returns null without a name lookup when the folder has no device id`(
        deviceId: String?,
    ) = runTest {
        val plainFolder = folder(device = deviceId)
        whenever(nodeRepository.getNodeById(nodeId)).thenReturn(plainFolder)

        assertThat(underTest(nodeId)).isNull()
        verify(getDeviceNameUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke returns null when the node is a file`() = runTest {
        whenever(nodeRepository.getNodeById(nodeId)).thenReturn(mock<FileNode>())

        assertThat(underTest(nodeId)).isNull()
    }

    @Test
    fun `test that invoke returns null when the node does not exist`() = runTest {
        whenever(nodeRepository.getNodeById(nodeId)).thenReturn(null)

        assertThat(underTest(nodeId)).isNull()
    }

    @ParameterizedTest(name = "device name: \"{0}\"")
    @NullAndEmptySource
    fun `test that invoke returns null when the device has no name`(deviceName: String?) =
        runTest {
            val deviceFolder = folder(device = DEVICE_ID)
            whenever(nodeRepository.getNodeById(nodeId)).thenReturn(deviceFolder)
            whenever(getDeviceNameUseCase(DEVICE_ID)).thenReturn(deviceName)

            assertThat(underTest(nodeId)).isNull()
        }

    private fun folder(device: String?) = mock<FolderNode> {
        on { this.device }.thenReturn(device)
    }

    companion object {
        private const val DEVICE_ID = "device-id"
    }
}
