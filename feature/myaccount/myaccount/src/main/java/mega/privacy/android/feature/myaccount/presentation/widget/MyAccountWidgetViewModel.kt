package mega.privacy.android.feature.myaccount.presentation.widget

import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.GetUserFirstNameUseCase
import mega.privacy.android.domain.usecase.MonitorMyAvatarFile
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateUseCase
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.feature.myaccount.presentation.mapper.AccountTypeNameMapper
import mega.privacy.android.shared.account.presentation.mapper.AvatarContentMapper
import mega.privacy.android.feature.myaccount.presentation.mapper.QuotaLevelMapper
import mega.privacy.android.feature.myaccount.presentation.model.MyAccountWidgetUiState
import mega.privacy.android.core.coroutine.asUiStateFlow
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for MyAccount widget
 */
@HiltViewModel
class MyAccountWidgetViewModel @Inject constructor(
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val monitorStorageStateUseCase: MonitorStorageStateUseCase,
    private val getUserFirstNameUseCase: GetUserFirstNameUseCase,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val monitorMyAvatarFile: MonitorMyAvatarFile,
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase,
    private val getMyAvatarColorUseCase: GetMyAvatarColorUseCase,
    private val accountTypeNameMapper: AccountTypeNameMapper,
    private val quotaLevelMapper: QuotaLevelMapper,
    private val avatarContentMapper: AvatarContentMapper,
) : ViewModel() {

    internal val uiState: StateFlow<MyAccountWidgetUiState> by lazy {
        combine(
            monitorAccountDetailUseCase().catch {
                Timber.e(
                    it,
                    "Error monitoring account details"
                )
            },
            monitorStorageStateUseCase().catch { Timber.e(it, "Error monitoring storage state") },
            monitorUserUpdates()
                .onStart { emit(UserChanges.Firstname) }
                .filter { it == UserChanges.Firstname || it == UserChanges.Lastname }
                .catch { Timber.w("Exception monitoring user updates: $it") },
            monitorMyAvatarFile()
                .onStart {
                    emit(getMyAvatarFileUseCase(isForceRefresh = false))
                    runCatching { getMyAvatarFileUseCase(isForceRefresh = true) }
                        .onSuccess { emit(it) }
                        .onFailure { Timber.w(it, "Error refreshing avatar file") }
                }
                .catch { Timber.e(it, "Error loading avatar data") }
        ) { accountDetail, storageState, _, avatarFile ->
            val storageDetail = accountDetail.storageDetail
            val usedPercentage = storageDetail?.usedPercentage ?: 0
            val userName =
                runCatching { getUserFirstNameUseCase(forceRefresh = false) }.getOrNull() ?: ""
            val avatarColor = runCatching { getMyAvatarColorUseCase() }.getOrDefault(0)

            val avatarContent = avatarContentMapper(
                fullName = userName,
                localFile = avatarFile,
                showBorder = false,
                textSize = 18.sp,
                backgroundColor = avatarColor,
            )

            MyAccountWidgetUiState(
                name = userName,
                usedStorage = storageDetail?.usedStorage ?: 0L,
                totalStorage = storageDetail?.totalStorage ?: 0L,
                usedStoragePercentage = usedPercentage,
                storageState = storageState,
                storageQuotaLevel = quotaLevelMapper(storageState),
                accountTypeNameResource = accountTypeNameMapper(accountDetail.levelDetail?.accountType),
                avatarContent = avatarContent,
                isLoading = storageDetail == null || accountDetail.levelDetail == null,
                isBusinessAccount = accountDetail.levelDetail?.accountType?.isBusinessAccount
                    ?: false
            )
        }.catch { Timber.e(it) }
            .asUiStateFlow(viewModelScope, MyAccountWidgetUiState())
    }
}
