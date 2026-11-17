package mega.privacy.android.feature.chat.room.link

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.entity.contacts.ContactLinkQueryResult
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.FolderInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarColorUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarUseCase
import mega.privacy.android.domain.usecase.chat.GetLinksFromMessageContentUseCase
import mega.privacy.android.domain.usecase.contact.ContactLinkQueryFromLinkUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicLinkInformationUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatLinkContentViewModelTest {

    private lateinit var underTest: ChatLinkContentViewModel
    private lateinit var viewModelStore: ViewModelStore

    @TempDir
    lateinit var avatarFolder: File

    private val getLinksFromMessageContentUseCase = mock<GetLinksFromMessageContentUseCase>()
    private val contactLinkQueryFromLinkUseCase = mock<ContactLinkQueryFromLinkUseCase>()
    private val checkChatLinkUseCase = mock<CheckChatLinkUseCase>()
    private val getPublicLinkInformationUseCase = mock<GetPublicLinkInformationUseCase>()
    private val getPublicNodeUseCase = mock<GetPublicNodeUseCase>()
    private val getUserAvatarUseCase = mock<GetUserAvatarUseCase>()
    private val getUserAvatarColorUseCase = mock<GetUserAvatarColorUseCase>()
    private val fileTypeIconMapper = FileTypeIconMapper()

    @BeforeEach
    fun setUp() {
        reset(
            getLinksFromMessageContentUseCase,
            contactLinkQueryFromLinkUseCase,
            checkChatLinkUseCase,
            getPublicLinkInformationUseCase,
            getPublicNodeUseCase,
            getUserAvatarUseCase,
            getUserAvatarColorUseCase,
        )
        viewModelStore = ViewModelStore()
        underTest = ChatLinkContentViewModel(
            getLinksFromMessageContentUseCase = getLinksFromMessageContentUseCase,
            contactLinkQueryFromLinkUseCase = contactLinkQueryFromLinkUseCase,
            checkChatLinkUseCase = checkChatLinkUseCase,
            getPublicLinkInformationUseCase = getPublicLinkInformationUseCase,
            getPublicNodeUseCase = getPublicNodeUseCase,
            getUserAvatarUseCase = getUserAvatarUseCase,
            getUserAvatarColorUseCase = getUserAvatarColorUseCase,
            fileTypeIconMapper = fileTypeIconMapper,
        ).also { viewModelStore.put("linkContent", it) }
    }

    @AfterEach
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `test that getLinks returns the links that the use case finds in the text`() {
        whenever(getLinksFromMessageContentUseCase(TEXT)).thenReturn(listOf(WEB_LINK))

        assertThat(underTest.getLinks(TEXT)).containsExactly(WEB_LINK)
    }

    @Test
    fun `test that getLinks finds the links of the same text only once`() {
        whenever(getLinksFromMessageContentUseCase(TEXT)).thenReturn(listOf(WEB_LINK))

        underTest.getLinks(TEXT)
        underTest.getLinks(TEXT)

        verify(getLinksFromMessageContentUseCase, times(1)).invoke(TEXT)
    }

    @Test
    fun `test that getLinks returns no links when the use case fails`() {
        whenever(getLinksFromMessageContentUseCase(TEXT)).thenThrow(RuntimeException())

        assertThat(underTest.getLinks(TEXT)).isEmpty()
    }

    @Test
    fun `test that uiState has no previews when no link was shown`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem().previews).isEmpty()
        }
    }

    @Test
    fun `test that onLinksShown loads the content of a contact link`() = runTest {
        val avatar = File(avatarFolder, "avatar.jpg").apply { writeText("image") }
        wheneverBlocking { contactLinkQueryFromLinkUseCase(CONTACT_LINK) }.thenReturn(
            ContactLinkQueryResult(
                isContact = true,
                email = "ann@mega.co.nz",
                contactHandle = USER_HANDLE,
                fullName = "Ann Smith",
                status = UserChatStatus.Online,
            )
        )
        wheneverBlocking { getUserAvatarUseCase(USER_HANDLE) }.thenReturn(avatar)
        wheneverBlocking { getUserAvatarColorUseCase(USER_HANDLE) }.thenReturn(AVATAR_COLOR)

        underTest.onLinksShown(listOf(LinkDetail(CONTACT_LINK, RegexPatternType.CONTACT_LINK)))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().previews[CONTACT_LINK]).isEqualTo(
                ChatLinkPreview.Contact(
                    link = CONTACT_LINK,
                    userHandle = USER_HANDLE,
                    email = "ann@mega.co.nz",
                    fullName = "Ann Smith",
                    isContact = true,
                    status = ContactItemStatus.Online,
                    avatar = ChatSenderAvatar(
                        name = "Ann Smith",
                        imageFilePath = avatar.absolutePath,
                        color = AVATAR_COLOR,
                    ),
                )
            )
        }
    }

    @Test
    fun `test that a contact link has no avatar picture when the avatar file does not exist`() =
        runTest {
            wheneverBlocking { contactLinkQueryFromLinkUseCase(CONTACT_LINK) }.thenReturn(
                ContactLinkQueryResult(contactHandle = USER_HANDLE, fullName = "Ann")
            )
            wheneverBlocking { getUserAvatarUseCase(USER_HANDLE) }
                .thenReturn(File(avatarFolder, "missing.jpg"))

            underTest.onLinksShown(listOf(LinkDetail(CONTACT_LINK, RegexPatternType.CONTACT_LINK)))

            underTest.uiState.test {
                val preview = expectMostRecentItem().previews[CONTACT_LINK]
                assertThat((preview as ChatLinkPreview.Contact).avatar.imageFilePath).isNull()
                assertThat(preview.status).isEqualTo(ContactItemStatus.Unknown)
            }
        }

    @Test
    fun `test that a contact link has no preview when the contact link is not found`() = runTest {
        wheneverBlocking { contactLinkQueryFromLinkUseCase(CONTACT_LINK) }.thenReturn(null)

        underTest.onLinksShown(listOf(LinkDetail(CONTACT_LINK, RegexPatternType.CONTACT_LINK)))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().previews).isEmpty()
        }
    }

    @Test
    fun `test that onLinksShown loads the content of a chat link`() = runTest {
        val request = mock<ChatRequest> {
            on { chatHandle } doReturn CHAT_ID
            on { text } doReturn "Project team"
            on { number } doReturn 5L
        }
        wheneverBlocking { checkChatLinkUseCase(CHAT_LINK) }.thenReturn(request)

        underTest.onLinksShown(listOf(LinkDetail(CHAT_LINK, RegexPatternType.CHAT_LINK)))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().previews[CHAT_LINK]).isEqualTo(
                ChatLinkPreview.Chat(
                    link = CHAT_LINK,
                    chatId = CHAT_ID,
                    title = "Project team",
                    numberOfParticipants = 5L,
                )
            )
        }
    }

    @Test
    fun `test that a chat link is not available when the chat link check fails`() = runTest {
        wheneverBlocking { checkChatLinkUseCase(CHAT_LINK) }.thenThrow(RuntimeException())

        underTest.onLinksShown(listOf(LinkDetail(CHAT_LINK, RegexPatternType.CHAT_LINK)))

        underTest.uiState.test {
            val preview = expectMostRecentItem().previews[CHAT_LINK] as ChatLinkPreview.Chat
            assertThat(preview.isAvailable).isFalse()
        }
    }

    @Test
    fun `test that onLinksShown loads the content of a folder link`() = runTest {
        wheneverBlocking { getPublicLinkInformationUseCase(FOLDER_LINK) }.thenReturn(
            FolderInfo(
                id = NodeId(1L),
                currentSize = 300L,
                numVersions = 0,
                numFiles = 3,
                numFolders = 2,
                versionsSize = 0L,
                folderName = "Photos",
            )
        )

        underTest.onLinksShown(listOf(LinkDetail(FOLDER_LINK, RegexPatternType.FOLDER_LINK)))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().previews[FOLDER_LINK]).isEqualTo(
                ChatLinkPreview.Folder(
                    link = FOLDER_LINK,
                    folderName = "Photos",
                    numberOfFolders = 2,
                    numberOfFiles = 3,
                    size = 300L,
                )
            )
        }
    }

    @Test
    fun `test that onLinksShown loads the content of a file link`() = runTest {
        val node = mock<TypedFileNode> {
            on { name } doReturn "file.pdf"
            on { size } doReturn 30L
            on { type } doReturn PdfFileTypeInfo
        }
        wheneverBlocking { getPublicNodeUseCase(FILE_LINK) }.thenReturn(node)

        underTest.onLinksShown(listOf(LinkDetail(FILE_LINK, RegexPatternType.FILE_LINK)))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().previews[FILE_LINK]).isEqualTo(
                ChatLinkPreview.File(
                    link = FILE_LINK,
                    fileName = "file.pdf",
                    size = 30L,
                    iconRes = fileTypeIconMapper(PdfFileTypeInfo.extension),
                )
            )
        }
    }

    @Test
    fun `test that a file link has no preview when the file cannot be loaded`() = runTest {
        wheneverBlocking { getPublicNodeUseCase(FILE_LINK) }.thenThrow(RuntimeException())

        underTest.onLinksShown(listOf(LinkDetail(FILE_LINK, RegexPatternType.FILE_LINK)))

        underTest.uiState.test {
            assertThat(expectMostRecentItem().previews).isEmpty()
        }
    }

    @Test
    fun `test that onLinksShown loads each link only once`() = runTest {
        wheneverBlocking { getPublicNodeUseCase(FILE_LINK) }.thenThrow(RuntimeException())
        val links = listOf(LinkDetail(FILE_LINK, RegexPatternType.FILE_LINK))

        underTest.onLinksShown(links)
        underTest.onLinksShown(links)

        verify(getPublicNodeUseCase, times(1)).invoke(FILE_LINK)
    }

    @Test
    fun `test that onLinksShown does not load a link of another type`() = runTest {
        underTest.onLinksShown(listOf(LinkDetail(WEB_LINK, RegexPatternType.WHITELISTED_URL)))

        verify(contactLinkQueryFromLinkUseCase, never()).invoke(any())
        verify(checkChatLinkUseCase, never()).invoke(any())
        verify(getPublicLinkInformationUseCase, never()).invoke(any())
        verify(getPublicNodeUseCase, never()).invoke(any())
    }

    private companion object {
        const val TEXT = "Look at https://mega.io"
        const val WEB_LINK = "https://mega.io"
        const val CONTACT_LINK = "https://mega.nz/C!contact"
        const val CHAT_LINK = "https://mega.nz/chat/chat#key"
        const val FOLDER_LINK = "https://mega.nz/folder/folder#key"
        const val FILE_LINK = "https://mega.nz/file/file#key"
        const val USER_HANDLE = 10L
        const val CHAT_ID = 20L
        const val AVATAR_COLOR = 0xFF00ACC1.toInt()
    }
}
