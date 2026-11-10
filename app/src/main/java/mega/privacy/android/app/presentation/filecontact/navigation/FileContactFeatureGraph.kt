package mega.privacy.android.app.presentation.filecontact.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.contact.navigation.addContactLegacyDestination
import mega.privacy.android.app.presentation.contactinfo.navigation.contactInfoDestination
import mega.privacy.android.app.presentation.contactinfo.navigation.nodeAttachmentHistoryDestination
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler

class FileContactFeatureDestination : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, transferHandler ->
            fileContacts(
                onNavigateBack = navigationHandler::back,
                onNavigate = navigationHandler::navigate,
                resultFlow = navigationHandler::monitorResult,
                clearResults = navigationHandler::clearResult
            )
            addContactLegacyDestination(navigationHandler = navigationHandler)
            contactInfoDestination(navigationHandler = navigationHandler)
            nodeAttachmentHistoryDestination(
                navigationHandler = navigationHandler,
                transferHandler = transferHandler,
            )
        }

}