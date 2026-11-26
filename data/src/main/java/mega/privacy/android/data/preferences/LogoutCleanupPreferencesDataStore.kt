package mega.privacy.android.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.firstOrNull
import mega.privacy.android.data.extensions.monitor
import mega.privacy.android.data.gateway.preferences.LogoutCleanupPreferencesGateway
import javax.inject.Inject

/**
 * The logout clean-up deletes the files of the app but not the datastore folder, so the
 * pending clean-up record stays until the clean-up sets it to false after all steps succeed.
 */
private val Context.logoutCleanupDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "LOGOUT_CLEANUP",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Logout clean-up preferences, stored for the device and not for an account.
 */
internal class LogoutCleanupPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : LogoutCleanupPreferencesGateway {

    override suspend fun setLogoutCleanupPending(pending: Boolean) {
        context.logoutCleanupDataStore.edit { it[KEY_LOGOUT_CLEANUP_PENDING] = pending }
    }

    override suspend fun isLogoutCleanupPending(): Boolean =
        context.logoutCleanupDataStore.monitor(KEY_LOGOUT_CLEANUP_PENDING).firstOrNull() ?: false

    companion object {
        private val KEY_LOGOUT_CLEANUP_PENDING = booleanPreferencesKey("LOGOUT_CLEANUP_PENDING")
    }
}
