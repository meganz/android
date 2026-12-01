package mega.privacy.android.app.presentation.editProfile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetAccountDetailsUseCase
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.MonitorMyAvatarFile
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.domain.usecase.chat.GetCurrentUserStatusUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserFirstName
import mega.privacy.android.domain.usecase.contact.GetCurrentUserLastName
import mega.privacy.android.domain.usecase.contact.MonitorMyChatOnlineStatusUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.offline.HasOfflineFilesUseCase
import mega.privacy.android.domain.usecase.transfers.OngoingTransfersExistUseCase
import mega.privacy.android.feature.myaccount.presentation.editprofile.model.EditProfileDialog
import mega.privacy.android.feature_flags.AppFeatures
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * View model to handle load user avatar
 */
@HiltViewModel
class EditProfileViewModel @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase,
    private val getMyAvatarColorUseCase: GetMyAvatarColorUseCase,
    private val monitorMyAvatarFile: MonitorMyAvatarFile,
    private val getCurrentUserFirstName: GetCurrentUserFirstName,
    private val getCurrentUserLastName: GetCurrentUserLastName,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val hasOfflineFilesUseCase: HasOfflineFilesUseCase,
    private val ongoingTransfersExistUseCase: OngoingTransfersExistUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getAccountDetailsUseCase: GetAccountDetailsUseCase,
    private val getCurrentUserStatusUseCase: GetCurrentUserStatusUseCase,
    private val monitorMyChatOnlineStatusUseCase: MonitorMyChatOnlineStatusUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(EditProfileState())

    /**
     * State of Edit Profile
     */
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch(ioDispatcher) {
            monitorMyAvatarFile()
                .collect { avatarFile ->
                    updateMyAvatarFile(avatarFile)
                }
        }
        viewModelScope.launch(ioDispatcher) {
            updateMyAvatarFile(getMyAvatarFileUseCase(isForceRefresh = false))
        }
        viewModelScope.launch {
            monitorUserUpdates()
                .catch { Timber.w("Exception monitoring user updates: $it") }
                .filter { it == UserChanges.Firstname || it == UserChanges.Lastname }
                .collect {
                    if (it == UserChanges.Firstname) {
                        getUserFistName(true)
                    } else {
                        getUserLastName(true)
                    }
                }
        }
        viewModelScope.launch {
            monitorMyChatOnlineStatusUseCase()
                .catch { Timber.w("Exception monitoring my chat online status: $it") }
                .collect { onlineStatus ->
                    _state.update { it.copy(userChatStatus = onlineStatus.status) }
                }
        }
        getUserFistName(false)
        getUserLastName(false)
        checkOfflineFiles()
        checkOngoingTransfers()
        checkCloudExplorerEnabled()
        checkCanEditNameAndEmail()
        getUserChatStatus()
    }

    private fun checkCanEditNameAndEmail() = viewModelScope.launch {
        runCatching { getAccountDetailsUseCase(forceRefresh = false) }
            .onSuccess { account ->
                val isBusinessSubUser = account.isBusinessAccount
                        && account.accountTypeIdentifier == AccountType.BUSINESS
                        && !account.isMasterBusinessAccount
                _state.update { it.copy(canEditNameAndEmail = !isBusinessSubUser) }
            }
            .onFailure { Timber.w("Exception getting account details.", it) }
    }

    private fun getUserChatStatus() = viewModelScope.launch {
        runCatching { getCurrentUserStatusUseCase() }
            .onSuccess { status -> _state.update { it.copy(userChatStatus = status) } }
            .onFailure { Timber.w("Exception getting current user chat status.", it) }
    }

    /**
     * Show a dialog
     *
     * @param dialog
     */
    fun showDialog(dialog: EditProfileDialog) {
        _state.update { it.copy(dialog = dialog) }
    }

    /**
     * Dismiss the dialog that is shown
     */
    fun dismissDialog() {
        _state.update { it.copy(dialog = null) }
    }

    private fun getUserFistName(forceRefresh: Boolean) = viewModelScope.launch {
        runCatching { getCurrentUserFirstName(forceRefresh) }
            .onSuccess { firstName -> 
                _state.update { state -> state.copy(firstName = firstName ?: "") } 
            }
            .onFailure { Timber.w("Exception getting user first name.", it) }
    }

    private fun getUserLastName(forceRefresh: Boolean) = viewModelScope.launch {
        runCatching { getCurrentUserLastName(forceRefresh) }
            .onSuccess { lastName -> 
                _state.update { state -> state.copy(lastName = lastName ?: "") } 
            }
            .onFailure { Timber.w("Exception getting user last name.", it) }
    }

    /**
     * Check if there are offline files
     */
    fun checkOfflineFiles() = viewModelScope.launch {
        runCatching { hasOfflineFilesUseCase() }
            .onSuccess { _state.update { state -> state.copy(offlineFilesExist = it) } }
            .onFailure { Timber.w("Exception while checking offline files.", it) }
    }

    /**
     * Check if there are ongoing transfers
     */
    fun checkOngoingTransfers() = viewModelScope.launch {
        runCatching { ongoingTransfersExistUseCase() }
            .onSuccess { _state.update { state -> state.copy(transfersExist = it) } }
            .onFailure { Timber.w("Exception while checking ongoing transfers.", it) }
    }

    private fun checkCloudExplorerEnabled() = viewModelScope.launch {
        runCatching { getFeatureFlagValueUseCase(AppFeatures.CloudExplorer) }
            .onSuccess { _state.update { state -> state.copy(isCloudExplorerEnabled = it) } }
            .onFailure { Timber.w("Exception while checking the cloud explorer feature flag.", it) }
    }


    /**
     * Update my avatar file
     *
     * @param avatarFile
     */
    private suspend fun updateMyAvatarFile(avatarFile: File?) {
        val color = getMyAvatarColorUseCase()
        _state.update { state ->
            state.copy(
                avatarFile = avatarFile,
                avatarColor = color,
                avatarFileLastModified = avatarFile?.lastModified() ?: 0L,
                avatarFileExists = avatarFile?.exists() == true,
            )
        }
    }

    /**
     * Whether my avatar exists or not
     */
    fun existsMyAvatar(): Boolean = state.value.avatarFileExists

    /**
     * Get first name
     *
     */
    fun getFirstName(): String = _state.value.firstName

    /**
     * Get last name
     *
     */
    fun getLastName(): String = _state.value.lastName
}