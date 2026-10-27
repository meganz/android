package mega.privacy.android.app.mediaplayer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.app.mediaplayer.miniplayer.hostKeyOf
import mega.privacy.android.app.mediaplayer.service.AudioPlayerService
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerCurrentLaunch
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerSessionSignals
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerScreenNavKey
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decides, for a built media-player [Intent] targeting the audio player, whether it should open as
 * the Compose single-activity route instead of launching [AudioPlayerActivity] as a standalone
 * Activity.
 *
 * When [ApiFeatures.AudioPlayerRevamp] is enabled and the Intent targets [AudioPlayerActivity],
 * the launch payload is stashed in [AudioPlayerLaunchSourceHolder] and an [AudioPlayerScreenNavKey]
 * is returned. Otherwise null is returned and the caller falls back to startActivity.
 *
 * A launch does not always need a screen: [playInVisibleMiniPlayer] answers it from the running
 * session while a mini player is on display, which is why callers ask it first.
 */
@Singleton
class Nav3AudioPlayerRouteLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val launchSourceHolder: AudioPlayerLaunchSourceHolder,
    private val sessionSignals: AudioPlayerSessionSignals,
    private val currentLaunch: AudioPlayerCurrentLaunch,
) {
    /**
     * Hands [intent] to the running playback session instead of opening the full-screen player,
     * and reports whether it did.
     *
     * Tapping another audio file while a mini player is on screen is a request to change the
     * track, not to leave the screen the user is on: the service takes the same launch intent
     * the player screen would have passed it, and the bar follows the new queue.
     *
     * Asked before [routeOrNull], which stores the intent for a route entry to pick up; an
     * intent stored for a route that is never navigated to is never claimed.
     *
     * @param launchContext the context the launch was started from, which identifies the screen
     * whose mini player would show the change. A context that belongs to no activity answers no.
     */
    suspend fun playInVisibleMiniPlayer(launchContext: Context, intent: Intent): Boolean {
        if (!targetsAudioPlayer(intent)) return false
        // The screen the launch came from, not any screen: a bar in a background activity would
        // leave this one with the audio changed and nothing on it to account for the tap.
        val hostKey = launchHostKeyOf(launchContext) ?: return false
        if (!sessionSignals.isMiniPlayerVisibleIn(hostKey)) return false
        // The visibility record can outlive the session it describes. Starting the service to
        // hand it a launch would create the session the bar only appeared to have, leaving the
        // user on a screen with nothing to show for the tap. The service can still stop between
        // this read and the start below, which is a narrow window this cannot close.
        if (!AudioPlayerService.isRunning) return false
        // Last, because it suspends: reading the screen's state after an await would describe
        // the screen as it is once the answer arrives, not as it was when the user tapped.
        if (!isRevampEnabled()) return false
        val extras = intent.extras ?: return false
        val serviceIntent = Intent(context, AudioPlayerService::class.java)
        serviceIntent.putExtras(extras)
        serviceIntent.setDataAndType(intent.data, intent.type)
        val started = runCatching { AudioPlayerService.start(context, serviceIntent) }
            .onFailure { Timber.e(it, "Failed to hand the launch to the audio player service") }
            .isSuccess
        // The player screen describes the launch it was opened with, and this one never opened
        // it. Recorded here, the screen adopts it whenever the user does open it.
        if (started) currentLaunch.record(intent)
        return started
    }

    suspend fun routeOrNull(intent: Intent): NavKey? {
        if (!isRevampEnabled() || !targetsAudioPlayer(intent)) {
            return null
        }

        val launchId = UUID.randomUUID().toString()
        launchSourceHolder.put(launchId, intent)
        return AudioPlayerScreenNavKey(launchId)
    }

    /**
     * The key the mini player host of [context]'s activity records its bar under, or null when
     * the context belongs to no activity.
     */
    private fun launchHostKeyOf(context: Context): String? {
        var current: Context? = context
        while (current != null) {
            if (current is Activity) return hostKeyOf(current)
            current = (current as? ContextWrapper)?.baseContext
        }
        return null
    }

    private suspend fun isRevampEnabled(): Boolean = runCatching {
        getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)
    }.getOrDefault(false)

    internal fun targetsAudioPlayer(intent: Intent): Boolean =
        intent.component?.className == AudioPlayerActivity::class.java.name
}
