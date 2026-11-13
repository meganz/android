package mega.privacy.android.app.presentation.featureflag.model

/**
 * Feature flag
 *
 * @property featureName
 * @property description
 * @property isEnabled
 * @property isSetLocally True when the feature flag has a local value set in the QA feature
 * flag menu, and not the remote or default value
 */
data class FeatureFlag(
    val featureName: String,
    val description: String,
    val isEnabled: Boolean,
    val isSetLocally: Boolean = false,
)
