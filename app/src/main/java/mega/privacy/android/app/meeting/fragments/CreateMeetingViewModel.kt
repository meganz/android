package mega.privacy.android.app.meeting.fragments

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import mega.privacy.android.app.R
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.contact.GetMyFullNameUseCase
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class CreateMeetingViewModel @Inject constructor(
    private val getMyFullNameUseCase: GetMyFullNameUseCase,
) : ViewModel() {

    private val _meetingName = MutableStateFlow("")

    /**
     * Current text of the meeting name field. It is empty until the user types a name, and holds
     * the default name if the user creates the meeting with an empty name.
     */
    val meetingName: StateFlow<String> = _meetingName.asStateFlow()

    /**
     * Full name of the current user, null until it has been loaded
     */
    val myFullName: StateFlow<String?> by lazy(LazyThreadSafetyMode.NONE) {
        flow { emit(getMyFullNameUseCase()) }
            .catch { Timber.e(it, "Failed to get my full name") }
            .asUiStateFlow(viewModelScope, null)
    }

    /**
     * Sets the default value of meetingName
     */
    fun initMeetingName() {
        _meetingName.value = ""
    }

    /**
     * Sets value of meetingName
     */
    fun updateMeetingName(newName: String) {
        _meetingName.value = newName
    }

    /**
     * Sets the default value of hint
     *
     * @return the string of default meetingName
     */
    fun initHintMeetingName(context: Context): String {
        return context.getString(
            R.string.type_meeting_name, myFullName.value
        )
    }
}
