package mega.privacy.android.app.presentation.settings.calls.model

import mega.privacy.android.domain.entity.CallsMeetingInvitations
import mega.privacy.android.domain.entity.CallsMeetingReminders
import mega.privacy.android.domain.entity.CallsSoundEnabledState

/**
 * Data class representing the state of the calls settings.
 *
 * @property soundNotifications         Current sound notifications status.
 * @property callsMeetingInvitations    Current meeting invitations status.
 * @property callsMeetingReminders      Current meeting reminders status.
 * @property isSystemCallIntegrationEnabled Current system call integration setting. Null when the
 * screen must hide the setting, because the feature is not available on the device or the setting
 * is not loaded yet.
 */
data class SettingsCallsState(
    val soundNotifications: CallsSoundEnabledState? = null,
    val callsMeetingInvitations: CallsMeetingInvitations? = null,
    val callsMeetingReminders: CallsMeetingReminders? = null,
    val isSystemCallIntegrationEnabled: Boolean?,
)
