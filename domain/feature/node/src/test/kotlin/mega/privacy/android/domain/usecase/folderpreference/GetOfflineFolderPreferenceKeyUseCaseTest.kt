package mega.privacy.android.domain.usecase.folderpreference

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.offline.BackupsOfflineNodeInformation
import mega.privacy.android.domain.entity.offline.IncomingShareOfflineNodeInformation
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys
import mega.privacy.android.domain.entity.preference.FolderPreferenceKeys.OfflineArea
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByIdUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOfflineFolderPreferenceKeyUseCaseTest {
    private lateinit var underTest: GetOfflineFolderPreferenceKeyUseCase

    private val getOfflineNodeInformationByIdUseCase = mock<GetOfflineNodeInformationByIdUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetOfflineFolderPreferenceKeyUseCase(
            getOfflineNodeInformationByIdUseCase = getOfflineNodeInformationByIdUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getOfflineNodeInformationByIdUseCase)
    }

    @Test
    fun `test that invoke returns the root key when the node id is the offline root`() = runTest {
        val actual = underTest(-1)

        assertThat(actual).isEqualTo("offline:/")
        verify(getOfflineNodeInformationByIdUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke returns null when no offline node exists for the id`() = runTest {
        whenever(getOfflineNodeInformationByIdUseCase(5)).thenReturn(null)

        assertThat(underTest(5)).isNull()
    }

    @Test
    fun `test that invoke returns the cloud key when the folder is from the cloud drive`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(5))
                .thenReturn(cloudFolder(path = "/", name = "Docs"))

            assertThat(underTest(5)).isEqualTo("offline:cloud:/Docs/")
        }

    @Test
    fun `test that invoke returns the backups key when the folder is from backups`() = runTest {
        whenever(getOfflineNodeInformationByIdUseCase(5))
            .thenReturn(backupsFolder(path = "/", name = "Docs"))

        assertThat(underTest(5)).isEqualTo("offline:backups:/Docs/")
    }

    @Test
    fun `test that invoke returns the incoming key with the share handle when the folder is from an incoming share`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(5))
                .thenReturn(incomingFolder(path = "/", name = "Docs", incomingHandle = "987"))

            assertThat(underTest(5)).isEqualTo("offline:incoming:987:/Docs/")
        }

    @Test
    fun `test that invoke returns the wrapped node area key when the folder is file information`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(5)).thenReturn(
                OfflineFileInformation(
                    nodeInfo = incomingFolder(path = "/", name = "Docs", incomingHandle = "987")
                )
            )

            assertThat(underTest(5)).isEqualTo("offline:incoming:987:/Docs/")
        }

    @Test
    fun `test that invoke returns different keys when the same path is in different areas`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(1))
                .thenReturn(cloudFolder(path = "/", name = "Docs"))
            whenever(getOfflineNodeInformationByIdUseCase(2))
                .thenReturn(backupsFolder(path = "/", name = "Docs"))
            whenever(getOfflineNodeInformationByIdUseCase(3))
                .thenReturn(incomingFolder(path = "/", name = "Docs", incomingHandle = "987"))
            whenever(getOfflineNodeInformationByIdUseCase(4))
                .thenReturn(incomingFolder(path = "/", name = "Docs", incomingHandle = "654"))

            val keys = listOf(underTest(1), underTest(2), underTest(3), underTest(4), underTest(-1))

            assertThat(keys).containsNoDuplicates()
        }

    @Test
    fun `test that invoke returns the nested path key when the folder is nested`() = runTest {
        whenever(getOfflineNodeInformationByIdUseCase(7))
            .thenReturn(cloudFolder(path = "/Photos/2026/", name = "October"))

        assertThat(underTest(7)).isEqualTo("offline:cloud:/Photos/2026/October/")
    }

    @Test
    fun `test that invoke adds the separator when the stored path has no trailing separator`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(7))
                .thenReturn(cloudFolder(path = "/Photos", name = "October"))

            assertThat(underTest(7)).isEqualTo("offline:cloud:/Photos/October/")
        }

    @Test
    fun `test that invoke returns the area root path key when the stored path is empty`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(5))
                .thenReturn(cloudFolder(path = "", name = "Photos"))

            assertThat(underTest(5)).isEqualTo("offline:cloud:/Photos/")
        }

    @Test
    fun `test that invoke returns a key built by FolderPreferenceKeys when the folder exists`() =
        runTest {
            whenever(getOfflineNodeInformationByIdUseCase(5))
                .thenReturn(incomingFolder(path = "/", name = "Docs", incomingHandle = "987"))

            assertThat(underTest(5)).isEqualTo(
                FolderPreferenceKeys.offlineFolder(OfflineArea.IncomingShare("987"), "/Docs/")
            )
        }

    private fun cloudFolder(path: String, name: String) = OtherOfflineNodeInformation(
        id = 5,
        path = path,
        name = name,
        handle = "123",
        isFolder = true,
        lastModifiedTime = null,
        parentId = -1,
    )

    private fun backupsFolder(path: String, name: String) = BackupsOfflineNodeInformation(
        id = 5,
        path = path,
        name = name,
        handle = "123",
        isFolder = true,
        lastModifiedTime = null,
        parentId = -1,
    )

    private fun incomingFolder(path: String, name: String, incomingHandle: String) =
        IncomingShareOfflineNodeInformation(
            id = 5,
            path = path,
            name = name,
            handle = "123",
            isFolder = true,
            lastModifiedTime = null,
            incomingHandle = incomingHandle,
            parentId = -1,
        )
}
