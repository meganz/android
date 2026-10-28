package mega.privacy.android.app.presentation.migrationtool

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.migrationtool.model.MigrationToolUiState
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.exception.NullSessionTransferURLException
import mega.privacy.android.domain.usecase.migrationtool.GetMigrationToolUrlUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class MigrationToolViewModelTest {

    private lateinit var underTest: MigrationToolViewModel

    private val getMigrationToolUrlUseCase = mock<GetMigrationToolUrlUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = MigrationToolViewModel(
            getMigrationToolUrlUseCase = getMigrationToolUrlUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getMigrationToolUrlUseCase)
    }

    @Test
    fun `test that uiState is Ready with the URL when the URL is created`() = runTest {
        val url = "https://mega.nz/#sitetransfer!abc"
        whenever(getMigrationToolUrlUseCase()).thenReturn(url)

        underTest.uiState.test {
            assertThat(awaitResult()).isEqualTo(MigrationToolUiState.Ready(url))
        }
    }

    @Test
    fun `test that uiState is Failed when the URL cannot be created`() = runTest {
        whenever(getMigrationToolUrlUseCase()).thenThrow(NullSessionTransferURLException())

        underTest.uiState.test {
            assertThat(awaitResult()).isEqualTo(MigrationToolUiState.Failed)
        }
    }

    private suspend fun ReceiveTurbine<MigrationToolUiState>.awaitResult(): MigrationToolUiState {
        var item = awaitItem()
        while (item is MigrationToolUiState.Loading) {
            item = awaitItem()
        }
        return item
    }
}
