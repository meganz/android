package mega.privacy.android.feature.chat.room.link

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarColorUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarUseCase
import mega.privacy.android.domain.usecase.chat.GetLinksFromMessageContentUseCase
import mega.privacy.android.domain.usecase.contact.ContactLinkQueryFromLinkUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicLinkInformationUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.feature.chat.room.link.model.ChatLinkContentUiState
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.runCatchingCancellable
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Finds the links in the text messages of a chat room and loads the content of their MEGA links.
 *
 * The view model is shared by all the text message rows of the room, so that each link loads only
 * once, also when the same link is in more than one message or a row scrolls out of the list and
 * back. Loading a link needs the server, so the content is kept until the view model is cleared.
 */
@HiltViewModel
class ChatLinkContentViewModel @Inject constructor(
    private val getLinksFromMessageContentUseCase: GetLinksFromMessageContentUseCase,
    private val contactLinkQueryFromLinkUseCase: ContactLinkQueryFromLinkUseCase,
    private val checkChatLinkUseCase: CheckChatLinkUseCase,
    private val getPublicLinkInformationUseCase: GetPublicLinkInformationUseCase,
    private val getPublicNodeUseCase: GetPublicNodeUseCase,
    private val getUserAvatarUseCase: GetUserAvatarUseCase,
    private val getUserAvatarColorUseCase: GetUserAvatarColorUseCase,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {

    private val loadedPreviews = Channel<ChatLinkPreview>(Channel.UNLIMITED)

    // The state is kept while the screen does not collect it, because a link loads only once and
    // a row does not ask again when the screen collects again.
    private val previews: StateFlow<PersistentMap<String, ChatLinkPreview>> by lazy(
        LazyThreadSafetyMode.NONE
    ) {
        loadedPreviews.receiveAsFlow()
            .scan(persistentMapOf<String, ChatLinkPreview>()) { previews, preview ->
                previews.put(preview.link, preview)
            }
            .catch { Timber.e(it, "Failed to update the link content state") }
            .stateIn(viewModelScope, SharingStarted.Eagerly, persistentMapOf())
    }

    /**
     * State of the content of the links of the chat room.
     */
    val uiState: StateFlow<ChatLinkContentUiState> by lazy(LazyThreadSafetyMode.NONE) {
        previews
            .map { ChatLinkContentUiState(previews = it) }
            .asUiStateFlow(viewModelScope, ChatLinkContentUiState(previews = previews.value))
    }

    private val linksByContent = ConcurrentHashMap<String, ImmutableList<String>>()

    private val requestedLinks = mutableSetOf<String>()

    /**
     * The links in the text of a message. The links of each text are found only once.
     *
     * @param content The text of the message.
     */
    fun getLinks(content: String): ImmutableList<String> = linksByContent.getOrPut(content) {
        runCatching { getLinksFromMessageContentUseCase(content).toImmutableList() }
            .onFailure { Timber.e(it, "Failed to find the links of the message") }
            .getOrDefault(emptyList<String>().toImmutableList())
    }

    /**
     * Loads the content of the contact, chat, folder and file links of a message. Call it each
     * time a text link message row is shown. Each link loads only once.
     *
     * @param links The MEGA links of the message.
     */
    fun onLinksShown(links: List<LinkDetail>) {
        links.filter { it.type in LOADABLE_TYPES && requestedLinks.add(it.link) }
            .forEach { linkDetail ->
                viewModelScope.launch {
                    load(linkDetail)?.let { loadedPreviews.send(it) }
                }
            }
    }

    private suspend fun load(linkDetail: LinkDetail): ChatLinkPreview? {
        val link = linkDetail.link
        return when (linkDetail.type) {
            RegexPatternType.CONTACT_LINK -> loadContact(link)
            RegexPatternType.CHAT_LINK -> loadChat(link)
            RegexPatternType.FOLDER_LINK -> loadFolder(link)
            RegexPatternType.FILE_LINK -> loadFile(link)
            else -> null
        }
    }

    private suspend fun loadContact(link: String): ChatLinkPreview? =
        runCatchingCancellable { contactLinkQueryFromLinkUseCase(link) }
            .onFailure { Timber.e(it, "Failed to load the contact link") }
            .getOrNull()
            ?.let { contact ->
                ChatLinkPreview.Contact(
                    link = link,
                    userHandle = contact.contactHandle,
                    email = contact.email.orEmpty(),
                    fullName = contact.fullName.orEmpty(),
                    isContact = contact.isContact,
                    status = contact.status.toContactItemStatus(),
                    avatar = ChatSenderAvatar(
                        name = contact.fullName,
                        imageFilePath = getAvatarPath(contact.contactHandle),
                        color = getAvatarColor(contact.contactHandle),
                    ),
                )
            }

    // A chat link that cannot be checked is shown as not available, so that the user knows that
    // the chat cannot open.
    private suspend fun loadChat(link: String): ChatLinkPreview {
        val request = runCatchingCancellable { checkChatLinkUseCase(link) }
            .onFailure { Timber.w(it, "Failed to check the chat link") }
            .getOrNull()
        return ChatLinkPreview.Chat(
            link = link,
            chatId = request?.chatHandle ?: -1L,
            title = request?.text.orEmpty(),
            numberOfParticipants = request?.number ?: -1L,
        )
    }

    private suspend fun loadFolder(link: String): ChatLinkPreview? =
        runCatchingCancellable { getPublicLinkInformationUseCase(link) }
            .onFailure { Timber.e(it, "Failed to load the folder link") }
            .getOrNull()
            ?.let { folder ->
                ChatLinkPreview.Folder(
                    link = link,
                    folderName = folder.folderName,
                    numberOfFolders = folder.numFolders,
                    numberOfFiles = folder.numFiles,
                    size = folder.currentSize,
                )
            }

    private suspend fun loadFile(link: String): ChatLinkPreview? =
        runCatchingCancellable { getPublicNodeUseCase(link) }
            .onFailure { Timber.e(it, "Failed to load the file link") }
            .getOrNull()
            ?.let { node ->
                ChatLinkPreview.File(
                    link = link,
                    fileName = node.name,
                    size = node.size,
                    iconRes = fileTypeIconMapper(node.type.extension),
                )
            }

    private suspend fun getAvatarPath(userHandle: Long): String? =
        runCatchingCancellable { getUserAvatarUseCase(userHandle) }
            .onFailure { Timber.w(it, "Failed to get the avatar of the contact link") }
            .getOrNull()
            ?.takeIf { it.exists() }
            ?.absolutePath

    private suspend fun getAvatarColor(userHandle: Long): Int? =
        runCatchingCancellable { getUserAvatarColorUseCase(userHandle) }
            .onFailure { Timber.w(it, "Failed to get the avatar color of the contact link") }
            .getOrNull()

    private fun UserChatStatus?.toContactItemStatus(): ContactItemStatus = when (this) {
        UserChatStatus.Online -> ContactItemStatus.Online
        UserChatStatus.Away -> ContactItemStatus.Away
        UserChatStatus.Busy -> ContactItemStatus.Busy
        UserChatStatus.Offline -> ContactItemStatus.Offline
        UserChatStatus.Invalid, null -> ContactItemStatus.Unknown
    }

    private companion object {
        val LOADABLE_TYPES = setOf(
            RegexPatternType.CONTACT_LINK,
            RegexPatternType.CHAT_LINK,
            RegexPatternType.FOLDER_LINK,
            RegexPatternType.FILE_LINK,
        )
    }
}
