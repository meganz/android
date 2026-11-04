package mega.privacy.android.app.presentation.sessiontransfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import mega.privacy.android.app.presentation.sessiontransfer.model.SessionTransferLinkState
import mega.privacy.android.app.presentation.sessiontransfer.model.SessionTransferTarget
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.login.GetSessionTransferURLUseCase
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Creates session transfer links for any web host, so that QA can sign in to a web test
 * environment with the session of the app
 */
@HiltViewModel
internal class SessionTransferTestViewModel @Inject constructor(
    private val getSessionTransferURLUseCase: GetSessionTransferURLUseCase,
) : ViewModel() {

    private val linkState =
        MutableStateFlow<SessionTransferLinkState>(SessionTransferLinkState.Idle)
    private var linkJob: Job? = null

    /**
     * State of the session transfer link
     */
    val uiState: StateFlow<SessionTransferLinkState> by lazy(LazyThreadSafetyMode.NONE) {
        linkState.asUiStateFlow(viewModelScope, SessionTransferLinkState.Idle)
    }

    /**
     * Creates a session transfer link for [input]. A new request replaces a request that is not
     * complete.
     *
     * @param input Full web link, for example "https://test.developers.mega.co.nz/d", or a path on
     * the SDK host, for example "mtool"
     */
    fun createLink(input: String) {
        val target = SessionTransferTarget.parse(input)
        linkJob?.cancel()
        // Launch in `viewModelScope`, not in the upstream flow of `uiState`, so that the request
        // completes while the screen is in the background.
        linkJob = viewModelScope.launch {
            linkState.value = SessionTransferLinkState.Loading
            linkState.value = runCatching { getSessionTransferURLUseCase(target.path) }
                .onFailure { if (it is CancellationException) throw it }
                .fold(
                    onSuccess = { SessionTransferLinkState.Ready(target.retarget(it)) },
                    onFailure = {
                        Timber.e(it, "Failed to create the session transfer URL")
                        SessionTransferLinkState.Failed
                    },
                )
        }
    }
}
