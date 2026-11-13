package mega.privacy.android.data.gateway.preferences

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.media.MediaTimelineSort

/**
 * UI preferences gateway
 *
 */
interface UIPreferencesGateway {
    /**
     * Monitor preferred start screen
     *
     * @return preferred start screen
     */
    fun monitorPreferredStartScreen(): Flow<Int?>

    /**
     * Set preferred start screen
     *
     * @param value
     */
    suspend fun setPreferredStartScreen(value: Int)

    /**
     * Monitor the View type
     *
     * @return a [Flow] to observe the View type
     */
    fun monitorViewType(): Flow<Int?>

    /**
     * Set the new View type
     *
     * @param value An [Integer] representing a new View type
     */
    suspend fun setViewType(value: Int)

    /**
     * Monitor hide recent activity
     *
     * @return true if recent activity should be hidden, else false
     */
    fun monitorHideRecentActivity(): Flow<Boolean?>

    /**
     * Monitor media discovery view
     *
     * @return media discovery state
     */
    fun monitorMediaDiscoveryView(): Flow<Int?>

    /**
     * Set hide recent activity
     *
     * @param value
     */
    suspend fun setHideRecentActivity(value: Boolean)

    /**
     * Set media discovery view
     *
     * @param value
     */
    suspend fun setMediaDiscoveryView(value: Int)

    /**
     * Monitor the timeline grid size preference
     *
     * @return a [Flow] to observe the timeline grid size preference
     */
    fun monitorTimelineGridSize(): Flow<Int?>

    /**
     * Set the timeline grid size preference
     *
     * @param value An [Int] representing the new timeline grid size preference
     */
    suspend fun setTimelineGridSize(value: Int)

    /**
     * Monitor the timeline sort preference
     *
     * @return a [Flow] to observe the timeline sort preference, or `null` when none is stored
     */
    fun monitorTimelineSort(): Flow<MediaTimelineSort?>

    /**
     * Set the timeline sort preference
     *
     * @param sort the new timeline sort preference
     */
    suspend fun setTimelineSort(sort: MediaTimelineSort)

    /**
     * Monitor subfolder media discovery setting
     *
     * @return subfolder media discovery option enabled status as a flow
     */
    fun monitorSubfolderMediaDiscoveryEnabled(): Flow<Boolean?>

    /**
     * set subfolder media discovery  enabled
     *
     * @param enabled
     */
    suspend fun setSubfolderMediaDiscoveryEnabled(enabled: Boolean)

    /**
     * Monitor the sorting order preference
     *
     * @return a [Flow] to observe the sorting order preference
     */
    fun monitorSortingPreference(): Flow<Int?>

    /**
     * Set the sorting order preference
     *
     * @param value An [Int] representing the new sorting order preference
     */
    suspend fun setSortingPreference(value: Int)

    /**
     * Monitor the view mode preference
     *
     * @return a [Flow] to observe the view mode preference
     */
    fun monitorViewModePreference(): Flow<Int?>

    /**
     * Set the view mode preference
     *
     * @param value An [Int] representing the new view mode preference
     */
    suspend fun setViewModePreference(value: Int)


    /**
     * Set offline warning message visibility
     * @param isVisible the visibility of the view to set
     */
    suspend fun setOfflineWarningMessageVisibility(isVisible: Boolean)

    /**
     * Monitor the offline warning message visibility
     *
     * @return the view visibility state
     */
    fun monitorOfflineWarningMessageVisibility(): Flow<Boolean?>

    /**
     * Set almost full storage quota banner timestamp
     *
     * @param timestamp
     */
    suspend fun setAlmostFullStorageBannerClosingTimestamp(timestamp: Long)

    /**
     * Monitor almost full storage quota banner timestamp
     *
     * @return almost full storage quota banner timestamp
     */
    fun monitorAlmostFullStorageBannerClosingTimestamp(): Flow<Long?>

    /**
     * Monitor search photos recent queries
     *
     * @return the recent queries
     */
    fun monitorPhotosRecentQueries(): Flow<List<String>>

    /**
     * Save recent queries
     */
    suspend fun setPhotosRecentQueries(queries: List<String>)

    /**
     * Monitor ads closing timestamp
     */
    fun monitorAdsClosingTimestamp(): Flow<Long?>

    /**
     * Set ads closing timestamp
     */
    suspend fun setAdsClosingTimestamp(timestamp: Long)

    /**
     * Monitor geo tagging status
     */
    fun monitorGeoTaggingStatus(): Flow<Boolean?>

    /**
     * Enable geo tagging
     *
     * @param enabled
     */
    suspend fun enableGeoTagging(enabled: Boolean)

    /**
     * Set notification permission shown timestamp
     *
     * @param timestamp the timestamp to set
     */
    suspend fun setNotificationPermissionShownTimestamp(timestamp: Long)

    /**
     * Monitor notification permission shown timestamp
     *
     * @return notification permission shown timestamp
     */
    fun monitorNotificationPermissionShownTimestamp(): Flow<Long?>


    /**
     * Set serialised start screen preference destination
     *
     * @param destination serialised string representing the start screen preference destination
     */
    suspend fun setSerialisedStartScreenPreferenceDestination(destination: String)

    /**
     * Monitor serialised start screen preference destination
     *
     * @return serialised string representing the start screen preference destination
     */
    fun monitorSerialisedStartScreenPreferenceDestination(): Flow<String?>

    /**
     * Set serialised navigation items preference
     *
     * @param preference serialised string representing the navigation items preference
     */
    suspend fun setSerialisedNavigationItemsPreference(preference: String)

    /**
     * Monitor serialised navigation items preference
     *
     * @return serialised string representing the navigation items preference
     */
    fun monitorSerialisedNavigationItemsPreference(): Flow<String?>

    /**
     * Clear serialised navigation items preference
     */
    suspend fun clearSerialisedNavigationItemsPreference()

    /**
     * Set the customise navigation tooltip as shown
     */
    suspend fun setCustomiseNavigationTooltipShown()

    /**
     * Monitor whether the customise navigation tooltip has been shown
     *
     * @return true if the tooltip has been shown, null if not set
     */
    fun monitorCustomiseNavigationTooltipShown(): Flow<Boolean?>

    /**
     * Monitor the last version that a new feature was shown
     *
     * @return ve
     */
    fun monitorLastVersionNewFeatureShownPreference(): Flow<String?>

    /**
     * Set the last version that a new feature was shown
     *
     * @param value
     */
    suspend fun setLastVersionNewFeatureShownPreference(value: String)

    /**
     * Set the meeting permissions education dialog as shown
     */
    suspend fun setMeetingPermissionsEducationShown()

    /**
     * Monitor whether the meeting permissions education dialog has been shown
     *
     * @return true if the dialog has been shown, null if not set
     */
    fun monitorMeetingPermissionsEducationShown(): Flow<Boolean?>
}
