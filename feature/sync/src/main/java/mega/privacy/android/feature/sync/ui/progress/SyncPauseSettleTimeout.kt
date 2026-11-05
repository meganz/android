package mega.privacy.android.feature.sync.ui.progress

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How long a pause or resume tap keeps its optimistic action while the syncs change state. */
internal val TOGGLE_SETTLE_TIMEOUT = 5.seconds

/** How long after a pause or resume tap further taps are ignored, so that a fast double tap counts once. */
internal val TOGGLE_TAP_GUARD = 500.milliseconds
