package mega.privacy.android.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import mega.privacy.android.data.cryptography.DecryptData
import mega.privacy.android.data.cryptography.EncryptData
import mega.privacy.android.data.extensions.monitor
import mega.privacy.android.data.gateway.preferences.AccountPreferencesGateway
import mega.privacy.android.domain.qualifier.IoDispatcher
import java.io.IOException
import javax.inject.Inject


private const val ACCOUNT_PREFERENCE = "ACCOUNT_PREFERENCE"
private const val accountPreferenceFileName = ACCOUNT_PREFERENCE
private const val SHOW_2FA_DIALOG = "SHOW_2FA_DIALOG"
private const val LATEST_TARGET_COPY = "LATEST_TARGET_PATH_COPY"
private const val LATEST_TARGET_MOVE = "LATEST_TARGET_PATH_MOVE"
private const val LATEST_TARGET_TIMESTAMP_COPY = "LATEST_TARGET_PATH_TIMESTAMP_COPY"
private const val LATEST_TARGET_TIMESTAMP_MOVE = "LATEST_TARGET_PATH_TIMESTAMP_MOVE"
private const val LAST_REGISTERED_EMAIL = "LAST_REGISTERED_EMAIL"
private const val STORAGE_QUOTA_WARNING_SHOWN_DAY = "STORAGE_QUOTA_WARNING_SHOWN_DAY"
private const val TRANSFER_QUOTA_WARNING_SHOWN_DAY = "TRANSFER_QUOTA_WARNING_SHOWN_DAY"
private const val ACCOUNT_DETAILS_TIMESTAMP = "ACCOUNT_DETAILS_TIMESTAMP"
private const val EXTENDED_ACCOUNT_DETAILS_TIMESTAMP = "EXTENDED_ACCOUNT_DETAILS_TIMESTAMP"
private const val SHOW_COPYRIGHT = "SHOW_COPYRIGHT"
private const val TRANSFERS_PAUSED = "TRANSFERS_PAUSED"
private const val ASK_BEFORE_LARGE_DOWNLOADS = "ASK_BEFORE_LARGE_DOWNLOADS"
private const val ASK_FOR_DOWNLOAD_LOCATION = "ASK_FOR_DOWNLOAD_LOCATION"
private const val SHOULD_PROMPT_TO_SAVE_DESTINATION = "SHOULD_PROMPT_TO_SAVE_DESTINATION"
private const val DOWNLOAD_LOCATION = "DOWNLOAD_LOCATION"
private const val CAMERA_SORT_ORDER = "CAMERA_SORT_ORDER"
private const val OTHERS_SORT_ORDER = "OTHERS_SORT_ORDER"
private const val CLOUD_SORT_ORDER = "CLOUD_SORT_ORDER"

private val Context.accountPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = accountPreferenceFileName,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Stores user account related info to data store
 *
 * @property context
 * @property ioDispatcher
 */
class AccountPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val encryptData: EncryptData,
    private val decryptData: DecryptData,
) : AccountPreferencesGateway {

    private val show2FADialog = booleanPreferencesKey(SHOW_2FA_DIALOG)
    private val latestTargetCopyPreferenceKey = longPreferencesKey(LATEST_TARGET_COPY)
    private val latestTargetMovePreferenceKey = longPreferencesKey(LATEST_TARGET_MOVE)
    private val latestTargetTimestampCopyPreferenceKey =
        longPreferencesKey(LATEST_TARGET_TIMESTAMP_COPY)
    private val latestTargetTimestampMovePreferenceKey =
        longPreferencesKey(LATEST_TARGET_TIMESTAMP_MOVE)
    private val lastRegisteredEmailPreferenceKey =
        stringPreferencesKey(LAST_REGISTERED_EMAIL)
    private val accountDetailsTimeStampKey = longPreferencesKey(ACCOUNT_DETAILS_TIMESTAMP)
    private val extendedAccountDetailsTimeStampKey =
        longPreferencesKey(EXTENDED_ACCOUNT_DETAILS_TIMESTAMP)
    private val showCopyrightKey = booleanPreferencesKey(SHOW_COPYRIGHT)
    private val transfersPausedKey = booleanPreferencesKey(TRANSFERS_PAUSED)
    private val askBeforeLargeDownloadsKey = booleanPreferencesKey(ASK_BEFORE_LARGE_DOWNLOADS)
    private val askForDownloadLocationKey = booleanPreferencesKey(ASK_FOR_DOWNLOAD_LOCATION)
    private val shouldPromptToSaveDestinationKey =
        booleanPreferencesKey(SHOULD_PROMPT_TO_SAVE_DESTINATION)
    private val downloadLocationKey = stringPreferencesKey(DOWNLOAD_LOCATION)
    private val cameraSortOrderKey = intPreferencesKey(CAMERA_SORT_ORDER)
    private val othersSortOrderKey = intPreferencesKey(OTHERS_SORT_ORDER)
    private val cloudSortOrderKey = intPreferencesKey(CLOUD_SORT_ORDER)

    override suspend fun setDisplay2FADialog(show2FA: Boolean) {
        context.accountPreferencesDataStore.edit {
            it[show2FADialog] = show2FA
        }
    }

    override fun monitorShow2FADialog(): Flow<Boolean> =
        context.accountPreferencesDataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }.map { it[show2FADialog] ?: false }

    override suspend fun setLatestTargetCopyPreference(path: Long) {
        context.accountPreferencesDataStore.edit {
            it[latestTargetCopyPreferenceKey] = path
        }
    }

    override fun getLatestTargetCopyPreference(): Flow<Long?> =
        context.accountPreferencesDataStore.monitor(latestTargetCopyPreferenceKey)

    override suspend fun setLatestTargetTimestampCopyPreference(timestamp: Long) {
        context.accountPreferencesDataStore.edit {
            it[latestTargetTimestampCopyPreferenceKey] = timestamp
        }
    }

    override fun getLatestTargetTimestampCopyPreference(): Flow<Long?> =
        context.accountPreferencesDataStore.monitor(latestTargetTimestampCopyPreferenceKey)

    override suspend fun setLatestTargetMovePreference(path: Long) {
        context.accountPreferencesDataStore.edit {
            it[latestTargetMovePreferenceKey] = path
        }
    }

    override fun getLatestTargetMovePreference(): Flow<Long?> =
        context.accountPreferencesDataStore.monitor(latestTargetMovePreferenceKey)

    override suspend fun setLatestTargetTimestampMovePreference(timestamp: Long) {
        context.accountPreferencesDataStore.edit {
            it[latestTargetTimestampMovePreferenceKey] = timestamp
        }
    }

    override fun getLatestTargetTimestampMovePreference(): Flow<Long?> =
        context.accountPreferencesDataStore.monitor(latestTargetTimestampMovePreferenceKey)

    override suspend fun getStorageQuotaWarningShownDay(trigger: String): Long? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore
                .monitor(storageQuotaWarningShownDayKey(trigger))
                .firstOrNull()
        }

    override suspend fun setStorageQuotaWarningShownDay(trigger: String, epochDay: Long) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[storageQuotaWarningShownDayKey(trigger)] = epochDay
            }
        }
    }

    override suspend fun getTransferQuotaWarningShownDay(trigger: String): Long? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore
                .monitor(transferQuotaWarningShownDayKey(trigger))
                .firstOrNull()
        }

    override suspend fun setTransferQuotaWarningShownDay(trigger: String, epochDay: Long) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[transferQuotaWarningShownDayKey(trigger)] = epochDay
            }
        }
    }

    override suspend fun getAccountDetailsTimeStamp(): Long? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(accountDetailsTimeStampKey).firstOrNull()
        }

    override suspend fun setAccountDetailsTimeStamp(timestamp: Long) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[accountDetailsTimeStampKey] = timestamp
            }
        }
    }

    override suspend fun clearAccountDetailsTimeStamp() {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it.remove(accountDetailsTimeStampKey)
            }
        }
    }

    override suspend fun getExtendedAccountDetailsTimeStamp(): Long? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore
                .monitor(extendedAccountDetailsTimeStampKey)
                .firstOrNull()
        }

    override suspend fun setExtendedAccountDetailsTimeStamp(timestamp: Long) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[extendedAccountDetailsTimeStampKey] = timestamp
            }
        }
    }

    override suspend fun clearExtendedAccountDetailsTimeStamp() {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it.remove(extendedAccountDetailsTimeStampKey)
            }
        }
    }

    override suspend fun getShowCopyright(): Boolean? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(showCopyrightKey).firstOrNull()
        }

    override suspend fun setShowCopyright(show: Boolean) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[showCopyrightKey] = show
            }
        }
    }

    override suspend fun isTransfersPaused(): Boolean? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(transfersPausedKey).firstOrNull()
        }

    override suspend fun setTransfersPaused(paused: Boolean) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[transfersPausedKey] = paused
            }
        }
    }

    override suspend fun isAskBeforeLargeDownloads(): Boolean? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(askBeforeLargeDownloadsKey).firstOrNull()
        }

    override suspend fun setAskBeforeLargeDownloads(askForConfirmation: Boolean) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[askBeforeLargeDownloadsKey] = askForConfirmation
            }
        }
    }

    override suspend fun isAskForDownloadLocation(): Boolean? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(askForDownloadLocationKey).firstOrNull()
        }

    override suspend fun setAskForDownloadLocation(askForDownloadLocation: Boolean) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[askForDownloadLocationKey] = askForDownloadLocation
            }
        }
    }

    override suspend fun isShouldPromptToSaveDestination(): Boolean? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(shouldPromptToSaveDestinationKey)
                .firstOrNull()
        }

    override suspend fun setShouldPromptToSaveDestination(value: Boolean) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[shouldPromptToSaveDestinationKey] = value
            }
        }
    }

    override suspend fun getDownloadLocation(): String? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(downloadLocationKey).firstOrNull()
        }

    override suspend fun setDownloadLocation(location: String) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[downloadLocationKey] = location
            }
        }
    }

    override suspend fun getCameraSortOrder(): Int? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(cameraSortOrderKey).firstOrNull()
        }

    override suspend fun setCameraSortOrder(order: Int) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[cameraSortOrderKey] = order
            }
        }
    }

    override suspend fun getOthersSortOrder(): Int? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(othersSortOrderKey).firstOrNull()
        }

    override suspend fun setOthersSortOrder(order: Int) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[othersSortOrderKey] = order
            }
        }
    }

    override suspend fun getCloudSortOrder(): Int? =
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.monitor(cloudSortOrderKey).firstOrNull()
        }

    override suspend fun setCloudSortOrder(order: Int) {
        withContext(ioDispatcher) {
            context.accountPreferencesDataStore.edit {
                it[cloudSortOrderKey] = order
            }
        }
    }

    override suspend fun clearPreferences() {
        withContext(ioDispatcher) {
            // After clearing all preferences, restore the last registered email if it exists.
            // This is because the last registered email should only be cleared
            // after the user's first login following account registration with that email.
            context.accountPreferencesDataStore.edit {
                val lastRegisteredEmail = it[lastRegisteredEmailPreferenceKey]
                it.clear()
                lastRegisteredEmail?.let { email ->
                    it[lastRegisteredEmailPreferenceKey] = email
                }
            }
        }
    }

    override fun monitorLastRegisteredEmail(): Flow<String?> =
        context.accountPreferencesDataStore.monitor(lastRegisteredEmailPreferenceKey).map {
            decryptData(it)
        }

    override suspend fun setLastRegisteredEmail(email: String) {
        context.accountPreferencesDataStore.edit {
            it[lastRegisteredEmailPreferenceKey] = encryptData(email).orEmpty()
        }
    }

    override suspend fun clearLastRegisteredEmail() {
        context.accountPreferencesDataStore.edit {
            it.remove(lastRegisteredEmailPreferenceKey)
        }
    }

    private fun storageQuotaWarningShownDayKey(trigger: String) =
        longPreferencesKey("${STORAGE_QUOTA_WARNING_SHOWN_DAY}_$trigger")

    private fun transferQuotaWarningShownDayKey(trigger: String) =
        longPreferencesKey("${TRANSFER_QUOTA_WARNING_SHOWN_DAY}_$trigger")
}