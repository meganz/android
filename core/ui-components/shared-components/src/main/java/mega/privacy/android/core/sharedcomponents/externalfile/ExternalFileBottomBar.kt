package mega.privacy.android.core.sharedcomponents.externalfile

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.surface.CardSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Bottom bar shown when a viewer opens a file that another app sent to MEGA. Exposes the
 * upload-to-Cloud-Drive action. Overlays the content and applies its own [navigationBarsPadding].
 *
 * @param onUploadToCloudDrive Callback invoked when the upload button is pressed
 * @param modifier Modifier for the composable
 */
@Composable
fun ExternalFileBottomBar(
    onUploadToCloudDrive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CardSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RectangleShape,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        surfaceColor = SurfaceColor.PageBackground,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            PrimaryFilledButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(sharedR.string.photos_save_to_cloud_drive_button_text),
                onClick = onUploadToCloudDrive,
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun PreviewExternalFileBottomBar() {
    AndroidThemeForPreviews {
        ExternalFileBottomBar(onUploadToCloudDrive = {})
    }
}
