package mega.privacy.android.domain.usecase.account

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.featureflag.MiscLoadedState
import mega.privacy.android.domain.repository.AccountRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorAchievementsEnabledUseCaseTest {
    private lateinit var underTest: MonitorAchievementsEnabledUseCase

    private val accountRepository = mock<AccountRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorAchievementsEnabledUseCase(
            accountRepository = accountRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(accountRepository)
    }

    @Test
    fun `test that invoke emits the current value when the misc flags are already loaded`() =
        runTest {
            whenever(accountRepository.monitorMiscState())
                .thenReturn(MutableStateFlow(MiscLoadedState.FlagsReady))
            whenever(accountRepository.isAchievementsEnabled()).thenReturn(true)

            underTest().test {
                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that invoke emits true when achievements are enabled after the misc flags load`() =
        runTest {
            val miscState = MutableStateFlow<MiscLoadedState>(MiscLoadedState.NotLoaded)
            whenever(accountRepository.monitorMiscState()).thenReturn(miscState)
            whenever(accountRepository.isAchievementsEnabled()).thenReturn(false)

            underTest().test {
                assertThat(awaitItem()).isFalse()

                whenever(accountRepository.isAchievementsEnabled()).thenReturn(true)
                miscState.value = MiscLoadedState.FlagsReady

                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that invoke does not emit the same value again when the misc state changes`() =
        runTest {
            val miscState = MutableStateFlow<MiscLoadedState>(MiscLoadedState.NotLoaded)
            whenever(accountRepository.monitorMiscState()).thenReturn(miscState)
            whenever(accountRepository.isAchievementsEnabled()).thenReturn(false)

            underTest().test {
                assertThat(awaitItem()).isFalse()

                miscState.value = MiscLoadedState.MethodCalled
                miscState.value = MiscLoadedState.FlagsReady

                expectNoEvents()
            }
        }
}
