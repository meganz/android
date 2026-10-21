package mega.privacy.android.app.contacts.requests

import android.graphics.drawable.Drawable
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.contacts.requests.adapter.ContactRequestPageAdapter
import mega.privacy.android.app.contacts.requests.data.ContactRequestItem
import mega.privacy.android.app.contacts.requests.mapper.ContactRequestItemMapper
import mega.privacy.android.app.contacts.usecase.ManageContactRequestUseCase
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.contacts.ContactRequest
import mega.privacy.android.domain.entity.contacts.ContactRequestAction
import mega.privacy.android.domain.entity.contacts.ContactRequestLists
import mega.privacy.android.domain.usecase.account.contactrequest.MonitorContactRequestsUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyBlocking

@ExtendWith(CoroutineMainDispatcherExtension::class)
class ContactRequestsViewModelTest {
    private lateinit var underTest: ContactRequestsViewModel

    private val manageContactRequestUseCase = mock<ManageContactRequestUseCase>()
    private val monitorContactRequestsUseCase = mock<MonitorContactRequestsUseCase>()
    private val contactRequestItemMapper = mock<ContactRequestItemMapper>()

    @BeforeEach
    fun setUp() {
        reset(
            manageContactRequestUseCase,
            monitorContactRequestsUseCase,
            contactRequestItemMapper,
        )

        monitorContactRequestsUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    awaitCancellation()
                }
            )
        }

        val placeholder = mock<Drawable>()
        contactRequestItemMapper.stub {
            on { invoke(any()) }.thenAnswer { invocation ->
                val request = invocation.arguments[0] as ContactRequest
                ContactRequestItem(
                    handle = request.handle,
                    email = if (request.isOutgoing) {
                        request.targetEmail ?: ""
                    } else request.sourceEmail,
                    placeholder = placeholder,
                    createdTime = "time",
                    isOutgoing = request.isOutgoing
                )

            }
        }
    }


    private fun initUnderTest() {
        underTest = ContactRequestsViewModel(
            manageContactRequestUseCase = manageContactRequestUseCase,
            monitorContactRequestsUseCase = monitorContactRequestsUseCase,
            contactRequestItemMapper = contactRequestItemMapper,
        )
    }

    @Test
    fun `test that handleContactRequest calls manageContactRequestUseCase`() {
        val requestHandle = 1L
        val action = ContactRequestAction.Accept
        initUnderTest()

        underTest.handleContactRequest(requestHandle, action)

        verifyBlocking(manageContactRequestUseCase) { invoke(requestHandle, action) }
    }

    @Test
    fun `test that getDefaultPagerPosition returns OUTGOING when there are outgoing requests and isOutgoing is true`() =
        runTest {
            stubRequestCounts(incomingCount = 0, outgoingCount = 1)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(true).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.OUTGOING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns INCOMING when there are incoming requests and isOutgoing is false`() =
        runTest {
            stubRequestCounts(incomingCount = 1, outgoingCount = 0)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(false).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.INCOMING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns INCOMING when there are only incoming requests and isOutgoing is true`() =
        runTest {
            stubRequestCounts(incomingCount = 1, outgoingCount = 0)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(true).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.INCOMING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns OUTGOING when there are both incoming and outgoing requests and isOutgoing is true`() =
        runTest {
            stubRequestCounts(incomingCount = 1, outgoingCount = 1)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(true).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.OUTGOING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns INCOMING when there are both incoming and outgoing requests and isOutgoing is false`() =
        runTest {
            stubRequestCounts(incomingCount = 1, outgoingCount = 1)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(false).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.INCOMING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns OUTGOING when there are no requests and isOutgoing is true`() =
        runTest {
            stubRequestCounts(incomingCount = 0, outgoingCount = 0)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(true).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.OUTGOING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns INCOMING when there are no requests and isOutgoing is false`() =
        runTest {
            stubRequestCounts(incomingCount = 0, outgoingCount = 0)
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(false).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.INCOMING.ordinal)
        }

    @Test
    fun `test that getDefaultPagerPosition returns OUTGOING when requests are not loaded and isOutgoing is true`() =
        runTest {
            initUnderTest()

            assertThat(underTest.getDefaultPagerPosition(true).first())
                .isEqualTo(ContactRequestPageAdapter.Tabs.OUTGOING.ordinal)
        }

    @Test
    fun `test that getIncomingRequest emits the incoming requests when they are returned`() =
        runTest {
            val expectedSize = 4
            stubRequestCounts(incomingCount = expectedSize, outgoingCount = 0)

            initUnderTest()
            underTest.getIncomingRequest().test {
                assertThat(awaitItem()).hasSize(expectedSize)
            }
        }

    @Test
    fun `test that getOutgoingRequest emits the outgoing requests when they are returned`() =
        runTest {
            val expectedSize = 4
            stubRequestCounts(incomingCount = 0, outgoingCount = expectedSize)

            initUnderTest()
            underTest.getOutgoingRequest().test {
                assertThat(awaitItem()).hasSize(expectedSize)
            }
        }

    @Test
    fun `test that getIncomingRequest emits nothing when the requests are not loaded`() =
        runTest {
            initUnderTest()

            underTest.getIncomingRequest().test {
                expectNoEvents()
            }
        }

    @Test
    fun `test that getIncomingRequest emits the filtered requests when setQuery is called`() =
        runTest {
            val expectedSize = 4
            val query = stubRequestCounts(
                incomingCount = expectedSize,
                outgoingCount = 0
            ).incomingContactRequests[0].sourceEmail

            initUnderTest()
            underTest.getIncomingRequest().test {
                assertThat(awaitItem()).hasSize(expectedSize)
                underTest.setQuery(query)
                assertThat(awaitItem()).hasSize(1)
            }
        }

    @Test
    fun `test that getOutgoingRequest emits the filtered requests when setQuery is called`() =
        runTest {
            val expectedSize = 4
            val query = stubRequestCounts(
                incomingCount = 0,
                outgoingCount = expectedSize
            ).outgoingContactRequests[0].targetEmail

            initUnderTest()
            underTest.getOutgoingRequest().test {
                assertThat(awaitItem()).hasSize(expectedSize)
                underTest.setQuery(query)
                assertThat(awaitItem()).hasSize(1)
            }
        }

    @Test
    fun `test that getContactRequest returns the request when it is found`() = runTest {
        val expected = stubRequestCounts(
            incomingCount = 1,
            outgoingCount = 0
        ).incomingContactRequests[0].handle

        initUnderTest()

        assertThat(underTest.getContactRequest(expected).first().handle).isEqualTo(expected)
    }

    private fun stubRequestCounts(incomingCount: Int, outgoingCount: Int): ContactRequestLists {
        val requestLists = ContactRequestLists(
            incomingContactRequests = List(incomingCount) { index ->
                mock<ContactRequest> {
                    on { sourceEmail } doReturn "sourceEmail$index"
                    on { targetEmail } doReturn "targetEmail$index"
                    on { isOutgoing } doReturn false
                }
            },
            outgoingContactRequests = List(outgoingCount) { index ->
                mock<ContactRequest> {
                    on { sourceEmail } doReturn "sourceEmail$index"
                    on { targetEmail } doReturn "targetEmail$index"
                    on { isOutgoing } doReturn true
                }
            }
        )
        monitorContactRequestsUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    emit(
                        requestLists
                    )
                    awaitCancellation()
                }
            )
        }

        return requestLists
    }
}
