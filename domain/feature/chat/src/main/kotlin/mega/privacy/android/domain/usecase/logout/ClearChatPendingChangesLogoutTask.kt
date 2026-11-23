package mega.privacy.android.domain.usecase.logout

import mega.privacy.android.domain.usecase.chat.ClearAllChatPendingChangesUseCase
import javax.inject.Inject

/**
 * Clear chat pending changes logout task
 *
 * The chat pending changes are stored by chat id only, so a draft message left behind is shown
 * to the next account that opens the same chat on this device.
 */
class ClearChatPendingChangesLogoutTask @Inject constructor(
    private val clearAllChatPendingChangesUseCase: ClearAllChatPendingChangesUseCase,
) : LogoutTask {

    override suspend fun onLogoutSuccess() {
        clearAllChatPendingChangesUseCase()
    }
}
