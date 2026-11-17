package mega.privacy.android.feature.chat.room.participants

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.entity.user.UserUpdate
import mega.privacy.android.domain.usecase.MonitorContactCacheUpdates
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarColorUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarUseCase
import mega.privacy.android.domain.usecase.chat.LoadUserAttributesUseCase
import mega.privacy.android.domain.usecase.chat.message.GetChatMessageUserFullNameUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserEmail
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.participants.model.ChatRoomParticipant
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatRoomParticipantsViewModelTest {

    private lateinit var underTest: ChatRoomParticipantsViewModel
    private lateinit var viewModelStore: ViewModelStore

    @TempDir
    lateinit var avatarFolder: File

    private val getChatMessageUserFullNameUseCase = mock<GetChatMessageUserFullNameUseCase>()
    private val loadUserAttributesUseCase = mock<LoadUserAttributesUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getCurrentUserEmail = mock<GetCurrentUserEmail>()
    private val getUserAvatarUseCase = mock<GetUserAvatarUseCase>()
    private val getUserAvatarColorUseCase = mock<GetUserAvatarColorUseCase>()
    private val monitorContactCacheUpdates = mock<MonitorContactCacheUpdates>()
    private val userUpdates = MutableSharedFlow<UserUpdate>()

    @BeforeEach
    fun setUp() {
        reset(
            getChatMessageUserFullNameUseCase,
            loadUserAttributesUseCase,
            getMyUserHandleUseCase,
            getCurrentUserEmail,
            getUserAvatarUseCase,
            getUserAvatarColorUseCase,
            monitorContactCacheUpdates,
        )
        whenever(monitorContactCacheUpdates()).thenReturn(userUpdates)
        wheneverBlocking { getMyUserHandleUseCase() } doReturn MY_HANDLE
        wheneverBlocking { getUserAvatarUseCase(any(), any()) } doReturn File(avatarFolder, "none")
        wheneverBlocking { getUserAvatarColorUseCase(any()) } doReturn COLOR
        viewModelStore = ViewModelStore()
        underTest = ChatRoomParticipantsViewModel(
            getChatMessageUserFullNameUseCase = getChatMessageUserFullNameUseCase,
            loadUserAttributesUseCase = loadUserAttributesUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getCurrentUserEmail = getCurrentUserEmail,
            getUserAvatarUseCase = getUserAvatarUseCase,
            getUserAvatarColorUseCase = getUserAvatarColorUseCase,
            monitorContactCacheUpdates = monitorContactCacheUpdates,
            chatId = CHAT_ID,
        ).also { viewModelStore.put("participants", it) }
    }

    @AfterEach
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `test that uiState has no participants when no user was shown`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem().participants).isEmpty()
        }
    }

    @Test
    fun `test that onUserShown loads the name and the avatar of the user`() = runTest {
        val avatarFile = File(avatarFolder, "avatar.jpg").apply { writeText("avatar") }
        wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NAME
        wheneverBlocking { getUserAvatarUseCase(OTHER_HANDLE) } doReturn avatarFile

        underTest.uiState.test {
            awaitItem()
            underTest.onUserShown(OTHER_HANDLE)

            assertThat(awaitItem().participants[OTHER_HANDLE]).isEqualTo(
                ChatRoomParticipant(
                    name = NAME,
                    avatar = ChatSenderAvatar(
                        name = NAME,
                        imageFilePath = avatarFile.absolutePath,
                        color = COLOR,
                    ),
                )
            )
        }
    }

    @Test
    fun `test that onUserShown gives no avatar picture when the avatar file does not exist`() =
        runTest {
            wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NAME

            underTest.uiState.test {
                awaitItem()
                underTest.onUserShown(OTHER_HANDLE)

                val avatar = awaitItem().participants[OTHER_HANDLE]?.avatar
                assertThat(avatar?.imageFilePath).isNull()
                assertThat(avatar?.color).isEqualTo(COLOR)
            }
        }

    @Test
    fun `test that onUserShown loads each user only once`() = runTest {
        wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NAME

        underTest.uiState.test {
            awaitItem()
            underTest.onUserShown(OTHER_HANDLE)
            awaitItem()
            underTest.onUserShown(OTHER_HANDLE)
            expectNoEvents()
        }

        verifyBlocking(getChatMessageUserFullNameUseCase, times(1)) { invoke(OTHER_HANDLE) }
    }

    @Test
    fun `test that onUserShown gives the email of the current user when the own name is not known`() =
        runTest {
            wheneverBlocking { getChatMessageUserFullNameUseCase(MY_HANDLE) } doReturn null
            wheneverBlocking { getCurrentUserEmail(false) } doReturn EMAIL

            underTest.uiState.test {
                awaitItem()
                underTest.onUserShown(MY_HANDLE)

                assertThat(awaitItem().participants[MY_HANDLE]?.name).isEqualTo(EMAIL)
            }
            verifyBlocking(loadUserAttributesUseCase, never()) { invoke(any(), any()) }
        }

    @Test
    fun `test that onUserShown loads the user attributes when the name of another user is not known`() =
        runTest {
            var isLoaded = false
            wheneverBlocking { loadUserAttributesUseCase(CHAT_ID, listOf(OTHER_HANDLE)) } doSuspendableAnswer {
                isLoaded = true
            }
            wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doSuspendableAnswer {
                if (isLoaded) EMAIL else null
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onUserShown(OTHER_HANDLE)

                assertThat(awaitItem().participants[OTHER_HANDLE]?.name).isEqualTo(EMAIL)
            }
        }

    @Test
    fun `test that onUserShown gives no name when the name of the user cannot be found`() =
        runTest {
            wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn " "
            wheneverBlocking { loadUserAttributesUseCase(any(), any()) } doSuspendableAnswer {
                throw RuntimeException()
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onUserShown(OTHER_HANDLE)

                val participant = awaitItem().participants[OTHER_HANDLE]
                assertThat(participant?.name).isNull()
                assertThat(participant?.avatar?.name).isNull()
            }
        }

    @Test
    fun `test that onUserShown gives no name when the name use case fails`() = runTest {
        wheneverBlocking { getChatMessageUserFullNameUseCase(anyOrNull()) } doSuspendableAnswer {
            throw RuntimeException()
        }

        underTest.uiState.test {
            awaitItem()
            underTest.onUserShown(OTHER_HANDLE)

            val participant = awaitItem().participants[OTHER_HANDLE]
            assertThat(participant?.name).isNull()
            assertThat(participant?.avatar?.color).isEqualTo(COLOR)
        }
    }

    @Test
    fun `test that uiState updates a loaded user when the user changes`() = runTest {
        wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NAME

        underTest.uiState.test {
            awaitItem()
            underTest.onUserShown(OTHER_HANDLE)
            awaitItem()

            wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NEW_NAME
            userUpdates.emit(userUpdate(OTHER_HANDLE, UserChanges.Firstname))

            assertThat(awaitItem().participants[OTHER_HANDLE]?.name).isEqualTo(NEW_NAME)
        }
    }

    @Test
    fun `test that uiState updates every loaded user when an alias changes`() = runTest {
        wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NAME

        underTest.uiState.test {
            awaitItem()
            underTest.onUserShown(OTHER_HANDLE)
            awaitItem()

            wheneverBlocking { getChatMessageUserFullNameUseCase(OTHER_HANDLE) } doReturn NEW_NAME
            userUpdates.emit(userUpdate(MY_HANDLE, UserChanges.Alias))

            assertThat(awaitItem().participants[OTHER_HANDLE]?.name).isEqualTo(NEW_NAME)
        }
    }

    @Test
    fun `test that uiState does not load a user that was not shown when the user changes`() =
        runTest {
            underTest.uiState.test {
                awaitItem()
                userUpdates.emit(userUpdate(OTHER_HANDLE, UserChanges.Avatar))
                expectNoEvents()
            }

            verifyBlocking(getChatMessageUserFullNameUseCase, never()) { invoke(any()) }
        }

    private fun userUpdate(userHandle: Long, change: UserChanges) = UserUpdate(
        changes = mapOf(UserId(userHandle) to listOf(change)),
        emailMap = emptyMap(),
    )

    private companion object {
        const val CHAT_ID = 10L
        const val MY_HANDLE = 1L
        const val OTHER_HANDLE = 2L
        const val NAME = "Ann Smith"
        const val NEW_NAME = "Ann Jones"
        const val EMAIL = "ann@example.com"
        const val COLOR = 0xFF00ACC1.toInt()
    }
}
