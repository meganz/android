package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.SystemCallDirection
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import mega.privacy.android.domain.entity.call.SystemCallRegistrationChange
import mega.privacy.android.domain.repository.SystemCallRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncSystemCallRegistrationUseCaseTest {
    private lateinit var underTest: SyncSystemCallRegistrationUseCase

    private val monitorSystemCallRegistrationUseCase = mock<MonitorSystemCallRegistrationUseCase>()
    private val systemCallRepository = mock<SystemCallRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SyncSystemCallRegistrationUseCase(
            monitorSystemCallRegistrationUseCase = monitorSystemCallRegistrationUseCase,
            systemCallRepository = systemCallRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorSystemCallRegistrationUseCase, systemCallRepository)
    }

    @Test
    fun `test that invoke applies each change to the repository in order`() = runTest {
        whenever(monitorSystemCallRegistrationUseCase()).thenReturn(
            flowOf(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, false),
                SystemCallRegistrationChange.Answer(CHAT_ID, isVideo = true),
                SystemCallRegistrationChange.SetInactive(CHAT_ID),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
                SystemCallRegistrationChange.Disconnect(CHAT_ID, SystemCallDisconnectReason.Local),
            )
        )

        underTest()

        inOrder(systemCallRepository) {
            verify(systemCallRepository).register(CHAT_ID, SystemCallDirection.Incoming, false)
            verify(systemCallRepository).answer(CHAT_ID, true)
            verify(systemCallRepository).setInactive(CHAT_ID)
            verify(systemCallRepository).setActive(CHAT_ID)
            verify(systemCallRepository).disconnect(CHAT_ID, SystemCallDisconnectReason.Local)
        }
    }

    @Test
    fun `test that invoke applies the next change when a change fails`() = runTest {
        whenever(monitorSystemCallRegistrationUseCase()).thenReturn(
            flowOf(
                SystemCallRegistrationChange.Answer(CHAT_ID, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            )
        )
        whenever(systemCallRepository.answer(any(), any())).thenThrow(IllegalStateException("failed"))

        underTest()

        verify(systemCallRepository).setActive(CHAT_ID)
    }

    companion object {
        private const val CHAT_ID = 123L
    }
}
