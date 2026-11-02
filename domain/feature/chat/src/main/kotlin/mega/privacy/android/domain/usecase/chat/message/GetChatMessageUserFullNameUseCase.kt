package mega.privacy.android.domain.usecase.chat.message

import mega.privacy.android.domain.repository.ChatRepository
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import javax.inject.Inject

/**
 * Gets the full name of a user that a chat message names, for example the sender of a management
 * message or the participant that a participant change applies to.
 *
 * The participant names do not include the current user, so the use case gets the full name of
 * the current user from the account instead.
 */
class GetChatMessageUserFullNameUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getParticipantFullNameUseCase: GetParticipantFullNameUseCase,
) {

    /**
     * Invoke.
     *
     * @param userHandle Handle of the user.
     * @return The full name of the user, or null if it is not known.
     */
    suspend operator fun invoke(userHandle: Long): String? =
        if (userHandle == getMyUserHandleUseCase()) {
            chatRepository.getMyFullName()
        } else {
            getParticipantFullNameUseCase(userHandle)
        }
}
