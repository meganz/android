package mega.privacy.android.app.contacts.group

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.app.contacts.group.data.ContactGroupItem
import mega.privacy.android.app.contacts.usecase.GetContactGroupsUseCase
import mega.privacy.android.domain.usecase.chat.CreateGroupChatRoomUseCase
import nz.mega.sdk.MegaChatApiJava.MEGACHAT_INVALID_HANDLE
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel that handles all related logic to Contact Groups for the current user.
 *
 * @param getContactGroupsUseCase   UseCase to retrieve all contact groups.
 */
@HiltViewModel
class ContactGroupsViewModel @Inject constructor(
    getContactGroupsUseCase: GetContactGroupsUseCase,
    private val createGroupChatRoomUseCase: CreateGroupChatRoomUseCase,
) : ViewModel() {

    private val groups = MutableStateFlow<List<ContactGroupItem>?>(null)
    private val queryString = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            runCatching {
                getContactGroupsUseCase()
            }.onSuccess {
                groups.value = it
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Get the contact groups filtered by the current query.
     * The flow emits nothing until the contact groups are loaded.
     */
    fun getGroups(): Flow<List<ContactGroupItem>> =
        combine(groups.filterNotNull(), queryString) { items, query ->
            if (!query.isNullOrBlank()) {
                items.filter { it.title.contains(query, true) }
            } else {
                items
            }
        }

    fun setQuery(query: String?) {
        queryString.value = query
    }

    /**
     * Method for creating a group chat room when multiple contacts have been selected
     *
     * @param contactsData List of contacts who will participate in the chat
     * @param chatTitle Title of the group chat room
     * @return Flow that emits the chat ID of the new group chat room one time only
     */
    fun getGroupChatRoom(
        contactsData: ArrayList<String>,
        chatTitle: String?,
        allowAddParticipants: Boolean,
    ): Flow<Long> {
        val result = Channel<Long>(Channel.CONFLATED)
        viewModelScope.launch {
            runCatching {
                createGroupChatRoomUseCase(
                    contactsData,
                    chatTitle,
                    false,
                    allowAddParticipants,
                    false
                )
            }.onSuccess { chatId ->
                result.send(chatId)
            }.onFailure {
                Timber.e(it)
                result.send(MEGACHAT_INVALID_HANDLE)
            }
        }

        return result.receiveAsFlow()
    }
}
