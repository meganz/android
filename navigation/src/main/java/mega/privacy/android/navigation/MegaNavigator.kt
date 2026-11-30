package mega.privacy.android.navigation

import android.content.Context
import mega.privacy.android.navigation.settings.SettingsNavigator

/**
 * Mega navigator
 *
 */
interface MegaNavigator : AppNavigator, SettingsNavigator {
    fun launchMegaActivityIfNeeded(context: Context)
    fun openHomeScreen(context: Context)

    /**
     * Clears the task and starts the main activity again, so that the screens of the outgoing
     * account are gone before a pending account switch runs.
     */
    fun restartMegaActivity(context: Context)
}