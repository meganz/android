package mega.privacy.android.app.contacts.group

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.contacts.group.data.ContactGroupItem
import mega.privacy.android.app.contacts.group.data.ContactGroupUser
import mega.privacy.android.app.contacts.usecase.GetContactGroupsUseCase
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.chat.CreateGroupChatRoomUseCase
import nz.mega.sdk.MegaChatApiJava.MEGACHAT_INVALID_HANDLE
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class ContactGroupsViewModelTest {
    private lateinit var underTest: ContactGroupsViewModel

    private val getContactGroupsUseCase = mock<GetContactGroupsUseCase>()
    private val createGroupChatRoomUseCase = mock<CreateGroupChatRoomUseCase>()

    private val groupUser = mock<ContactGroupUser>()
    private val groups = listOf(
        ContactGroupItem(1L, "Family", groupUser, groupUser, false),
        ContactGroupItem(2L, "Work", groupUser, groupUser, true),
    )

    @AfterEach
    fun tearDown() {
        reset(getContactGroupsUseCase, createGroupChatRoomUseCase)
    }

    private fun initUnderTest() {
        underTest = ContactGroupsViewModel(
            getContactGroupsUseCase = getContactGroupsUseCase,
            createGroupChatRoomUseCase = createGroupChatRoomUseCase,
        )
    }

    @Test
    fun `test that getGroups emits all groups when the query is not set`() = runTest {
        whenever(getContactGroupsUseCase()).thenReturn(groups)
        initUnderTest()

        underTest.getGroups().test {
            assertThat(awaitItem()).isEqualTo(groups)
        }
    }

    @Test
    fun `test that getGroups emits nothing when the groups are not loaded`() = runTest {
        whenever(getContactGroupsUseCase()).thenThrow(RuntimeException())
        initUnderTest()

        underTest.getGroups().test {
            expectNoEvents()
        }
    }

    @Test
    fun `test that getGroups emits the filtered groups when setQuery is called`() = runTest {
        whenever(getContactGroupsUseCase()).thenReturn(groups)
        initUnderTest()

        underTest.getGroups().test {
            assertThat(awaitItem()).isEqualTo(groups)
            underTest.setQuery("wor")
            assertThat(awaitItem()).containsExactly(groups[1])
            underTest.setQuery(null)
            assertThat(awaitItem()).isEqualTo(groups)
        }
    }

    @Test
    fun `test that getGroups emits the filtered groups when setQuery is called before the groups are loaded`() =
        runTest {
            whenever(getContactGroupsUseCase()).thenReturn(groups)
            initUnderTest()
            underTest.setQuery("fam")

            underTest.getGroups().test {
                assertThat(awaitItem()).containsExactly(groups[0])
            }
        }

    @Test
    fun `test that getGroupChatRoom emits the chat id when the chat room is created`() =
        runTest {
            val chatId = 123L
            whenever(getContactGroupsUseCase()).thenReturn(groups)
            whenever(createGroupChatRoomUseCase(any(), anyOrNull(), any(), any(), any()))
                .thenReturn(chatId)
            initUnderTest()

            underTest.getGroupChatRoom(arrayListOf("email"), "title", true).test {
                assertThat(awaitItem()).isEqualTo(chatId)
            }
            verifyBlocking(createGroupChatRoomUseCase) {
                invoke(listOf("email"), "title", false, true, false)
            }
        }

    @Test
    fun `test that getGroupChatRoom emits invalid handle when the chat room creation fails`() =
        runTest {
            whenever(getContactGroupsUseCase()).thenReturn(groups)
            whenever(createGroupChatRoomUseCase(any(), anyOrNull(), any(), any(), any()))
                .thenThrow(RuntimeException())
            initUnderTest()

            underTest.getGroupChatRoom(arrayListOf("email"), null, false).test {
                assertThat(awaitItem()).isEqualTo(MEGACHAT_INVALID_HANDLE)
            }
        }

    @Test
    fun `test that getGroupChatRoom delivers the chat id one time only when the flow is collected again`() =
        runTest {
            val chatId = 123L
            whenever(getContactGroupsUseCase()).thenReturn(groups)
            whenever(createGroupChatRoomUseCase(any(), anyOrNull(), any(), any(), any()))
                .thenReturn(chatId)
            initUnderTest()

            val result = underTest.getGroupChatRoom(arrayListOf("email"), "title", true)
            result.test {
                assertThat(awaitItem()).isEqualTo(chatId)
            }
            result.test {
                expectNoEvents()
            }
            verifyBlocking(createGroupChatRoomUseCase, times(1)) {
                invoke(any(), anyOrNull(), any(), any(), any())
            }
        }
}
