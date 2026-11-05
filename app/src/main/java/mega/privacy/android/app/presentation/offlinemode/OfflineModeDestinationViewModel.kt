package mega.privacy.android.app.presentation.offlinemode

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.domain.usecase.network.IsOfflineModeEnabledUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Returns whether offline mode is enabled for a destination that starts a legacy activity
 * instead of composing a screen, because the value must be in the intent before the activity is
 * created.
 */
@HiltViewModel
class OfflineModeDestinationViewModel @Inject constructor(
    private val isOfflineModeEnabledUseCase: IsOfflineModeEnabledUseCase,
) : ViewModel() {

    /**
     * Reports whether the app is offline with Offline Mode Phase 1 enabled.
     *
     * @return true while the app is offline and the feature is on, false when it cannot be read
     */
    suspend fun isOfflineMode(): Boolean = runCatching { isOfflineModeEnabledUseCase() }
        .onFailure { Timber.e(it) }
        .getOrDefault(false)
}
