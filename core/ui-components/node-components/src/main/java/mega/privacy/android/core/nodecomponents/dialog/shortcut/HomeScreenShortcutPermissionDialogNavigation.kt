package mega.privacy.android.core.nodecomponents.dialog.shortcut

import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import kotlinx.serialization.Serializable

@Serializable
data object HomeScreenShortcutPermissionDialogNavKey : NavKey

fun EntryProviderScope<NavKey>.homeScreenShortcutPermissionDialog(
    onBack: () -> Unit,
) {
    entry<HomeScreenShortcutPermissionDialogNavKey>(
        metadata = DialogSceneStrategy.dialog(
            DialogProperties(
                windowTitle = "Home Screen Shortcut Permission Dialog"
            )
        )
    ) {
        HomeScreenShortcutPermissionDialog(onDismiss = onBack)
    }
}
