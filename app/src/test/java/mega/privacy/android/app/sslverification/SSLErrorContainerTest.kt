package mega.privacy.android.app.sslverification

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.usecase.apiserver.ResetConnectionUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.network.AcknowledgeSecureConnectionFailureUseCase
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking
import mega.privacy.android.shared.resources.R as sharedR

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SSLErrorContainerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val acknowledgeSecureConnectionFailureUseCase =
        mock<AcknowledgeSecureConnectionFailureUseCase>()

    @Test
    fun `test that the dialog is displayed when the failure is unacknowledged`() {
        setContainer(SecureConnectionState.FailedUnacknowledged)

        composeRule.onNodeWithText(sharedR.string.ssl_error_dialog_secure_connection_failed_title)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the dialog is not displayed when the failure is acknowledged`() {
        setContainer(SecureConnectionState.FailedAcknowledged)

        composeRule.onNodeWithText(sharedR.string.ssl_error_dialog_secure_connection_failed_title)
            .assertDoesNotExist()
    }

    @Test
    fun `test that cancel acknowledges the failure`() {
        setContainer(SecureConnectionState.FailedUnacknowledged)

        composeRule.onNodeWithText(sharedR.string.general_dialog_cancel_button).performClick()

        verifyBlocking(acknowledgeSecureConnectionFailureUseCase) { invoke() }
    }

    private fun setContainer(secureConnectionState: SecureConnectionState) {
        val viewModel = SSLErrorViewModel(
            getDomainNameUseCase = mock<GetDomainNameUseCase> {
                on { invoke() } doReturn "example.com"
            },
            resetConnectionUseCase = mock<ResetConnectionUseCase>(),
            monitorSecureConnectionStateUseCase = mock<MonitorSecureConnectionStateUseCase> {
                on { invoke() } doReturn MutableStateFlow(secureConnectionState)
            },
            acknowledgeSecureConnectionFailureUseCase = acknowledgeSecureConnectionFailureUseCase,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
        composeRule.setContent {
            AndroidThemeForPreviews {
                SSLErrorContainer(viewModel = viewModel) {}
            }
        }
    }
}
