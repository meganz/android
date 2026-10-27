package mega.privacy.android.feature.chat.meeting.create

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.contact.GetMyFullNameUseCase
import mega.privacy.android.feature.chat.meeting.create.model.CreateMeetingUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@ExtendWith(CoroutineMainDispatcherExtension::class)
class CreateMeetingViewModelTest {

    private lateinit var underTest: CreateMeetingViewModel

    private val getMyFullNameUseCase = mock<GetMyFullNameUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = CreateMeetingViewModel(
            getMyFullNameUseCase = getMyFullNameUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getMyFullNameUseCase)
    }

    @Test
    fun `test that initial state is Loading`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(CreateMeetingUiState.Loading)
    }

    @Test
    fun `test that uiState emits Data with the full name when the name loads`() = runTest {
        getMyFullNameUseCase.stub {
            onBlocking { invoke() } doReturn "Jane Doe"
        }

        underTest.uiState.test {
            assertThat(awaitDataState().myFullName).isEqualTo("Jane Doe")
        }
    }

    @Test
    fun `test that uiState emits Data without a full name when the use case returns null`() =
        runTest {
            getMyFullNameUseCase.stub {
                onBlocking { invoke() } doReturn null
            }

            underTest.uiState.test {
                assertThat(awaitDataState().myFullName).isNull()
            }
        }

    @Test
    fun `test that uiState emits Data without a full name when the use case fails`() = runTest {
        getMyFullNameUseCase.stub {
            onBlocking { invoke() } doThrow RuntimeException("Failed")
        }

        underTest.uiState.test {
            assertThat(awaitDataState().myFullName).isNull()
        }
    }

    private suspend fun ReceiveTurbine<CreateMeetingUiState>.awaitDataState(): CreateMeetingUiState.Data {
        var item = awaitItem()
        while (item !is CreateMeetingUiState.Data) {
            item = awaitItem()
        }
        return item
    }
}
