package mega.privacy.android.app.presentation.meeting.chat.view.message.link

import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.entity.FolderInfo
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.entity.contacts.ContactLinkQueryResult
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.contact.ContactLinkQueryFromLinkUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicLinkInformationUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.navigation.destination.FileLinkNavKey
import mega.privacy.android.navigation.destination.FolderLinkNavKey
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ChatLinksMessageViewModelTest {
    private lateinit var underTest: ChatLinksMessageViewModel
    private val contactLinkQueryFromLinkUseCase: ContactLinkQueryFromLinkUseCase = mock()
    private val checkChatLinkUseCase: CheckChatLinkUseCase = mock()
    private val getPublicLinkInformationUseCase: GetPublicLinkInformationUseCase = mock()
    private val getPublicNodeUseCase: GetPublicNodeUseCase = mock()
    private val fileTypeIconMapper = FileTypeIconMapper()

    @BeforeEach
    fun resetMocks() {
        reset(
            contactLinkQueryFromLinkUseCase,
            checkChatLinkUseCase,
            getPublicLinkInformationUseCase,
            getPublicNodeUseCase,
        )
        underTest = ChatLinksMessageViewModel(
            contactLinkQueryFromLinkUseCase,
            checkChatLinkUseCase,
            getPublicLinkInformationUseCase,
            getPublicNodeUseCase,
            fileTypeIconMapper,
        )
    }

    @Test
    fun `test that load contact info return correctly`() = runTest {
        val link = "link"
        val contactHandle = 1L
        val email = "email"
        val fullName = "fullName"
        val isContact = false
        val contactLinkQueryResult = mock<ContactLinkQueryResult> {
            on { this.contactHandle } doReturn contactHandle
            on { this.email } doReturn email
            on { this.fullName } doReturn fullName
            on { this.isContact } doReturn isContact
        }
        val click = mock<(Long, String?, String?, Boolean) -> Unit>()
        val expectedResult = ContactLinkContent(
            content = contactLinkQueryResult,
            link = link,
            onClick = {
                click(
                    contactHandle,
                    email,
                    fullName,
                    isContact
                )
            }
        )
        whenever(contactLinkQueryFromLinkUseCase(link)).thenReturn(contactLinkQueryResult)
        underTest.loadContactInfo(link, click)
        // make sure it is called only once because the other call we load from cache
        verify(contactLinkQueryFromLinkUseCase).invoke(link)
        val actual = underTest.loadContactInfo(link, click) as ContactLinkContent
        Truth.assertThat(actual.content).isEqualTo(expectedResult.content)
        Truth.assertThat(actual.link).isEqualTo(expectedResult.link)
    }

    @Test
    fun `test that load chat link info return correctly when link is valid`() = runTest {
        val link = "link"
        val numberOfParticipants = 1L
        val name = "name"
        val chatId = 12L
        val request = mock<ChatRequest> {
            on { number } doReturn numberOfParticipants
            on { text } doReturn name
            on { chatHandle } doReturn chatId
        }
        whenever(checkChatLinkUseCase(link)).thenReturn(request)
        Truth.assertThat(underTest.loadChatLinkInfo(link))
            .isEqualTo(
                ChatGroupLinkContent(
                    numberOfParticipants,
                    name,
                    chatId,
                    link,
                )
            )
    }

    @Test
    fun `test that load chat link info return correctly when link is invalid`() = runTest {
        val link = "link"
        whenever(checkChatLinkUseCase(link)).thenThrow(IllegalStateException())
        Truth.assertThat(underTest.loadChatLinkInfo(link))
            .isEqualTo(
                ChatGroupLinkContent(
                    numberOfParticipants = -1,
                    name = "",
                    link = link,
                    chatId = -1,
                )
            )
    }

    @Test
    fun `test that load folder link info return correctly`() = runTest {
        val link = "link"
        val folderInfo = mock<FolderInfo>()
        whenever(getPublicLinkInformationUseCase(link)).thenReturn(folderInfo)
        val actual = underTest.loadFolderLinkInfo(link) {} as FolderLinkContent
        Truth.assertThat(actual.folderInfo).isEqualTo(folderInfo)
        Truth.assertThat(actual.link).isEqualTo(link)
        underTest.loadFolderLinkInfo(link) {}
        // make sure it is called only once because the other call we load from cache
        verify(getPublicLinkInformationUseCase).invoke(link)
    }

    @Test
    fun `test that load folder link info returns content invoking onClick with FolderLinkNavKey when it is clicked`() =
        runTest {
            val link = "link"
            val onClick = mock<(NavKey) -> Unit>()
            whenever(getPublicLinkInformationUseCase(link)).thenReturn(mock<FolderInfo>())
            val actual = underTest.loadFolderLinkInfo(link, onClick) as FolderLinkContent

            actual.onClick()

            verify(onClick).invoke(FolderLinkNavKey(link))
        }

    @Test
    fun `test that load file link info return correctly`() = runTest {
        val link = "link"
        val fileNode = mock<TypedFileNode>()
        whenever(getPublicNodeUseCase(link)).thenReturn(fileNode)
        val actual = underTest.loadFileLinkInfo(link) {} as FileLinkContent
        Truth.assertThat(actual.node).isEqualTo(fileNode)
        Truth.assertThat(actual.fileTypeIconMapper).isEqualTo(fileTypeIconMapper)
        Truth.assertThat(actual.link).isEqualTo(link)
        underTest.loadFileLinkInfo(link) {}
        // make sure it is called only once because the other call we load from cache
        verify(getPublicNodeUseCase).invoke(link)
    }

    @Test
    fun `test that load file link info returns content invoking onClick with FileLinkNavKey when it is clicked`() =
        runTest {
            val link = "link"
            val onClick = mock<(NavKey) -> Unit>()
            whenever(getPublicNodeUseCase(link)).thenReturn(mock<TypedFileNode>())
            val actual = underTest.loadFileLinkInfo(link, onClick) as FileLinkContent

            actual.onClick()

            verify(onClick).invoke(FileLinkNavKey(link))
        }

    @Test
    fun `test that getNavKey returns FileLinkNavKey when the link is a file link`() {
        val link = "link"

        Truth.assertThat(underTest.getNavKey(LinkDetail(link, RegexPatternType.FILE_LINK)))
            .isEqualTo(FileLinkNavKey(link))
    }

    @Test
    fun `test that getNavKey returns FolderLinkNavKey when the link is a folder link`() {
        val link = "link"

        Truth.assertThat(underTest.getNavKey(LinkDetail(link, RegexPatternType.FOLDER_LINK)))
            .isEqualTo(FolderLinkNavKey(link))
    }

    @ParameterizedTest(name = "type: {0}")
    @EnumSource(
        value = RegexPatternType::class,
        names = ["FILE_LINK", "FOLDER_LINK"],
        mode = EnumSource.Mode.EXCLUDE,
    )
    fun `test that getNavKey returns null when the link is not a file or folder link`(
        type: RegexPatternType,
    ) {
        Truth.assertThat(underTest.getNavKey(LinkDetail("link", type))).isNull()
    }
}
