package mega.privacy.android.domain.usecase.chat.message

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.ChatRepository
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetChatMessageUserFullNameUseCaseTest {

    private lateinit var underTest: GetChatMessageUserFullNameUseCase

    private val chatRepository = mock<ChatRepository>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getParticipantFullNameUseCase = mock<GetParticipantFullNameUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetChatMessageUserFullNameUseCase(
            chatRepository = chatRepository,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getParticipantFullNameUseCase = getParticipantFullNameUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(chatRepository, getMyUserHandleUseCase, getParticipantFullNameUseCase)
    }

    @Test
    fun `test that invoke returns my full name when the handle is the current user`() = runTest {
        whenever(getMyUserHandleUseCase()).thenReturn(MY_HANDLE)
        whenever(chatRepository.getMyFullName()).thenReturn("Me Myself")

        assertThat(underTest(MY_HANDLE)).isEqualTo("Me Myself")
        verify(getParticipantFullNameUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke returns the participant full name when the handle is another user`() =
        runTest {
            whenever(getMyUserHandleUseCase()).thenReturn(MY_HANDLE)
            whenever(getParticipantFullNameUseCase(OTHER_HANDLE)).thenReturn("Ann Other")

            assertThat(underTest(OTHER_HANDLE)).isEqualTo("Ann Other")
            verify(chatRepository, never()).getMyFullName()
        }

    @Test
    fun `test that invoke returns null when the participant full name is not known`() = runTest {
        whenever(getMyUserHandleUseCase()).thenReturn(MY_HANDLE)
        whenever(getParticipantFullNameUseCase(OTHER_HANDLE)).thenReturn(null)

        assertThat(underTest(OTHER_HANDLE)).isNull()
    }

    private companion object {
        const val MY_HANDLE = 1L
        const val OTHER_HANDLE = 2L
    }
}
