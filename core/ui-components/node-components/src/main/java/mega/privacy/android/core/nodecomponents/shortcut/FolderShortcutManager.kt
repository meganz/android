package mega.privacy.android.core.nodecomponents.shortcut

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import mega.privacy.android.core.nodecomponents.R
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.shared.resources.R as sharedR
import javax.inject.Inject

/**
 * Pins folders to the launcher's Home screen and keeps those shortcuts in sync with their folder
 * nodes.
 *
 * Each shortcut remembers the account it was pinned from, because a node handle is only valid
 * inside that account. Android never lets an app remove a pinned shortcut; only the user can.
 * The app can only disable the shortcut, which greys the icon out and shows a message when the
 * user taps the icon.
 */
class FolderShortcutManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
) {

    fun isPinSupported(): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    /**
     * Requests a pin without retaining the caller while the launcher waits for user input.
     * The manifest receiver reports success; cancelling the launcher needs no cleanup.
     *
     * @return false when the request could not be handed to the launcher
     */
    suspend fun requestPin(folder: FolderNode): Boolean = try {
        val shortcut = buildShortcut(folder)
        if (shortcut == null) {
            false
        } else {
            val callback = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, FolderShortcutPinnedReceiver::class.java)
                    .setAction("$ACTION_PINNED_PREFIX${shortcut.id}"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            try {
                ShortcutManagerCompat.requestPinShortcut(context, shortcut, callback.intentSender)
                    .also { if (!it) callback.cancel() }
            } catch (exception: Exception) {
                callback.cancel()
                throw exception
            }
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Timber.e(exception, "Could not request a folder shortcut")
        false
    }

    /**
     * Folder shortcuts the user currently has on the Home screen, whether enabled or greyed out.
     */
    fun pinnedFolders(): List<PinnedFolderShortcut> =
        ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
            .mapNotNull { shortcut ->
                shortcut.id.takeIf { it.startsWith(SHORTCUT_ID_PREFIX) }
                    ?.removePrefix(SHORTCUT_ID_PREFIX)
                    ?.toLongOrNull()
                    ?.let {
                        PinnedFolderShortcut(
                            folderId = NodeId(it),
                            accountHandle = shortcut.intent.accountHandle(),
                            isEnabled = shortcut.isEnabled,
                        )
                    }
            }

    /**
     * Refreshes the pinned shortcut's label when the folder was renamed after the shortcut was
     * pinned.
     */
    suspend fun syncLabel(folder: FolderNode) {
        val pinned = ShortcutManagerCompat.getShortcuts(
            context,
            ShortcutManagerCompat.FLAG_MATCH_PINNED
        ).firstOrNull { it.id == shortcutId(folder.id) } ?: return
        if (pinned.shortLabel.toString() == folder.name) return
        buildShortcut(folder)?.let { ShortcutManagerCompat.updateShortcuts(context, listOf(it)) }
    }

    /**
     * Disables the pinned shortcut because its folder no longer exists. The launcher greys the icon
     * out and shows the "unavailable" message when the user taps the shortcut.
     */
    fun disable(folderId: NodeId) {
        ShortcutManagerCompat.disableShortcuts(
            context,
            listOf(shortcutId(folderId)),
            context.getString(sharedR.string.folder_shortcut_unavailable),
        )
    }

    /**
     * Enables a disabled shortcut again once its folder exists again.
     */
    suspend fun enable(folder: FolderNode) {
        buildShortcut(folder)?.let { ShortcutManagerCompat.enableShortcuts(context, listOf(it)) }
    }

    private suspend fun buildShortcut(folder: FolderNode): ShortcutInfoCompat? {
        val launcherComponent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)?.component ?: return null
        val intent = Intent(ACTION_OPEN_FOLDER)
            .setComponent(launcherComponent)
            .putExtra(EXTRA_FOLDER_HANDLE, folder.id.longValue)
            .putExtra(EXTRA_ACCOUNT_HANDLE, getMyUserHandleUseCase())
        return ShortcutInfoCompat.Builder(context, shortcutId(folder.id))
            .setShortLabel(folder.name)
            .setLongLabel(folder.name)
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_folder))
            .setIntent(intent)
            .build()
    }

    private fun shortcutId(folderId: NodeId) = "$SHORTCUT_ID_PREFIX${folderId.longValue}"

    companion object {
        const val ACTION_OPEN_FOLDER = "mega.privacy.android.action.SHORTCUT_OPEN_FOLDER"
        const val EXTRA_FOLDER_HANDLE = "EXTRA_SHORTCUT_FOLDER_HANDLE"
        const val EXTRA_ACCOUNT_HANDLE = "EXTRA_SHORTCUT_ACCOUNT_HANDLE"
        const val UNKNOWN_ACCOUNT_HANDLE = -1L
        private const val ACTION_PINNED_PREFIX = "mega.privacy.android.action.FOLDER_SHORTCUT_PINNED."
        private const val SHORTCUT_ID_PREFIX = "folder_"

        /**
         * Returns the account a folder shortcut intent was pinned from, or null when the intent has
         * no [EXTRA_ACCOUNT_HANDLE] extra.
         */
        fun Intent.accountHandle(): Long? =
            getLongExtra(EXTRA_ACCOUNT_HANDLE, UNKNOWN_ACCOUNT_HANDLE)
                .takeIf { it != UNKNOWN_ACCOUNT_HANDLE }
    }
}

/**
 * A folder shortcut currently pinned on the Home screen
 *
 * @property folderId the folder the shortcut opens
 * @property accountHandle the account the folder belongs to, or null when unknown
 * @property isEnabled false when the shortcut was disabled because its folder no longer exists
 */
data class PinnedFolderShortcut(
    val folderId: NodeId,
    val accountHandle: Long?,
    val isEnabled: Boolean,
)
