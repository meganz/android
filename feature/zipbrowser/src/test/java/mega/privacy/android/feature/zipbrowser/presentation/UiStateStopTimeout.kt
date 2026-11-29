package mega.privacy.android.feature.zipbrowser.presentation

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The stop timeout of `asUiStateFlow`. When the screen stays in the background for this time,
 * `uiState` stops collecting its upstream flows.
 */
internal val UI_STATE_STOP_TIMEOUT = 5.seconds

/**
 * The time that a test advances so that `uiState` stops collecting its upstream flows.
 */
internal val PAST_UI_STATE_STOP_TIMEOUT = UI_STATE_STOP_TIMEOUT + 1.milliseconds
