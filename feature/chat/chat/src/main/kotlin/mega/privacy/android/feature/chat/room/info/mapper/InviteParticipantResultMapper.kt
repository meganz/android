package mega.privacy.android.feature.chat.room.info.mapper

import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.exception.chat.ParticipantAlreadyExistsException
import mega.privacy.android.feature.chat.room.info.model.InviteContactToChatResult
import javax.inject.Inject

/**
 * Maps the results of inviting each contact to a chat room to one [InviteContactToChatResult].
 */
class InviteParticipantResultMapper @Inject constructor() {

    /**
     * @param results One result for each invited contact.
     * @return The [InviteContactToChatResult] that describes all the invitations.
     */
    operator fun invoke(results: List<Result<ChatRequest>>): InviteContactToChatResult {
        val errorCount = results.count { it.isFailure }
        val successCount = results.size - errorCount

        return when {
            errorCount == 1 -> {
                val error = results.first { it.isFailure }.exceptionOrNull()
                if (error is ParticipantAlreadyExistsException) {
                    InviteContactToChatResult.AlreadyExistsError
                } else {
                    InviteContactToChatResult.GeneralError
                }
            }

            errorCount > 1 -> InviteContactToChatResult.SomeAddedSomeNot(successCount, errorCount)
            successCount == 1 -> InviteContactToChatResult.OnlyOneContactAdded
            else -> InviteContactToChatResult.MultipleContactsAdded(successCount)
        }
    }
}
