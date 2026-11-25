package mega.privacy.android.feature.officeviewer.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.OfficeViewerNavKey

/**
 * Feature destination of the viewer for Word, Excel and PowerPoint files.
 */
object OfficeViewerFeatureDestination : FeatureDestination {

    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { _, _ ->
            entry<OfficeViewerNavKey> { }
        }
}
