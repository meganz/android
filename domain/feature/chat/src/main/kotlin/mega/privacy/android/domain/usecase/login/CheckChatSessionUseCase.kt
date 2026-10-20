package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.entity.chat.ChatInitState
import mega.privacy.android.domain.usecase.GetChatInitStateUseCase
import mega.privacy.android.domain.usecase.chat.InitAnonymousChatModeUseCase
import javax.inject.Inject

/**
 * Check chat session use case
 *
 */
class CheckChatSessionUseCase @Inject constructor(
    private val initialiseMegaChatUseCase: InitialiseMegaChatUseCase,
    private val getSessionUseCase: GetSessionUseCase,
    private val getChatInitStateUseCase: GetChatInitStateUseCase,
    private val initAnonymousChatModeUseCase: InitAnonymousChatModeUseCase,
) {
    /**
     * Invoke
     *
     * @param allowAnonymous True if the chat may be initialised in anonymous mode when there is
     * no session, e.g. a chat link previewed while logged out. Otherwise a missing session is an
     * error.
     */
    suspend operator fun invoke(allowAnonymous: Boolean = false) {
        val state = getChatInitStateUseCase()
        if (state == ChatInitState.NOT_DONE || state == ChatInitState.ERROR) {
            val session = getSessionUseCase()
            when {
                session != null -> initialiseMegaChatUseCase(session)
                allowAnonymous -> initAnonymousChatModeUseCase()
                else -> throw IllegalStateException("Session not found")
            }
        }
    }
}