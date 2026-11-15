package mega.privacy.android.feature.passcode.check

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState
import mega.privacy.android.domain.usecase.passcode.MonitorEvaluatedPasscodeLockStateUseCase
import timber.log.Timber
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PasscodeCheckViewModel @Inject constructor(
    private val monitorEvaluatedPasscodeLockStateUseCase: MonitorEvaluatedPasscodeLockStateUseCase,
) : ViewModel() {

    private val _state: MutableStateFlow<PasscodeCheckState> =
        MutableStateFlow(PasscodeCheckState.Loading)
    val state = _state.asStateFlow()

    init {
        Timber.d("PasscodeCheckViewModel initialized")
        viewModelScope.launch {
            monitorEvaluatedPasscodeLockStateUseCase()
                .onEach { Timber.d("Passcode lock state changed: $it") }
                .mapLatest { locked ->
                    if (locked) PasscodeCheckState.Locked else PasscodeCheckState.UnLocked
                }
                .logAndSwallowExceptions()
                .collectLatest {
                    _state.emit(it)
                }
        }
    }
}
