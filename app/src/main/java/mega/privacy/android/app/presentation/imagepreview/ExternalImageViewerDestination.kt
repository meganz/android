package mega.privacy.android.app.presentation.imagepreview

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key as composeKey
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.slideshow.SlideshowActivity
import mega.privacy.android.app.presentation.imagepreview.view.ImagePreviewScreen
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ExternalImageViewerNavKey
import mega.privacy.android.navigation.destination.LoginNavKey
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.mobile.analytics.event.PlaySlideshowMenuToolbarEvent

/**
 * Shows an image that another app sent to MEGA, as a destination of the MegaActivity that received
 * it, as the PDF viewer does.
 *
 * Login and "Save to Cloud Drive" are destinations of the same back stack, so that Back from them
 * returns to the image. Back from the image closes the activity, so that the user returns to the app
 * that sent the image.
 */
internal fun EntryProviderScope<NavKey>.externalImageViewerScreen(
    navigationHandler: NavigationHandler,
) {
    entry<ExternalImageViewerNavKey> { key ->
        ExternalImageViewerRoute(key = key, navigationHandler = navigationHandler)
    }
}

@Composable
private fun ExternalImageViewerRoute(
    key: ExternalImageViewerNavKey,
    navigationHandler: NavigationHandler,
) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val externalImageViewModel =
        hiltViewModel<ExternalImageViewerViewModel, ExternalImageViewerViewModel.Factory>(
            creationCallback = { it.create(key) }
        )
    val entryViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val imagePreviewViewModelStoreOwner = remember(entryViewModelStoreOwner) {
        ArgsViewModelStoreOwner(
            delegate = entryViewModelStoreOwner,
            args = externalImageViewModel.imagePreviewArgs,
        )
    }
    val viewModel = hiltViewModel<ImagePreviewViewModel>(imagePreviewViewModelStoreOwner)
    val snackbarHostState = remember { SnackbarHostState() }
    val closeViewer: () -> Unit = { activity?.finish() ?: navigationHandler.back() }

    BackHandler(onBack = closeViewer)

    // A chat that the user sends the image to opens in ChatActivity, and the chat destination
    // leaves the back stack at once. The viewer is then composed again while this activity is
    // stopped, and the fade-in of the image stops after its first frame, so the image stays at
    // about 10% opacity. In this case only, the viewer is composed again when the activity
    // starts, so that the fade-in runs. A viewer composed while started keeps its zoom.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var restartCount by remember { mutableIntStateOf(0) }
    var isComposedWhileStopped by remember {
        mutableStateOf(!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (isComposedWhileStopped) {
            isComposedWhileStopped = false
            restartCount++
        }
    }

    OriginalTheme(isDark = isSystemInDarkTheme()) {
        composeKey(restartCount) {
            ImagePreviewScreen(
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
                onClickBack = closeViewer,
                // The external source shows one image, so there is no video to play and no
                // node to edit or to show information for.
                onClickVideoPlay = {},
                onClickEdit = {},
                onClickInfo = {},
                onClickSlideshow = {
                    Analytics.tracker.trackEvent(PlaySlideshowMenuToolbarEvent)
                    context.startActivity(
                        Intent(context, SlideshowActivity::class.java)
                            .putExtras(externalImageViewModel.imagePreviewArgs)
                            .putExtra(
                                PARAMS_CURRENT_IMAGE_NODE_ID_VALUE,
                                viewModel.state.value.currentImageNode?.id?.longValue,
                            )
                    )
                },
                onUploadToCloudDrive = {
                    // The upload reads the copy, because the read grant of the original uri can
                    // be removed before the upload completes.
                    externalImageViewModel.onSaveToCloudDrive()
                    navigationHandler.navigate(
                        ShareFilesToMegaNavKey(listOf(UriPath(key.copyUri)))
                    )
                    // The navigation handler queues the upload while the user is logged out, but
                    // it shows login only when the back stack is empty. Login must be pushed
                    // here, so that Back from login returns to the image.
                    if (!viewModel.state.value.isLoggedIn) {
                        navigationHandler.navigate(LoginNavKey())
                    }
                },
            )
        }
    }
}

/**
 * Gives [args] to the [androidx.lifecycle.SavedStateHandle] of the view models that it creates, as
 * the intent extras do for a view model of an activity.
 */
private class ArgsViewModelStoreOwner(
    private val delegate: ViewModelStoreOwner,
    private val args: Bundle,
) : ViewModelStoreOwner by delegate, HasDefaultViewModelProviderFactory {

    private val delegateFactoryOwner = delegate as HasDefaultViewModelProviderFactory

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = delegateFactoryOwner.defaultViewModelProviderFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras(delegateFactoryOwner.defaultViewModelCreationExtras).apply {
            set(DEFAULT_ARGS_KEY, args)
        }
}
