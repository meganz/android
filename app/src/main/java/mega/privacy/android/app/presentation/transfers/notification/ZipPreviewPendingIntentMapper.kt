package mega.privacy.android.app.presentation.transfers.notification

import android.app.PendingIntent
import android.content.Context
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.destination.LegacyZipBrowserNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import java.io.File
import javax.inject.Inject

/**
 * Maps a downloaded zip file to the [PendingIntent] that opens the file in the zip browser.
 */
class ZipPreviewPendingIntentMapper @Inject constructor(
    private val megaNavigator: MegaNavigator,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    /**
     * Invoke
     *
     * @param context the Context that creates the [PendingIntent]
     * @param zipFile the downloaded zip file
     * @return a [PendingIntent] to [ZipBrowserNavKey] when [ApiFeatures.ZipBrowserRevamp] is
     * enabled, otherwise to [LegacyZipBrowserNavKey]. A failed flag read opens
     * [LegacyZipBrowserNavKey].
     */
    suspend operator fun invoke(context: Context, zipFile: File): PendingIntent {
        val isRevampEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)
        }.getOrDefault(false)
        return megaNavigator.getPendingIntentWithDestination(
            context = context,
            singleActivityDestination = {
                if (isRevampEnabled) {
                    ZipBrowserNavKey(
                        zipFilePath = zipFile.absolutePath,
                        archiveName = zipFile.name,
                    )
                } else {
                    LegacyZipBrowserNavKey(zipFile.absolutePath)
                }
            }
        )
    }
}
