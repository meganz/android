package mega.privacy.android.shared.account.accountswitch

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.navigation.MegaNavigator
import javax.inject.Inject

/**
 * Starts a switch to another registered account.
 *
 * It records the target and restarts the main activity. The fetch nodes screen of the new task
 * runs the switch.
 */
class AccountSwitchLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pendingAccountSwitch: PendingAccountSwitch,
    private val megaNavigator: MegaNavigator,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
) {

    /**
     * Start the switch.
     *
     * @param session Session of the account.
     * @param userId User handle of the account.
     * @return False when the device is offline. The app does not restart, because without the
     * network the new task shows the login screen instead of running the switch.
     */
    fun launch(session: String, userId: UserId): Boolean {
        if (!isConnectedToInternetUseCase()) return false
        pendingAccountSwitch.set(session = session, userId = userId)
        megaNavigator.restartMegaActivity(context)
        return true
    }
}
