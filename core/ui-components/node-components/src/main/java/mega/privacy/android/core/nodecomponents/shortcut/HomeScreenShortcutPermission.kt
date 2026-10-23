package mega.privacy.android.core.nodecomponents.shortcut

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject

/**
 * MIUI and HyperOS require a per-app "Home screen shortcuts" permission for pinned shortcuts,
 * and that permission is denied by default. When it is denied, the launcher ignores the pin
 * request without any UI, so the app must detect the denial itself and send the user to the
 * permission page.
 */
class HomeScreenShortcutPermission @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * True on every device except a Xiaomi one whose app op denies shortcuts. Any failure to read
     * the op is treated as granted, so the standard pin flow still runs.
     */
    fun isGranted(): Boolean {
        if (!isXiaomiDevice()) return true
        return runCatching {
            val appOps = context.getSystemService(AppOpsManager::class.java)
            val checkOp = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            val mode = checkOp.invoke(appOps, MIUI_OP_INSTALL_SHORTCUT, Process.myUid(), context.packageName)
            mode == AppOpsManager.MODE_ALLOWED
        }.onFailure {
            Timber.w(it, "Could not read the MIUI shortcut app op, assuming granted")
        }.getOrDefault(true)
    }

    /**
     * Returns an intent that opens the MIUI per-app permission page when the device has one,
     * otherwise the standard app info page.
     */
    fun settingsIntent(): Intent {
        val miuiPermissionEditor = Intent(MIUI_ACTION_APP_PERM_EDITOR)
            .putExtra(MIUI_EXTRA_PACKAGE_NAME, context.packageName)
            .putExtra(MIUI_EXTRA_PACKAGE_UID, Process.myUid())
        val intent = if (context.packageManager.resolveActivity(miuiPermissionEditor, 0) != null) {
            miuiPermissionEditor
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun isXiaomiDevice() = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    private companion object {
        /** MIUI app op OP_INSTALL_SHORTCUT, the "Home screen shortcuts" toggle in app permissions. */
        const val MIUI_OP_INSTALL_SHORTCUT = 10017
        const val MIUI_ACTION_APP_PERM_EDITOR = "miui.intent.action.APP_PERM_EDITOR"
        const val MIUI_EXTRA_PACKAGE_NAME = "extra_pkgname"
        const val MIUI_EXTRA_PACKAGE_UID = "extra_package_uid"
    }
}
