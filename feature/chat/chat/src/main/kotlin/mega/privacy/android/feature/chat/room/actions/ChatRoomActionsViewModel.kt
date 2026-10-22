package mega.privacy.android.feature.chat.room.actions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.chat.message.reactions.AddReactionUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.DeleteReactionUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.actions.mapper.ApplicableMessageActionsMapper
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionsUiState
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.feature.chat.room.actions.model.ReactionsInfo
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Drives the actions on the messages of the chat room: which actions apply to the messages that
 * the user selected, and the reactions of the messages.
 *
 * The screen keeps select mode and the selected messages in a [ChatMessageSelectionState], and
 * gives the selected messages to this view model.
 */
@HiltViewModel(assistedFactory = ChatRoomActionsViewModel.Factory::class)
class ChatRoomActionsViewModel @AssistedInject constructor(
    private val monitorPausedTransfersUseCase: MonitorPausedTransfersUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getParticipantFullNameUseCase: GetParticipantFullNameUseCase,
    private val addReactionUseCase: AddReactionUseCase,
    private val deleteReactionUseCase: DeleteReactionUseCase,
    private val applicableMessageActionsMapper: ApplicableMessageActionsMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatRoomActionsViewModel] for the chat room the destination was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat room of the messages.
         */
        fun create(chatId: Long): ChatRoomActionsViewModel
    }

    private val reactionsInfoRequestChannel = Channel<ReactionsInfoRequest?>(Channel.BUFFERED)

    val uiState: StateFlow<ChatRoomActionsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorPausedTransfersUseCase()
                .catch {
                    Timber.e(it, "Failed to monitor the paused transfers")
                    emit(false)
                },
            monitorReactionsInfo(),
        ) { areTransfersPaused, reactionsInfo ->
            ChatRoomActionsUiState.Data(
                areTransfersPaused = areTransfersPaused,
                reactionsInfo = reactionsInfo,
            )
        }.catch { Timber.e(it, "Failed to observe the chat room actions") }
            .asUiStateFlow(viewModelScope, ChatRoomActionsUiState.Loading)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorReactionsInfo(): Flow<ReactionsInfo?> =
        reactionsInfoRequestChannel.receiveAsFlow()
            .mapLatest { request -> request?.let { resolveReactionsInfo(it) } }
            .onStart { emit(null) }

    private suspend fun resolveReactionsInfo(request: ReactionsInfoRequest): ReactionsInfo {
        val myUserHandle = runCatchingCancellable { getMyUserHandleUseCase() }
            .onFailure { Timber.e(it, "Failed to get the user handle") }
            .getOrNull()
        val names = getFullNames(
            request.reactions.flatMap { reaction -> reaction.userList.map { it.userHandle } }
                .distinct()
        )
        return ReactionsInfo(
            initialReaction = request.initialReaction,
            reactions = request.reactions.map { reaction ->
                reaction.copy(
                    userList = reaction.userList.map { user ->
                        user.copy(name = names[user.userHandle].orEmpty())
                    }
                )
            }.toImmutableList(),
            myUserHandle = myUserHandle,
        )
    }

    private suspend fun getFullNames(userHandles: List<Long>): Map<Long, String?> =
        coroutineScope {
            userHandles.map { userHandle ->
                async {
                    userHandle to runCatchingCancellable { getParticipantFullNameUseCase(userHandle) }
                        .onFailure { Timber.e(it, "Failed to get the participant name") }
                        .getOrNull()
                }
            }.awaitAll().toMap()
        }

    /**
     * Gets the actions that apply to all the messages that the user selected.
     *
     * The result depends on [uiState], so the screen must get the actions again when [uiState]
     * changes.
     *
     * @param messages The messages that the user selected, or the message of the options sheet.
     */
    fun getApplicableActions(messages: Collection<TypedMessage>): ImmutableList<MessageAction> =
        applicableMessageActionsMapper(
            messages = messages,
            areTransfersPaused = (uiState.value as? ChatRoomActionsUiState.Data)
                ?.areTransfersPaused == true,
        )

    /**
     * Adds a reaction of the current user to a message.
     *
     * @param messageId Id of the message.
     * @param reaction The emoji of the reaction.
     */
    fun onAddReaction(messageId: Long, reaction: String) {
        applicationScope.launch {
            runCatchingCancellable { addReactionUseCase(chatId, messageId, reaction) }
                .onFailure { Timber.e(it, "Failed to add the reaction") }
        }
    }

    /**
     * Removes a reaction of the current user from a message.
     *
     * @param messageId Id of the message.
     * @param reaction The emoji of the reaction.
     */
    fun onDeleteReaction(messageId: Long, reaction: String) {
        applicationScope.launch {
            runCatchingCancellable { deleteReactionUseCase(chatId, messageId, reaction) }
                .onFailure { Timber.e(it, "Failed to delete the reaction") }
        }
    }

    /**
     * Adds the reaction of the current user when the current user did not give it, and removes it
     * when the current user gave it.
     *
     * @param messageId Id of the message.
     * @param reaction The reaction that the user clicked.
     */
    fun onReactionClicked(messageId: Long, reaction: UIReaction) {
        if (reaction.hasMe) {
            onDeleteReaction(messageId, reaction.reaction)
        } else {
            onAddReaction(messageId, reaction.reaction)
        }
    }

    /**
     * Shows the reactions information sheet for the reactions of a message.
     *
     * @param initialReaction The reaction that the user clicked, which the sheet shows first.
     * @param reactions The reactions of the message.
     */
    fun onShowReactionsInfo(initialReaction: String, reactions: List<UIReaction>) {
        if (initialReaction.isEmpty() || reactions.isEmpty()) return
        reactionsInfoRequestChannel.trySend(ReactionsInfoRequest(initialReaction, reactions))
    }

    /**
     * Clears the reactions information once the sheet is closed.
     */
    fun onReactionsInfoDismissed() {
        reactionsInfoRequestChannel.trySend(null)
    }

    private data class ReactionsInfoRequest(
        val initialReaction: String,
        val reactions: List<UIReaction>,
    )
}
