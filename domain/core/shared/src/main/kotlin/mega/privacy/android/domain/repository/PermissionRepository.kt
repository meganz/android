package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Permission repository
 *
 */
interface PermissionRepository {
    /**
     * Has media permission
     */
    fun hasMediaPermission(): Boolean

    /**
     * Has audio permission
     */
    fun hasAudioPermission(): Boolean

    /**
     * Returns true if the app can record audio from the microphone.
     */
    fun hasRecordAudioPermission(): Boolean

    /**
     * Has manage external storage permission
     */
    fun hasManageExternalStoragePermission(): Boolean

    /**
     * Has location permission
     */
    fun isLocationPermissionGranted(): Boolean

    /**
     * Has notification permission
     */
    fun hasNotificationPermission(): Boolean

    /**
     * Set notification permission shown and save its timestamp
     *
     * @param timestamp The timestamp when the notification permission was shown
     */
    suspend fun setNotificationPermissionShownTimestamp(timestamp: Long)

    /**
     * Monitor the last timestamp when the notification permission was shown
     */
    suspend fun monitorNotificationPermissionShownTimestamp(): Flow<Long?>

    /**
     * Set the meeting permissions education dialog as shown
     */
    suspend fun setMeetingPermissionsEducationShown()

    /**
     * Check whether the meeting permissions education dialog has been shown
     *
     * @return true if it has already been shown, false otherwise
     */
    suspend fun isMeetingPermissionsEducationShown(): Boolean

    /**
     * Has CU permission
     */
    fun hasCameraUploadsPermission(): Boolean
}