package mega.privacy.android.feature.chat.room.contact

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.contacts.ContactItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.domain.usecase.contact.GetContactFromEmailUseCase
import mega.privacy.android.domain.usecase.contact.IsContactRequestSentUseCase
import mega.privacy.android.feature.chat.room.contact.model.ContactAttachmentClickResult
import mega.privacy.android.feature.chat.room.contact.model.ContactAttachmentUiState
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Loads the contact of one contact attachment message and decides what a tap on the contact does.
 *
 * The name and the status come from the contact cache. If the cache has no full name for the
 * contact, the contact is read again from the server, because the cache can be empty for a user
 * that the app has not loaded yet.
 *
 * The chat room handles [ContactAttachmentUiState.clickResult]:
 * - [ContactAttachmentClickResult.OpenContactInfo]: open the contact information by the email of
 * the contact.
 * - [ContactAttachmentClickResult.OfferInvitation]: show that the user is not a contact, with an
 * action that invites the user through the invite message action of the chat room.
 * - [ContactAttachmentClickResult.InvitationAlreadySent]: show that the invitation was already
 * sent, with an action that opens the sent contact requests.
 */
@HiltViewModel(assistedFactory = ContactAttachmentViewModel.Factory::class)
class ContactAttachmentViewModel @AssistedInject constructor(
    private val getContactFromEmailUseCase: GetContactFromEmailUseCase,
    private val isContactRequestSentUseCase: IsContactRequestSentUseCase,
    @Assisted private val message: ContactAttachmentMessage,
) : ViewModel() {

    /**
     * Creates a [ContactAttachmentViewModel] for a contact attachment message.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param message The contact attachment message.
         */
        fun create(message: ContactAttachmentMessage): ContactAttachmentViewModel
    }

    private val clickResultChannel =
        Channel<StateEventWithContent<ContactAttachmentClickResult>>(Channel.BUFFERED)

    val uiState: StateFlow<ContactAttachmentUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            flow { emit(loadContact()) }.onStart { emit(null) },
            clickResultChannel.receiveAsFlow().onStart { emit(consumed()) },
        ) { contact, clickResult ->
            ContactAttachmentUiState(
                contactName = contact?.displayName() ?: message.contactUserName,
                contactStatus = contact?.contactStatus() ?: ContactItemStatus.Unknown,
                clickResult = clickResult,
            )
        }.asUiStateFlow(
            viewModelScope,
            ContactAttachmentUiState(
                contactName = message.contactUserName,
                contactStatus = ContactItemStatus.Unknown,
                clickResult = consumed(),
            ),
        )
    }

    private suspend fun loadContact(): ContactItem? = runCatchingCancellable {
        getContactFromEmailUseCase(message.contactEmail, skipCache = false)
            ?.takeIf { !it.contactData.fullName.isNullOrEmpty() }
            ?: getContactFromEmailUseCase(message.contactEmail, skipCache = true)
    }.onFailure { Timber.e(it, "Failed to get the contact of the contact attachment") }
        .getOrNull()

    private fun ContactItem.displayName(): String? =
        contactData.alias?.takeIf { it.isNotBlank() }
            ?: contactData.fullName?.takeIf { it.isNotBlank() }

    private fun ContactItem.contactStatus(): ContactItemStatus {
        if (visibility != UserVisibility.Visible) return ContactItemStatus.Unknown
        return when (status) {
            UserChatStatus.Online -> ContactItemStatus.Online
            UserChatStatus.Away -> ContactItemStatus.Away
            UserChatStatus.Busy -> ContactItemStatus.Busy
            UserChatStatus.Offline -> ContactItemStatus.Offline
            UserChatStatus.Invalid -> ContactItemStatus.Unknown
        }
    }

    /**
     * Decides what a tap on the contact does. A tap on the current user does nothing.
     */
    fun onContactClick() {
        if (message.isMe) return
        if (message.isContact) {
            clickResultChannel.trySend(triggered(ContactAttachmentClickResult.OpenContactInfo))
            return
        }
        viewModelScope.launch {
            runCatchingCancellable { isContactRequestSentUseCase(message.contactEmail) }
                .onSuccess { isSent ->
                    val result = if (isSent) {
                        ContactAttachmentClickResult.InvitationAlreadySent
                    } else {
                        ContactAttachmentClickResult.OfferInvitation
                    }
                    clickResultChannel.send(triggered(result))
                }
                .onFailure { Timber.e(it, "Failed to check the sent contact request") }
        }
    }

    /**
     * Clears the click result once the chat room has handled it.
     */
    fun onClickResultConsumed() {
        clickResultChannel.trySend(consumed())
    }
}
