package mega.privacy.android.app.presentation.meeting.chat.view.message.link

import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.core.coroutine.logTypeName
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.chat.LinkDetail
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.contact.ContactLinkQueryFromLinkUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicLinkInformationUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.navigation.destination.FileLinkNavKey
import mega.privacy.android.navigation.destination.FolderLinkNavKey
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Chat link message view model
 *
 */
@HiltViewModel
class ChatLinksMessageViewModel @Inject constructor(
    private val contactLinkQueryFromLinkUseCase: ContactLinkQueryFromLinkUseCase,
    private val checkChatLinkUseCase: CheckChatLinkUseCase,
    private val getPublicLinkInformationUseCase: GetPublicLinkInformationUseCase,
    private val getPublicNodeUseCase: GetPublicNodeUseCase,
    private val fileTypeIconMapper: FileTypeIconMapper,
) : ViewModel() {
    // check link is expensive operation, so we cache it
    private val contactLinks = mutableMapOf<String, LinkContent>()
    private val mutex = Mutex()

    /**
     * Load contact info
     *
     * @param link Link
     * @return Contact link
     */
    suspend fun loadContactInfo(
        link: String,
        onClick: (Long, String?, String?, Boolean) -> Unit,
    ): LinkContent? {
        return runCatching {
            getLinkContentFromCache(link)
                ?: contactLinkQueryFromLinkUseCase(link)?.let { contactLink ->
                    ContactLinkContent(
                        content = contactLink,
                        link = link,
                        onClick = {
                            onClick(
                                contactLink.contactHandle,
                                contactLink.email,
                                contactLink.fullName,
                                contactLink.isContact,
                            )
                        }
                    ).also {
                        mutex.withLock {
                            contactLinks[link] = it
                        }
                    }
                }
        }.onFailure {
            Timber.e(it, "Failed to get contact from email")
        }.getOrNull()
    }

    /**
     * Load chat link info
     *
     * @param link
     * @return
     */
    suspend fun loadChatLinkInfo(link: String): LinkContent {
        return getLinkContentFromCache(link) ?: run {
            val request = try {
                checkChatLinkUseCase(link)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                null // if different CancellationException the link is invalid
            }
            ChatGroupLinkContent(
                numberOfParticipants = request?.number ?: -1,
                name = request?.text.orEmpty(),
                link = link,
                chatId = request?.chatHandle ?: -1,
            ).also { content ->
                mutex.withLock {
                    Timber.d(
                        "loadChatLinkInfo set: chatId=${content.chatId}, " +
                                "participants=${content.numberOfParticipants}"
                    )
                    contactLinks[link] = content
                }
            }
        }.also {
            Timber.d("loadChatLinkInfo: ${it.logTypeName()}")
        }
    }

    /**
     * Get the [NavKey] of a link that the app can open without loading the link content.
     *
     * @param linkDetail Link detail
     * @return [FileLinkNavKey] or [FolderLinkNavKey], or null if [LinkDetail.type] is not a file
     * link or a folder link
     */
    fun getNavKey(linkDetail: LinkDetail): NavKey? = when (linkDetail.type) {
        RegexPatternType.FILE_LINK -> FileLinkNavKey(linkDetail.link)
        RegexPatternType.FOLDER_LINK -> FolderLinkNavKey(linkDetail.link)
        else -> null
    }

    /**
     * Load folder link info
     *
     * @param link Link
     * @param onClick Invoked with the destination of the link when its card is clicked
     * @return Folder link content
     */
    suspend fun loadFolderLinkInfo(link: String, onClick: (NavKey) -> Unit) = runCatching {
        getLinkContentFromCache(link)
            ?: getPublicLinkInformationUseCase(link).let { folderInfo ->
                FolderLinkContent(
                    folderInfo = folderInfo,
                    link = link,
                    onClick = { onClick(FolderLinkNavKey(link)) },
                ).also {
                    mutex.withLock {
                        contactLinks[link] = it
                    }
                }
            }
    }.onFailure {
        Timber.e(it, "Failed to get folder link info")
    }.getOrNull()

    /**
     * Load file link info
     *
     * @param link Link
     * @param onClick Invoked with the destination of the link when its card is clicked
     * @return File link content
     */
    suspend fun loadFileLinkInfo(link: String, onClick: (NavKey) -> Unit) =
        runCatching {
            getLinkContentFromCache(link)
                ?: getPublicNodeUseCase(link).let { node ->
                    FileLinkContent(
                        node = node,
                        link = link,
                        fileTypeIconMapper = fileTypeIconMapper,
                        onClick = { onClick(FileLinkNavKey(link)) },
                    ).also {
                        mutex.withLock {
                            contactLinks[link] = it
                        }
                    }
                }
        }.onFailure {
            Timber.e(it, "Failed to get file link info")
        }.getOrNull()

    private suspend fun getLinkContentFromCache(link: String) = mutex.withLock {
        contactLinks[link]
    }
}