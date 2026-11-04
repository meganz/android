package mega.privacy.android.app.presentation.sessiontransfer

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.sessiontransfer.model.SessionTransferLinkState
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.exception.NullSessionTransferURLException
import mega.privacy.android.domain.usecase.login.GetSessionTransferURLUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SessionTransferTestViewModelTest {

    private lateinit var underTest: SessionTransferTestViewModel

    private val getSessionTransferURLUseCase = mock<GetSessionTransferURLUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = SessionTransferTestViewModel(
            getSessionTransferURLUseCase = getSessionTransferURLUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getSessionTransferURLUseCase)
    }

    @Test
    fun `test that uiState is Idle before a link is requested`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SessionTransferLinkState.Idle)
        }
    }

    @Test
    fun `test that createLink emits the SDK link on the typed host when the input is a web link`() =
        runTest {
            whenever(getSessionTransferURLUseCase("d"))
                .thenReturn("https://mega.app/#sitetransfer!key!session!d")

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(SessionTransferLinkState.Idle)
                underTest.createLink("https://test.developers.mega.co.nz/d")
                assertThat(awaitResult()).isEqualTo(
                    SessionTransferLinkState.Ready(
                        "https://test.developers.mega.co.nz/#sitetransfer!key!session!d"
                    )
                )
            }
        }

    @Test
    fun `test that createLink emits the SDK link unchanged when the input is a path`() = runTest {
        val link = "https://mega.app/#sitetransfer!key!session!mtool"
        whenever(getSessionTransferURLUseCase("mtool")).thenReturn(link)

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SessionTransferLinkState.Idle)
            underTest.createLink("mtool")
            assertThat(awaitResult()).isEqualTo(SessionTransferLinkState.Ready(link))
        }
    }

    @Test
    fun `test that createLink emits Failed when the SDK cannot create the link`() = runTest {
        whenever(getSessionTransferURLUseCase("mtool")).thenThrow(NullSessionTransferURLException())

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SessionTransferLinkState.Idle)
            underTest.createLink("mtool")
            assertThat(awaitResult()).isEqualTo(SessionTransferLinkState.Failed)
        }
    }

    @Test
    fun `test that createLink emits only the latest link when a second request replaces the first`() =
        runTest {
            val firstRequest = CompletableDeferred<String>()
            val latestLink = "https://mega.app/#sitetransfer!key!session!pro"
            whenever(getSessionTransferURLUseCase("mtool")).doSuspendableAnswer {
                firstRequest.await()
            }
            whenever(getSessionTransferURLUseCase("pro")).thenReturn(latestLink)

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(SessionTransferLinkState.Idle)
                underTest.createLink("mtool")
                assertThat(awaitItem()).isEqualTo(SessionTransferLinkState.Loading)
                underTest.createLink("pro")
                firstRequest.complete("https://mega.app/#sitetransfer!key!session!mtool")
                assertThat(awaitResult()).isEqualTo(SessionTransferLinkState.Ready(latestLink))
                expectNoEvents()
            }
        }

    private suspend fun ReceiveTurbine<SessionTransferLinkState>.awaitResult(): SessionTransferLinkState {
        var item = awaitItem()
        while (item is SessionTransferLinkState.Loading) {
            item = awaitItem()
        }
        return item
    }
}
