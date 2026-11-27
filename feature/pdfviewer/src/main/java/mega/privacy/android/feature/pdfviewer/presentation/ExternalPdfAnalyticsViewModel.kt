package mega.privacy.android.feature.pdfviewer.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.mobile.analytics.event.ExternalPdfOpenedEvent
import mega.privacy.mobile.analytics.event.ExternalPdfSaveToCloudDriveTappedEvent
import javax.inject.Inject

/**
 * Sends the analytics events of a PDF that another app sent to MEGA.
 *
 * The PDF viewer creates this ViewModel only for an external PDF, so a PDF from a MEGA node does
 * not send these events.
 */
@HiltViewModel
internal class ExternalPdfAnalyticsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    private val externalPdfUploadStartedTracker: ExternalPdfUploadStartedTracker,
) : ViewModel() {

    init {
        // `KEY_OPEN_TRACKED` is kept in `savedStateHandle`, so that process death does not send
        // `ExternalPdfOpenedEvent` a second time for the same open of the PDF.
        if (savedStateHandle.get<Boolean>(KEY_OPEN_TRACKED) != true) {
            savedStateHandle[KEY_OPEN_TRACKED] = true
            viewModelScope.launch {
                Analytics.tracker.trackEvent(ExternalPdfOpenedEvent(isLoggedIn()))
            }
        }
    }

    /**
     * Sends the tap event of "Save to MEGA".
     *
     * When the user is logged out, the tap shows the login prompt and does not start an upload, so
     * the upload is monitored only for a logged-in user.
     *
     * @param contentUri the uri that the other app sent
     * @param isLoggedIn true when the user is logged in at the time of the tap
     */
    fun onSaveToMegaClick(contentUri: String?, isLoggedIn: Boolean) {
        Analytics.tracker.trackEvent(ExternalPdfSaveToCloudDriveTappedEvent(isLoggedIn))
        if (isLoggedIn && contentUri != null) externalPdfUploadStartedTracker.track(contentUri)
    }

    private suspend fun isLoggedIn(): Boolean =
        runCatching { isUserLoggedInUseCase() }
            .onFailure { if (it is CancellationException) throw it }
            .getOrDefault(false)

    companion object {
        private const val KEY_OPEN_TRACKED = "external_pdf_open_tracked"
    }
}
