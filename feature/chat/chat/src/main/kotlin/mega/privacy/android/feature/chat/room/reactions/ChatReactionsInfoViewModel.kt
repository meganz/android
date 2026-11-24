package mega.privacy.android.feature.chat.room.reactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.domain.usecase.chat.message.reactions.GetReactionsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.domain.usecase.contact.GetUserUseCase
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.mapper.UiReactionMapper
import mega.privacy.android.feature.chat.room.reactions.model.ChatReactionsInfoUiState
import mega.privacy.android.feature.chat.room.reactions.model.ReactionUserClick
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Drives the reactions information sheet of a message: the reactions with the names of the users
 * who gave them, and what a click on a user opens.
 */
@HiltViewModel(assistedFactory = ChatReactionsInfoViewModel.Factory::class)
class ChatReactionsInfoViewModel @AssistedInject constructor(
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getReactionsUseCase: GetReactionsUseCase,
    private val getParticipantFullNameUseCase: GetParticipantFullNameUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val uiReactionMapper: UiReactionMapper,
    @Assisted private val args: Args,
) : ViewModel() {

    /**
     * The message of the sheet.
     *
     * @property chatId Id of the chat room of the message.
     * @property messageId Id of the message.
     */
    data class Args(val chatId: Long, val messageId: Long)

    /**
     * Creates a [ChatReactionsInfoViewModel] for the message the sheet was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param args The message of the sheet.
         */
        fun create(args: Args): ChatReactionsInfoViewModel
    }

    private val userClickEventChannel =
        Channel<StateEventWithContent<ReactionUserClick>>(Channel.BUFFERED)

    val uiState: StateFlow<ChatReactionsInfoUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorReactions(),
            userClickEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ) { (myUserHandle, reactions), userClickEvent ->
            ChatReactionsInfoUiState.Data(
                reactions = reactions,
                myUserHandle = myUserHandle,
                userClickEvent = userClickEvent,
            )
        }.catch { Timber.e(it, "Failed to observe the reactions information") }
            .asUiStateFlow(viewModelScope, ChatReactionsInfoUiState.Loading)
    }

    // The reactions show first without the names, so that the sheet does not stay empty while
    // the names of many users are resolved.
    private fun monitorReactions(): Flow<Pair<Long?, ImmutableList<UIReaction>>> = flow {
        val myHandle = getMyUserHandle()
        val reactions = runCatchingCancellable {
            uiReactionMapper(
                getReactionsUseCase(args.chatId, args.messageId, myHandle ?: INVALID_HANDLE)
            )
        }.onFailure { Timber.e(it, "Failed to get the reactions of the message") }
            .getOrDefault(persistentListOf())
        emit(myHandle to reactions)
        if (reactions.isEmpty()) return@flow
        val names = getFullNames(
            reactions.flatMap { reaction -> reaction.userList.map { it.userHandle } }.distinct()
        )
        emit(
            myHandle to reactions.map { reaction ->
                reaction.copy(
                    userList = reaction.userList.map { user ->
                        user.copy(name = names[user.userHandle].orEmpty())
                    }
                )
            }.toImmutableList()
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
     * Finds out what the sheet must do for the user who gave a reaction and was clicked.
     *
     * @param userHandle Handle of the user that was clicked.
     */
    fun onUserClick(userHandle: Long) {
        viewModelScope.launch {
            val result = if (userHandle == getMyUserHandle()) {
                ReactionUserClick.Me
            } else {
                runCatchingCancellable { getUserUseCase(UserId(userHandle)) }
                    .onFailure { Timber.e(it, "Failed to get the user") }
                    .getOrNull()
                    ?.takeIf { it.visibility == UserVisibility.Visible }
                    ?.let { ReactionUserClick.Contact(it.email) }
                    ?: ReactionUserClick.NotContact
            }
            userClickEventChannel.send(triggered(result))
        }
    }

    private suspend fun getMyUserHandle(): Long? =
        runCatchingCancellable { getMyUserHandleUseCase() }
            .onFailure { Timber.e(it, "Failed to get the user handle") }
            .getOrNull()

    /**
     * Clears the user click event once the sheet has handled it.
     */
    fun onUserClickEventConsumed() {
        userClickEventChannel.trySend(consumed())
    }

    private companion object {
        const val INVALID_HANDLE = -1L
    }
}
