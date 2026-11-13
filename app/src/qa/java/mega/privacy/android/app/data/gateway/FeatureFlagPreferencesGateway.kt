package mega.privacy.android.app.data.gateway

import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow

/**
 * Gateway for interaction with Preferences
 */
interface FeatureFlagPreferencesGateway {

    /**
     * Sets feature value to true or false
     *
     * @param featureName : name of the feature
     * @param isEnabled: Boolean value
     */
    suspend fun setFeature(featureName: String, isEnabled: Boolean)

    /**
     * Removes the local value of a feature, so that the remote or default value applies again
     *
     * @param featureName : name of the feature
     */
    suspend fun clearFeature(featureName: String)

    /**
     * Removes the local values of all features, so that the remote or default values apply again.
     * The feature flag for the quick settings tile is kept.
     */
    suspend fun clearAllFeatures()

    /**
     * Gets all features
     *
     * @return Flow of Map of feature name & boolean value
     */
    fun getAllFeatures(): Flow<Preferences>

    /**
     * Set feature flag that will be used for quick settings tile
     */
    suspend fun setFeatureFlagForQuickSettingsTile(featureName: String?)

    /**
     * Get feature flag used for quick settings tile
     * @return a [Flow] that emits current feature flag for quick settings tile
     */
    fun getCurrentFeatureFlagForQuickSettingsTile(): Flow<String?>
}