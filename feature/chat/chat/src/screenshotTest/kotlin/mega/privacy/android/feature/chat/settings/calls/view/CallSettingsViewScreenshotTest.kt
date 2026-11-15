package mega.privacy.android.feature.chat.settings.calls.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [CallSettingsView], with the system call integration setting hidden and
 * shown.
 */
class CallSettingsViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallSettingsViewSoundNotificationOn() {
        AndroidThemeForPreviews {
            CallSettingsView(
                isSoundNotificationActive = true,
                onSoundNotificationChanged = {},
                isSystemCallIntegrationEnabled = null,
                onSystemCallIntegrationChanged = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CallSettingsViewSystemCallIntegrationOn() {
        AndroidThemeForPreviews {
            CallSettingsView(
                isSoundNotificationActive = true,
                onSoundNotificationChanged = {},
                isSystemCallIntegrationEnabled = true,
                onSystemCallIntegrationChanged = {},
            )
        }
    }
}
