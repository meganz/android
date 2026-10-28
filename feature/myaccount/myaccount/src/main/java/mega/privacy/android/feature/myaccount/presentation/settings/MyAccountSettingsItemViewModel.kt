package mega.privacy.android.feature.myaccount.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.usecase.GetAccountDetailsUseCase
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.MonitorMyAvatarFile
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.feature.myaccount.presentation.settings.mapper.MyAccountSettingsItemUiStateMapper
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of the My account item on the settings landing screen.
 */
@HiltViewModel
internal class MyAccountSettingsItemViewModel @Inject constructor(
    private val getAccountDetailsUseCase: GetAccountDetailsUseCase,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val monitorMyAvatarFile: MonitorMyAvatarFile,
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase,
    private val getMyAvatarColorUseCase: GetMyAvatarColorUseCase,
    private val myAccountSettingsItemUiStateMapper: MyAccountSettingsItemUiStateMapper,
) : ViewModel() {

    val uiState: StateFlow<MyAccountSettingsItemUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorUserUpdates()
                .filter { it in nameAndEmailChanges }
                .onStart { emit(UserChanges.Firstname) }
                .map { getAccountDetailsUseCase(forceRefresh = false) },
            monitorMyAvatarFile()
                .onStart {
                    emit(runCatching { getMyAvatarFileUseCase(isForceRefresh = false) }.getOrNull())
                    emit(runCatching { getMyAvatarFileUseCase(isForceRefresh = true) }.getOrNull())
                }
                .catch { Timber.e(it, "Failed to monitor the avatar file") },
        ) { userAccount, avatarFile ->
            val avatarColor = runCatching { getMyAvatarColorUseCase() }.getOrDefault(0)
            myAccountSettingsItemUiStateMapper(
                userAccount = userAccount,
                avatarFile = avatarFile,
                avatarColor = avatarColor,
            )
        }.filterNotNull()
            .catch { Timber.e(it, "Failed to load the My account settings item") }
            .asUiStateFlow(viewModelScope, MyAccountSettingsItemUiState.Loading)
    }

    private val nameAndEmailChanges =
        setOf(UserChanges.Firstname, UserChanges.Lastname, UserChanges.Email)
}
