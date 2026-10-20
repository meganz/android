package mega.privacy.android.app.components.chatsession

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.app.components.session.navigateToRefreshSession
import mega.privacy.android.shared.original.core.ui.controls.text.MegaText
import mega.privacy.android.shared.original.core.ui.preview.BooleanProvider
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import timber.log.Timber

/**
 * Session container, check session is ready or not.
 * If not, navigate to login page.
 *
 * @param optimistic If true, assumes that the SDK session exists while waiting for a response. That way it starts showing the content immediately
 * @param allowAnonymous If true, a missing session initialises the chat in anonymous mode instead of navigating to login. Used for pages that work without a session, such as Preview Chat.
 * @param loadingView Composable function that will be shown while waiting for the check session result. Use { DefaultLoadingSessionView() } for basic implementation.
 * @param content
 */
@Composable
internal fun ChatSessionContainer(
    viewModel: ChatSessionViewModel = hiltViewModel(),
    optimistic: Boolean = false,
    allowAnonymous: Boolean = false,
    loadingView: @Composable () -> Unit = { },
    content: @Composable () -> Unit,
) {
    LifecycleEventEffect(event = Lifecycle.Event.ON_RESUME) {
        viewModel.checkChatSession(optimistic = optimistic, allowAnonymous = allowAnonymous)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val context = LocalActivity.current

    LaunchedEffect(state) {
        if (state.sessionState is ChatSessionState.Invalid) {
            Timber.d("Chat session not valid. Navigating to login")
            navigateToRefreshSession(context)
        }
    }

    if (state.sessionState is ChatSessionState.Valid) {
        Timber.d("Chat session is valid. Displaying content")
        content()
    } else if (state.sessionState is ChatSessionState.Pending) {
        loadingView()
    }
}

@Composable
@CombinedThemePreviews
private fun ChatSessionContainerPreview(
    @PreviewParameter(BooleanProvider::class) optimistic: Boolean,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        ChatSessionContainer(optimistic = optimistic) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MegaText("Content", TextColor.Primary)
            }
        }
    }
}