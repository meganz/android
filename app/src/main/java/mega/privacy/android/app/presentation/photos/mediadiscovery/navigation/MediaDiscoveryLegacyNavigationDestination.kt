package mega.privacy.android.app.presentation.photos.mediadiscovery.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.photos.mediadiscovery.MediaDiscoveryActivity
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.photos.navigation.FolderLinkMediaDiscoveryContent
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.destination.MediaDiscoveryNavKey

/**
 * Navigation destination for [MediaDiscoveryNavKey]. Behind
 * [ApiFeatures.FolderLinkMediaDiscovery] a folder link key renders the Compose media discovery
 * screen inline (flag on). With the flag off, or for a key that is not from a folder link, it
 * launches the legacy [MediaDiscoveryActivity] and pops the entry.
 */
fun EntryProviderScope<NavKey>.mediaDiscoveryLegacyDestination(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<MediaDiscoveryNavKey> { key ->
        FeatureFlagGate(
            feature = ApiFeatures.FolderLinkMediaDiscovery,
            disabled = {
                LegacyMediaDiscoveryEntry(
                    key = key,
                    removeDestination = { navigationHandler.remove(key) },
                )
            },
            enabled = {
                if (key.isFromFolderLink) {
                    FolderLinkMediaDiscoveryContent(
                        folderId = key.nodeHandle,
                        folderName = key.nodeName.orEmpty(),
                        folderLinkUrl = key.folderLinkUrl,
                        navigationHandler = navigationHandler,
                        onTransfer = onTransfer,
                    )
                } else {
                    LegacyMediaDiscoveryEntry(
                        key = key,
                        removeDestination = { navigationHandler.remove(key) },
                    )
                }
            },
        )
    }
}

@Composable
private fun LegacyMediaDiscoveryEntry(
    key: MediaDiscoveryNavKey,
    removeDestination: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        MediaDiscoveryActivity.startMDActivity(
            context = context,
            mediaHandle = key.nodeHandle,
            folderName = key.nodeName.orEmpty(),
            isFromFolderLink = key.isFromFolderLink,
        )
        removeDestination()
    }
}
