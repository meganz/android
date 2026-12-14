package mega.privacy.android.app.myAccount

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Patterns
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.app.R
import mega.privacy.android.app.interfaces.SnackbarShower
import mega.privacy.android.app.interfaces.showSnackbar
import mega.privacy.android.app.main.dialog.storagestatus.SubscriptionCheckResult
import mega.privacy.android.app.main.dialog.storagestatus.TYPE_ANDROID_PLATFORM
import mega.privacy.android.app.main.dialog.storagestatus.TYPE_ANDROID_PLATFORM_NO_NAVIGATION
import mega.privacy.android.app.main.dialog.storagestatus.TYPE_ITUNES
import mega.privacy.android.app.middlelayer.iab.BillingConstant
import mega.privacy.android.app.presentation.mapper.file.FileSizeStringMapper
import mega.privacy.android.app.presentation.verifytwofactor.VerifyTwoFactorActivity
import mega.privacy.android.app.utils.CacheFolderManager
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.Constants.CANCEL_ACCOUNT_LINK_REGEX_ARRAY
import mega.privacy.android.app.utils.Constants.CHANGE_MAIL_2FA
import mega.privacy.android.app.utils.Constants.EMAIL_ADDRESS
import mega.privacy.android.app.utils.Constants.INVALID_VALUE
import mega.privacy.android.app.utils.Constants.REQUEST_CAMERA
import mega.privacy.android.app.utils.Constants.REQUEST_CODE_REFRESH
import mega.privacy.android.app.utils.Constants.REQUEST_WRITE_STORAGE
import mega.privacy.android.app.utils.Constants.TAKE_PICTURE_PROFILE_CODE
import mega.privacy.android.app.utils.FileUtil
import mega.privacy.android.app.utils.FileUtil.JPG_EXTENSION
import mega.privacy.android.app.utils.Util
import mega.privacy.android.app.utils.permission.PermissionUtils.hasPermissions
import mega.privacy.android.app.utils.permission.PermissionUtils.requestPermission
import mega.privacy.android.core.sharedcomponents.snackbar.MegaSnackbarDuration
import mega.privacy.android.core.sharedcomponents.snackbar.SnackBarHandler
import mega.privacy.android.data.qualifier.MegaApi
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.PaymentMethodType
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.SubscriptionStatus
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.account.AccountStorageDetail
import mega.privacy.android.domain.entity.account.AccountTransferDetail
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.transfer.UsedTransferStatus
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.entity.verification.VerifiedPhoneNumber
import mega.privacy.android.domain.exception.account.ConfirmCancelAccountException
import mega.privacy.android.domain.exception.account.ConfirmChangeEmailException
import mega.privacy.android.domain.exception.account.QueryCancelLinkException
import mega.privacy.android.domain.exception.account.QueryChangeEmailLinkException
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetAccountDetailsUseCase
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetCurrentUserFullName
import mega.privacy.android.domain.usecase.GetExportMasterKeyUseCase
import mega.privacy.android.domain.usecase.GetExtendedAccountDetail
import mega.privacy.android.domain.usecase.GetFolderTreeInfo
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.GetNumberOfSubscription
import mega.privacy.android.domain.usecase.IsUrlMatchesRegexUseCase
import mega.privacy.android.domain.usecase.MonitorBackupFolder
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.account.BroadcastRefreshSessionUseCase
import mega.privacy.android.domain.usecase.account.ChangeEmailUseCase
import mega.privacy.android.domain.usecase.account.CheckVersionsUseCase
import mega.privacy.android.domain.usecase.account.ConfirmCancelAccountUseCase
import mega.privacy.android.domain.usecase.account.ConfirmChangeEmailUseCase
import mega.privacy.android.domain.usecase.account.GetUserDataUseCase
import mega.privacy.android.domain.usecase.account.IsMultiFactorAuthEnabledUseCase
import mega.privacy.android.domain.usecase.account.KillOtherSessionsUseCase
import mega.privacy.android.domain.usecase.account.LegacyCancelSubscriptionsUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorMyAccountUpdateUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateUseCase
import mega.privacy.android.domain.usecase.account.QueryCancelLinkUseCase
import mega.privacy.android.domain.usecase.account.QueryChangeEmailLinkUseCase
import mega.privacy.android.domain.usecase.account.UpdateCurrentUserName
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.domain.usecase.avatar.SetAvatarUseCase
import mega.privacy.android.domain.usecase.billing.GetPaymentMethodUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserEmail
import mega.privacy.android.domain.usecase.file.GetFileVersionsOption
import mega.privacy.android.domain.usecase.login.CheckPasswordReminderUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPreviewUseCase
import mega.privacy.android.domain.usecase.transfers.GetUsedTransferStatusUseCase
import mega.privacy.android.domain.usecase.verification.MonitorVerificationStatusUseCase
import mega.privacy.android.domain.usecase.verification.ResetSMSVerifiedPhoneNumberUseCase
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError.API_EARGS
import nz.mega.sdk.MegaError.API_OK
import nz.mega.sdk.MegaUtilsAndroid
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * My account view model
 *
 * @property context
 * @property megaApi
 * @property setAvatarUseCase
 * @property isMultiFactorAuthEnabledUseCase [IsMultiFactorAuthEnabledUseCase]
 * @property checkVersionsUseCase
 * @property killOtherSessionsUseCase [KillOtherSessionsUseCase]
 * @property legacyCancelSubscriptionsUseCase
 * @property getMyAvatarFileUseCase
 * @property checkPasswordReminderUseCase
 * @property resetSMSVerifiedPhoneNumberUseCase
 * @property getUserDataUseCase
 * @property getFileVersionsOption
 * @property queryCancelLinkUseCase Queries information on an Account Cancellation Link
 * @property queryChangeEmailLinkUseCase Queries information on a Change Email Link
 * @property isUrlMatchesRegexUseCase Checks if the URL Matches any of the Regex Patterns provided
 * @property [confirmCancelAccountUseCase] [ConfirmCancelAccountUseCase]
 * @property confirmChangeEmailUseCase
 * @property getAccountDetailsUseCase
 * @property getExtendedAccountDetail
 * @property getNumberOfSubscription
 * @property getPaymentMethodUseCase
 * @property getCurrentUserFullName
 * @property monitorUserUpdates
 * @property changeEmailUseCase
 * @property updateCurrentUserName
 * @property getCurrentUserEmail
 * @property monitorVerificationStatusUseCase
 * @property snackBarHandler Handler used to display a Snackbar
 * @property getBusinessStatusUseCase
 * @property monitorAccountDetailUseCase
 * @property fileSizeStringMapper
 */
@HiltViewModel
@SuppressLint("StaticFieldLeak")
class MyAccountViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    @MegaApi private val megaApi: MegaApiAndroid,
    private val fileSizeStringMapper: FileSizeStringMapper,
    private val setAvatarUseCase: SetAvatarUseCase,
    private val isMultiFactorAuthEnabledUseCase: IsMultiFactorAuthEnabledUseCase,
    private val checkVersionsUseCase: CheckVersionsUseCase,
    private val killOtherSessionsUseCase: KillOtherSessionsUseCase,
    private val legacyCancelSubscriptionsUseCase: LegacyCancelSubscriptionsUseCase,
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase,
    private val checkPasswordReminderUseCase: CheckPasswordReminderUseCase,
    private val resetSMSVerifiedPhoneNumberUseCase: ResetSMSVerifiedPhoneNumberUseCase,
    private val getUserDataUseCase: GetUserDataUseCase,
    private val getFileVersionsOption: GetFileVersionsOption,
    private val queryCancelLinkUseCase: QueryCancelLinkUseCase,
    private val queryChangeEmailLinkUseCase: QueryChangeEmailLinkUseCase,
    private val isUrlMatchesRegexUseCase: IsUrlMatchesRegexUseCase,
    private val confirmCancelAccountUseCase: ConfirmCancelAccountUseCase,
    private val confirmChangeEmailUseCase: ConfirmChangeEmailUseCase,
    private val getAccountDetailsUseCase: GetAccountDetailsUseCase,
    private val getExtendedAccountDetail: GetExtendedAccountDetail,
    private val getNumberOfSubscription: GetNumberOfSubscription,
    private val getPaymentMethodUseCase: GetPaymentMethodUseCase,
    private val getCurrentUserFullName: GetCurrentUserFullName,
    private val monitorUserUpdates: MonitorUserUpdates,
    private val changeEmailUseCase: ChangeEmailUseCase,
    private val updateCurrentUserName: UpdateCurrentUserName,
    private val getCurrentUserEmail: GetCurrentUserEmail,
    private val monitorVerificationStatusUseCase: MonitorVerificationStatusUseCase,
    private val getExportMasterKeyUseCase: GetExportMasterKeyUseCase,
    private val broadcastRefreshSessionUseCase: BroadcastRefreshSessionUseCase,
    private val monitorBackupFolder: MonitorBackupFolder,
    private val getFolderTreeInfo: GetFolderTreeInfo,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val snackBarHandler: SnackBarHandler,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val monitorStorageStateUseCase: MonitorStorageStateUseCase,
    private val getUsedTransferStatusUseCase: GetUsedTransferStatusUseCase,
    private val getPreviewUseCase: GetPreviewUseCase,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    monitorMyAccountUpdateUseCase: MonitorMyAccountUpdateUseCase,
) : ViewModel() {

    companion object {
        const val CHECKING_2FA = "CHECKING_2FA"
    }

    private val withElevation: MutableLiveData<Boolean> = MutableLiveData()

    private val defaultSubscriptionDialogState = SubscriptionDialogState.Invisible
    private val defaultCancelAccountDialogState = CancelAccountDialogState.Invisible

    private val _subscriptionDialogState =
        MutableStateFlow<SubscriptionDialogState>(defaultSubscriptionDialogState)
    val dialogVisibleState: StateFlow<SubscriptionDialogState>
        get() = _subscriptionDialogState

    private val _cancelAccountDialogState =
        MutableStateFlow<CancelAccountDialogState>(defaultCancelAccountDialogState)
    val cancelAccountDialogState: StateFlow<CancelAccountDialogState>
        get() = _cancelAccountDialogState

    private val _numberOfSubscription = MutableStateFlow(INVALID_VALUE.toLong())

    private var resetJob: Job? = null
    private var numVersions = INVALID_VALUE
    private var previousVersionsSize = INVALID_VALUE.toLong()

    /**
     * Number of subscription
     */
    val numberOfSubscription = _numberOfSubscription.asStateFlow()

    /**
     * Monitor My Account Update
     */
    val monitorMyAccountUpdate = monitorMyAccountUpdateUseCase()

    private val _state = MutableStateFlow(MyAccountUiState())
    val state = _state.asStateFlow()

    init {
        refreshNumberOfSubscription(false)
        refreshUserName(false)
        refreshCurrentUserEmail()

        viewModelScope.launch {
            flow {
                emitAll(
                    monitorUserUpdates()
                        .catch { Timber.w("Exception monitoring user updates: $it") }
                        .filter { it == UserChanges.Firstname || it == UserChanges.Lastname || it == UserChanges.Email })
            }.collect {
                when (it) {
                    UserChanges.Email -> refreshCurrentUserEmail()
                    UserChanges.Firstname, UserChanges.Lastname -> refreshUserName(true)
                    else -> Unit
                }
            }
        }
        viewModelScope.launch {
            monitorVerificationStatusUseCase().collect { status ->
                _state.update {
                    it.copy(
                        verifiedPhoneNumber = (status.phoneNumber as? VerifiedPhoneNumber.PhoneNumber)
                            ?.phoneNumberString,
                        canVerifyPhoneNumber = status.canRequestOptInVerification,
                    )
                }
            }
        }
        viewModelScope.launch {
            monitorBackupFolder()
                .catch { Timber.w("Exception monitoring backups folder: $it") }
                .map { it.getOrNull() }
                .collectLatest { backupsFolderNodeId ->
                    backupsFolderNodeId?.let {
                        runCatching {
                            getNodeByIdUseCase(it)?.let { node ->
                                getFolderTreeInfo(node as TypedFolderNode).let { folderTreeInfo ->
                                    _state.update {
                                        it.copy(
                                            backupStorageSize = folderTreeInfo.totalCurrentSizeInBytes
                                        )
                                    }
                                }
                            }
                        }.onFailure { Timber.w(it) }
                    }
                }
        }
        viewModelScope.launch {
            monitorAccountDetailUseCase()
                .catch { Timber.w("Exception monitoring account details: $it") }
                .collectLatest { accountDetail ->
                    val isProSubscription = isProSubscriptionCheck(accountDetail.levelDetail)
                    _state.update {
                        it.copy(
                            subscriptionDetails = accountDetail.levelDetail,
                            accountType = accountDetail.levelDetail?.accountType
                                ?: AccountType.FREE,
                            isProSubscription = isProSubscription,
                            usedStorage = accountDetail.storageDetail.formatSize { usedStorage },
                            totalStorage = accountDetail.storageDetail.formatSize { totalStorage },
                            usedStoragePercentage = accountDetail.storageDetail?.usedPercentage ?: 0,
                            cloudStorage = accountDetail.storageDetail.formatSize { usedCloudDrive },
                            incomingStorage = accountDetail.storageDetail.formatSize { usedIncoming },
                            rubbishStorage = accountDetail.storageDetail.formatSize { usedRubbish },
                            usedTransfer = accountDetail.transferDetail.formatSize { usedTransfer },
                            totalTransfer = accountDetail.transferDetail.formatSize { totalTransfer },
                            usedTransferPercentage = accountDetail.transferDetail?.usedTransferPercentage ?: 0,
                        )
                    }
                }
        }
        viewModelScope.launch {
            monitorStorageStateUseCase()
                .catch { Timber.e(it) }
                .collectLatest { storageState ->
                    _state.update {
                        it.copy(storageState = storageState)
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        resetJob?.cancel()
    }

    private fun refreshUserName(forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    name = getCurrentUserFullName(
                        forceRefresh = forceRefresh,
                        defaultFirstName = context.getString(sharedR.string.general_first_name),
                        defaultLastName = context.getString(sharedR.string.general_last_name),
                    )
                )
            }
        }
    }

    private fun refreshCurrentUserEmail() {
        viewModelScope.launch {
            _state.update {
                it.copy(email = getCurrentUserEmail().orEmpty())
            }
        }
    }

    /**
     * Refresh number of subscription
     *
     * @param clearCache
     */
    private fun refreshNumberOfSubscription(clearCache: Boolean) {
        viewModelScope.launch {
            _numberOfSubscription.value =
                runCatching { getNumberOfSubscription(clearCache) }
                    .getOrDefault(INVALID_VALUE.toLong())
        }
    }

    /**
     * Checks the User's Subscription type
     */
    private suspend fun checkSubscription() {
        val currentSubscriptionMethodId = monitorAccountDetailUseCase()
            .catch { emit(AccountDetail()) }
            .firstOrNull()?.levelDetail?.subscriptionMethodId
        PlatformInfo.entries.firstOrNull {
            it.subscriptionMethodId == currentSubscriptionMethodId
        }?.run {
            when {
                isSubscriptionAndGatewaySame(subscriptionMethodId) -> {
                    _subscriptionDialogState.value = SubscriptionDialogState.Visible(
                        SubscriptionCheckResult(typeID = TYPE_ANDROID_PLATFORM, platformInfo = this)
                    )
                }

                subscriptionMethodId == MegaApiJava.PAYMENT_METHOD_GOOGLE_WALLET ||
                        subscriptionMethodId == MegaApiJava.PAYMENT_METHOD_HUAWEI_WALLET -> {
                    _subscriptionDialogState.value = SubscriptionDialogState.Visible(
                        SubscriptionCheckResult(
                            typeID = TYPE_ANDROID_PLATFORM_NO_NAVIGATION,
                            platformInfo = this
                        )
                    )
                }

                subscriptionMethodId == MegaApiJava.PAYMENT_METHOD_ITUNES -> {
                    _subscriptionDialogState.value = SubscriptionDialogState.Visible(
                        SubscriptionCheckResult(typeID = TYPE_ITUNES, platformInfo = this)
                    )
                }

                else -> {
                    _cancelAccountDialogState.value =
                        CancelAccountDialogState.VisibleWithSubscription
                }
            }
        } ?: run {
            _cancelAccountDialogState.value =
                CancelAccountDialogState.VisibleDefault
        }
    }

    /**
     * Restore subscription dialog state
     *
     */
    fun restoreSubscriptionDialogState() {
        _subscriptionDialogState.value = defaultSubscriptionDialogState
    }

    /**
     * Restore cancel account dialog state
     *
     */
    fun restoreCancelAccountDialogState() {
        _cancelAccountDialogState.value = defaultCancelAccountDialogState
    }

    /**
     * Set cancel account dialog state
     *
     * @param isVisible
     */
    fun setCancelAccountDialogState(isVisible: Boolean) {
        _cancelAccountDialogState.value = if (isVisible) {
            CancelAccountDialogState.VisibleDefault
        } else {
            CancelAccountDialogState.Invisible
        }
    }

    /**
     * Check the subscription platform and current gateway if is same
     * @param subscriptionMethodId current subscription method id
     * @return ture is same
     */
    private fun isSubscriptionAndGatewaySame(subscriptionMethodId: Int): Boolean {
        return (BillingConstant.PAYMENT_GATEWAY == MegaApiJava.PAYMENT_METHOD_GOOGLE_WALLET
                && subscriptionMethodId == MegaApiJava.PAYMENT_METHOD_GOOGLE_WALLET) ||
                (BillingConstant.PAYMENT_GATEWAY == MegaApiJava.PAYMENT_METHOD_HUAWEI_WALLET
                        && subscriptionMethodId == MegaApiJava.PAYMENT_METHOD_HUAWEI_WALLET)
    }

    /**
     * Check elevation
     *
     * @return
     */
    fun checkElevation(): LiveData<Boolean> = withElevation

    /**
     * Set elevation
     *
     * @param withElevation
     */
    fun setElevation(withElevation: Boolean) {
        this.withElevation.value = withElevation
    }

    private fun formattedVersionsSize(): String? =
        if (previousVersionsSize >= 0) fileSizeStringMapper(previousVersionsSize) else null

    private fun setVersionsInfo() {
        _state.update {
            it.copy(versionsInfo = formattedVersionsSize())
        }
    }

    private var is2FaEnabled = false

    private lateinit var snackbarShower: SnackbarShower

    private var confirmationLink: String? = null

    /**
     * Get email
     *
     * @return
     */
    fun getEmail(): String = state.value.email

    /**
     * Get account type
     *
     * @return
     */
    fun getAccountType(): AccountType = state.value.accountType

    /**
     * Get storage state
     */
    fun getStorageState(): StorageState = state.value.storageState

    /**
     * Is free account
     *
     * @return
     */
    fun isFreeAccount(): Boolean = getAccountType().isPaid.not()

    /**
     * Get used storage
     *
     * @return
     */
    fun getUsedStorage(): String = state.value.usedStorage

    /**
     * Get used storage percentage
     *
     * @return
     */
    fun getUsedStoragePercentage(): Int = state.value.usedStoragePercentage

    /**
     * Get total storage
     *
     * @return
     */
    fun getTotalStorage(): String = state.value.totalStorage

    /**
     * Get used transfer
     *
     * @return
     */
    fun getUsedTransfer(): String = state.value.usedTransfer

    /**
     * Get used transfer percentage
     *
     * @return
     */
    fun getUsedTransferPercentage(): Int = state.value.usedTransferPercentage


    /**
     * Get used transfer status
     *
     * @return
     */
    fun getUsedTransferStatus(): UsedTransferStatus =
        getUsedTransferStatusUseCase(state.value.usedTransferPercentage)

    /**
     * Get total transfer
     *
     * @return
     */
    fun getTotalTransfer(): String = state.value.totalTransfer

    /**
     * Get renew time
     *
     * @return
     */
    fun getRenewTime(): Long = state.value.subscriptionDetails?.subscriptionRenewTime ?: 0L

    /**
     * Has renewable subscription
     *
     * @return
     */
    fun hasRenewableSubscription(): Boolean {
        val details = state.value.subscriptionDetails ?: return false
        return details.subscriptionStatus == SubscriptionStatus.VALID
                && details.subscriptionRenewTime > 0
    }

    /**
     * Get expiration time
     *
     * @return
     */
    fun getExpirationTime(): Long = state.value.subscriptionDetails?.proExpirationTime ?: 0L

    /**
     * Has expirable subscription
     *
     * @return
     */
    fun hasExpirableSubscription(): Boolean =
        (state.value.subscriptionDetails?.proExpirationTime ?: 0L) > 0

    /**
     * There is no subscription
     *
     * @return
     */
    fun thereIsNoSubscription(): Boolean = _numberOfSubscription.value <= 0L

    /**
     * Get registered phone number
     *
     * @return
     */
    fun getRegisteredPhoneNumber(): String? = megaApi.smsVerifiedPhoneNumber()

    /**
     * Is already registered phone number
     *
     * @return
     */
    fun isAlreadyRegisteredPhoneNumber(): Boolean = !getRegisteredPhoneNumber().isNullOrEmpty()

    /**
     * Get cloud storage
     *
     * @return
     */
    fun getCloudStorage(): String = state.value.cloudStorage

    /**
     * Get incoming storage
     *
     * @return
     */
    fun getIncomingStorage(): String = state.value.incomingStorage

    /**
     * Get rubbish storage
     *
     * @return
     */
    fun getRubbishStorage(): String = state.value.rubbishStorage

    /**
     * Get master key
     *
     * @return
     */
    suspend fun getMasterKey(): String? = getExportMasterKeyUseCase()

    /**
     * Check versions
     *
     */
    fun checkVersions() {
        if (numVersions == INVALID_VALUE) {
            viewModelScope.launch {
                runCatching { checkVersionsUseCase() }
                    .fold(
                        onSuccess = { value ->
                            value?.let {
                                numVersions = value.numberOfVersions
                                previousVersionsSize = value.sizeOfPreviousVersionsInBytes
                                setVersionsInfo()
                            }
                        },
                        onFailure = Timber::w
                    )
            }
        } else setVersionsInfo()
    }

    /**
     * Kills all other active Sessions except the current Session
     */
    fun killOtherSessions() = viewModelScope.launch {
        runCatching {
            killOtherSessionsUseCase()
        }.onSuccess {
            Timber.d("Successfully killed all other sessions")
            snackBarHandler.postSnackbarMessage(
                resId = R.string.success_kill_all_sessions,
                snackbarDuration = MegaSnackbarDuration.Long,
            )
        }.onFailure {
            Timber.w("Error killing all other sessions: ${it.message}")
            snackBarHandler.postSnackbarMessage(
                resId = R.string.error_kill_all_sessions,
                snackbarDuration = MegaSnackbarDuration.Long,
            )
        }
    }

    /**
     * Manage activity result
     *
     * @param requestCode
     * @param resultCode
     * @param snackbarShower
     */
    fun manageActivityResult(
        requestCode: Int,
        resultCode: Int,
        snackbarShower: SnackbarShower,
    ) {
        if (resultCode != RESULT_OK) {
            Timber.w("Result code not OK. Request code $requestCode")
            return
        }

        this.snackbarShower = snackbarShower

        when (requestCode) {
            REQUEST_CODE_REFRESH -> {
                viewModelScope.launch {
                    runCatching {
                        getAccountDetailsUseCase(true)
                        getExtendedAccountDetail(
                            forceRefresh = true,
                            sessions = true,
                            purchases = false,
                            transactions = false
                        )
                    }.onFailure {
                        Timber.e(it)
                    }
                    broadcastRefreshSessionUseCase()
                }
            }

            TAKE_PICTURE_PROFILE_CODE -> addProfileAvatar(null)
        }
    }

    /**
     * Handle avatar change
     * we use @ioDispatcher to avoid blocking the main thread but it's temporary
     * will replace by the use case in the future
     *
     * @param uri Uri containing the file to be set as avatar.
     */
    fun handleAvatarChange(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(ioDispatcher) {
                    context.contentResolver?.openInputStream(uri)?.use { inputStream ->
                        CacheFolderManager.getCacheFile(
                            CacheFolderManager.TEMPORARY_FOLDER,
                            "picture.jpg"
                        )?.let {
                            it.outputStream().use { outputStream ->
                                inputStream.copyTo(outputStream)
                            }
                            addProfileAvatar(it.absolutePath)
                        }
                    }
                }
            }.onFailure {
                showResult(context.getString(R.string.error_changing_user_avatar_image_not_available))
            }
        }
    }

    /**
     * Sets the avatar to the image node [nodeId] from the Cloud drive. The function uses the preview
     * of the image, because the preview is much smaller than the original file and still larger than
     * the avatar. The function shows an error immediately when the device is offline, because the
     * SDK does not fail the preview download but waits until the connection returns, and until then
     * the user sees no message.
     *
     * @param nodeId Id of the image node to be set as avatar.
     */
    fun handleAvatarChange(nodeId: NodeId) {
        if (!isConnectedToInternetUseCase()) {
            snackBarHandler.postSnackbarMessage(resId = sharedR.string.error_no_internet_title)
            return
        }
        viewModelScope.launch {
            runCatching {
                val node = requireNotNull(getNodeByIdUseCase(nodeId))
                val preview = requireNotNull(getPreviewUseCase(node))
                withContext(ioDispatcher) { addProfileAvatar(preview.absolutePath) }
            }.onFailure {
                Timber.e(it, "Error setting the avatar from a Cloud drive image")
                showResult(context.getString(R.string.error_changing_user_avatar_image_not_available))
            }
        }
    }

    /**
     * Cancel subscriptions
     *
     * @param feedback Feedback message to cancel subscriptions.
     */
    fun cancelSubscriptions(feedback: String?) {
        viewModelScope.launch {
            runCatching {
                legacyCancelSubscriptionsUseCase(feedback).let { isSuccessful ->
                    snackBarHandler.postSnackbarMessage(
                        if (isSuccessful) R.string.cancel_subscription_ok
                        else R.string.cancel_subscription_error,
                        snackbarDuration = MegaSnackbarDuration.Long,
                    )
                }
            }.onFailure {
                Timber.e(it, "Error cancelling subscriptions")
                snackBarHandler.postSnackbarMessage(
                    R.string.cancel_subscription_error,
                    snackbarDuration = MegaSnackbarDuration.Long,
                )
            }
            refreshNumberOfSubscription(true)
        }
    }

    /**
     * Logout
     */
    fun logout() {
        viewModelScope.launch {
            runCatching { checkPasswordReminderUseCase(true) }
                .onSuccess { show ->
                    if (show) {
                        _state.update {
                            it.copy(openTestPasswordScreenEvent = true)
                        }
                    } else {
                        _state.update {
                            it.copy(showLogoutConfirmationDialog = true)
                        }
                    }
                }.onFailure { error ->
                    Timber.e(error, "Error when killing sessions")
                }
        }
    }

    /**
     * Capture photo
     *
     * @param activity
     */
    fun capturePhoto(activity: Activity) {
        val hasStoragePermission: Boolean = hasPermissions(
            activity,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        val hasCameraPermission: Boolean = hasPermissions(
            activity,
            Manifest.permission.CAMERA
        )

        if (!hasStoragePermission && !hasCameraPermission) {
            requestPermission(
                activity,
                REQUEST_WRITE_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.CAMERA
            )

            return
        } else if (!hasStoragePermission) {
            requestPermission(
                activity,
                REQUEST_WRITE_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )

            return
        } else if (!hasCameraPermission) {
            requestPermission(
                activity,
                REQUEST_CAMERA,
                Manifest.permission.CAMERA
            )

            return
        }

        Util.checkTakePicture(activity, TAKE_PICTURE_PROFILE_CODE)
    }

    /**
     * Adds a photo as avatar.
     *
     * @param path           Path of the chosen photo or null if is a new taken photo.
     */
    private fun addProfileAvatar(path: String?) {
        val myEmail = megaApi.myUser?.email
        val imgFile = if (!path.isNullOrEmpty()) File(path)
        else CacheFolderManager.getCacheFile(
            CacheFolderManager.TEMPORARY_FOLDER,
            "picture.jpg"
        )
        if (!FileUtil.isFileAvailable(imgFile) || myEmail.isNullOrEmpty()) {
            showResult(context.getString(R.string.general_error))
            return
        }

        val newFile = CacheFolderManager.buildAvatarFile(myEmail + "Temp.jpg")

        if (newFile != null) {
            MegaUtilsAndroid.createAvatar(imgFile, newFile)
            viewModelScope.launch {
                runCatching {
                    setAvatarUseCase(newFile.absolutePath)
                }.onSuccess {
                    showResult(context.getString(R.string.success_changing_user_avatar))
                }.onFailure {
                    showResult(context.getString(R.string.error_changing_user_avatar))
                }
                _state.update { it.copy(isLoading = false) }
            }
        } else {
            Timber.e("Destination PATH is NULL")
        }
    }

    /**
     * Delete profile avatar
     *
     * @param context
     * @param snackbarShower
     */
    fun deleteProfileAvatar(context: Context, snackbarShower: SnackbarShower) {
        CacheFolderManager.buildAvatarFile(megaApi.myEmail + JPG_EXTENSION)?.let {
            if (FileUtil.isFileAvailable(it)) {
                Timber.d("Avatar to delete: ${it.absolutePath}")
                it.delete()
            }
        }
        viewModelScope.launch {
            runCatching {
                setAvatarUseCase(null)
            }.onSuccess {
                snackbarShower.showSnackbar(context.getString(R.string.success_deleting_user_avatar))
            }.onFailure {
                snackbarShower.showSnackbar(context.getString(R.string.error_deleting_user_avatar))
            }
        }
    }

    /**
     * Change name
     *
     * @param oldFirstName
     * @param oldLastName
     * @param newFirstName
     * @param newLastName
     */
    fun changeName(
        oldFirstName: String,
        oldLastName: String,
        newFirstName: String,
        newLastName: String,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val result = runCatching {
                updateCurrentUserName(
                    oldFirstName = oldFirstName,
                    oldLastName = oldLastName,
                    newFirstName = newFirstName,
                    newLastName = newLastName,
                )
            }
            _state.update { it.copy(changeUserNameResult = result, isLoading = false) }
        }
    }

    /**
     * Checks if Multi-Factor Authentication has been enabled or not
     */
    fun checkMultiFactorAuthenticationState() {
        viewModelScope.launch {
            runCatching {
                isMultiFactorAuthEnabledUseCase()
            }.onSuccess {
                Timber.d("Multi-Factor Authentication check successful")
                is2FaEnabled = it
            }.onFailure {
                Timber.w("Error checking the Multi-Factor Authentication state: ${it.message}")
            }
        }
    }

    /**
     * Change email
     *
     * @param context
     * @param newEmail
     * @return
     */
    fun changeEmail(context: Context, newEmail: String): String? =
        when (val result = requestEmailChange(newEmail)) {
            ChangeEmailRequestResult.SameAsCurrentEmail -> context.getString(R.string.mail_same_as_old)
            ChangeEmailRequestResult.InvalidEmail -> context.getString(R.string.error_invalid_email)
            is ChangeEmailRequestResult.Requires2FA -> {
                context.startActivity(
                    Intent(context, VerifyTwoFactorActivity::class.java)
                        .putExtra(VerifyTwoFactorActivity.KEY_VERIFY_TYPE, CHANGE_MAIL_2FA)
                        .putExtra(VerifyTwoFactorActivity.KEY_NEW_EMAIL, result.newEmail)
                )

                CHECKING_2FA
            }

            ChangeEmailRequestResult.Started -> null
        }

    /**
     * Validates the new email and, if 2FA is not enabled, starts the request to change the email
     *
     * @param newEmail
     * @return [ChangeEmailRequestResult]
     */
    fun requestEmailChange(newEmail: String): ChangeEmailRequestResult = when {
        newEmail == getEmail() -> ChangeEmailRequestResult.SameAsCurrentEmail
        !EMAIL_ADDRESS.matcher(newEmail).matches() -> ChangeEmailRequestResult.InvalidEmail
        is2FaEnabled -> ChangeEmailRequestResult.Requires2FA(newEmail)
        else -> {
            viewModelScope.launch {
                val changeEmailResult = runCatching { changeEmailUseCase(newEmail) }
                _state.update { it.copy(changeEmailResult = changeEmailResult) }
            }
            ChangeEmailRequestResult.Started
        }
    }

    /**
     * Reset phone number
     *
     * @param isModify
     * @param snackbarShower
     * @receiver
     */
    fun resetPhoneNumber(isModify: Boolean, snackbarShower: SnackbarShower) {
        resetJob = viewModelScope.launch {
            runCatching { resetSMSVerifiedPhoneNumberUseCase() }
                .onSuccess {
                    getUserData(isModify, snackbarShower)
                }
                .onFailure {
                    Timber.e(it, "Reset phone number failed")
                    snackbarShower.showSnackbar(context.getString(R.string.remove_phone_number_fail))
                }
        }
    }

    /**
     * Gets the current account user data.
     *
     * @param isModify       True if the action is modify phone number, false if is remove.
     * @param snackbarShower Callback to show the request result if needed.
     */
    private fun getUserData(isModify: Boolean, snackbarShower: SnackbarShower) {
        viewModelScope.launch {
            runCatching {
                getUserDataUseCase()
            }.onSuccess {
                if (isModify) {
                    _state.update {
                        it.copy(shouldNavigateToSmsVerification = true)
                    }
                } else {
                    snackbarShower.showSnackbar(context.getString(R.string.remove_phone_number_success))
                }
            }.onFailure {
                Timber.w("Reset phone number failed: ${it.message}")
                snackbarShower.showSnackbar(context.getString(R.string.remove_phone_number_fail))
            }
        }
    }

    /**
     * Get file versions option
     *
     */
    fun getFileVersionsOption() {
        viewModelScope.launch {
            runCatching {
                getFileVersionsOption(forceRefresh = true)
            }.onSuccess { isDisableFileVersions ->
                _state.update {
                    it.copy(
                        versionsInfo = formattedVersionsSize(),
                        isFileVersioningEnabled = isDisableFileVersions.not()
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Begins the process of cancelling the User's Account
     *
     * @param accountCancellationLink the Account Cancellation Link
     */
    fun cancelAccount(accountCancellationLink: String) {
        viewModelScope.launch {
            runCatching {
                queryCancelLinkUseCase(accountCancellationLink)
            }.onSuccess { newAccountCancellationLink ->
                Timber.d("Successfully queried the Account Cancellation Link")
                confirmationLink = newAccountCancellationLink
                checkAccountCancellationLinkValidity()
            }.onFailure { exception ->
                Timber.e(exception, "An issue occurred when querying the Account Cancellation Link")
                _state.update {
                    it.copy(
                        errorMessageRes = when (exception) {
                            is QueryCancelLinkException.UnrelatedAccountCancellationLink -> R.string.error_not_logged_with_correct_account
                            is QueryCancelLinkException.ExpiredAccountCancellationLink -> R.string.cancel_link_expired
                            else -> sharedR.string.general_invalid_link
                        }
                    )
                }
            }
        }
    }

    /**
     * Once the Account Cancellation Link has been successfully queried and no issues were found,
     * check if the Account Cancellation Link matches the specified Regex
     */
    private fun checkAccountCancellationLinkValidity() {
        viewModelScope.launch {
            runCatching {
                isUrlMatchesRegexUseCase(
                    url = confirmationLink,
                    patterns = CANCEL_ACCOUNT_LINK_REGEX_ARRAY,
                )
            }.onSuccess { isMatching ->
                Timber.d(
                    "Successfully checked if the URL matches the Cancel Account Link Regex\n" +
                            "Is Account Cancellation Link Valid: $isMatching"
                )
                if (isMatching) {
                    checkSubscription()
                } else {
                    _state.update { it.copy(errorMessageRes = R.string.general_error_word) }
                }
            }.onFailure { exception ->
                Timber.e(
                    exception,
                    "An issue occurred when checking if the URL matches the Cancel Account Link Regex"
                )
                _state.update { it.copy(errorMessageRes = R.string.general_error_word) }
            }
        }
    }

    /**
     * Finishes the Account cancellation process
     *
     * @param accountPassword The password of the Account to be cancelled
     */
    fun finishAccountCancellation(accountPassword: String) {
        viewModelScope.launch {
            confirmationLink?.let { link ->
                runCatching {
                    confirmCancelAccountUseCase(
                        cancellationLink = link,
                        accountPassword = accountPassword,
                    )
                }.onSuccess {
                    Timber.d("Successfully cancelled the Account")
                }.onFailure { exception ->
                    Timber.e("An issue occurred when cancelling the Account:\n${exception}")
                    _state.update {
                        it.copy(
                            errorMessageRes = if (exception is ConfirmCancelAccountException.IncorrectPassword) {
                                R.string.old_password_provided_incorrect
                            } else {
                                sharedR.string.general_text_error
                            },
                        )
                    }
                }
            }
        }
    }

    /**
     * Resets the value of [MyAccountUiState.errorMessage]
     */
    fun resetErrorMessage() {
        _state.update { it.copy(errorMessage = "") }
    }

    /**
     * Resets the value of [MyAccountUiState.errorMessageRes]
     */
    fun resetErrorMessageRes() {
        _state.update { it.copy(errorMessageRes = null) }
    }

    /**
     * Begins the process of changing the User's Email Address
     *
     * @param changeEmailLink the Change Email Link
     */
    fun beginChangeEmailProcess(changeEmailLink: String) {
        viewModelScope.launch {
            runCatching {
                queryChangeEmailLinkUseCase(changeEmailLink)
            }.onSuccess { newChangeEmailLink ->
                Timber.d("Successfully queried the Change Email Link")
                confirmationLink = newChangeEmailLink
                checkChangeEmailLinkValidity()
            }.onFailure { exception ->
                Timber.e(exception, "An issue occurred when querying the Change Email Link")
                if (exception is QueryChangeEmailLinkException.LinkNotGenerated) {
                    _state.update { it.copy(showInvalidChangeEmailLinkPrompt = true) }
                } else {
                    _state.update { it.copy(errorMessageRes = R.string.general_error_word) }
                }
            }
        }
    }

    /**
     * Once the Change Email Link has been successfully queried and no issues were found,
     * check if the Change Email Link matches the specified Regex
     */
    private fun checkChangeEmailLinkValidity() {
        runCatching {
            isUrlMatchesRegexUseCase(
                url = confirmationLink,
                patterns = Constants.VERIFY_CHANGE_MAIL_LINK_REGEX_ARRAY,
            )
        }.onSuccess { isMatching ->
            Timber.d(
                "Successfully checked if the URL matches the Change Email Link Regex\n" +
                        "Is Change Email Link Valid: $isMatching"
            )
            if (isMatching) {
                _state.update { it.copy(showChangeEmailConfirmation = true) }
            } else {
                _state.update { it.copy(errorMessageRes = R.string.general_error_word) }
            }
        }.onFailure { exception ->
            Timber.e(
                exception,
                "An issue occurred when checking if the URL matches the Change Email Link Regex"
            )
            _state.update { it.copy(errorMessageRes = R.string.general_error_word) }
        }
    }

    /**
     * Change the specific State Parameter to hide the Change Email Confirmation
     */
    fun resetChangeEmailConfirmation() {
        _state.update { it.copy(showChangeEmailConfirmation = false) }
    }

    /**
     * Change the specific State Parameter to hide the Invalid Change Email Link Prompt
     */
    fun resetInvalidChangeEmailLinkPrompt() {
        _state.update { it.copy(showInvalidChangeEmailLinkPrompt = false) }
    }

    /**
     * Finishes the process of changing the User's Email Address
     *
     * @param accountPassword The password of the Account whose email to be changed
     */
    fun finishChangeEmailConfirmation(accountPassword: String) {
        viewModelScope.launch {
            confirmationLink?.let { link ->
                runCatching {
                    confirmChangeEmailUseCase(
                        changeEmailLink = link,
                        accountPassword = accountPassword,
                    )
                }.onSuccess { newEmail ->
                    if (Patterns.EMAIL_ADDRESS.matcher(newEmail).find()) {
                        Timber.d("Successfully changed the email address associated to the Account")
                        snackBarHandler.postSnackbarMessage(
                            message = context.getString(R.string.email_changed, newEmail),
                            snackbarDuration = MegaSnackbarDuration.Long,
                        )
                    } else {
                        Timber.e("The new email address does not match the email address pattern")
                        _state.update { it.copy(errorMessage = newEmail) }
                    }
                }.onFailure { exception ->
                    Timber.e("An issue occurred when changing the email address:\n${exception}")
                    _state.update {
                        it.copy(
                            errorMessageRes = when (exception) {
                                is ConfirmChangeEmailException.EmailAlreadyInUse -> R.string.mail_already_used
                                is ConfirmChangeEmailException.IncorrectPassword -> R.string.old_password_provided_incorrect
                                else -> sharedR.string.general_text_error
                            }
                        )
                    }
                }
            }
        }
    }

    /**
     * Finish password change
     *
     * @param result
     * @param actionSuccess
     * @param actionError
     * @receiver
     * @receiver
     */
    fun finishPasswordChange(
        result: Int,
        actionSuccess: (String) -> Unit,
        actionError: (String) -> Unit,
    ) {
        when (result) {
            API_OK -> actionSuccess.invoke(context.getString(R.string.pass_changed_alert))
            API_EARGS -> actionError.invoke(context.getString(R.string.old_password_provided_incorrect))
            else -> actionError.invoke(context.getString(sharedR.string.general_text_error))
        }
    }

    /**
     * Uses the SnackbarShower object if is initialized to show an action result.
     *
     * @param result String to show as result.
     */
    private fun showResult(result: String) {
        if (this::snackbarShower.isInitialized) {
            snackbarShower.showSnackbar(result)
        }
    }

    /**
     * Refresh account info
     *
     */
    fun refreshAccountInfo() {
        viewModelScope.launch {
            runCatching {
                val accountDetails = getAccountDetailsUseCase(
                    forceRefresh = state.value.usedStorage.trim().isEmpty()
                )
                getExtendedAccountDetail(
                    forceRefresh = false,
                    sessions = true,
                    purchases = false,
                    transactions = false
                )
                getPaymentMethodUseCase(false)

                val businessProFlexiStatus = getBusinessStatusUseCase()
                _state.update { state ->
                    state.copy(
                        isBusinessAccount = accountDetails.isBusinessAccount &&
                                accountDetails.accountTypeIdentifier == AccountType.BUSINESS,
                        isProFlexiAccount = accountDetails.isBusinessAccount && accountDetails.accountTypeIdentifier == AccountType.PRO_FLEXI,
                        businessProFlexiStatus = businessProFlexiStatus,
                    )
                }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Mark handle change email result
     *
     */
    fun markHandleChangeEmailResult() {
        _state.update { it.copy(changeEmailResult = null) }
    }

    /**
     * Mark handle change user name result
     *
     */
    fun markHandleChangeUserNameResult() {
        _state.update { it.copy(changeUserNameResult = null) }
    }

    /**
     * Reset shouldNavigateToSmsVerification state
     */
    fun onNavigatedToSmsVerification() {
        _state.update {
            it.copy(shouldNavigateToSmsVerification = false)
        }
    }

    /**
     * To check if user has active Pro subscription and update UI state
     *
     * @param subscriptionDetails
     */
    private fun isProSubscriptionCheck(subscriptionDetails: AccountLevelDetail?): Boolean {
        val subscriptionList = subscriptionDetails?.accountSubscriptionDetailList ?: return false
        val planDetail = subscriptionDetails.accountPlanDetail
        return subscriptionList.any { it.paymentMethodType == PaymentMethodType.GOOGLE_WALLET }
                && planDetail?.accountType?.isPaid == true
    }

    /**
     * Check if account has active Pro subscription (Pro Lite, Pro I, Pro II, Pro III)
     */
    fun isProSubscription(): Boolean =
        state.value.isProSubscription

    private fun AccountStorageDetail?.formatSize(selector: AccountStorageDetail.() -> Long): String =
        this?.let { fileSizeStringMapper(selector(it)) } ?: ""

    private fun AccountTransferDetail?.formatSize(selector: AccountTransferDetail.() -> Long): String =
        this?.let { fileSizeStringMapper(selector(it)) } ?: ""

    /**
     * Dismiss logout confirmation dialog
     */
    fun dismissLogoutConfirmationDialog() {
        _state.update {
            it.copy(showLogoutConfirmationDialog = false)
        }
    }

    /**
     * Reset open test password screen event
     */
    fun resetOpenTestPasswordScreenEvent() {
        _state.update {
            it.copy(openTestPasswordScreenEvent = false)
        }
    }
}
