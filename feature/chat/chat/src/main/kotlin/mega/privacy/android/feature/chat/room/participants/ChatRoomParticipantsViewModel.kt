package mega.privacy.android.feature.chat.room.participants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.usecase.MonitorContactCacheUpdates
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarColorUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarUseCase
import mega.privacy.android.domain.usecase.chat.LoadUserAttributesUseCase
import mega.privacy.android.domain.usecase.chat.message.GetChatMessageUserFullNameUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserEmail
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.participants.model.ChatRoomParticipant
import mega.privacy.android.feature.chat.room.participants.model.ChatRoomParticipantsUiState
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Loads the names and the avatars of the users that the messages of one chat room show: the
 * senders of the messages and the users that the management messages name.
 *
 * The view model is shared by all the message rows of the room, so that each user loads only
 * once. A loaded user loads again when the name, the alias or the avatar of the user changes.
 *
 * The name of a user is the full name. If the full name is not known, it is the email. A user
 * that is not a participant any more is not in the participant cache, so the view model asks the
 * server for the attributes of that user before it uses the email.
 */
@HiltViewModel(assistedFactory = ChatRoomParticipantsViewModel.Factory::class)
class ChatRoomParticipantsViewModel @AssistedInject constructor(
    private val getChatMessageUserFullNameUseCase: GetChatMessageUserFullNameUseCase,
    private val loadUserAttributesUseCase: LoadUserAttributesUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getCurrentUserEmail: GetCurrentUserEmail,
    private val getUserAvatarUseCase: GetUserAvatarUseCase,
    private val getUserAvatarColorUseCase: GetUserAvatarColorUseCase,
    private val monitorContactCacheUpdates: MonitorContactCacheUpdates,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatRoomParticipantsViewModel] for one chat.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat whose users are shown.
         */
        fun create(chatId: Long): ChatRoomParticipantsViewModel
    }

    private val loadedParticipants = Channel<Pair<Long, ChatRoomParticipant>>(Channel.UNLIMITED)

    private val requestedHandles = mutableSetOf<Long>()

    private var myUserHandle: Long? = null

    // The state is kept while the screen does not collect it, because a row asks for a user only
    // once and does not ask again when the screen collects again.
    private val participants: StateFlow<PersistentMap<Long, ChatRoomParticipant>> by lazy(
        LazyThreadSafetyMode.NONE
    ) {
        merge(loadedParticipants.receiveAsFlow(), changedParticipants())
            .scan(persistentMapOf<Long, ChatRoomParticipant>()) { participants, (handle, participant) ->
                participants.put(handle, participant)
            }
            .catch { Timber.e(it, "Failed to update the participant state") }
            .stateIn(viewModelScope, SharingStarted.Eagerly, persistentMapOf())
    }

    /**
     * State of the names and the avatars of the users of the chat room.
     */
    val uiState: StateFlow<ChatRoomParticipantsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        participants
            .map { ChatRoomParticipantsUiState(participants = it) }
            .asUiStateFlow(
                viewModelScope,
                ChatRoomParticipantsUiState(participants = participants.value),
            )
    }

    /**
     * Loads the name and the avatar of a user. Call it each time a row that shows the user is
     * shown. Each user loads only once.
     *
     * @param userHandle Handle of the user.
     */
    fun onUserShown(userHandle: Long) {
        if (!requestedHandles.add(userHandle)) return
        viewModelScope.launch {
            loadedParticipants.send(userHandle to load(userHandle))
        }
    }

    // An alias change of the current user can change the name of any user, so all the loaded
    // users load again.
    private fun changedParticipants(): Flow<Pair<Long, ChatRoomParticipant>> =
        monitorContactCacheUpdates()
            .catch { Timber.e(it, "Failed to monitor the user updates") }
            .transform { update ->
                val isAliasChanged = update.changes.values.any { UserChanges.Alias in it }
                val changedHandles = update.changes.keys.map { it.id }.toSet()
                requestedHandles
                    .filter { isAliasChanged || it in changedHandles }
                    .forEach { handle -> emit(handle to load(handle)) }
            }

    private suspend fun load(userHandle: Long): ChatRoomParticipant {
        val name = getName(userHandle)
        return ChatRoomParticipant(
            name = name,
            avatar = ChatSenderAvatar(
                name = name,
                imageFilePath = getAvatarPath(userHandle),
                color = getAvatarColor(userHandle),
            ),
        )
    }

    private suspend fun getName(userHandle: Long): String? =
        getFullName(userHandle) ?: if (userHandle == getMyUserHandle()) {
            getMyEmail()
        } else {
            runCatchingCancellable { loadUserAttributesUseCase(chatId, listOf(userHandle)) }
                .onFailure { Timber.w(it, "Failed to load the attributes of the user") }
            getFullName(userHandle)
        }

    private suspend fun getFullName(userHandle: Long): String? =
        runCatchingCancellable { getChatMessageUserFullNameUseCase(userHandle) }
            .onFailure { Timber.w(it, "Failed to get the name of the user") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

    private suspend fun getMyUserHandle(): Long? = myUserHandle
        ?: runCatchingCancellable { getMyUserHandleUseCase() }
            .onFailure { Timber.w(it, "Failed to get the handle of the current user") }
            .getOrNull()
            ?.also { myUserHandle = it }

    private suspend fun getMyEmail(): String? =
        runCatchingCancellable { getCurrentUserEmail(forceRefresh = false) }
            .onFailure { Timber.w(it, "Failed to get the email of the current user") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

    private suspend fun getAvatarPath(userHandle: Long): String? =
        runCatchingCancellable { getUserAvatarUseCase(userHandle) }
            .onFailure { Timber.w(it, "Failed to get the avatar of the user") }
            .getOrNull()
            ?.takeIf { it.exists() && it.length() > 0 }
            ?.absolutePath

    private suspend fun getAvatarColor(userHandle: Long): Int? =
        runCatchingCancellable { getUserAvatarColorUseCase(userHandle) }
            .onFailure { Timber.w(it, "Failed to get the avatar color of the user") }
            .getOrNull()
}
