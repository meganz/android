package mega.privacy.android.feature.sync.ui.model.progress

import androidx.compose.runtime.Stable
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus

/**
 * The status line: desktop's engine label, or Preparing while the episode still counts files that the
 * engine no longer reports.
 */
@Stable
internal sealed interface SyncProgressStatusLine {

    /** Desktop's engine label. */
    data class Engine(val status: SyncEngineStatus) : SyncProgressStatusLine

    /** The episode still has [filesLeft] files while the engine status is `UpToDate`. */
    data class Preparing(val filesLeft: Int) : SyncProgressStatusLine
}
