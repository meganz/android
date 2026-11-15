package mega.privacy.android.feature.chat.settings.calls.model

/**
 * @param isSoundNotificationActive whether the sound notifications are active or not, null value indicates it's not known yet.
 * @param isSystemCallIntegrationEnabled whether the system call integration setting is on. Null
 * when the screen must hide the setting, because the feature is not available on the device or
 * the setting is not loaded yet.
 */
data class CallSettingsUiState(
    val isSoundNotificationActive: Boolean?,
    val isSystemCallIntegrationEnabled: Boolean?,
)
