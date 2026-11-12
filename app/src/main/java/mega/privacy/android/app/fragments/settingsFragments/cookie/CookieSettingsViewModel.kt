package mega.privacy.android.app.fragments.settingsFragments.cookie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import mega.privacy.android.app.fragments.settingsFragments.cookie.model.CookieSettingsUIState
import mega.privacy.android.domain.entity.settings.cookie.CookieType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.setting.GetCookieSettingsUseCase
import mega.privacy.android.domain.usecase.setting.UpdateCookieSettingsUseCase
import mega.privacy.android.domain.usecase.setting.UpdateCrashAndPerformanceReportersUseCase
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class CookieSettingsViewModel @Inject constructor(
    private val getCookieSettingsUseCase: GetCookieSettingsUseCase,
    private val updateCookieSettingsUseCase: UpdateCookieSettingsUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val updateCrashAndPerformanceReportersUseCase: UpdateCrashAndPerformanceReportersUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CookieSettingsUIState())

    /**
     * CookieSettings state
     */
    val uiState = _uiState.asStateFlow()

    private val updateResult = MutableStateFlow<Boolean?>(null)

    @Volatile
    private var savedCookiesSize = CookieSettingsUIState().enabledCookies.size

    init {
        loadCookieSettings()
        checkForInAppAdvertisement()
    }

    fun onUpdateResult(): StateFlow<Boolean?> = updateResult.asStateFlow()

    /**
     * Change cookie state
     *
     * @param cookie Cookie type to change
     * @param enable Flag to enable/disable cookie
     */
    fun changeCookie(cookie: CookieType, enable: Boolean) {
        _uiState.update { state ->
            state.copy(
                enabledCookies = if (enable) {
                    state.enabledCookies + cookie
                } else {
                    state.enabledCookies - cookie
                }
            )
        }
        saveCookieSettings()
    }

    /**
     * Change all cookies state at once
     *
     * @param enable Flag to enable/disable all cookies
     */
    fun toggleCookies(enable: Boolean) {
        if (enable) {
            _uiState.update { it.copy(enabledCookies = CookieType.entries.toSet()) }
        } else {
            resetCookies()
        }
        saveCookieSettings()
    }

    /**
     * Check if showAdsCookiePreference is enabled
     */
    private fun checkForInAppAdvertisement() {
        viewModelScope.launch {
            runCatching {
                val showAdsCookiePreference =
                    getFeatureFlagValueUseCase(ApiFeatures.GoogleAdsFeatureFlag)
                _uiState.update { state ->
                    state.copy(showAdsCookiePreference = showAdsCookiePreference)
                }
            }.onFailure {
                Timber.e("Failed to fetch feature flag with error: ${it.message}")
            }
        }
    }

    /**
     * Add ads check cookie if cookies get changed
     *
     * @return Enabled cookies after the update
     */
    private fun addAdsCheckCookieIfNeeded(): Set<CookieType> =
        _uiState.updateAndGet { state ->
            if (state.showAdsCookiePreference && state.enabledCookies.size != savedCookiesSize) {
                state.copy(enabledCookies = state.enabledCookies + CookieType.ADS_CHECK)
            } else {
                state
            }
        }.enabledCookies

    private var saveCookieJob: Job? = null

    /**
     * Save cookie settings to SDK
     */
    fun saveCookieSettings() {
        saveCookieJob?.cancel()
        saveCookieJob = applicationScope.launch {
            updateResult.value = null
            val enabledCookieSettings = addAdsCheckCookieIfNeeded()
            runCatching {
                updateCookieSettingsUseCase(enabledCookieSettings)
                updateCrashAndPerformanceReportersUseCase(enabledCookieSettings)
                updateResult.value = true
            }.onFailure {
                // A newer change cancels this job and saves the full current settings, so a
                // cancellation is not a failure. Reloading here would overwrite the newer change.
                if (it is CancellationException) throw it
                Timber.e(it)
                updateResult.value = false
                loadCookieSettings()
            }
        }
    }

    /**
     * Retrieve current cookie settings from SDK
     */
    private fun loadCookieSettings() {
        viewModelScope.launch {
            runCatching {
                val settings = getCookieSettingsUseCase()
                if (settings.isNotEmpty()) {
                    savedCookiesSize = settings.size
                    _uiState.update { it.copy(enabledCookies = settings) }
                }
                updateResult.value = true
            }.onFailure {
                Timber.e(it)
                updateResult.value = false
                resetCookies()
            }
        }
    }

    /**
     * Reset cookies to essentials ones
     */
    private fun resetCookies() {
        _uiState.update { it.copy(enabledCookies = setOf(CookieType.ESSENTIAL)) }
    }
}
