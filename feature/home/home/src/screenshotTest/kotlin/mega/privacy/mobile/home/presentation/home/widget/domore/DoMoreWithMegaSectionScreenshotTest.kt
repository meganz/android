package mega.privacy.mobile.home.presentation.home.widget.domore

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.tools.screenshot.PreviewTest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

class DoMoreWithMegaSectionScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun DoMoreWithMegaSectionDefault() {
        AndroidThemeForPreviews {
            DoMoreWithMegaSection(
                items = listOf(
                    item(
                        DoMoreWithMegaItem.Identifier.CameraUploads,
                        IconPack.Medium.Thin.Outline.Camera,
                        sharedR.string.home_do_more_with_mega_camera_uploads,
                    ),
                    item(
                        DoMoreWithMegaItem.Identifier.AddSync,
                        IconPack.Medium.Thin.Outline.Sync01,
                        sharedR.string.home_do_more_with_mega_add_sync,
                    ),
                    item(
                        DoMoreWithMegaItem.Identifier.ScanDocument,
                        IconPack.Medium.Thin.Outline.FileScan,
                        sharedR.string.home_do_more_with_mega_scan_document,
                    ),
                    item(
                        DoMoreWithMegaItem.Identifier.CreateAlbum,
                        IconPack.Medium.Thin.Outline.Image01,
                        sharedR.string.home_do_more_with_mega_create_album,
                    ),
                ),
                onItemClick = {},
            )
        }
    }

    private fun item(
        identifier: DoMoreWithMegaItem.Identifier,
        icon: ImageVector,
        labelRes: Int,
    ) = object : DoMoreWithMegaItem {
        override val identifier = identifier
        override val icon = icon
        override val labelRes = labelRes
        override val monitorVisibility: Flow<Boolean> = flowOf(true)
    }
}
