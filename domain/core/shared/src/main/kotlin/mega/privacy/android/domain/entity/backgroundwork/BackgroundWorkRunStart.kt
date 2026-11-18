package mega.privacy.android.domain.entity.backgroundwork

/**
 * The values recorded when a background work run starts. [startedAt] is wall-clock milliseconds,
 * [bootCount] is null when the device does not report it.
 */
data class BackgroundWorkRunStart(
    val startedAt: Long,
    val startedElapsedRealtime: Long,
    val bootCount: Int?,
    val appVersionCode: Long,
)
