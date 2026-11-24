package mega.privacy.android.feature.photos.presentation.effects

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
internal fun MediaMainEffects(
    checkCameraUploadsPermissions: () -> Unit,
    checkNotificationPermission: () -> Unit,
    checkBackgroundRestriction: () -> Unit,
) {
    LifecycleResumeEffect(Unit) {
        checkCameraUploadsPermissions()
        onPauseOrDispose {}
    }

    LifecycleResumeEffect(Unit) {
        checkNotificationPermission()
        onPauseOrDispose {}
    }

    LifecycleResumeEffect(Unit) {
        checkBackgroundRestriction()
        onPauseOrDispose {}
    }
}
