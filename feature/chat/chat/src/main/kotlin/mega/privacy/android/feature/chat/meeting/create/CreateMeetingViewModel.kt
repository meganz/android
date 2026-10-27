package mega.privacy.android.feature.chat.meeting.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.contact.GetMyFullNameUseCase
import mega.privacy.android.feature.chat.meeting.create.model.CreateMeetingUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * View model for the create meeting screen. It supplies the name of the user for the default
 * meeting name. The meeting onboarding view model controls the microphone, the camera and the
 * speaker.
 */
@HiltViewModel
internal class CreateMeetingViewModel @Inject constructor(
    private val getMyFullNameUseCase: GetMyFullNameUseCase,
) : ViewModel() {

    /**
     * UI state of the create meeting screen.
     */
    val uiState: StateFlow<CreateMeetingUiState> by lazy(LazyThreadSafetyMode.NONE) {
        flow<CreateMeetingUiState> {
            emit(CreateMeetingUiState.Data(myFullName = getMyFullNameUseCase()))
        }.catch {
            Timber.e(it, "Failed to get my full name")
            emit(CreateMeetingUiState.Data(myFullName = null))
        }.asUiStateFlow(viewModelScope, CreateMeetingUiState.Loading)
    }
}
