package mega.privacy.android.data.repository.security

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.repository.security.RestoreOptInRepositoryImpl.Companion.RESTORE_OPT_IN_KEY
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RestoreOptInRepositoryImplTest {
    private lateinit var underTest: RestoreOptInRepositoryImpl

    private val appPreferencesGateway = mock<AppPreferencesGateway>()

    @BeforeAll
    fun setUp() {
        underTest = RestoreOptInRepositoryImpl(
            appPreferencesGateway = appPreferencesGateway,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(appPreferencesGateway)
    }

    @Test
    fun `test that monitorRestoreOptIn reads the key with a default of false`() = runTest {
        whenever(appPreferencesGateway.monitorBoolean(RESTORE_OPT_IN_KEY, false))
            .thenReturn(flowOf(false))

        underTest.monitorRestoreOptIn().test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }

    @Test
    fun `test that monitorRestoreOptIn emits true when the stored value is true`() = runTest {
        whenever(appPreferencesGateway.monitorBoolean(RESTORE_OPT_IN_KEY, false))
            .thenReturn(flowOf(true))

        underTest.monitorRestoreOptIn().test {
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    @ParameterizedTest(name = "enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setRestoreOptIn stores the value under the key`(enabled: Boolean) = runTest {
        underTest.setRestoreOptIn(enabled)

        verify(appPreferencesGateway).putBoolean(RESTORE_OPT_IN_KEY, enabled)
    }
}
