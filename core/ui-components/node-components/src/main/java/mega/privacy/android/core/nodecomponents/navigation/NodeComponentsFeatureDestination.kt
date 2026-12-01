package mega.privacy.android.core.nodecomponents.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.core.nodecomponents.dialog.delete.moveToRubbishOrDeleteDialogM3
import mega.privacy.android.core.nodecomponents.dialog.leaveshare.leaveShareDialogM3
import mega.privacy.android.core.nodecomponents.dialog.shortcut.homeScreenShortcutPermissionDialog
import mega.privacy.android.core.nodecomponents.dialog.removeshare.removeShareFolderDialogM3
import mega.privacy.android.core.nodecomponents.dialog.rename.renameNodeDialogM3
import mega.privacy.android.core.nodecomponents.dialog.sharefolder.shareFolderAccessDialogM3
import mega.privacy.android.core.nodecomponents.dialog.sharefolder.shareFolderDialogM3
import mega.privacy.android.core.nodecomponents.sheet.changelabel.changeLabelBottomSheetNavigation
import mega.privacy.android.core.nodecomponents.sheet.home.homeFabOptionsBottomSheetNavigation
import mega.privacy.android.core.nodecomponents.sheet.options.nodeOptionsBottomSheet
import mega.privacy.android.shared.nodes.dialog.batchrename.batchRenameDialog
import mega.privacy.android.shared.nodes.dialog.removelink.removeNodeLinkDialogM3
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.shared.nodes.dialog.stopbackup.stopBackupDialog
import mega.privacy.android.shared.nodes.dialog.stopsync.stopSyncDialog
import mega.privacy.android.shared.nodes.sheet.managesync.manageSyncBottomSheet

class NodeComponentsFeatureDestination : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, transferHandler ->
            renameNodeDialogM3(navigationHandler::back)
            batchRenameDialog(navigationHandler::back)
            moveToRubbishOrDeleteDialogM3(
                onBack = navigationHandler::back,
                navigate = { navigationHandler.navigate(it) },
                returnResult = navigationHandler::returnResult,
            )
            removeNodeLinkDialogM3(navigationHandler::back)
            removeShareFolderDialogM3(navigationHandler::back)
            leaveShareDialogM3(navigationHandler::back)
            homeScreenShortcutPermissionDialog(navigationHandler::back)
            shareFolderAccessDialogM3(navigationHandler::back)
            stopSyncDialog(navigationHandler::remove)
            stopBackupDialog(
                navigate = { navigationHandler.navigate(it) },
                remove = navigationHandler::remove,
            )
            shareFolderDialogM3(
                onDismiss = navigationHandler::back,
                returnResult = navigationHandler::returnResult
            )
            nodeOptionsBottomSheet(
                navigationHandler = navigationHandler,
                returnResult = navigationHandler::returnResult
            )
            changeLabelBottomSheetNavigation(navigationHandler::back)
            manageSyncBottomSheet(
                remove = navigationHandler::remove,
                navigate = { navigationHandler.navigate(it) },
            )
            homeFabOptionsBottomSheetNavigation(
                returnResult = navigationHandler::returnResult
            )
        }
}
