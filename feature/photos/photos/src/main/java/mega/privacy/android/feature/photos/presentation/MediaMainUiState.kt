package mega.privacy.android.feature.photos.presentation

/**
 * UI state for Media Main Screen
 */
data class MediaMainUiState(
    val isTimelineRevampEnabled: Boolean? = null,
    val isTimelinePinchToZoomEnabled: Boolean? = null,
    /**
     * Resolved once when Media opens, because a dropped connection must not clear loaded media.
     * Camera uploads cannot be turned on without a connection, so its onboarding page is withheld.
     */
    val isOfflineMode: Boolean = false,
)