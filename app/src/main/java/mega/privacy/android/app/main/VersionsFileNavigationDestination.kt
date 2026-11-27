package mega.privacy.android.app.main

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.versions.VersionsFileComposeActivity
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.VersionsFileNavKey

/**
 * Registers the [VersionsFileNavKey] destination. [ApiFeatures.VersionsFileComposeUI] selects
 * [VersionsFileComposeActivity] (flag on) or the legacy [VersionsFileActivity] (flag off).
 */
fun EntryProviderScope<NavKey>.versionsFileScreen(
    removeDestination: () -> Unit,
) {
    entry<VersionsFileNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        VersionsFileEntry(nodeHandle = key.nodeHandle, removeDestination = removeDestination)
    }
}

/**
 * Starts the versions screen of the file with [nodeHandle], then calls [removeDestination].
 */
@Composable
private fun VersionsFileEntry(
    nodeHandle: Long,
    removeDestination: () -> Unit,
) {
    FeatureFlagGate(
        feature = ApiFeatures.VersionsFileComposeUI,
        disabled = {
            StartVersionsActivity(removeDestination) { context ->
                Intent(context, VersionsFileActivity::class.java)
                    .putExtra(Constants.HANDLE, nodeHandle)
            }
        },
        enabled = {
            StartVersionsActivity(removeDestination) { context ->
                VersionsFileComposeActivity.getIntent(context, nodeHandle)
            }
        },
    )
}

@Composable
private fun StartVersionsActivity(
    removeDestination: () -> Unit,
    createIntent: (Context) -> Intent,
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        context.startActivity(createIntent(context))
        removeDestination()
    }
}
