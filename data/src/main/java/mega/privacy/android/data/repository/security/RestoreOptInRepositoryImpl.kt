package mega.privacy.android.data.repository.security

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import javax.inject.Inject

/**
 * Implementation of [RestoreOptInRepository] that keeps the choice in the app preferences.
 *
 * The value is not secret, so it does not need an encrypted store. The data extraction rules
 * exclude the app files from the cloud backup and from device-to-device transfer, so the value
 * stays on this device.
 */
internal class RestoreOptInRepositoryImpl @Inject constructor(
    private val appPreferencesGateway: AppPreferencesGateway,
) : RestoreOptInRepository {

    override fun monitorRestoreOptIn(): Flow<Boolean> =
        appPreferencesGateway.monitorBoolean(RESTORE_OPT_IN_KEY, false)

    override suspend fun setRestoreOptIn(enabled: Boolean) {
        appPreferencesGateway.putBoolean(RESTORE_OPT_IN_KEY, enabled)
    }

    companion object {
        internal const val RESTORE_OPT_IN_KEY = "restore_on_new_device_enabled"
    }
}
