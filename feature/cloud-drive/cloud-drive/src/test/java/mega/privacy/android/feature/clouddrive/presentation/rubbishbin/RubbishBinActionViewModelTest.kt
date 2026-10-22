package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.node.CleanRubbishBinUseCase
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.wheneverBlocking

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RubbishBinActionViewModelTest {

    private val cleanRubbishBinUseCase = mock<CleanRubbishBinUseCase>()

    private lateinit var underTest: RubbishBinActionViewModel

    @BeforeEach
    fun setUp() {
        reset(cleanRubbishBinUseCase)
        underTest = RubbishBinActionViewModel(cleanRubbishBinUseCase)
    }

    @Test
    fun `test that clearRubbishBin shows the success message when the bin is emptied`() = runTest {
        underTest.clearRubbishBin()

        verify(cleanRubbishBinUseCase).invoke()
        val event = underTest.uiState.value.messageEvent as StateEventWithContentTriggered
        assertThat(event.content)
            .isEqualTo(LocalizedText.StringRes(sharedR.string.empty_rubbish_bin_success_message))
    }

    @Test
    fun `test that clearRubbishBin shows the error message when emptying fails`() = runTest {
        wheneverBlocking { cleanRubbishBinUseCase() }.thenThrow(IllegalStateException("failed"))

        underTest.clearRubbishBin()

        val event = underTest.uiState.value.messageEvent as StateEventWithContentTriggered
        assertThat(event.content)
            .isEqualTo(LocalizedText.StringRes(sharedR.string.empty_rubbish_bin_error_message))
    }

    @Test
    fun `test that onMessageShown consumes the message`() = runTest {
        underTest.clearRubbishBin()

        underTest.onMessageShown()

        assertThat(underTest.uiState.value.messageEvent).isEqualTo(consumed())
    }
}
