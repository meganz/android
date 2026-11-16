package mega.privacy.android.app.mediaplayer.miniplayer

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.mediaplayer.service.AudioPlayerService
import mega.privacy.android.app.presentation.search.view.MiniAudioPlayerView
import mega.privacy.android.app.utils.CallUtil
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerScreenNavKey
import mega.privacy.android.feature.mediaplayer.presentation.miniplayer.AudioMiniPlayerRoute
import mega.privacy.android.navigation.contract.state.LocalNavigationRailVisible
import mega.privacy.android.shared.original.core.ui.theme.extensions.conditional
import mega.privacy.mobile.analytics.event.AudioMiniPlayerClosePressedEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerOpenedFullPlayerEvent
import java.util.UUID

/**
 * The key a mini player host records its bar under, and that a launch started from [activity]
 * is matched against. The instance, not the class: two instances of one activity class can be
 * alive at once, and a launch must be answered by the bar of the screen it came from.
 */
internal fun hostKeyOf(activity: Activity): String =
    "${activity.javaClass.name}@${System.identityHashCode(activity)}"

/**
 * The mini player a host should place: the Compose bar for the revamped player, the Media3
 * `PlayerView` bar for the legacy one.
 *
 * Only one of the two is ever composed. Both open their own `MediaController` against the same
 * session, so composing both would show two bars playing the same audio.
 *
 * @param modifier Modifier.
 * @param lifecycleOwner Owner the legacy bar observes; unused by the Compose bar, which follows
 * the composition.
 * @param onVisibilityChanged Called whenever the bar appears or disappears, so a host can adjust
 * the layout around it.
 * @param applyNavigationBarsPadding Inset the bar from the system navigation bar while visible,
 * for hosts where nothing below it already does so.
 */
@Composable
fun MiniAudioPlayerHost(
    modifier: Modifier = Modifier,
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
    onVisibilityChanged: ((Boolean) -> Unit)? = null,
    applyNavigationBarsPadding: Boolean = false,
) {
    val activity = LocalActivity.current as? ComponentActivity
    if (activity == null) {
        // The Compose bar has to be scoped to an activity to keep one MediaController per host.
        // The Media3 bar needs no activity, so falling back to it keeps the mini player working
        // instead of dropping it silently.
        // It records no visibility, so a launch started from such a screen matches no record
        // and opens the full-screen player.
        MiniAudioPlayerView(
            modifier = modifier,
            lifecycleOwner = lifecycleOwner,
            onVisibilityChanged = onVisibilityChanged,
            applyNavigationBarsPadding = applyNavigationBarsPadding,
        )
        return
    }

    val viewModel = hiltViewModel<MiniAudioPlayerHostViewModel>(activity)
    val isComposeBarEnabled by viewModel.isComposeMiniPlayerEnabled.collectAsStateWithLifecycle()

    var isBarOnScreen by remember { mutableStateOf(false) }
    val reportVisibility: (Boolean) -> Unit = remember(onVisibilityChanged) {
        { visible ->
            isBarOnScreen = visible
            onVisibilityChanged?.invoke(visible)
        }
    }
    val hostKey = remember(activity) { hostKeyOf(activity) }
    val instanceId = remember { UUID.randomUUID().toString() }
    // Keyed on the composition, not on the lifecycle: opening a file pushes a destination
    // before the launch is routed, and that pauses this host, while the bar is still there.
    DisposableEffect(hostKey, instanceId, isBarOnScreen) {
        viewModel.onBarVisibilityChanged(hostKey, instanceId, isBarOnScreen)
        onDispose { viewModel.onBarVisibilityChanged(hostKey, instanceId, visible = false) }
    }

    when (isComposeBarEnabled) {
        null -> Unit

        true -> ComposeMiniAudioPlayer(
            activity = activity,
            modifier = modifier,
            onVisibilityChanged = reportVisibility,
            applyNavigationBarsPadding = applyNavigationBarsPadding,
        )

        false -> MiniAudioPlayerView(
            modifier = modifier,
            lifecycleOwner = lifecycleOwner,
            onVisibilityChanged = reportVisibility,
            applyNavigationBarsPadding = applyNavigationBarsPadding,
        )
    }
}

/**
 * Supplies the revamped bar with the behaviour that only the app module can reach: the
 * full-screen player destination and stopping the playback service.
 *
 * [AudioMiniPlayerRoute] resolves its ViewModel from the nearest owner and opens a
 * `MediaController` per instance, so the activity is provided as the owner here. A host inside a
 * navigation entry would otherwise reconnect the controller on every destination change.
 */
@Composable
private fun ComposeMiniAudioPlayer(
    activity: ComponentActivity,
    modifier: Modifier,
    onVisibilityChanged: ((Boolean) -> Unit)?,
    applyNavigationBarsPadding: Boolean,
) {
    val context = LocalContext.current
    val isNavigationRailVisible = LocalNavigationRailVisible.current

    CompositionLocalProvider(LocalViewModelStoreOwner provides activity) {
        AudioMiniPlayerRoute(
            onPlayerClicked = {
                if (!CallUtil.participatingInACall()) {
                    Analytics.tracker.trackEvent(AudioMiniPlayerOpenedFullPlayerEvent)
                    context.startActivity(
                        MegaActivity.getIntentWithExtraDestinations(
                            context,
                            listOf(AudioPlayerScreenNavKey(AudioPlayerScreenNavKey.RESUME_LAUNCH_ID)),
                            bringToFront = true,
                        ).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            )
                        }
                    )
                }
            },
            onCloseClicked = {
                Analytics.tracker.trackEvent(AudioMiniPlayerClosePressedEvent)
                AudioPlayerService.stopAudioPlayer(context)
            },
            onVisibilityChanged = onVisibilityChanged,
            modifier = modifier.conditional(
                isNavigationRailVisible || applyNavigationBarsPadding
            ) { navigationBarsPadding() },
        )
    }
}
