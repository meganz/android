package mega.privacy.android.app.presentation.versions.model

import androidx.annotation.DrawableRes
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.shared.nodes.model.NodeSubtitleText

/**
 * One row of the file versions list
 *
 * @property id Node id of the version
 * @property name File name of the version
 * @property subtitle Size and modification time of the version
 * @property iconRes File type icon, shown when there is no thumbnail
 * @property thumbnailData Thumbnail request, or null when the version has no thumbnail
 * @property isCurrentVersion True for the current version, which is the first item of the list
 */
data class VersionItemUiModel(
    val id: NodeId,
    val name: String,
    val subtitle: NodeSubtitleText.FileSubtitle,
    @DrawableRes val iconRes: Int,
    val thumbnailData: ThumbnailData?,
    val isCurrentVersion: Boolean,
)
