package mega.privacy.android.domain.usecase.texteditor

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.SettingsRepository
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetRichTextEditModePreferenceUseCaseTest {

    private val settingsRepository: SettingsRepository = mock()

    private val underTest = GetRichTextEditModePreferenceUseCase(settingsRepository)

    @Test
    fun `test that invoke returns true when the stored preference is rich text`() = runTest {
        stubPreference(true)

        assertThat(underTest()).isTrue()
    }

    @Test
    fun `test that invoke returns false when the stored preference is plain text`() = runTest {
        stubPreference(false)

        assertThat(underTest()).isFalse()
    }

    private suspend fun stubPreference(stored: Boolean) {
        whenever(
            settingsRepository.monitorBooleanPreference(KEY_RICH_TEXT_EDIT_MODE, true)
        ).thenReturn(flowOf(stored))
    }
}
