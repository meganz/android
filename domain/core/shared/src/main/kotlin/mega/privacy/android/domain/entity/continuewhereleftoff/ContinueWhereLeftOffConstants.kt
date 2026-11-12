package mega.privacy.android.domain.entity.continuewhereleftoff

import java.util.concurrent.TimeUnit

/**
 * Audio/video items within this many milliseconds of completion are considered effectively
 * watched-through and are excluded from the Continue Where Left Off carousel.
 *
 * Two seconds comes from AND-21215.
 */
val CWLO_NEAR_COMPLETION_THRESHOLD_MS: Long = TimeUnit.SECONDS.toMillis(2)

/**
 * Whether [remainingMs] of playback is little enough that the item counts as played through.
 *
 * Both the write side, which drops the position and the carousel entry together, and the read
 * side, which offers a position the user asked to continue from, must answer this the same way;
 * sharing the comparison is what stops the two drifting apart at the boundary.
 */
fun isPlayedThrough(remainingMs: Long): Boolean = remainingMs < CWLO_NEAR_COMPLETION_THRESHOLD_MS

/**
 * An audio/video item must be played past this position before it is added to the Continue
 * Where Left Off carousel. Items that were only briefly opened (<= 15 seconds) are not
 * considered resumable and are not surfaced back to the user.
 */
val CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS: Long = TimeUnit.SECONDS.toMillis(15)

/**
 * Document items (PDF, text editor) read to at least this fraction of their length are
 * considered effectively read-through and are excluded from the Continue Where Left Off
 * carousel, mirroring [CWLO_NEAR_COMPLETION_THRESHOLD_MS] for audio/video.
 */
const val CWLO_NEAR_COMPLETION_FRACTION: Float = 0.9f

/**
 * Audio items with this much (or less) playback remaining are not resumed silently, because
 * long-form audio (podcasts, audiobooks) commonly ends with outros the user should not have to
 * sit through. An explicit request to continue the item resumes it anyway, as long as the
 * position was kept. Whether it was kept, and whether the item stays in the Continue Where Left
 * Off carousel, is decided by [CWLO_NEAR_COMPLETION_THRESHOLD_MS].
 */
val AUDIO_RESUME_FINISHED_THRESHOLD_MS: Long = TimeUnit.SECONDS.toMillis(30)

/**
 * Interval at which the playing audio or video item's position is persisted to storage. Position
 * loss on a hard kill or crash is bounded by this; session-ending events (pause, stop, seek, track
 * change, app backgrounding) force an immediate save on top of the periodic one.
 */
val PLAYBACK_INFO_SAVE_INTERVAL_MS: Long = TimeUnit.SECONDS.toMillis(3)

/**
 * Only audio items longer than this are silently resumed from their saved playback position
 * when reopened; shorter items always restart from the beginning.
 *
 * The six-minute floor is a product requirement, not a tuning heuristic: silent resume is meant
 * for long-form audio such as podcasts and audiobooks, not for music. Change it only with
 * product sign-off.
 */
val AUDIO_RESUME_MINIMUM_DURATION_MS: Long = TimeUnit.MINUTES.toMillis(6)
