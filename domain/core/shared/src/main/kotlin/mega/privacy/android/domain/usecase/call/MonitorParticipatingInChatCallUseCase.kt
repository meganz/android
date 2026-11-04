package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import javax.inject.Inject

/**
 * Monitors whether the user is participating in any chat call.
 *
 * A call update only triggers a new read; the answer comes from
 * [IsParticipatingInChatCallUseCase], so that this flow and a one-shot read follow the same rule.
 */
class MonitorParticipatingInChatCallUseCase @Inject constructor(
    private val monitorChatCallUpdatesUseCase: MonitorChatCallUpdatesUseCase,
    private val isParticipatingInChatCallUseCase: IsParticipatingInChatCallUseCase,
) {
    /**
     * Invoke
     *
     * @return a [Flow] that emits true while the user is participating in a call.
     */
    operator fun invoke(): Flow<Boolean> = monitorChatCallUpdatesUseCase()
        .map { isParticipatingInChatCallUseCase() }
        .onStart { emit(isParticipatingInChatCallUseCase()) }
        .distinctUntilChanged()
}
