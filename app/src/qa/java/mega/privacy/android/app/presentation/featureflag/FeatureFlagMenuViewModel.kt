package mega.privacy.android.app.presentation.featureflag


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.domain.usecase.ClearAllFeatureFlagsUseCase
import mega.privacy.android.app.domain.usecase.ClearFeatureFlagUseCase
import mega.privacy.android.app.domain.usecase.GetAllFeatureFlags
import mega.privacy.android.app.domain.usecase.MonitorLocalFeatureFlagNamesUseCase
import mega.privacy.android.app.domain.usecase.SetFeatureFlag
import mega.privacy.android.app.featuretoggle.QAFeatures
import mega.privacy.android.app.presentation.featureflag.model.FeatureFlag
import mega.privacy.android.app.presentation.featureflag.model.FeatureFlagMapper
import mega.privacy.android.domain.entity.Feature
import timber.log.Timber
import javax.inject.Inject

/**
 * View model for feature flag menu
 */
@HiltViewModel
class FeatureFlagMenuViewModel @Inject constructor(
    private val setFeatureFlag: SetFeatureFlag,
    private val getAllFeatureFlags: GetAllFeatureFlags,
    private val featureFlagMapper: FeatureFlagMapper,
    private val clearFeatureFlagUseCase: ClearFeatureFlagUseCase,
    private val monitorLocalFeatureFlagNamesUseCase: MonitorLocalFeatureFlagNamesUseCase,
    private val clearAllFeatureFlagsUseCase: ClearAllFeatureFlagsUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(FeatureFlagState())

    /**
     * UI State for feature flag list
     */
    internal val state: StateFlow<FeatureFlagState> = _state

    init {
        viewModelScope.launch {
            combine(
                getAllFeatureFlags(),
                monitorLocalFeatureFlagNamesUseCase(),
            ) { map: Map<Feature, Boolean>, localNames: Set<String> ->
                map.mapValues { (key, value) ->
                    featureFlagMapper(key, value).copy(isSetLocally = key.name in localNames)
                }
            }.collect { featureFlags ->
                _state.value =
                    FeatureFlagState(
                        featureFlags = featureFlags.values.toList(),
                        filter = _state.value.filter,
                        showDescription = featureFlags[QAFeatures.QATest]?.isEnabled == true
                    )
            }
        }
    }

    /**
     * Removes the local value of a feature flag, so that the remote or default value applies
     * again
     *
     * @param featureName Name of the feature
     */
    fun resetFeature(featureName: String) {
        viewModelScope.launch {
            runCatching { clearFeatureFlagUseCase(featureName) }
                .onFailure { Timber.e(it, "Failed to reset feature flag $featureName") }
        }
    }

    /**
     * Removes the local values of all feature flags, so that the remote or default values apply
     * again
     */
    fun resetAllFeatures() {
        viewModelScope.launch {
            runCatching { clearAllFeatureFlagsUseCase() }
                .onFailure { Timber.e(it, "Failed to reset all feature flags") }
        }
    }


    /**
     * Sets feature flag value
     * @param featureName : Name of the feature
     * @param isEnabled: Boolean value
     */
    fun setFeatureEnabled(featureName: String, isEnabled: Boolean) {
        viewModelScope.launch {
            setFeatureFlag(featureName, isEnabled)
        }
    }

    /**
     * Sets the filter for features flags
     */
    fun onFilterChanged(filter: String) {
        _state.update {
            it.copy(filter = filter)
        }
    }
}

internal data class FeatureFlagState(
    val featureFlags: List<FeatureFlag> = emptyList(),
    val filter: String? = null,
    val showDescription: Boolean = true,
) {
    val hasLocalFeatureFlags = featureFlags.any { it.isSetLocally }

    val filteredFeatureFlags = if (filter.isNullOrBlank()) {
        featureFlags
    } else {
        featureFlags.filter {
            it.featureName.contains(filter, true) || it.description.contains(filter, true)
        }
    }
}