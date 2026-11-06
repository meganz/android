package mega.privacy.android.feature.chat.room.contact

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.contacts.ContactData
import mega.privacy.android.domain.entity.contacts.ContactItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.domain.usecase.contact.GetContactFromEmailUseCase
import mega.privacy.android.domain.usecase.contact.IsContactRequestSentUseCase
import mega.privacy.android.feature.chat.room.contact.model.ContactAttachmentClickResult
import mega.privacy.android.feature.chat.room.contact.model.ContactAttachmentUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions
import java.util.stream.Stream

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContactAttachmentViewModelTest {

    private val getContactFromEmailUseCase = mock<GetContactFromEmailUseCase>()
    private val isContactRequestSentUseCase = mock<IsContactRequestSentUseCase>()

    @AfterEach
    fun tearDown() {
        reset(getContactFromEmailUseCase, isContactRequestSentUseCase)
    }

    private fun createViewModel(message: ContactAttachmentMessage = message()) =
        ContactAttachmentViewModel(
            getContactFromEmailUseCase = getContactFromEmailUseCase,
            isContactRequestSentUseCase = isContactRequestSentUseCase,
            message = message,
        )

    @Test
    fun `test that uiState shows the nickname when the cached contact has one`() = runTest {
        stubContact(skipCache = false, contact(fullName = "Full name", alias = "Nickname"))

        createViewModel().uiState.test {
            assertThat(expectMostRecentItem().contactName).isEqualTo("Nickname")
        }
    }

    @Test
    fun `test that uiState shows the full name when the cached contact has no nickname`() =
        runTest {
            stubContact(skipCache = false, contact(fullName = "Full name", alias = null))

            createViewModel().uiState.test {
                assertThat(expectMostRecentItem().contactName).isEqualTo("Full name")
            }
        }

    @Test
    fun `test that uiState reads the contact from the server when the cache has no full name`() =
        runTest {
            stubContact(skipCache = false, contact(fullName = "", alias = null))
            stubContact(skipCache = true, contact(fullName = "Server name", alias = null))

            createViewModel().uiState.test {
                assertThat(expectMostRecentItem().contactName).isEqualTo("Server name")
            }
        }

    @Test
    fun `test that uiState shows the name of the message when the contact has no name`() =
        runTest {
            stubContact(skipCache = false, null)
            stubContact(skipCache = true, null)

            createViewModel().uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.contactName).isEqualTo(MESSAGE_NAME)
                assertThat(state.contactStatus).isEqualTo(ContactItemStatus.Unknown)
            }
        }

    @Test
    fun `test that uiState shows the name of the message when loading the contact fails`() =
        runTest {
            getContactFromEmailUseCase.stub {
                onBlocking { invoke(any(), any()) } doThrow RuntimeException()
            }

            createViewModel().uiState.test {
                assertThat(expectMostRecentItem().contactName).isEqualTo(MESSAGE_NAME)
            }
        }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("statuses")
    fun `test that uiState maps the status when the contact is visible`(
        status: UserChatStatus,
        expected: ContactItemStatus,
    ) = runTest {
        stubContact(skipCache = false, contact(status = status))

        createViewModel().uiState.test {
            assertThat(expectMostRecentItem().contactStatus).isEqualTo(expected)
        }
    }

    private fun statuses(): Stream<Arguments> = Stream.of(
        Arguments.of(UserChatStatus.Online, ContactItemStatus.Online),
        Arguments.of(UserChatStatus.Away, ContactItemStatus.Away),
        Arguments.of(UserChatStatus.Busy, ContactItemStatus.Busy),
        Arguments.of(UserChatStatus.Offline, ContactItemStatus.Offline),
        Arguments.of(UserChatStatus.Invalid, ContactItemStatus.Unknown),
    )

    @Test
    fun `test that uiState shows no status when the contact is not visible`() = runTest {
        stubContact(
            skipCache = false,
            contact(status = UserChatStatus.Online, visibility = UserVisibility.Hidden),
        )

        createViewModel().uiState.test {
            assertThat(expectMostRecentItem().contactStatus).isEqualTo(ContactItemStatus.Unknown)
        }
    }

    @Test
    fun `test that onContactClick opens the contact info when the user is a contact`() = runTest {
        val underTest = createViewModel(message(isContact = true))

        underTest.uiState.test {
            expectMostRecentItem()
            underTest.onContactClick()

            assertThat(awaitClickResult())
                .isEqualTo(ContactAttachmentClickResult.OpenContactInfo)
        }
        verifyNoInteractions(isContactRequestSentUseCase)
    }

    @Test
    fun `test that onContactClick offers an invitation when no request was sent`() = runTest {
        isContactRequestSentUseCase.stub { onBlocking { invoke(EMAIL) } doReturn false }
        val underTest = createViewModel(message(isContact = false))

        underTest.uiState.test {
            expectMostRecentItem()
            underTest.onContactClick()

            assertThat(awaitClickResult())
                .isEqualTo(ContactAttachmentClickResult.OfferInvitation)
        }
    }

    @Test
    fun `test that onContactClick tells the invitation was sent when a request was sent`() =
        runTest {
            isContactRequestSentUseCase.stub { onBlocking { invoke(EMAIL) } doReturn true }
            val underTest = createViewModel(message(isContact = false))

            underTest.uiState.test {
                expectMostRecentItem()
                underTest.onContactClick()

                assertThat(awaitClickResult())
                    .isEqualTo(ContactAttachmentClickResult.InvitationAlreadySent)
            }
        }

    @Test
    fun `test that onContactClick does nothing when the contact is the current user`() = runTest {
        val underTest = createViewModel(message(isMe = true, isContact = false))

        underTest.uiState.test {
            expectMostRecentItem()
            underTest.onContactClick()

            expectNoEvents()
        }
        verifyNoInteractions(isContactRequestSentUseCase)
    }

    @Test
    fun `test that onContactClick does nothing when the request check fails`() = runTest {
        isContactRequestSentUseCase.stub { onBlocking { invoke(any()) } doThrow RuntimeException() }
        val underTest = createViewModel(message(isContact = false))

        underTest.uiState.test {
            expectMostRecentItem()
            underTest.onContactClick()

            expectNoEvents()
        }
    }

    @Test
    fun `test that onClickResultConsumed clears the click result`() = runTest {
        val underTest = createViewModel(message(isContact = true))

        underTest.uiState.test {
            expectMostRecentItem()
            underTest.onContactClick()
            awaitClickResult()
            underTest.onClickResultConsumed()

            assertThat(awaitItem().clickResult).isEqualTo(consumed())
        }
    }

    private suspend fun ReceiveTurbine<ContactAttachmentUiState>.awaitClickResult(): ContactAttachmentClickResult {
        val event = awaitItem().clickResult
        assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
        return (event as StateEventWithContentTriggered).content
    }

    private fun stubContact(skipCache: Boolean, contact: ContactItem?) {
        getContactFromEmailUseCase.stub {
            onBlocking { invoke(EMAIL, skipCache) } doReturn contact
        }
    }

    private fun contact(
        fullName: String? = "Full name",
        alias: String? = null,
        status: UserChatStatus = UserChatStatus.Online,
        visibility: UserVisibility = UserVisibility.Visible,
    ) = ContactItem(
        handle = CONTACT_HANDLE,
        email = EMAIL,
        contactData = ContactData(
            fullName = fullName,
            alias = alias,
            avatarUri = null,
            userVisibility = visibility,
        ),
        defaultAvatarColor = null,
        visibility = visibility,
        timestamp = 0L,
        areCredentialsVerified = false,
        status = status,
        chatroomId = null,
    )

    private fun message(
        isMe: Boolean = false,
        isContact: Boolean = true,
    ) = ContactAttachmentMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = false,
        userHandle = 3L,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
        rowId = 4L,
        contactEmail = EMAIL,
        contactUserName = MESSAGE_NAME,
        contactHandle = CONTACT_HANDLE,
        isMe = isMe,
        isContact = isContact,
        isVerified = false,
    )

    private companion object {
        const val EMAIL = "contact@example.com"
        const val MESSAGE_NAME = "Message name"
        const val CONTACT_HANDLE = 5L
    }
}
