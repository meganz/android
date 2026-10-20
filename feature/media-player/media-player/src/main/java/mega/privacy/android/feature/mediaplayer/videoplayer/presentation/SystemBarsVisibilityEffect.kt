package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Shows or hides the status and navigation bars, and puts them back on dispose.
 *
 * The bars follow the player controls: the live player hides them in the same step that hides
 * its control strip, so the picture is uninterrupted once the controls go.
 *
 * A swipe brings the bars back by itself; [WindowInsetsControllerCompat
 * .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE] makes that gesture transient rather than a change of
 * state, so the controls stay hidden and the bars disappear again on their own.
 *
 * Applying [visible] and restoring the bars are two effects rather than one. A single effect
 * keyed on [visible] would dispose itself on every toggle, so each hide would be preceded by a
 * show that nothing asked for.
 *
 * Lives here rather than beside the other system-bar effects in
 * `:core:ui-components:shared-components`, which is deprecated and closed to new code. Move it
 * out when a second player needs it.
 */
@Composable
internal fun SystemBarsVisibilityEffect(visible: Boolean) {
    val view = LocalView.current
    val activity = LocalActivity.current
    val insetsController = remember(activity, view) {
        activity?.window?.let { WindowCompat.getInsetsController(it, view) }
    }

    LaunchedEffect(insetsController, visible) {
        val controller = insetsController ?: return@LaunchedEffect
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(insetsController) {
        // The window belongs to a host activity that outlives the player, so the behaviour has to
        // go back as well as the bars. Set once here rather than on every toggle, because only
        // the visibility changes while the player is open.
        val originalBehavior = insetsController?.systemBarsBehavior
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            // The player is the only screen that hides them, so whatever follows expects them
            // back. Restoring on dispose keeps that true even when the player closes while the
            // controls are hidden.
            insetsController?.let { controller ->
                controller.show(WindowInsetsCompat.Type.systemBars())
                if (originalBehavior != null) controller.systemBarsBehavior = originalBehavior
            }
        }
    }
}
