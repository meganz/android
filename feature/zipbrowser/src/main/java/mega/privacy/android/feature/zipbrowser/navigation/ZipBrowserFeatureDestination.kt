package mega.privacy.android.feature.zipbrowser.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.zipbrowser.presentation.browser.zipBrowserScreen
import mega.privacy.android.feature.zipbrowser.presentation.preview.zipEntryPreviewScreen
import mega.privacy.android.feature.zipbrowser.presentation.search.zipSearchScreen
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler

/**
 * Adds the zip browser destinations to the app navigation graph.
 */
class ZipBrowserFeatureDestination : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, transferHandler ->
            zipBrowserScreen(navigationHandler, transferHandler)
            zipEntryPreviewScreen(navigationHandler, transferHandler)
            zipSearchScreen(navigationHandler, transferHandler)
        }
}
