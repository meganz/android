package mega.privacy.android.app.contacts.list

import android.content.Context
import android.graphics.drawable.Drawable
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.R
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.contacts.list.data.ContactItem
import mega.privacy.android.app.contacts.mapper.ContactItemDataMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.domain.usecase.account.contactrequest.MonitorContactRequestsUseCase
import mega.privacy.android.domain.usecase.call.MonitorSFUServerUpgradeUseCase
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.domain.usecase.call.StartCallUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.contact.GetContactsUseCase
import mega.privacy.android.domain.usecase.contact.RemoveContactByEmailUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import mega.privacy.android.domain.entity.contacts.ContactItem as DomainContactItem

@ExtendWith(CoroutineMainDispatcherExtension::class)
class ContactListViewModelTest {
    private lateinit var underTest: ContactListViewModel

    private val getContactsUseCase = mock<GetContactsUseCase>()
    private val get1On1ChatIdUseCase = mock<Get1On1ChatIdUseCase>()
    private val removeContactByEmailUseCase = mock<RemoveContactByEmailUseCase>()
    private val startCallUseCase = mock<StartCallUseCase>()
    private val chatApiGateway = mock<MegaChatApiGateway>()
    private val setChatVideoInDeviceUseCase = mock<SetChatVideoInDeviceUseCase>()
    private val chatManagement = mock<ChatManagement>()
    private val monitorSFUServerUpgradeUseCase = mock<MonitorSFUServerUpgradeUseCase>()
    private val monitorContactRequestsUseCase = mock<MonitorContactRequestsUseCase>()
    private val contactItemDataMapper = mock<ContactItemDataMapper>()
    private val context = mock<Context> {
        on { getString(R.string.section_recently_added) } doReturn RECENTLY_ADDED
    }

    private val placeholder = mock<Drawable>()
    private val oldContact = ContactItem.Data(
        handle = 1L,
        email = "a@mega.nz",
        alias = "A",
        placeholder = placeholder,
    )
    private val newContact = ContactItem.Data(
        handle = 2L,
        email = "b@mega.nz",
        alias = "B",
        placeholder = placeholder,
        isNew = true,
    )
    private val domainContacts = MutableStateFlow<List<DomainContactItem>>(emptyList())

    @BeforeEach
    fun setUp() {
        reset(
            getContactsUseCase,
            get1On1ChatIdUseCase,
            removeContactByEmailUseCase,
            startCallUseCase,
            chatApiGateway,
            setChatVideoInDeviceUseCase,
            chatManagement,
            monitorSFUServerUpgradeUseCase,
            monitorContactRequestsUseCase,
            contactItemDataMapper,
        )
        val domainOld = mock<DomainContactItem>()
        val domainNew = mock<DomainContactItem>()
        domainContacts.value = listOf(domainOld, domainNew)
        getContactsUseCase.stub {
            on { invoke() } doReturn domainContacts
        }
        monitorContactRequestsUseCase.stub {
            on { invoke() } doReturn flow { awaitCancellation() }
        }
        contactItemDataMapper.stub {
            on { invoke(any()) }.thenAnswer { invocation ->
                if (invocation.arguments[0] === domainOld) oldContact else newContact
            }
        }

        underTest = ContactListViewModel(
            getContactsUseCase = getContactsUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            removedContactByEmailUseCase = removeContactByEmailUseCase,
            startCallUseCase = startCallUseCase,
            chatApiGateway = chatApiGateway,
            setChatVideoInDeviceUseCase = setChatVideoInDeviceUseCase,
            chatManagement = chatManagement,
            monitorSFUServerUpgradeUseCase = monitorSFUServerUpgradeUseCase,
            monitorContactRequestsUseCase = monitorContactRequestsUseCase,
            contactItemDataMapper = contactItemDataMapper,
            context = context,
        )
    }

    @Test
    fun `test that getContactsWithHeaders emits the contacts grouped by first letter`() =
        runTest {
            assertThat(underTest.getContactsWithHeaders().value).containsExactly(
                ContactItem.Header("A"),
                oldContact,
                ContactItem.Header("B"),
                newContact,
            ).inOrder()
        }

    @Test
    fun `test that getContactsWithHeaders emits the matching contacts when setQuery is called`() =
        runTest {
            underTest.setQuery("b@mega")

            assertThat(underTest.getContactsWithHeaders().value).containsExactly(newContact)
        }

    @Test
    fun `test that getRecentlyAddedContacts emits a header and the new contacts when the query is not set`() =
        runTest {
            underTest.getRecentlyAddedContacts().test {
                assertThat(awaitItem()).containsExactly(
                    ContactItem.Header(RECENTLY_ADDED),
                    newContact,
                ).inOrder()
            }
        }

    @Test
    fun `test that getRecentlyAddedContacts emits an empty list when the query is set`() =
        runTest {
            underTest.setQuery("b@mega")

            underTest.getRecentlyAddedContacts().test {
                assertThat(awaitItem()).isEmpty()
            }
        }

    @Test
    fun `test that getContact emits the contact when it is found`() = runTest {
        underTest.getContact(newContact.handle).test {
            assertThat(awaitItem()).isEqualTo(newContact)
        }
    }

    @Test
    fun `test that getContact emits nothing when the contact is not found`() = runTest {
        underTest.getContact(-1L).test {
            expectNoEvents()
        }
    }

    @Test
    fun `test that getContactEmail emits the email again when the contacts change`() =
        runTest {
            underTest.getContactEmail(oldContact.handle).test {
                assertThat(awaitItem()).isEqualTo(oldContact.email)
                domainContacts.value = domainContacts.value.take(1)
                assertThat(awaitItem()).isEqualTo(oldContact.email)
            }
        }

    companion object {
        private const val RECENTLY_ADDED = "Recently added"
    }
}
