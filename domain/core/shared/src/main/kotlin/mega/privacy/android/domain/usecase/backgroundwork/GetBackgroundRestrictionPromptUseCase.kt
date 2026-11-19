package mega.privacy.android.domain.usecase.backgroundwork

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.entity.backgroundwork.BackgroundRestriction
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject
import kotlin.time.Duration.Companion.days

/**
 * Decides whether to ask the user to remove the system restriction that delays Camera Uploads,
 * and which restriction to remove.
 *
 * Only Camera Uploads runs are counted, so Sync never causes this prompt.
 */
class GetBackgroundRestrictionPromptUseCase @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase,
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
    private val environmentRepository: EnvironmentRepository,
) {

    /**
     * Invoke
     *
     * @return The restriction to remove, or null when the prompt must not show.
     */
    suspend operator fun invoke(): BackgroundRestriction? {
        if (!getFeatureFlagValueUseCase(ApiFeatures.BackgroundRestrictionPrompt)) return null
        if (!isCameraUploadsEnabledUseCase()) return null
        val now = environmentRepository.now
        if (backgroundWorkRunTimingRepository.getLongLateCount(now) < PROMPT_LONG_LATE_COUNT) {
            return null
        }
        if (isSnoozed(now)) return null
        val state = environmentRepository.getBackgroundExecutionState()
        return when {
            state.isBackgroundRestricted -> BackgroundRestriction.BackgroundRestricted
            !state.isIgnoringBatteryOptimizations -> BackgroundRestriction.BatteryOptimised
            else -> null
        }
    }

    // A dismissal time after now was written while the clock was ahead. It is treated as
    // expired so that a clock set back cannot hide the prompt for longer than the snooze.
    private suspend fun isSnoozed(now: Long): Boolean {
        val dismissedAt = backgroundWorkRunTimingRepository.monitorPromptDismissedAt().first()
            ?: return false
        return dismissedAt <= now && now - dismissedAt <= PROMPT_SNOOZE_MILLIS
    }

    companion object {
        /**
         * Long-late Camera Uploads runs in the current 7-day window that show the prompt.
         */
        const val PROMPT_LONG_LATE_COUNT = 3

        /**
         * Time after a dismissal during which the prompt does not show.
         */
        val PROMPT_SNOOZE_MILLIS = 30.days.inWholeMilliseconds
    }
}
