package mega.privacy.android.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.preferences.BackgroundWorkRunTimingPreferenceGateway
import mega.privacy.android.data.qualifier.BackgroundWorkRunTimingPreference
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkNetworkConstraint
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunConditions
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunStart
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunTiming
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal const val backgroundWorkRunTimingPreferenceFileName =
    "BACKGROUND_WORK_RUN_TIMING_PREFERENCES"

internal class BackgroundWorkRunTimingPreferenceDataStore @Inject constructor(
    @BackgroundWorkRunTimingPreference private val dataStore: DataStore<Preferences>,
    private val deviceGateway: DeviceGateway,
) : BackgroundWorkRunTimingPreferenceGateway {

    override suspend fun recordScheduled(
        kind: BackgroundWorkKind,
        firstRunDelay: Duration,
        interval: Duration,
    ) {
        val now = deviceGateway.now
        updateRunTiming(kind) {
            (it ?: emptyRunTiming).copy(
                isScheduled = true,
                lastScheduledAt = now,
                firstRunDelay = firstRunDelay,
                interval = interval,
            )
        }
    }

    override suspend fun recordCancelled(kind: BackgroundWorkKind) {
        updateRunTiming(kind) { it?.copy(isScheduled = false) }
    }

    override suspend fun recordRunStart(
        kind: BackgroundWorkKind,
        start: BackgroundWorkRunStart,
    ): BackgroundWorkRunTiming? = updateRunTiming(kind) {
        it?.copy(
            isScheduled = true,
            lastStartedAt = start.startedAt,
            lastStartedElapsedRealtime = start.startedElapsedRealtime,
            bootCount = start.bootCount,
            appVersionCode = start.appVersionCode,
        )
    }

    override suspend fun recordRunEnd(
        kind: BackgroundWorkKind,
        finishedAt: Long,
        finishedElapsedRealtime: Long,
    ) {
        updateRunTiming(kind) {
            it?.copy(
                lastFinishedAt = finishedAt,
                lastFinishedElapsedRealtime = finishedElapsedRealtime,
            )
        }
    }

    override suspend fun clearRunTiming(kind: BackgroundWorkKind) {
        dataStore.edit { it.removeRunTiming(kind.keys) }
    }

    override suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    override suspend fun incrementLongLateCount(now: Long, window: Duration): Int =
        dataStore.edit { preferences ->
            val windowStartedAt = preferences.windowStartedAt(now, window)
            if (windowStartedAt == null) {
                preferences[LONG_LATE_COUNT_KEY] = 1
                preferences[LONG_LATE_WINDOW_STARTED_AT_KEY] = now
            } else {
                preferences[LONG_LATE_COUNT_KEY] = (preferences[LONG_LATE_COUNT_KEY] ?: 0) + 1
                preferences[LONG_LATE_WINDOW_STARTED_AT_KEY] = windowStartedAt
            }
        }[LONG_LATE_COUNT_KEY] ?: 0

    override suspend fun getLongLateCount(now: Long, window: Duration): Int {
        val current = dataStore.data.first()
        val isWindowStartInFuture = (current[LONG_LATE_WINDOW_STARTED_AT_KEY] ?: now) > now
        // The clamped start must be saved, because a read that only clamps it keeps the window
        // open until the clock reaches the stored start again.
        val preferences = if (isWindowStartInFuture) {
            dataStore.edit { preferences ->
                val storedStart = preferences[LONG_LATE_WINDOW_STARTED_AT_KEY]
                if (storedStart != null && storedStart > now) {
                    preferences[LONG_LATE_WINDOW_STARTED_AT_KEY] = now
                }
            }
        } else {
            current
        }
        return if (preferences.windowStartedAt(now, window) == null) {
            0
        } else {
            preferences[LONG_LATE_COUNT_KEY] ?: 0
        }
    }

    override fun monitorPromptDismissedAt(): Flow<Long?> =
        dataStore.data.map { it[PROMPT_DISMISSED_AT_KEY] }

    override suspend fun setPromptDismissedAt(timestamp: Long) {
        dataStore.edit { it[PROMPT_DISMISSED_AT_KEY] = timestamp }
    }

    override suspend fun addPendingLatenessEvent(event: BackgroundWorkLatenessEvent, limit: Int) {
        dataStore.edit { preferences ->
            val events = preferences.readPendingLatenessEvents() + event.toStored()
            preferences[PENDING_LATENESS_EVENTS_KEY] = json.encodeToString(events.takeLast(limit))
        }
    }

    override suspend fun takePendingLatenessEvents(): List<BackgroundWorkLatenessEvent> {
        var events = emptyList<StoredLatenessEvent>()
        dataStore.edit { preferences ->
            events = preferences.readPendingLatenessEvents()
            preferences.remove(PENDING_LATENESS_EVENTS_KEY)
        }
        return events.map { it.toEvent() }
    }

    override fun monitorPendingLatenessEvents(): Flow<List<BackgroundWorkLatenessEvent>> =
        dataStore.data.map { preferences ->
            preferences.readPendingLatenessEvents().map { it.toEvent() }
        }.distinctUntilChanged()

    /**
     * Applies [transform] to the record of [kind] in one edit and returns the record from before.
     * A null result removes the record.
     */
    private suspend fun updateRunTiming(
        kind: BackgroundWorkKind,
        transform: (BackgroundWorkRunTiming?) -> BackgroundWorkRunTiming?,
    ): BackgroundWorkRunTiming? {
        var previous: BackgroundWorkRunTiming? = null
        dataStore.edit { preferences ->
            val keys = kind.keys
            val current = preferences.readRunTiming(keys)
            previous = current
            val updated = transform(current)
            if (updated == null) {
                preferences.removeRunTiming(keys)
            } else {
                preferences.writeRunTiming(keys, updated)
            }
        }
        return previous
    }

    /**
     * Returns the start of the current window, or null if there is none or it has ended.
     * A start later than [now] is moved to [now], because otherwise a clock that was set back
     * keeps the window open until the clock reaches the stored start again.
     */
    private fun Preferences.windowStartedAt(now: Long, window: Duration): Long? =
        this[LONG_LATE_WINDOW_STARTED_AT_KEY]
            ?.coerceAtMost(now)
            ?.takeIf { now - it < window.inWholeMilliseconds }

    private fun Preferences.readRunTiming(keys: RunTimingKeys): BackgroundWorkRunTiming? {
        val isScheduled = this[keys.isScheduled] ?: return null
        return BackgroundWorkRunTiming(
            isScheduled = isScheduled,
            lastScheduledAt = this[keys.lastScheduledAt],
            firstRunDelay = (this[keys.firstRunDelay] ?: 0L).milliseconds,
            interval = (this[keys.interval] ?: 0L).milliseconds,
            lastStartedAt = this[keys.lastStartedAt],
            lastStartedElapsedRealtime = this[keys.lastStartedElapsedRealtime],
            bootCount = this[keys.bootCount],
            appVersionCode = this[keys.appVersionCode],
            lastFinishedAt = this[keys.lastFinishedAt],
            lastFinishedElapsedRealtime = this[keys.lastFinishedElapsedRealtime],
        )
    }

    private fun MutablePreferences.writeRunTiming(
        keys: RunTimingKeys,
        runTiming: BackgroundWorkRunTiming,
    ) {
        this[keys.isScheduled] = runTiming.isScheduled
        setOrRemove(keys.lastScheduledAt, runTiming.lastScheduledAt)
        this[keys.firstRunDelay] = runTiming.firstRunDelay.inWholeMilliseconds
        this[keys.interval] = runTiming.interval.inWholeMilliseconds
        setOrRemove(keys.lastStartedAt, runTiming.lastStartedAt)
        setOrRemove(keys.lastStartedElapsedRealtime, runTiming.lastStartedElapsedRealtime)
        setOrRemove(keys.bootCount, runTiming.bootCount)
        setOrRemove(keys.appVersionCode, runTiming.appVersionCode)
        setOrRemove(keys.lastFinishedAt, runTiming.lastFinishedAt)
        setOrRemove(keys.lastFinishedElapsedRealtime, runTiming.lastFinishedElapsedRealtime)
    }

    private fun MutablePreferences.removeRunTiming(keys: RunTimingKeys) {
        keys.all.forEach { remove(it) }
    }

    private fun <T> MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    /**
     * Unreadable events are dropped, because a value written by another app version must not
     * block the events that follow it.
     */
    private fun Preferences.readPendingLatenessEvents(): List<StoredLatenessEvent> =
        this[PENDING_LATENESS_EVENTS_KEY]?.let {
            runCatching { json.decodeFromString<List<StoredLatenessEvent>>(it) }.getOrNull()
        }.orEmpty()

    private fun BackgroundWorkLatenessEvent.toStored() = StoredLatenessEvent(
        kind = kind,
        latenessMillis = lateness?.inWholeMilliseconds,
        isCounted = isCounted,
        longLateCount = longLateCount,
        isIgnoringBatteryOptimizations = conditions.executionState.isIgnoringBatteryOptimizations,
        isBackgroundRestricted = conditions.executionState.isBackgroundRestricted,
        standbyBucket = conditions.executionState.standbyBucket,
        isPowerSaveMode = conditions.executionState.isPowerSaveMode,
        isDeviceIdleMode = conditions.executionState.isDeviceIdleMode,
        isCharging = conditions.isCharging,
        lastExit = conditions.lastExit,
        isColdStart = conditions.isColdStart,
        sdk = conditions.sdk,
        networkConstraint = conditions.networkConstraint,
        isReboot = isReboot,
        isAppUpdate = isAppUpdate,
        isRetry = isRetry,
        isPreviousRunUnfinished = isPreviousRunUnfinished,
    )

    private fun StoredLatenessEvent.toEvent() = BackgroundWorkLatenessEvent(
        kind = kind,
        lateness = latenessMillis?.milliseconds,
        isCounted = isCounted,
        longLateCount = longLateCount,
        conditions = BackgroundWorkRunConditions(
            executionState = BackgroundExecutionState(
                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                isBackgroundRestricted = isBackgroundRestricted,
                standbyBucket = standbyBucket,
                isPowerSaveMode = isPowerSaveMode,
                isDeviceIdleMode = isDeviceIdleMode,
            ),
            isCharging = isCharging,
            lastExit = lastExit,
            isColdStart = isColdStart,
            sdk = sdk,
            networkConstraint = networkConstraint,
        ),
        isReboot = isReboot,
        isAppUpdate = isAppUpdate,
        isRetry = isRetry,
        isPreviousRunUnfinished = isPreviousRunUnfinished,
    )

    /**
     * A flat copy of [BackgroundWorkLatenessEvent], so that the stored JSON does not depend on
     * the shape of the domain entities.
     */
    @Serializable
    private data class StoredLatenessEvent(
        val kind: BackgroundWorkKind,
        val latenessMillis: Long?,
        val isCounted: Boolean,
        val longLateCount: Int,
        val isIgnoringBatteryOptimizations: Boolean,
        val isBackgroundRestricted: Boolean,
        val standbyBucket: AppStandbyBucket,
        val isPowerSaveMode: Boolean,
        val isDeviceIdleMode: Boolean,
        val isCharging: Boolean,
        val lastExit: ProcessExitReason,
        val isColdStart: Boolean,
        val sdk: Int,
        val networkConstraint: BackgroundWorkNetworkConstraint,
        val isReboot: Boolean,
        val isAppUpdate: Boolean,
        val isRetry: Boolean,
        val isPreviousRunUnfinished: Boolean,
    )

    private class RunTimingKeys(prefix: String) {
        val isScheduled = booleanPreferencesKey("${prefix}_IS_SCHEDULED")
        val lastScheduledAt = longPreferencesKey("${prefix}_LAST_SCHEDULED_AT")
        val firstRunDelay = longPreferencesKey("${prefix}_FIRST_RUN_DELAY_MS")
        val interval = longPreferencesKey("${prefix}_INTERVAL_MS")
        val lastStartedAt = longPreferencesKey("${prefix}_LAST_STARTED_AT")
        val lastStartedElapsedRealtime =
            longPreferencesKey("${prefix}_LAST_STARTED_ELAPSED_REALTIME")
        val bootCount = intPreferencesKey("${prefix}_BOOT_COUNT")
        val appVersionCode = longPreferencesKey("${prefix}_APP_VERSION_CODE")
        val lastFinishedAt = longPreferencesKey("${prefix}_LAST_FINISHED_AT")
        val lastFinishedElapsedRealtime =
            longPreferencesKey("${prefix}_LAST_FINISHED_ELAPSED_REALTIME")
        val all = listOf(
            isScheduled,
            lastScheduledAt,
            firstRunDelay,
            interval,
            lastStartedAt,
            lastStartedElapsedRealtime,
            bootCount,
            appVersionCode,
            lastFinishedAt,
            lastFinishedElapsedRealtime,
        )
    }

    private val BackgroundWorkKind.keys: RunTimingKeys
        get() = when (this) {
            BackgroundWorkKind.CameraUploads -> cameraUploadsKeys
            BackgroundWorkKind.Sync -> syncKeys
        }

    companion object {
        // Fixed prefixes, so that renaming an enum entry does not orphan the stored values.
        private val cameraUploadsKeys = RunTimingKeys("CAMERA_UPLOADS")
        private val syncKeys = RunTimingKeys("SYNC")
        private val emptyRunTiming = BackgroundWorkRunTiming(
            isScheduled = false,
            lastScheduledAt = null,
            firstRunDelay = Duration.ZERO,
            interval = Duration.ZERO,
            lastStartedAt = null,
            lastStartedElapsedRealtime = null,
            bootCount = null,
            appVersionCode = null,
            lastFinishedAt = null,
            lastFinishedElapsedRealtime = null,
        )
        private val LONG_LATE_COUNT_KEY = intPreferencesKey("LONG_LATE_COUNT")
        private val LONG_LATE_WINDOW_STARTED_AT_KEY =
            longPreferencesKey("LONG_LATE_WINDOW_STARTED_AT")
        private val PROMPT_DISMISSED_AT_KEY = longPreferencesKey("PROMPT_DISMISSED_AT")
        private val PENDING_LATENESS_EVENTS_KEY = stringPreferencesKey("PENDING_LATENESS_EVENTS")
        private val json = Json { ignoreUnknownKeys = true }
    }
}
