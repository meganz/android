package mega.privacy.android.feature.photos.presentation.timeline

import mega.privacy.android.domain.entity.photos.FilterMediaType
import mega.privacy.android.feature.photos.model.FilterMediaSource

data class TimelineTabActionUiState(
    val isReady: Boolean = false,
    val normalModeItem: TimelineTabNormalModeActionUiState = TimelineTabNormalModeActionUiState(),
)

data class TimelineTabNormalModeActionUiState(
    val enableSort: Boolean = true,
)

data class TimelineFilterUiState(
    val isRemembered: Boolean = false,
    val mediaType: FilterMediaType = FilterMediaType.ALL_MEDIA,
    val mediaSource: FilterMediaSource = FilterMediaSource.AllPhotos,
)
