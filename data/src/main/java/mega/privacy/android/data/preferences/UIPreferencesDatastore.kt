package mega.privacy.android.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mega.privacy.android.data.extensions.monitor
import mega.privacy.android.data.gateway.preferences.UIPreferencesGateway
import mega.privacy.android.domain.entity.media.MediaTimelineSort
import mega.privacy.android.domain.entity.media.MediaTimelineSortField
import mega.privacy.android.domain.entity.node.SortDirection
import javax.inject.Inject

private const val USER_INTERFACE_PREFERENCES = "USER_INTERFACE_PREFERENCES"
private const val PREFERRED_START_SCREEN = "PREFERRED_START_SCREEN"
private const val HIDE_RECENT_ACTIVITY = "HIDE_RECENT_ACTIVITY"
private const val MEDIA_DISCOVERY_VIEW = "MEDIA_DISCOVERY_VIEW"
private const val SUBFOLDER_MEDIA_DISCOVERY = "SUBFOLDER_MEDIA_DISCOVERY"
private const val SHOW_OFFLINE_WARNING_VIEW = "SHOW_OFFLINE_WARNING_VIEW"
private const val PHOTOS_RECENT_QUERIES = "PHOTOS_RECENT_QUERIES"
private const val VIEW_TYPE = "VIEW_TYPE"
private const val TIMELINE_GRID_SIZE = "TIMELINE_GRID_SIZE"
private const val TIMELINE_SORT_FIELD = "TIMELINE_SORT_FIELD"
private const val TIMELINE_SORT_DIRECTION = "TIMELINE_SORT_DIRECTION"
private const val SORTING_PREFERENCE = "SORTING_PREFERENCE"
private const val VIEW_MODE_PREFERENCE = "VIEW_MODE_PREFERENCE"
private const val ALMOST_FULL_STORAGE_BANNER_CLOSING_TIMESTAMP =
    "ALMOST_FULL_STORAGE_BANNER_CLOSING_TIMESTAMP"
private const val ADS_CLOSING_TIMESTAMP = "ADS_CLOSING_TIMESTAMP"
private const val GEO_TAGGING = "GEO_TAGGING"
private const val NOTIFICATION_SHOWN_TIMESTAMP = "NOTIFICATION_SHOWN_TIMESTAMP"
private const val SERIALISED_START_SCREEN_PREFERENCE_DESTINATION =
    "SERIALISED_START_SCREEN_PREFERENCE_DESTINATION"
private const val LAST_VERSION_NEW_FEATURE_SHOWN = "LAST_VERSION_NEW_FEATURE_SHOWN"
private const val SERIALISED_NAVIGATION_ITEMS_PREFERENCE =
    "SERIALISED_NAVIGATION_ITEMS_PREFERENCE"
private const val CUSTOMISE_NAVIGATION_TOOLTIP_SHOWN = "CUSTOMISE_NAVIGATION_TOOLTIP_SHOWN"
private const val MEETING_PREFERENCES = "meeting_preference"
private const val SHOW_MEETING_PERMISSIONS_EDUCATION = "show_education"

private val Context.uiPreferenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = USER_INTERFACE_PREFERENCES,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    produceMigrations = {
        listOf(
            SharedPreferencesMigration(
                context = it,
                sharedPreferencesName = USER_INTERFACE_PREFERENCES,
                keysToMigrate = setOf(
                    PREFERRED_START_SCREEN,
                    HIDE_RECENT_ACTIVITY,
                )
            ),
            SharedPreferencesMigration(
                context = it,
                sharedPreferencesName = MEETING_PREFERENCES,
                keysToMigrate = setOf(SHOW_MEETING_PERMISSIONS_EDUCATION),
            ),
        )
    })

internal class UIPreferencesDatastore @Inject constructor(
    @ApplicationContext private val context: Context,
) : UIPreferencesGateway {
    private val preferredStartScreenKey = intPreferencesKey(PREFERRED_START_SCREEN)
    private val hideRecentActivityKey = booleanPreferencesKey(HIDE_RECENT_ACTIVITY)
    private val mediaDiscoveryViewKey = intPreferencesKey(MEDIA_DISCOVERY_VIEW)
    private val subFolderMediaDiscoveryKey = booleanPreferencesKey(SUBFOLDER_MEDIA_DISCOVERY)
    private val viewTypeKey = intPreferencesKey(VIEW_TYPE)
    private val timelineGridSizeKey = intPreferencesKey(TIMELINE_GRID_SIZE)
    private val timelineSortFieldKey = stringPreferencesKey(TIMELINE_SORT_FIELD)
    private val timelineSortDirectionKey = stringPreferencesKey(TIMELINE_SORT_DIRECTION)
    private val sortingPreferenceKey = intPreferencesKey(SORTING_PREFERENCE)
    private val viewModePreferenceKey = intPreferencesKey(VIEW_MODE_PREFERENCE)
    private val offlineWarningViewKey = booleanPreferencesKey(SHOW_OFFLINE_WARNING_VIEW)
    private val almostFullStorageBannerClosingTimestampKey =
        longPreferencesKey(ALMOST_FULL_STORAGE_BANNER_CLOSING_TIMESTAMP)
    private val photosRecentQueriesKey = stringPreferencesKey(PHOTOS_RECENT_QUERIES)
    private val notificationShownTimestampKey =
        longPreferencesKey(NOTIFICATION_SHOWN_TIMESTAMP)

    override fun monitorPreferredStartScreen() =
        context.uiPreferenceDataStore.monitor(preferredStartScreenKey)

    override suspend fun setPreferredStartScreen(value: Int) {
        context.uiPreferenceDataStore.edit {
            it[preferredStartScreenKey] = value
        }
    }

    override fun monitorViewType(): Flow<Int?> =
        context.uiPreferenceDataStore.monitor(viewTypeKey)

    override suspend fun setViewType(value: Int) {
        context.uiPreferenceDataStore.edit {
            it[viewTypeKey] = value
        }
    }

    override fun monitorTimelineGridSize(): Flow<Int?> =
        context.uiPreferenceDataStore.monitor(timelineGridSizeKey)

    override suspend fun setTimelineGridSize(value: Int) {
        context.uiPreferenceDataStore.edit {
            it[timelineGridSizeKey] = value
        }
    }

    override fun monitorTimelineSort(): Flow<MediaTimelineSort?> =
        context.uiPreferenceDataStore.data.map { prefs ->
            val field = prefs[timelineSortFieldKey]
                ?.let { runCatching { MediaTimelineSortField.valueOf(it) }.getOrNull() }
            val direction = prefs[timelineSortDirectionKey]
                ?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
            if (field != null && direction != null) MediaTimelineSort(field, direction) else null
        }

    override suspend fun setTimelineSort(sort: MediaTimelineSort) {
        context.uiPreferenceDataStore.edit {
            it[timelineSortFieldKey] = sort.field.name
            it[timelineSortDirectionKey] = sort.direction.name
        }
    }

    override fun monitorSortingPreference(): Flow<Int?> =
        context.uiPreferenceDataStore.monitor(sortingPreferenceKey)

    override suspend fun setSortingPreference(value: Int) {
        context.uiPreferenceDataStore.edit {
            it[sortingPreferenceKey] = value
        }
    }

    override fun monitorViewModePreference(): Flow<Int?> =
        context.uiPreferenceDataStore.monitor(viewModePreferenceKey)

    override suspend fun setViewModePreference(value: Int) {
        context.uiPreferenceDataStore.edit {
            it[viewModePreferenceKey] = value
        }
    }

    override fun monitorHideRecentActivity(): Flow<Boolean?> =
        context.uiPreferenceDataStore.monitor(hideRecentActivityKey)

    override fun monitorMediaDiscoveryView(): Flow<Int?> =
        context.uiPreferenceDataStore.monitor(mediaDiscoveryViewKey)

    override suspend fun setHideRecentActivity(value: Boolean) {
        context.uiPreferenceDataStore.edit {
            it[hideRecentActivityKey] = value
        }
    }

    override suspend fun setMediaDiscoveryView(value: Int) {
        context.uiPreferenceDataStore.edit {
            it[mediaDiscoveryViewKey] = value
        }
    }

    override fun monitorSubfolderMediaDiscoveryEnabled(): Flow<Boolean?> =
        context.uiPreferenceDataStore.monitor(subFolderMediaDiscoveryKey)


    override suspend fun setSubfolderMediaDiscoveryEnabled(enabled: Boolean) {
        context.uiPreferenceDataStore.edit {
            it[subFolderMediaDiscoveryKey] = enabled
        }
    }

    override suspend fun setOfflineWarningMessageVisibility(isVisible: Boolean) {
        context.uiPreferenceDataStore.edit {
            it[offlineWarningViewKey] = isVisible
        }
    }

    override fun monitorOfflineWarningMessageVisibility(): Flow<Boolean?> =
        context.uiPreferenceDataStore.monitor(offlineWarningViewKey)

    override fun monitorAlmostFullStorageBannerClosingTimestamp(): Flow<Long?> =
        context.uiPreferenceDataStore.monitor(almostFullStorageBannerClosingTimestampKey)

    override suspend fun setAlmostFullStorageBannerClosingTimestamp(timestamp: Long) {
        context.uiPreferenceDataStore.edit {
            it[almostFullStorageBannerClosingTimestampKey] = timestamp
        }
    }

    override suspend fun setPhotosRecentQueries(queries: List<String>) {
        context.uiPreferenceDataStore.edit {
            it[photosRecentQueriesKey] = queries.joinToString("[SEP]")
        }
    }

    override fun monitorPhotosRecentQueries(): Flow<List<String>> {
        return context.uiPreferenceDataStore
            .monitor(photosRecentQueriesKey)
            .map { text ->
                if (text.isNullOrBlank()) listOf()
                else text.split("[SEP]")
            }
    }

    override suspend fun setAdsClosingTimestamp(timestamp: Long) {
        context.uiPreferenceDataStore.edit {
            it[longPreferencesKey(ADS_CLOSING_TIMESTAMP)] = timestamp
        }
    }

    override fun monitorAdsClosingTimestamp(): Flow<Long?> {
        return context.uiPreferenceDataStore.monitor(longPreferencesKey(ADS_CLOSING_TIMESTAMP))
    }

    override fun monitorGeoTaggingStatus(): Flow<Boolean?> =
        context.uiPreferenceDataStore.monitor(booleanPreferencesKey(GEO_TAGGING))

    override suspend fun enableGeoTagging(enabled: Boolean) {
        context.uiPreferenceDataStore.edit {
            it[booleanPreferencesKey(GEO_TAGGING)] = enabled
        }
    }

    override suspend fun setNotificationPermissionShownTimestamp(timestamp: Long) {
        context.uiPreferenceDataStore.edit {
            it[longPreferencesKey(NOTIFICATION_SHOWN_TIMESTAMP)] = timestamp
        }
    }

    override fun monitorNotificationPermissionShownTimestamp(): Flow<Long?> =
        context.uiPreferenceDataStore.monitor(longPreferencesKey(NOTIFICATION_SHOWN_TIMESTAMP))

    override suspend fun setSerialisedStartScreenPreferenceDestination(destination: String) {
        context.uiPreferenceDataStore.edit { preferences ->
            preferences[stringPreferencesKey(SERIALISED_START_SCREEN_PREFERENCE_DESTINATION)] =
                destination
        }
    }

    override fun monitorSerialisedStartScreenPreferenceDestination() =
        context.uiPreferenceDataStore.monitor(
            stringPreferencesKey(SERIALISED_START_SCREEN_PREFERENCE_DESTINATION)
        )

    override suspend fun setSerialisedNavigationItemsPreference(preference: String) {
        context.uiPreferenceDataStore.edit {
            it[stringPreferencesKey(SERIALISED_NAVIGATION_ITEMS_PREFERENCE)] = preference
        }
    }

    override fun monitorSerialisedNavigationItemsPreference() =
        context.uiPreferenceDataStore.monitor(
            stringPreferencesKey(SERIALISED_NAVIGATION_ITEMS_PREFERENCE)
        )

    override suspend fun clearSerialisedNavigationItemsPreference() {
        context.uiPreferenceDataStore.edit {
            it.remove(stringPreferencesKey(SERIALISED_NAVIGATION_ITEMS_PREFERENCE))
        }
    }

    override suspend fun setCustomiseNavigationTooltipShown() {
        context.uiPreferenceDataStore.edit {
            it[booleanPreferencesKey(CUSTOMISE_NAVIGATION_TOOLTIP_SHOWN)] = true
        }
    }

    override fun monitorCustomiseNavigationTooltipShown() =
        context.uiPreferenceDataStore.monitor(
            booleanPreferencesKey(CUSTOMISE_NAVIGATION_TOOLTIP_SHOWN)
        )

    override suspend fun setMeetingPermissionsEducationShown() {
        context.uiPreferenceDataStore.edit {
            it[booleanPreferencesKey(SHOW_MEETING_PERMISSIONS_EDUCATION)] = false
        }
    }

    override fun monitorMeetingPermissionsEducationShown() =
        context.uiPreferenceDataStore.monitor(
            booleanPreferencesKey(SHOW_MEETING_PERMISSIONS_EDUCATION)
        ).map { showEducation -> showEducation?.not() }

    override fun monitorLastVersionNewFeatureShownPreference() =
        context.uiPreferenceDataStore.monitor(
            stringPreferencesKey(LAST_VERSION_NEW_FEATURE_SHOWN)
        )

    override suspend fun setLastVersionNewFeatureShownPreference(value: String) {
        context.uiPreferenceDataStore.edit {
            it[stringPreferencesKey(LAST_VERSION_NEW_FEATURE_SHOWN)] = value
        }
    }
}