package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.SettingsRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetSystemCallIntegrationSettingUseCaseTest {
    private lateinit var underTest: SetSystemCallIntegrationSettingUseCase

    private val settingsRepository = mock<SettingsRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SetSystemCallIntegrationSettingUseCase(
            settingsRepository = settingsRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(settingsRepository)
    }

    @ParameterizedTest(name = "enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke passes the value to the repository`(enabled: Boolean) = runTest {
        underTest(enabled)

        verify(settingsRepository).setSystemCallIntegrationSetting(enabled)
    }
}
