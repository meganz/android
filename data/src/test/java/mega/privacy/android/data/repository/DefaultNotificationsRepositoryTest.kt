package mega.privacy.android.data.repository

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.AppEventGateway
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.NotificationsGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.CallsPreferencesGateway
import mega.privacy.android.data.mapper.EventMapper
import mega.privacy.android.data.mapper.UserAlertMapper
import mega.privacy.android.data.mapper.meeting.IntegerListMapper
import mega.privacy.android.data.mapper.notification.PromoNotificationListMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.data.model.chat.NonContactInfo
import mega.privacy.android.domain.entity.CallsMeetingInvitations
import mega.privacy.android.domain.entity.Contact
import mega.privacy.android.domain.entity.ContactAlert
import mega.privacy.android.domain.entity.NewSharedNodesAlert
import mega.privacy.android.domain.entity.NodesCurrentEvent
import mega.privacy.android.domain.entity.TakeDownAlert
import mega.privacy.android.domain.entity.TakeDownReinstatedAlert
import mega.privacy.android.domain.entity.TransferQuotaStateEvent
import mega.privacy.android.domain.entity.UserAlertDestination
import mega.privacy.android.domain.entity.notifications.PromoNotification
import mega.privacy.android.domain.entity.transfer.TransferQuotaState
import mega.privacy.android.domain.repository.NotificationsRepository
import mega.privacy.android.domain.usecase.meeting.FetchNumberOfScheduledMeetingOccurrencesByChat
import mega.privacy.android.domain.usecase.meeting.GetScheduledMeeting
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaEvent
import nz.mega.sdk.MegaIntegerList
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaNotification
import nz.mega.sdk.MegaNotificationList
import nz.mega.sdk.MegaPushNotificationSettings
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaRequestListenerInterface
import nz.mega.sdk.MegaStringMap
import nz.mega.sdk.MegaUserAlert
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DefaultNotificationsRepositoryTest {
    private lateinit var underTest: NotificationsRepository

    private val megaApiGateway = mock<MegaApiGateway>()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val eventMapper = mock<EventMapper>()
    private val userHandle = 12L
    private val email = "email"

    private val userAlertsMapper: UserAlertMapper = UserAlertMapper()
    private val megaLocalStorageGateway = mock<MegaLocalStorageGateway>()
    private val fetchSchedOccurrencesByChatUseCase =
        mock<FetchNumberOfScheduledMeetingOccurrencesByChat>()
    private val getScheduledMeetingUseCase = mock<GetScheduledMeeting>()
    private val callsPreferencesGateway = mock<CallsPreferencesGateway>()
    private val appEventGateway = mock<AppEventGateway>()
    private val notificationsGateway = mock<NotificationsGateway>()
    private val promoNotificationListMapper = mock<PromoNotificationListMapper>()
    private val integerListMapper = mock<IntegerListMapper>()

    @BeforeAll
    fun setUp() {
        underTest = createRepository()
    }

    private fun createRepository() = DefaultNotificationsRepository(
        megaApiGateway = megaApiGateway,
        megaApiFolderGateway = megaApiFolderGateway,
        userAlertsMapper = userAlertsMapper,
        eventMapper = eventMapper,
        localStorageGateway = megaLocalStorageGateway,
        fetchSchedOccurrencesByChatUseCase = fetchSchedOccurrencesByChatUseCase,
        getScheduledMeetingUseCase = getScheduledMeetingUseCase,
        callsPreferencesGateway = callsPreferencesGateway,
        dispatcher = UnconfinedTestDispatcher(),
        appEventGateway = appEventGateway,
        notificationsGateway = notificationsGateway,
        promoNotificationListMapper = promoNotificationListMapper,
        integerListMapper = integerListMapper,
    )

    @BeforeEach
    fun resetMocks() {
        reset(
            megaApiGateway,
            megaApiFolderGateway,
            eventMapper,
            megaLocalStorageGateway,
            fetchSchedOccurrencesByChatUseCase,
            getScheduledMeetingUseCase,
            callsPreferencesGateway,
            appEventGateway,
            notificationsGateway,
            promoNotificationListMapper,
            integerListMapper
        )

        whenever(callsPreferencesGateway.getCallsMeetingInvitationsPreference())
            .thenReturn(flowOf(CallsMeetingInvitations.Enabled))
        whenever(megaApiGateway.createInstanceMegaPushNotificationSettings())
            .thenReturn(mock())
    }

    @Test
    fun `test that user alert email is fetched locally`() = runTest {
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(
            arrayListOf(
                mock<MegaUserAlert> {
                    on { this.userHandle }.thenReturn(userHandle)
                })
        )
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        val contactInfo = mock<NonContactInfo> { on { email }.thenReturn("Email") }
        whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(contactInfo)

        underTest.monitorUserAlerts().test {
            cancelAndConsumeRemainingEvents()
            verify(megaLocalStorageGateway).getNonContactByHandle(userHandle)
            verify(megaApiGateway, never()).getUserEmail(any(), any())
        }
    }

    @Test
    fun `test that email is fetched if not found locally`() = runTest {
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(
            arrayListOf(mock<MegaUserAlert> {
                on { this.userHandle }.thenReturn(userHandle)
            })
        )
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(null)
        val megaApiJava = mock<MegaApiJava>()
        val request = mock<MegaRequest> { on { email }.thenReturn("Email") }
        val mock = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }
        whenever(megaApiGateway.getUserEmail(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                request,
                mock
            )
        }

        underTest.monitorUserAlerts().test {
            cancelAndConsumeRemainingEvents()
            verify(megaLocalStorageGateway).getNonContactByHandle(userHandle)
            verify(megaApiGateway).getUserEmail(any(), any())
        }
    }

    @Test
    fun `test that fetched email is cached`() = runTest {
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(
            arrayListOf(
                mock<MegaUserAlert> {
                    on { this.userHandle }.thenReturn(userHandle)
                })
        )
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(null)
        val megaApiJava = mock<MegaApiJava>()
        val fetchedEmail = "Email"
        val request = mock<MegaRequest> { on { email }.thenReturn(fetchedEmail) }
        val mock = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }
        whenever(megaApiGateway.getUserEmail(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                request,
                mock
            )
        }

        underTest.monitorUserAlerts().test {
            cancelAndConsumeRemainingEvents()
            verify(megaLocalStorageGateway).setNonContactEmail(userHandle, fetchedEmail)
        }
    }

    @Test
    fun `test that contact is fetched from the api gateway`() = runTest {
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(mock()))
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        val contactInfo = mock<NonContactInfo> { on { email }.thenReturn(email) }
        whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(contactInfo)
        whenever(megaApiGateway.getContact(any())).thenReturn(mock())

        underTest.monitorUserAlerts().test {
            cancelAndConsumeRemainingEvents()
            verify(megaApiGateway).getContact(email)
        }
    }

    @Test
    fun `test that current user alerts are fetched`() = runTest {
        whenever(megaApiGateway.getUserAlerts()).thenReturn(listOf())

        underTest.getUserAlerts()

        verify(megaApiGateway).getUserAlerts()
    }

    @Test
    fun `test that alert email is returned if found on alert`() = runTest {
        val expectedEmail = "expected@email"
        val userAlert = mock<MegaUserAlert> { on { email }.thenReturn(expectedEmail) }
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(userAlert))
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))

        whenever(megaApiGateway.getContact(any())).thenReturn(mock())

        underTest.monitorUserAlerts().test {
            cancelAndConsumeRemainingEvents()
            verify(megaLocalStorageGateway, never()).getNonContactByHandle(any())
            verify(megaApiGateway).getContact(expectedEmail)
        }
    }

    @Test
    fun `test that nickname is returned with user alert`() = runTest {
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(mock()))
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        val contactInfo = mock<NonContactInfo> { on { email }.thenReturn(email) }
        whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(contactInfo)
        whenever(megaApiGateway.getContact(any())).thenReturn(mock())
        val expectedNickname = "A nickname"
        val contactDB = mock<Contact> { on { nickname }.thenReturn(expectedNickname) }
        whenever(megaLocalStorageGateway.getContactByEmail(any())).thenReturn(contactDB)

        underTest.monitorUserAlerts().test {
            val alert = awaitItem().first() as ContactAlert
            assertThat(alert.contact.nickname).isEqualTo(expectedNickname)
            awaitComplete()
        }
    }

    @Test
    fun `test that event is returned if found`() = runTest {
        val expectedEvent = NodesCurrentEvent(
            handle = 1L,
        )
        val megaEvent = mock<MegaEvent> {
            on { type }.thenReturn(MegaEvent.EVENT_NODES_CURRENT)
            on { handle }.thenReturn(expectedEvent.handle)
        }
        val globalUpdate = GlobalUpdate.OnEvent(megaEvent)
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        whenever(eventMapper(megaEvent)).thenReturn(expectedEvent)

        underTest.monitorEvent().test {
            assertThat(awaitItem()).isEqualTo(expectedEvent)
            awaitComplete()
        }
    }

    @Test
    fun `test that multiple events are returned if found`() = runTest {
        val expectedEvent = NodesCurrentEvent(
            handle = 1L,
        )
        val megaEvent = mock<MegaEvent> {
            on { type }.thenReturn(MegaEvent.EVENT_NODES_CURRENT)
            on { handle }.thenReturn(expectedEvent.handle)
        }
        val globalUpdate = GlobalUpdate.OnEvent(megaEvent)
        whenever(megaApiGateway.globalUpdates).thenReturn(
            flowOf(
                globalUpdate,
                globalUpdate,
                globalUpdate
            )
        )
        whenever(eventMapper(megaEvent)).thenReturn(expectedEvent)

        underTest.monitorEvent().test {
            assertThat(awaitItem()).isEqualTo(expectedEvent)
            assertThat(awaitItem()).isEqualTo(expectedEvent)
            assertThat(awaitItem()).isEqualTo(expectedEvent)
            awaitComplete()
        }
    }

    @Test
    fun `test that monitorFolderLinkEvent emits the events of the folder link instance`() =
        runTest {
            val expectedEvent = TransferQuotaStateEvent(
                handle = 1L,
                state = TransferQuotaState.Orange,
            )
            val megaEvent = mock<MegaEvent>()
            whenever(megaApiFolderGateway.events).thenReturn(flowOf(megaEvent))
            whenever(eventMapper(megaEvent)).thenReturn(expectedEvent)

            underTest.monitorFolderLinkEvent().test {
                assertThat(awaitItem()).isEqualTo(expectedEvent)
                awaitComplete()
            }
        }

    @Test
    fun `test that list of enabled notifications will be returned when requested`() = runTest {
        val expectedList = listOf(1, 2, 3)

        val megaIntegerList = mock<MegaIntegerList> {
            on { size() } doReturn 3
            on { get(0) }.thenReturn(1)
            on { get(1) }.thenReturn(2)
            on { get(2) }.thenReturn(3)

        }
        whenever(notificationsGateway.getEnabledNotifications()).thenReturn(megaIntegerList)
        whenever(integerListMapper.invoke(megaIntegerList))
            .thenReturn(expectedList)
        val result = underTest.getEnabledNotifications()

        assertThat(result).isEqualTo(expectedList)
    }

    @Test
    fun `test that list of enabled notifications will be empty when there are no enabled notifications`() =
        runTest {
            val expectedList = emptyList<Int>()

            val megaIntegerList = mock<MegaIntegerList> {
                on { size() } doReturn 0
            }
            whenever(notificationsGateway.getEnabledNotifications()).thenReturn(megaIntegerList)
            whenever(integerListMapper.invoke(megaIntegerList))
                .thenReturn(expectedList)
            val result = underTest.getEnabledNotifications()

            assertThat(result).isEqualTo(expectedList)
        }

    @Test
    fun `test that list of promo notifications is fetched`() = runTest {
        val staticURL = "https://eu.static.mega.co.nz/psa/"
        val testImageName = "vpn"
        val promoNotification = PromoNotification(
            promoID = 1L,
            title = "title",
            description = "description",
            iconURL = "$staticURL$testImageName@2x.png",
            imageURL = "$staticURL$testImageName@2x.png",
            startTimeStamp = 1L,
            endTimeStamp = 2L,
            actionName = "actionName",
            actionURL = "actionURL"
        )
        val callToAction1Mock = mock<MegaStringMap> {
            on { get("text") } doReturn promoNotification.actionName
            on { get("link") } doReturn promoNotification.actionURL
        }
        val callToAction2Mock = mock<MegaStringMap> {
            on { get("text") } doReturn "actionName1"
            on { get("link") } doReturn "actionURL1"
        }
        val megaNotification = mock<MegaNotification> {
            on { id } doReturn 1L
            on { title } doReturn promoNotification.title
            on { description } doReturn promoNotification.description
            on { iconName } doReturn testImageName
            on { imageName } doReturn testImageName
            on { imagePath } doReturn staticURL
            on { start } doReturn 1L
            on { end } doReturn 2L
            on { callToAction1 }.thenReturn(callToAction1Mock)
            on { callToAction2 }.thenReturn(callToAction2Mock)
        }
        val megaNotificationList = mock<MegaNotificationList> {
            on { size() } doReturn 1
            on { get(0) }.thenReturn(megaNotification)
        }
        val megaApiJava = mock<MegaApiJava>()
        val request =
            mock<MegaRequest> { on { megaNotifications }.thenReturn(megaNotificationList) }
        val mock = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }

        whenever(notificationsGateway.getNotifications(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                request,
                mock
            )
        }
        whenever(promoNotificationListMapper.invoke(megaNotificationList))
            .thenReturn(listOf(promoNotification))
        val result = underTest.getPromoNotifications()
        assertThat(result).isEqualTo(listOf(promoNotification))
    }

    @Test
    fun `test that the empty list is returned if getNotifications throws API_ENOENT error`() =
        runTest {
            val megaNotificationList = mock<MegaNotificationList> {
                on { size() } doReturn 0
            }
            val megaApiJava = mock<MegaApiJava>()
            val request =
                mock<MegaRequest> { on { megaNotifications }.thenReturn(megaNotificationList) }
            val mock = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_ENOENT) }

            whenever(notificationsGateway.getNotifications(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    megaApiJava,
                    request,
                    mock
                )
            }
            val result = underTest.getPromoNotifications()
            assertThat(result).isEmpty()
        }

    @Test
    fun `test that the last notification id is returned`() = runTest {
        val expectedId = 123L
        val megaApiJava = mock<MegaApiJava>()
        val request = mock<MegaRequest> { on { number }.thenReturn(expectedId) }
        val mock = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }

        whenever(notificationsGateway.getLastReadNotificationId(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                request,
                mock
            )
        }
        val result = underTest.getLastReadNotificationId()
        assertThat(result).isEqualTo(expectedId)
    }

    @Test
    fun `test that the last notification id is 0 when MegaError is API_ENOENT`() = runTest {
        val expectedId = 0L
        val megaApiJava = mock<MegaApiJava>()
        val request = mock<MegaRequest> { on { number }.thenReturn(expectedId) }
        val mock = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_ENOENT) }

        whenever(notificationsGateway.getLastReadNotificationId(any())).thenAnswer {
            (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                megaApiJava,
                request,
                mock
            )
        }
        val result = underTest.getLastReadNotificationId()
        assertThat(result).isEqualTo(expectedId)
    }

    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    @Nested
    inner class PushNotificationSettings {

        private val settings = mock<MegaPushNotificationSettings>()

        @BeforeEach
        fun setupMocks(): Unit = runBlocking {
            whenever(megaApiGateway.getPushNotificationSettings(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock { on { megaPushNotificationSettings }.thenReturn(settings) },
                    mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                )
            }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(settings)).thenReturn(settings)
        }

        @Test
        fun `test that the constructor does not create push notification settings`() {
            createRepository()

            verify(megaApiGateway, never()).createInstanceMegaPushNotificationSettings()
        }

        @Test
        fun `test that isChatDndEnabled creates push notification settings once when first called`() =
            runTest {
                val chatId = 123L
                val initialSettings = mock<MegaPushNotificationSettings> {
                    on { isChatDndEnabled(chatId) }.thenReturn(true)
                }
                whenever(megaApiGateway.createInstanceMegaPushNotificationSettings())
                    .thenReturn(initialSettings)
                val repository = createRepository()

                repository.isChatDndEnabled(chatId)
                val result = repository.isChatDndEnabled(chatId)

                assertThat(result).isTrue()
                verify(megaApiGateway, times(1)).createInstanceMegaPushNotificationSettings()
            }

        @Test
        fun `test that isChatDndEnabled returns correct value`() = runTest {
            val chatId = 123L
            val enabled = false
            val settings = mock<MegaPushNotificationSettings> {
                on { isChatDndEnabled(chatId) }.thenReturn(enabled)
            }

            whenever(megaApiGateway.getPushNotificationSettings(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock { on { megaPushNotificationSettings }.thenReturn(settings) },
                    mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                )
            }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(settings)).thenReturn(settings)

            underTest.updatePushNotificationSettings()

            val result = underTest.isChatDndEnabled(chatId)

            assertThat(result).isEqualTo(enabled)
        }

        @Test
        fun `test that isChatDoNotDisturbEnabled returns correct value`() = runTest {
            val chatId = 123L
            val enabled = true
            val settings = mock<MegaPushNotificationSettings> {
                on { isChatDndEnabled(chatId) }.thenReturn(enabled)
            }

            whenever(megaApiGateway.getPushNotificationSettings(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock { on { megaPushNotificationSettings }.thenReturn(settings) },
                    mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                )
            }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(settings)).thenReturn(settings)

            underTest.updatePushNotificationSettings()

            val result = underTest.isChatDoNotDisturbEnabled(chatId)

            assertThat(result).isEqualTo(enabled)
        }

        @Test
        fun `test that isChatsDoNotDisturbEnabled returns the global chats do not disturb state`() =
            runTest {
                val settings = mock<MegaPushNotificationSettings> {
                    on { isGlobalChatsDndEnabled }.thenReturn(true)
                }

                whenever(megaApiGateway.getPushNotificationSettings(any())).thenAnswer {
                    (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(settings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }
                whenever(megaApiGateway.copyMegaPushNotificationsSettings(settings))
                    .thenReturn(settings)

                underTest.updatePushNotificationSettings()

                assertThat(underTest.isChatsDoNotDisturbEnabled()).isTrue()
            }

        @Test
        fun `test that getChatDoNotDisturbTime returns correct value`() = runTest {
            val chatId = 123L
            val timestamp = 1234567890L
            val settings = mock<MegaPushNotificationSettings> {
                on { getChatDnd(chatId) }.thenReturn(timestamp)
            }

            whenever(megaApiGateway.getPushNotificationSettings(any())).thenAnswer {
                (it.arguments[0] as MegaRequestListenerInterface).onRequestFinish(
                    mock(),
                    mock { on { megaPushNotificationSettings }.thenReturn(settings) },
                    mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                )
            }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(settings)).thenReturn(settings)

            underTest.updatePushNotificationSettings()

            val result = underTest.getChatDoNotDisturbTime(chatId)

            assertThat(result).isEqualTo(timestamp)
        }

        @Test
        fun `test that setChatEnabled updates settings correctly`() = runTest {
            val chatId = 123L
            val enabled = true
            val expectedSettings = settings.apply {
                enableChat(chatId, enabled)
            }

            whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                .thenAnswer {
                    (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                .thenReturn(expectedSettings)

            underTest.updatePushNotificationSettings()

            underTest.setChatEnabled(chatId, enabled)

            verify(megaApiGateway).setPushNotificationSettings(eq(expectedSettings), any())
        }

        @Test
        fun `test that setChatEnabled broadcasts a PushNotificationSettings event`() = runTest {
            val chatId = 123L
            val enabled = true
            val expectedSettings = settings.apply {
                enableChat(chatId, enabled)
            }

            whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                .thenAnswer {
                    (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }

            underTest.updatePushNotificationSettings()

            underTest.setChatEnabled(chatId, enabled)

            verify(appEventGateway, times(2)).broadcastPushNotificationSettings()
        }

        @Test
        fun `test that setChatDoNotDisturb updates settings correctly`() = runTest {
            val chatId = 123L
            val timestamp = 111111L
            val expectedSettings = settings.apply {
                setChatDnd(chatId, timestamp)
            }

            whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                .thenAnswer {
                    (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                .thenReturn(expectedSettings)

            underTest.updatePushNotificationSettings()

            underTest.setChatDoNotDisturb(chatId, timestamp)

            verify(megaApiGateway).setPushNotificationSettings(eq(expectedSettings), any())
        }

        @Test
        fun `test that setChatDoNotDisturb broadcasts a PushNotificationSettings event`() =
            runTest {
                val chatId = 123L
                val timestamp = 111111L
                val expectedSettings = settings.apply {
                    setChatDnd(chatId, timestamp)
                }

                whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                    .thenAnswer {
                        (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                            mock(),
                            mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                            mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                        )
                    }
                whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                    .thenReturn(expectedSettings)

                underTest.updatePushNotificationSettings()

                underTest.setChatDoNotDisturb(chatId, timestamp)

                verify(appEventGateway, times(2)).broadcastPushNotificationSettings()
            }

        @Test
        fun `test that setChatsEnabled updates settings correctly`() = runTest {
            val enabled = true
            val expectedSettings = settings.apply {
                enableChats(enabled)
            }

            whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                .thenAnswer {
                    (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                .thenReturn(expectedSettings)

            underTest.updatePushNotificationSettings()

            underTest.setChatsEnabled(enabled)

            verify(megaApiGateway).setPushNotificationSettings(eq(expectedSettings), any())
        }

        @Test
        fun `test that setChatsEnabled broadcasts a PushNotificationSettings event`() = runTest {
            val enabled = true
            val expectedSettings = settings.apply {
                enableChats(enabled)
            }

            whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                .thenAnswer {
                    (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                .thenReturn(expectedSettings)

            underTest.updatePushNotificationSettings()

            underTest.setChatsEnabled(enabled)

            verify(appEventGateway, times(2)).broadcastPushNotificationSettings()
        }

        @Test
        fun `test that setChatsDoNotDisturb updates settings correctly`() = runTest {
            val timestamp = 111111L
            val expectedSettings = settings.apply {
                globalChatsDnd = timestamp
            }

            whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                .thenAnswer {
                    (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                        mock(),
                        mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                        mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                    )
                }
            whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                .thenReturn(expectedSettings)

            underTest.updatePushNotificationSettings()

            underTest.setChatsDoNotDisturb(timestamp)

            verify(megaApiGateway).setPushNotificationSettings(eq(expectedSettings), any())
        }

        @Test
        fun `test that setChatsDoNotDisturb broadcasts a PushNotificationSettings event`() =
            runTest {
                val timestamp = 111111L
                val expectedSettings = settings.apply {
                    globalChatsDnd = timestamp
                }

                whenever(megaApiGateway.setPushNotificationSettings(eq(expectedSettings), any()))
                    .thenAnswer {
                        (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                            mock(),
                            mock { on { megaPushNotificationSettings }.thenReturn(expectedSettings) },
                            mock { on { errorCode }.thenReturn(MegaError.API_OK) }
                        )
                    }
                whenever(megaApiGateway.copyMegaPushNotificationsSettings(expectedSettings))
                    .thenReturn(expectedSettings)

                underTest.updatePushNotificationSettings()

                underTest.setChatsDoNotDisturb(timestamp)

                verify(appEventGateway, times(2)).broadcastPushNotificationSettings()
            }

        @Test
        fun `test that updatePushNotificationsSettings will fetch the MegaPushNotificationSettings from the server`() =
            runTest {
                underTest.updatePushNotificationSettings()
                verify(megaApiGateway).getPushNotificationSettings(any())
            }

        @Test
        fun `test that updatePushNotificationSettings broadcasts a PushNotificationSettings event`() =
            runTest {
                underTest.updatePushNotificationSettings()
                verify(appEventGateway).broadcastPushNotificationSettings()
            }
    }

    @Test
    fun `test that takedown alert destination is CloudDrive when root parent matches root node`() =
        runTest {
            val expectedNodeId = 2L
            val rootNodeId = 1L
            val rootNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
            val rootParentNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
            val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(3L) }

            val megaUserAlert = mock<MegaUserAlert> {
                on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN)
                on { id }.thenReturn(1L)
                on { seen }.thenReturn(false)
                on { userHandle }.thenReturn(2L)
                on { getTimestamp(0L) }.thenReturn(3L)
                on { isOwnChange }.thenReturn(false)
                on { nodeHandle }.thenReturn(expectedNodeId)
                on { email }.thenReturn("")
                on { name }.thenReturn("testName")
                on { path }.thenReturn("testPath")
                on { heading }.thenReturn("testHeading")
            }

            val node = mock<MegaNode> {
                on { handle }.thenReturn(expectedNodeId)
                on { isFile }.thenReturn(true)
                on { parentHandle }.thenReturn(rootNodeId)
            }
            val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(megaUserAlert))
            whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
            whenever(megaApiGateway.getMegaNodeByHandle(expectedNodeId)).thenReturn(
                node
            )
            whenever(megaApiGateway.getParentNode(any())).thenReturn(null)
            whenever(megaApiGateway.getMegaNodeByHandle(rootNodeId)).thenReturn(rootParentNode)
            whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
            whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
            whenever(megaApiGateway.getContact(any())).thenReturn(mock())

            underTest.monitorUserAlerts().test {
                val alert = awaitItem().first() as TakeDownAlert
                assertThat(alert.destination).isEqualTo(UserAlertDestination.CloudDrive)
                awaitComplete()
            }
        }

    @Test
    fun `test that takedown alert destination is RubbishBin when root parent matches rubbish node`() =
        runTest {
            val expectedNodeId = 2L
            val rootNodeId = 1L
            val rubbishNodeId = 3L
            val rootNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
            val rootParentNode =
                mock<MegaNode> { on { handle }.thenReturn(rubbishNodeId) }
            val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(rubbishNodeId) }

            val megaUserAlert = mock<MegaUserAlert> {
                on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN)
                on { id }.thenReturn(1L)
                on { seen }.thenReturn(false)
                on { userHandle }.thenReturn(2L)
                on { getTimestamp(0L) }.thenReturn(3L)
                on { isOwnChange }.thenReturn(false)
                on { nodeHandle }.thenReturn(expectedNodeId)
                on { email }.thenReturn("")
                on { name }.thenReturn("testName")
                on { path }.thenReturn("testPath")
                on { heading }.thenReturn("testHeading")
            }

            val node = mock<MegaNode> {
                on { handle }.thenReturn(expectedNodeId)
                on { isFile }.thenReturn(true)
                on { parentHandle }.thenReturn(rootNodeId)
            }
            val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(megaUserAlert))
            whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
            whenever(megaApiGateway.getMegaNodeByHandle(expectedNodeId)).thenReturn(
                node
            )
            whenever(megaApiGateway.getParentNode(any())).thenReturn(null)
            whenever(megaApiGateway.getMegaNodeByHandle(rootNodeId)).thenReturn(rootParentNode)
            whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
            whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
            whenever(megaApiGateway.getContact(any())).thenReturn(mock())

            underTest.monitorUserAlerts().test {
                val alert = awaitItem().first() as TakeDownAlert
                assertThat(alert.destination).isEqualTo(UserAlertDestination.RubbishBin)
                awaitComplete()
            }
        }

    @Test
    fun `test that takedown alert destination is IncomingShares when root parent does not match root or rubbish node`() =
        runTest {
            val expectedNodeId = 2L
            val rootNodeId = 1L
            val rubbishNodeId = 3L
            val otherNodeId = 4L
            val rootNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
            val rootParentNode =
                mock<MegaNode> { on { handle }.thenReturn(otherNodeId) }
            val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(rubbishNodeId) }

            val megaUserAlert = mock<MegaUserAlert> {
                on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN)
                on { id }.thenReturn(1L)
                on { seen }.thenReturn(false)
                on { userHandle }.thenReturn(2L)
                on { getTimestamp(0L) }.thenReturn(3L)
                on { isOwnChange }.thenReturn(false)
                on { nodeHandle }.thenReturn(expectedNodeId)
                on { email }.thenReturn("")
                on { name }.thenReturn("testName")
                on { path }.thenReturn("testPath")
                on { heading }.thenReturn("testHeading")
            }

            val node = mock<MegaNode> {
                on { handle }.thenReturn(expectedNodeId)
                on { isFile }.thenReturn(true)
                on { parentHandle }.thenReturn(rootNodeId)
            }
            val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(megaUserAlert))
            whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
            whenever(megaApiGateway.getMegaNodeByHandle(expectedNodeId)).thenReturn(
                node
            )
            whenever(megaApiGateway.getParentNode(any())).thenReturn(null)
            whenever(megaApiGateway.getMegaNodeByHandle(rootNodeId)).thenReturn(rootParentNode)
            whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
            whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
            whenever(megaApiGateway.getContact(any())).thenReturn(mock())

            underTest.monitorUserAlerts().test {
                val alert = awaitItem().first() as TakeDownAlert
                assertThat(alert.destination).isEqualTo(UserAlertDestination.IncomingShares)
                awaitComplete()
            }
        }

    @Test
    fun `test that takedown reinstated alert destination is CloudDrive when root parent matches root node`() =
        runTest {
            val expectedNodeId = 2L
            val rootNodeId = 1L
            val rootNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
            val rootParentNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
            val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(3L) }

            val megaUserAlert = mock<MegaUserAlert> {
                on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN_REINSTATED)
                on { id }.thenReturn(1L)
                on { seen }.thenReturn(false)
                on { userHandle }.thenReturn(2L)
                on { getTimestamp(0L) }.thenReturn(3L)
                on { isOwnChange }.thenReturn(false)
                on { nodeHandle }.thenReturn(expectedNodeId)
                on { email }.thenReturn("")
                on { name }.thenReturn("testName")
                on { path }.thenReturn("testPath")
                on { heading }.thenReturn("testHeading")
            }

            val node = mock<MegaNode> {
                on { handle }.thenReturn(expectedNodeId)
                on { isFile }.thenReturn(true)
                on { parentHandle }.thenReturn(rootNodeId)
            }
            val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(megaUserAlert))
            whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
            whenever(megaApiGateway.getMegaNodeByHandle(expectedNodeId)).thenReturn(
                node
            )
            whenever(megaApiGateway.getParentNode(any())).thenReturn(null)
            whenever(megaApiGateway.getMegaNodeByHandle(rootNodeId)).thenReturn(rootParentNode)
            whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
            whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
            whenever(megaApiGateway.getContact(any())).thenReturn(mock())

            underTest.monitorUserAlerts().test {
                val alert = awaitItem().first() as TakeDownReinstatedAlert
                assertThat(alert.destination).isEqualTo(UserAlertDestination.CloudDrive)
                awaitComplete()
            }
        }

    @Test
    fun `test that takedown alert destination is null when root node id is null`() = runTest {
        val invalidNodeId = -1L
        val rootNode = mock<MegaNode> { on { handle }.thenReturn(1L) }
        val rootParentNode = mock<MegaNode> { on { handle }.thenReturn(1L) }
        val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(3L) }

        val megaUserAlert = mock<MegaUserAlert> {
            on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN)
            on { id }.thenReturn(1L)
            on { seen }.thenReturn(false)
            on { userHandle }.thenReturn(2L)
            on { getTimestamp(0L) }.thenReturn(3L)
            on { isOwnChange }.thenReturn(false)
            on { nodeHandle }.thenReturn(invalidNodeId)
            on { email }.thenReturn("")
            on { name }.thenReturn("testName")
            on { path }.thenReturn("testPath")
            on { heading }.thenReturn("testHeading")
        }

        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(megaUserAlert))
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        whenever(megaApiGateway.getMegaNodeByHandle(invalidNodeId)).thenReturn(null)
        whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
        whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
        whenever(megaApiGateway.getContact(any())).thenReturn(mock())

        underTest.monitorUserAlerts().test {
            val alert = awaitItem().first() as TakeDownAlert
            assertThat(alert.destination).isNull()
            awaitComplete()
        }
    }

    @Test
    fun `test that takedown alert destination is null when root parent node is null`() = runTest {
        val expectedNodeId = 2L
        val rootNodeId = 1L
        val rootNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
        val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(3L) }

        val megaUserAlert = mock<MegaUserAlert> {
            on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN)
            on { id }.thenReturn(1L)
            on { seen }.thenReturn(false)
            on { userHandle }.thenReturn(2L)
            on { getTimestamp(0L) }.thenReturn(3L)
            on { isOwnChange }.thenReturn(false)
            on { nodeHandle }.thenReturn(expectedNodeId)
            on { email }.thenReturn("")
            on { name }.thenReturn("testName")
            on { path }.thenReturn("testPath")
            on { heading }.thenReturn("testHeading")
        }

        val node = mock<MegaNode> {
            on { handle }.thenReturn(expectedNodeId)
            on { isFile }.thenReturn(true)
            on { parentHandle }.thenReturn(rootNodeId)
        }
        val globalUpdate = GlobalUpdate.OnUserAlertsUpdate(arrayListOf(megaUserAlert))
        whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(globalUpdate))
        whenever(megaApiGateway.getMegaNodeByHandle(expectedNodeId)).thenReturn(
            node
        )
        whenever(megaApiGateway.getParentNode(any())).thenReturn(null)
        whenever(megaApiGateway.getMegaNodeByHandle(rootNodeId)).thenReturn(null)
        whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
        whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
        whenever(megaApiGateway.getContact(any())).thenReturn(mock())

        underTest.monitorUserAlerts().test {
            val alert = awaitItem().first() as TakeDownAlert
            assertThat(alert.destination).isNull()
            awaitComplete()
        }
    }

    @Test
    fun `test that getUserAlerts returns alerts with destination`() = runTest {
        val expectedNodeId = 2L
        val rootNodeId = 1L
        val rootNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
        val rootParentNode = mock<MegaNode> { on { handle }.thenReturn(rootNodeId) }
        val rubbishNode = mock<MegaNode> { on { handle }.thenReturn(3L) }

        val megaUserAlert = mock<MegaUserAlert> {
            on { type }.thenReturn(MegaUserAlert.TYPE_TAKEDOWN)
            on { id }.thenReturn(1L)
            on { seen }.thenReturn(false)
            on { userHandle }.thenReturn(2L)
            on { getTimestamp(0L) }.thenReturn(3L)
            on { isOwnChange }.thenReturn(false)
            on { nodeHandle }.thenReturn(expectedNodeId)
            on { email }.thenReturn("")
            on { name }.thenReturn("testName")
            on { path }.thenReturn("testPath")
            on { heading }.thenReturn("testHeading")
        }

        val node = mock<MegaNode> {
            on { handle }.thenReturn(expectedNodeId)
            on { isFile }.thenReturn(true)
            on { parentHandle }.thenReturn(rootNodeId)
        }
        whenever(megaApiGateway.getUserAlerts()).thenReturn(listOf(megaUserAlert))
        whenever(megaApiGateway.getMegaNodeByHandle(expectedNodeId)).thenReturn(
            node
        )
        whenever(megaApiGateway.getParentNode(any())).thenReturn(null)
        whenever(megaApiGateway.getMegaNodeByHandle(rootNodeId)).thenReturn(rootParentNode)
        whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishNode)
        whenever(megaApiGateway.getRootNode()).thenReturn(rootNode)
        whenever(megaApiGateway.getContact(any())).thenReturn(mock())

        val result = underTest.getUserAlerts()

        assertThat(result).hasSize(1)
        val alert = result.first() as TakeDownAlert
        assertThat(alert.destination).isEqualTo(UserAlertDestination.CloudDrive)
    }

    @Test
    fun `test that getUserAlerts requests the email once when alerts of the same user have no email`() =
        runTest {
            val alerts = List(3) { sharedNodesAlert() }
            whenever(megaApiGateway.getUserAlerts()).thenReturn(alerts)
            whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(null)
            stubGetUserEmailFailure()

            val result = underTest.getUserAlerts()

            assertThat(result.map { (it as NewSharedNodesAlert).contact.email })
                .containsExactly(null, null, null)
            verify(megaApiGateway).getUserEmail(eq(userHandle), any())
        }

    @Test
    fun `test that getUserAlerts requests the email again when the previous call failed`() =
        runTest {
            val alerts = listOf(sharedNodesAlert())
            whenever(megaApiGateway.getUserAlerts()).thenReturn(alerts)
            whenever(megaLocalStorageGateway.getNonContactByHandle(any())).thenReturn(null)
            stubGetUserEmailFailure()

            underTest.getUserAlerts()
            underTest.getUserAlerts()

            verify(megaApiGateway, times(2)).getUserEmail(eq(userHandle), any())
        }

    @Test
    fun `test that getNotSeenUserAlertsCount counts only the not seen alerts`() = runTest {
        val alerts = listOf(
            userAlert(seen = false),
            userAlert(seen = true),
            userAlert(seen = false),
        )
        whenever(megaApiGateway.getUserAlerts()).thenReturn(alerts)

        assertThat(underTest.getNotSeenUserAlertsCount()).isEqualTo(2)
    }

    @Test
    fun `test that getNotSeenUserAlertsCount does not request the email when the user is unknown`() =
        runTest {
            val alerts = List(3) { sharedNodesAlert() }
            whenever(megaApiGateway.getUserAlerts()).thenReturn(alerts)

            assertThat(underTest.getNotSeenUserAlertsCount()).isEqualTo(3)
            verify(megaApiGateway, never()).getUserEmail(any(), any())
        }

    @ParameterizedTest
    @ValueSource(
        ints = [
            MegaUserAlert.TYPE_SCHEDULEDMEETING_NEW,
            MegaUserAlert.TYPE_SCHEDULEDMEETING_UPDATED,
            MegaUserAlert.TYPE_SCHEDULEDMEETING_DELETED,
        ]
    )
    fun `test that getNotSeenUserAlertsCount counts meeting alerts only when meeting invitations are enabled`(
        meetingAlertType: Int,
    ) = runTest {
        val alerts = listOf(
            userAlert(seen = false),
            userAlert(seen = false, type = meetingAlertType),
        )
        whenever(megaApiGateway.getUserAlerts()).thenReturn(alerts)

        assertThat(underTest.getNotSeenUserAlertsCount()).isEqualTo(2)

        whenever(callsPreferencesGateway.getCallsMeetingInvitationsPreference())
            .thenReturn(flowOf(CallsMeetingInvitations.Disabled))

        assertThat(underTest.getNotSeenUserAlertsCount()).isEqualTo(1)
    }

    @Test
    fun `test that monitorNotSeenUserAlertsCount emits the current count on each update`() =
        runTest {
            val notSeen = userAlert(seen = false)
            val seen = userAlert(seen = true)
            whenever(megaApiGateway.getUserAlerts())
                .thenReturn(listOf(notSeen), listOf(notSeen, notSeen, seen), emptyList())
            val update = GlobalUpdate.OnUserAlertsUpdate(arrayListOf())
            whenever(megaApiGateway.globalUpdates).thenReturn(flowOf(update, update, update))

            underTest.monitorNotSeenUserAlertsCount().test {
                assertThat(awaitItem()).isEqualTo(1)
                assertThat(awaitItem()).isEqualTo(2)
                assertThat(awaitItem()).isEqualTo(0)
                awaitComplete()
            }
        }

    private fun userAlert(
        seen: Boolean,
        type: Int = MegaUserAlert.TYPE_PAYMENT_SUCCEEDED,
    ) = mock<MegaUserAlert> {
        on { this.seen }.thenReturn(seen)
        on { this.type }.thenReturn(type)
    }

    private fun sharedNodesAlert() = mock<MegaUserAlert> {
        on { type }.thenReturn(MegaUserAlert.TYPE_NEWSHAREDNODES)
        on { userHandle }.thenReturn(userHandle)
        on { email }.thenReturn(null)
    }

    private suspend fun stubGetUserEmailFailure() {
        val error = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_ENOENT) }
        whenever(megaApiGateway.getUserEmail(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                mock<MegaApiJava>(),
                mock<MegaRequest>(),
                error,
            )
        }
    }
}
