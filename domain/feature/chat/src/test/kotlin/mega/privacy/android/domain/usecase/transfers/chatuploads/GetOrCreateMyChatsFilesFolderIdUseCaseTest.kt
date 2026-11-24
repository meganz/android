package mega.privacy.android.domain.usecase.transfers.chatuploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.NotEnoughQuotaMegaException
import mega.privacy.android.domain.exception.ResourceAlreadyExistsMegaException
import mega.privacy.android.domain.repository.ChatRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.node.CreateFolderNodeUseCase
import mega.privacy.android.domain.usecase.node.GetChildNodeUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInCloudDriveUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOrCreateMyChatsFilesFolderIdUseCaseTest {
    private lateinit var underTest: GetOrCreateMyChatsFilesFolderIdUseCase

    private val chatRepository = mock<ChatRepository>()
    private val createFolderNodeUseCase = mock<CreateFolderNodeUseCase>()
    private val isNodeInCloudDriveUseCase = mock<IsNodeInCloudDriveUseCase>()
    private val getRootNodeUseCase = mock<GetRootNodeUseCase>()
    private val getChildNodeUseCase = mock<GetChildNodeUseCase>()

    @BeforeAll
    fun setup() {
        underTest = GetOrCreateMyChatsFilesFolderIdUseCase(
            createFolderNodeUseCase = createFolderNodeUseCase,
            chatRepository = chatRepository,
            isNodeInCloudDriveUseCase = isNodeInCloudDriveUseCase,
            getChildNodeUseCase = getChildNodeUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() =
        reset(
            chatRepository,
            createFolderNodeUseCase,
            isNodeInCloudDriveUseCase,
            getRootNodeUseCase,
            getChildNodeUseCase,
        )

    @Test
    fun `test that repository folder id is returned when the folder exists and is not in the rubbish bin`() =
        runTest {
            val folderId = NodeId(11L)
            whenever(chatRepository.getMyChatsFilesFolderId()).thenReturn(folderId)
            whenever(isNodeInCloudDriveUseCase(folderId.longValue)).thenReturn(true)
            val actual = underTest()
            assertThat(actual).isEqualTo(folderId)
        }

    @Test
    fun `test that created folder is returned when existing folder id is null`() = runTest {
        val handle = 11L
        val folderId = NodeId(handle)
        stubFolderCreation()
        val actual = underTest()
        assertThat(actual).isEqualTo(folderId)
    }

    @Test
    fun `test that a new folder is created and set when the existing folder is not in the cloud drive`() =
        runTest {
            val existingFolderId = NodeId(22L)
            val newHandle = 11L
            stubFolderCreation(handle = newHandle)
            whenever(chatRepository.getMyChatsFilesFolderId()).thenReturn(existingFolderId)
            whenever(isNodeInCloudDriveUseCase(existingFolderId.longValue)).thenReturn(false)

            val actual = underTest()

            assertThat(actual).isEqualTo(NodeId(newHandle))
            verify(chatRepository).setMyChatFilesFolder(newHandle)
        }

    @Test
    fun `test that folder is created with the proper name`() = runTest {
        val folderName = "folder name"
        stubFolderCreation(folderName = folderName)
        underTest()
        verify(chatRepository).getDefaultChatFolderName()
        verify(createFolderNodeUseCase).invoke(folderName)
    }

    @Test
    fun `test that exception is thrown when create folder fails`() = runTest {
        stubFolderCreation()
        whenever(createFolderNodeUseCase(any(), anyOrNull())).thenThrow(IllegalArgumentException())
        assertThrows<Exception> {
            underTest()
        }
    }

    @Test
    fun `test that exception is thrown when set folder fails`() = runTest {
        stubFolderCreation()
        whenever(chatRepository.setMyChatFilesFolder(any())).thenReturn(null)
        assertThrows<Exception> {
            underTest()
        }
    }

    @Test
    fun `test that pre-existing folder is set to MyChatFilesFolder when a normal folder with default chat folder name already exists`() =
        runTest {
            val folderName = "My chat files"
            val folderHandle = 11L
            val rootNodeHandle = 0L
            val rootNode = mock<Node> {
                on { id } doReturn NodeId(rootNodeHandle)
            }

            whenever(chatRepository.getMyChatsFilesFolderId()).thenReturn(null)
            whenever(chatRepository.getDefaultChatFolderName()).thenReturn(folderName)
            whenever(chatRepository.setMyChatFilesFolder(any())).thenReturn(folderHandle)
            whenever(createFolderNodeUseCase(folderName)).thenAnswer {
                throw ResourceAlreadyExistsMegaException(
                    errorCode = 0,
                    errorString = null,
                    value = folderHandle,
                )
            }

            whenever(getRootNodeUseCase()).thenReturn(rootNode)

            val existingFolderNode = mock<FolderNode> {
                on { id } doReturn NodeId(folderHandle)
            }
            whenever(getChildNodeUseCase(NodeId(rootNodeHandle), folderName))
                .thenReturn(existingFolderNode)

            assertThat(underTest()).isEqualTo(NodeId(folderHandle))
        }

    @Test
    fun `test that exception is thrown when create chat files folder fails due to error that is other than already_exists`() =
        runTest {
            val folderName = "My chat files"
            val folderHandle = 11L

            whenever(chatRepository.getMyChatsFilesFolderId()).thenReturn(null)
            whenever(chatRepository.getDefaultChatFolderName()).thenReturn(folderName)
            whenever(chatRepository.setMyChatFilesFolder(any())).thenReturn(folderHandle)
            whenever(createFolderNodeUseCase(folderName)).thenAnswer {
                throw NotEnoughQuotaMegaException(
                    errorCode = 0,
                    errorString = null,
                )
            }

            assertThrows<MegaException> { underTest() }
        }

    private suspend fun stubFolderCreation(handle: Long = 11L, folderName: String = "Folder name") {
        whenever(chatRepository.getMyChatsFilesFolderId()).thenReturn(null)
        whenever(chatRepository.getDefaultChatFolderName()).thenReturn(folderName)
        whenever(chatRepository.setMyChatFilesFolder(any())).thenReturn(handle)
        whenever(createFolderNodeUseCase(any(), anyOrNull())).thenReturn(NodeId(handle))
    }
}
