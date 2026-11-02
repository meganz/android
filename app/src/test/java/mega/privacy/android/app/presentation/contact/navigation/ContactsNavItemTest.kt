package mega.privacy.android.app.presentation.contact.navigation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.contacts.ContactRequest
import mega.privacy.android.domain.entity.contacts.ContactRequestLists
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.contactrequest.MonitorContactRequestsUseCase
import mega.privacy.android.navigation.contract.DefaultNumberBadge
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.destination.ContactsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.ContactsBottomNavigationItemEvent
import mega.privacy.mobile.analytics.event.MyMenuContactsNavigationItemEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContactsNavItemTest {
    private val monitorContactRequestsUseCase = mock<MonitorContactRequestsUseCase>()

    private lateinit var underTest: ContactsNavItem

    @BeforeEach
    fun setUp() {
        reset(monitorContactRequestsUseCase)
        whenever(monitorContactRequestsUseCase()).thenReturn(flowOf(contactRequests(0)))
        underTest = ContactsNavItem(monitorContactRequestsUseCase)
    }

    @Test
    fun `test that id is stable`() {
        assertThat(underTest.id).isEqualTo("contacts")
    }

    @Test
    fun `test that preferred slot is None`() {
        assertThat(underTest.preferredSlot).isEqualTo(PreferredSlot.None)
    }

    @Test
    fun `test that item is flagged with the customisable bottom navigation feature`() {
        assertThat(underTest.feature).isEqualTo(ApiFeatures.CustomisableBottomNavigation)
    }

    @Test
    fun `test that item also requires the contact compose feature`() {
        assertThat(underTest.additionalFeatures)
            .containsExactly(ApiFeatures.ContactComposeFeature)
    }

    @Test
    fun `test that destination is the contacts nav key`() {
        assertThat(underTest.destination).isEqualTo(ContactsNavKey)
    }

    @Test
    fun `test that item is not available offline`() {
        assertThat(underTest.availableOffline).isFalse()
    }

    @Test
    fun `test that label is the contacts string`() {
        assertThat(underTest.label).isEqualTo(sharedR.string.general_section_contacts)
    }

    @Test
    fun `test that analytics event identifier is the contacts bottom navigation event`() {
        assertThat(underTest.analyticsEventIdentifier)
            .isEqualTo(ContactsBottomNavigationItemEvent)
    }

    @Test
    fun `test that drawer analytics event identifier is the contacts drawer event`() {
        assertThat(underTest.drawerAnalyticsEventIdentifier)
            .isEqualTo(MyMenuContactsNavigationItemEvent)
    }

    @Test
    fun `test that badge shows the number of incoming contact requests`() = runTest {
        whenever(monitorContactRequestsUseCase()).thenReturn(flowOf(contactRequests(3)))
        underTest = ContactsNavItem(monitorContactRequestsUseCase)

        underTest.badge.test {
            assertThat(awaitItem()).isEqualTo(DefaultNumberBadge(3))
            awaitComplete()
        }
    }

    @Test
    fun `test that badge is null when there are no incoming contact requests`() = runTest {
        underTest.badge.test {
            assertThat(awaitItem()).isNull()
            awaitComplete()
        }
    }

    @Test
    fun `test that badge completes without a value when monitoring the requests fails`() =
        runTest {
            whenever(monitorContactRequestsUseCase()).thenReturn(
                flow { throw RuntimeException("error") }
            )
            underTest = ContactsNavItem(monitorContactRequestsUseCase)

            underTest.badge.test {
                awaitComplete()
            }
        }

    private fun contactRequests(incomingCount: Int) = ContactRequestLists(
        incomingContactRequests = List(incomingCount) { mock<ContactRequest>() },
        outgoingContactRequests = emptyList(),
    )
}
