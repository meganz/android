package mega.privacy.android.domain.usecase.chat

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.domain.entity.chat.ChatConnectionStatus
import mega.privacy.android.domain.usecase.call.IsChatStatusConnectedForCallUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import javax.inject.Inject

/**
 * Monitors if a chat room is connected to the chat server.
 *
 * The chat room is connected only when the device has a network and the chat connection of the
 * chat room is online. A network change does not tell if the chat connection is online, so the
 * chat connection is checked again on each network change and on each chat connection change of
 * the chat room. A failed check counts as not connected and does not end the flow, so that the
 * next change can still emit true.
 */
class MonitorChatRoomConnectedUseCase @Inject constructor(
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorChatConnectionStateUseCase: MonitorChatConnectionStateUseCase,
    private val isChatStatusConnectedForCallUseCase: IsChatStatusConnectedForCallUseCase,
) {

    /**
     * Invoke
     *
     * @param chatId Id of the chat room.
     * @return Flow that emits true while the chat room is connected.
     */
    operator fun invoke(chatId: Long): Flow<Boolean> = merge(
        monitorConnectivityUseCase()
            .map { isOnline -> isOnline && isChatStatusConnected(chatId) },
        monitorChatConnectionStateUseCase()
            .filter { it.chatId == chatId }
            .map {
                it.chatConnectionStatus == ChatConnectionStatus.Online
                        && isChatStatusConnected(chatId)
            },
    ).onStart { emit(isChatStatusConnected(chatId)) }
        .distinctUntilChanged()

    private suspend fun isChatStatusConnected(chatId: Long): Boolean = try {
        isChatStatusConnectedForCallUseCase(chatId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
}
