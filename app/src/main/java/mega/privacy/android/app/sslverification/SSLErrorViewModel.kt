package mega.privacy.android.app.sslverification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import mega.privacy.android.app.sslverification.model.SSLDialogState
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.apiserver.ResetConnectionUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.network.AcknowledgeSecureConnectionFailureUseCase
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import mega.privacy.android.core.coroutine.asUiStateFlow
import timber.log.Timber
import javax.inject.Inject

/**
 * Ssl error view model
 * This VM is responsible for handling the ssl error after it has been emitted, and not for monitoring ssl errors
 *
 * @property getDomainNameUseCase
 * @property resetConnectionUseCase
 * @constructor Create empty S s l error view model
 */
@HiltViewModel
class SSLErrorViewModel @Inject constructor(
    private val getDomainNameUseCase: GetDomainNameUseCase,
    private val resetConnectionUseCase: ResetConnectionUseCase,
    private val monitorSecureConnectionStateUseCase: MonitorSecureConnectionStateUseCase,
    private val acknowledgeSecureConnectionFailureUseCase: AcknowledgeSecureConnectionFailureUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    /**
     * The state is [SSLDialogState.Hidden] unless the secure connection state is
     * [SecureConnectionState.FailedUnacknowledged], so that a dialog that waited in the queue does
     * not show after the user handled the failure in another screen, or after the connection is
     * verified again.
     */
    val state by lazy {
        combine(
            monitorSecureConnectionStateUseCase(),
            flow { emit("https://${getDomainNameUseCase()}/") },
        ) { secureConnectionState, webUrl ->
            if (secureConnectionState == SecureConnectionState.FailedUnacknowledged) {
                SSLDialogState.Ready(webUrl = webUrl)
            } else {
                SSLDialogState.Hidden
            }
        }.catch {
            Timber.e(it, "Error fetching domain name for SSL verification")
        }.asUiStateFlow(viewModelScope, SSLDialogState.Loading)
    }

    /**
     * Retry the SSL verification
     */
    fun onRetry() {
        Timber.d("Retrying SSL verification")
        resetConnection()
    }

    /**
     * Acknowledge the failure when the dialog closes, so that the dialog does not show again
     * for the same failure.
     */
    fun onDialogClosed() {
        applicationScope.launch {
            runCatching { acknowledgeSecureConnectionFailureUseCase() }
                .onFailure { Timber.e(it, "Failed to acknowledge the secure connection failure") }
        }
    }

    private fun resetConnection() {
        applicationScope.launch {
            try {
                resetConnectionUseCase()
                Timber.d("SSL verification reset connection successful")
            } catch (e: Exception) {
                Timber.e(e, "Failed to reset connection for SSL verification")
            }
        }
    }

}
