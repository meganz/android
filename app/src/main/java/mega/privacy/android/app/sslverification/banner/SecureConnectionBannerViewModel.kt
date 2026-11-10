package mega.privacy.android.app.sslverification.banner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import mega.privacy.android.app.sslverification.banner.model.SecureConnectionBannerUiState
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.usecase.apiserver.ResetConnectionUseCase
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for the secure connection banner in the app shell.
 *
 * The banner is visible after the user acknowledged a secure connection failure, while the API
 * connection still cannot be verified. Before the acknowledgement the SSL error dialog shows
 * instead. Retry reconnects the APIs and keeps public-key pinning on.
 */
@HiltViewModel
class SecureConnectionBannerViewModel @Inject constructor(
    private val monitorSecureConnectionStateUseCase: MonitorSecureConnectionStateUseCase,
    private val resetConnectionUseCase: ResetConnectionUseCase,
) : ViewModel() {

    private val resetMutex = Mutex()

    /**
     * UI state of the banner.
     */
    val uiState: StateFlow<SecureConnectionBannerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorSecureConnectionStateUseCase()
            .map { state ->
                if (state == SecureConnectionState.FailedAcknowledged) {
                    SecureConnectionBannerUiState.Visible
                } else {
                    SecureConnectionBannerUiState.Hidden
                }
            }
            .catch { Timber.e(it, "Failed to monitor the secure connection state") }
            .asUiStateFlow(viewModelScope, SecureConnectionBannerUiState.Hidden)
    }

    /**
     * Reconnects the APIs. A tap while a reconnect is running is ignored, so that the
     * connection is not reset twice at the same time.
     */
    fun onRetry() {
        viewModelScope.launch {
            if (!resetMutex.tryLock()) return@launch
            try {
                runCatching { resetConnectionUseCase() }
                    .onFailure { Timber.e(it, "Failed to reset the connection from the banner") }
            } finally {
                resetMutex.unlock()
            }
        }
    }
}
