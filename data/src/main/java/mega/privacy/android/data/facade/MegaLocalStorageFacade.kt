package mega.privacy.android.data.facade

import dagger.Lazy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.database.DatabaseHandler
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.model.chat.NonContactInfo
import mega.privacy.android.domain.qualifier.DatabaseDispatcher
import nz.mega.sdk.MegaApiJava.ORDER_DEFAULT_ASC
import nz.mega.sdk.MegaApiJava.ORDER_MODIFICATION_DESC
import javax.inject.Inject

/**
 * Mega preferences facade
 *
 * Implements [MegaLocalStorageGateway] and provides a facade over [DatabaseHandler]
 *
 * @property dbHandler
 */
internal class MegaLocalStorageFacade @Inject constructor(
    private val dbHandler: Lazy<DatabaseHandler>,
    private val megaLocalRoomGateway: MegaLocalRoomGateway,
    @DatabaseDispatcher private val databaseDispatcher: CoroutineDispatcher,
) : MegaLocalStorageGateway {

    override suspend fun getCloudSortOrder(): Int = withContext(databaseDispatcher) {
        dbHandler.get().preferences?.preferredSortCloud?.toInt() ?: ORDER_DEFAULT_ASC
    }

    override suspend fun getCameraSortOrder(): Int = withContext(databaseDispatcher) {
        dbHandler.get().preferences?.preferredSortCameraUpload?.toInt() ?: ORDER_MODIFICATION_DESC
    }

    override suspend fun getOthersSortOrder(): Int = withContext(databaseDispatcher) {
        dbHandler.get().preferences?.preferredSortOthers?.toInt() ?: ORDER_DEFAULT_ASC
    }

    override suspend fun doPreferencesExist(): Boolean = withContext(databaseDispatcher) {
        dbHandler.get().preferences != null
    }

    override suspend fun getNonContactByHandle(userHandle: Long): NonContactInfo? =
        megaLocalRoomGateway.getNonContactByHandle(userHandle)

    override suspend fun setNonContactEmail(userHandle: Long, email: String) =
        megaLocalRoomGateway.setNonContactEmail(userHandle, email)

    override suspend fun setNonContactFirstName(userHandle: Long, firstName: String?) =
        megaLocalRoomGateway.setNonContactFirstName(userHandle, firstName)

    override suspend fun setNonContactLastName(userHandle: Long, lastName: String?) =
        megaLocalRoomGateway.setNonContactLastName(userHandle, lastName)

    override suspend fun getContactByEmail(email: String?) = withContext(databaseDispatcher) {
        dbHandler.get().findContactByEmail(email)
    }

    override suspend fun setUserHasLoggedIn() = withContext(databaseDispatcher) {
        dbHandler.get().setFirstTime(false)
    }

    override suspend fun getDownloadLocation(): String? = withContext(databaseDispatcher) {
        dbHandler.get().preferences?.storageDownloadLocation
    }

    override suspend fun isAskForDownloadLocation(): Boolean = withContext(databaseDispatcher) {
        dbHandler.get().preferences?.storageAskAlways?.toBoolean() ?: true
    }

    override suspend fun isShouldPromptToSaveDestination(): Boolean =
        withContext(databaseDispatcher) {
            dbHandler.get().askSetDownloadLocation
        }

    override suspend fun setDownloadLocation(downloadLocation: String?) =
        withContext(databaseDispatcher) {
            dbHandler.get().setStorageDownloadLocation(downloadLocation)
        }

    override suspend fun isAskBeforeLargeDownloads() = withContext(databaseDispatcher) {
        dbHandler.get().isAskBeforeLargeDownloads
    }

    override suspend fun clearPreferences() = withContext(databaseDispatcher) {
        dbHandler.get().clearPreferences()
    }

    override suspend fun setFirstTime(firstTime: Boolean) = withContext(databaseDispatcher) {
        dbHandler.get().setFirstTime(firstTime)
    }

    override suspend fun getFirstTime(): Boolean? = withContext(databaseDispatcher) {
        dbHandler.get().preferences?.firstTime?.toBooleanStrictOrNull()
    }

    override suspend fun clearContacts() = withContext(databaseDispatcher) {
        dbHandler.get().clearContacts()
    }

    override suspend fun clearNonContacts() = megaLocalRoomGateway.deleteAllNonContacts()

    override suspend fun clearChatItems() = withContext(databaseDispatcher) {
        dbHandler.get().clearChatItems()
    }

    override suspend fun clearAttributes() = withContext(databaseDispatcher) {
        dbHandler.get().clearAttributes()
    }

    override suspend fun getTransferQueueStatus() = withContext(databaseDispatcher) {
        dbHandler.get().transferQueueStatus
    }

    override suspend fun shouldShowCopyright(): Boolean = withContext(databaseDispatcher) {
        dbHandler.get().shouldShowCopyright
    }
}
