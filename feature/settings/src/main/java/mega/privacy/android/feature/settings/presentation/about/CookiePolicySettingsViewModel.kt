package mega.privacy.android.feature.settings.presentation.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.GetSessionTransferURLUseCase
import mega.privacy.android.feature.settings.presentation.about.model.CookiePolicySettingsUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for the Cookie policy row of the About settings screen.
 *
 * When the ads are enabled, the Cookie Policy web page opens in the session of the user, so that
 * the page can show the cookie settings of the account. Otherwise, or when the session URL is not
 * available, the public Cookie Policy web page opens.
 *
 * @param getFeatureFlagValueUseCase Gets the value of the ads feature flag
 * @param getSessionTransferURLUseCase Gets the URL that opens a web page in the session of the user
 */
@HiltViewModel
class CookiePolicySettingsViewModel @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getSessionTransferURLUseCase: GetSessionTransferURLUseCase,
) : ViewModel() {

    private val openCookiePolicyEventChannel =
        Channel<StateEventWithContent<String>>(Channel.BUFFERED)

    /**
     * UI state of the row.
     */
    val uiState: StateFlow<CookiePolicySettingsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        openCookiePolicyEventChannel.receiveAsFlow()
            .onStart { emit(consumed()) }
            .map { CookiePolicySettingsUiState(openCookiePolicyEvent = it) }
            .asUiStateFlow(viewModelScope, CookiePolicySettingsUiState(consumed()))
    }

    /**
     * Gets the URL of the Cookie Policy web page and triggers the event that opens it.
     */
    fun onClick() {
        viewModelScope.launch {
            openCookiePolicyEventChannel.send(triggered(getCookiePolicyUrl()))
        }
    }

    /**
     * Marks the event that opens the Cookie Policy web page as consumed.
     */
    fun onOpenCookiePolicyEventConsumed() {
        openCookiePolicyEventChannel.trySend(consumed())
    }

    private suspend fun getCookiePolicyUrl() = runCatching {
        if (getFeatureFlagValueUseCase(ApiFeatures.GoogleAdsFeatureFlag)) {
            getSessionTransferURLUseCase(COOKIE_POLICY_SESSION_PATH)
        } else {
            COOKIE_POLICY_URL
        }
    }.onFailure {
        Timber.e(it, "Failed to get the session URL of the Cookie Policy web page")
    }.getOrDefault(COOKIE_POLICY_URL)

    companion object {
        /**
         * Public URL of the Cookie Policy web page.
         */
        const val COOKIE_POLICY_URL = "https://mega.io/cookie"

        private const val COOKIE_POLICY_SESSION_PATH = "cookie"
    }
}
