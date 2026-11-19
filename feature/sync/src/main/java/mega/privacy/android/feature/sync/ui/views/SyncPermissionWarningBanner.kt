package mega.privacy.android.feature.sync.ui.views

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import mega.android.core.ui.components.banner.InlineWarningBanner
import mega.privacy.android.feature.sync.R
import timber.log.Timber

/**
 * Battery optimisation banner shown on top of the sync list while the app is not exempt.
 *
 * @param isBackgroundRestricted True opens App info, where the user can remove the background
 * restriction. False opens the battery optimisation request.
 */
@Composable
internal fun SyncPermissionWarningBanner(
    isBackgroundRestricted: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    InlineWarningBanner(
        body = stringResource(id = R.string.sync_battery_optimisation_banner),
        showCancelButton = false,
        modifier = modifier.clickable {
            runCatching { context.startActivity(batterySettingsIntent(context, isBackgroundRestricted)) }
                .onFailure { Timber.e(it, "Failed to open the battery settings") }
        },
    )
}

@SuppressLint("BatteryLife")
private fun batterySettingsIntent(context: Context, isBackgroundRestricted: Boolean): Intent {
    val action = if (isBackgroundRestricted) {
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
    } else {
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
    }
    return Intent(action)
        .setData("package:${context.packageName}".toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
