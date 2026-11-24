package mega.privacy.android.domain.entity.backgroundwork

import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason

/**
 * The device and process state when a background work run starts.
 *
 * @property isColdStart True when the process started less than 30 seconds before the run.
 * @property sdk The Android API level.
 */
data class BackgroundWorkRunConditions(
    val executionState: BackgroundExecutionState,
    val isCharging: Boolean,
    val lastExit: ProcessExitReason,
    val isColdStart: Boolean,
    val sdk: Int,
    val networkConstraint: BackgroundWorkNetworkConstraint,
)
