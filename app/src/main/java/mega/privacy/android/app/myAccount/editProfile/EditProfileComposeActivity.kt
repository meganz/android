package mega.privacy.android.app.myAccount.editProfile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.app.R
import mega.privacy.android.app.activities.PasscodeActivity
import mega.privacy.android.app.activities.contract.SelectProfilePictureActivityContract
import mega.privacy.android.app.interfaces.SnackbarShower
import mega.privacy.android.app.modalbottomsheet.ModalBottomSheetUtil.isBottomSheetDialogShown
import mega.privacy.android.app.modalbottomsheet.PhoneNumberBottomSheetDialogFragment
import mega.privacy.android.app.modalbottomsheet.PhotoBottomSheetDialogFragment
import mega.privacy.android.app.myAccount.ChangeEmailRequestResult
import mega.privacy.android.app.myAccount.MyAccountViewModel
import mega.privacy.android.app.presentation.changepassword.ChangePasswordActivity
import mega.privacy.android.app.presentation.editProfile.EditProfileViewModel
import mega.privacy.android.app.presentation.logout.LogoutConfirmationDialogM3
import mega.privacy.android.app.presentation.logout.LogoutViewModel
import mega.privacy.android.app.presentation.settings.exportrecoverykey.ExportRecoveryKeyActivity
import mega.privacy.android.app.presentation.testpassword.TestPasswordActivity
import mega.privacy.android.app.presentation.verification.SMSVerificationActivity
import mega.privacy.android.app.presentation.verifytwofactor.VerifyTwoFactorActivity
import mega.privacy.android.app.utils.Constants.CHANGE_MAIL_2FA
import mega.privacy.android.app.utils.Constants.REQUEST_CAMERA
import mega.privacy.android.app.utils.Constants.TAKE_PICTURE_PROFILE_CODE
import mega.privacy.android.app.utils.Util.checkTakePicture
import mega.privacy.android.app.utils.permission.PermissionUtils.hasPermissions
import mega.privacy.android.core.sharedcomponents.extension.isDarkMode
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.feature.myaccount.presentation.editprofile.model.EditProfileDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.EditProfileScreen
import timber.log.Timber
import javax.inject.Inject

/**
 * Compose implementation of [EditProfileActivity]. `MyAccountFragment` opens this activity
 * when the `ApiFeatures.EditProfileComposeUI` feature flag is enabled.
 */
@AndroidEntryPoint
class EditProfileComposeActivity : PasscodeActivity(), PhotoBottomSheetDialogFragment.PhotoCallback,
    PhoneNumberBottomSheetDialogFragment.PhoneNumberCallback, SnackbarShower {

    private val viewModel by viewModels<MyAccountViewModel>()
    private val editProfileViewModel by viewModels<EditProfileViewModel>()
    private val logoutViewModel by viewModels<LogoutViewModel>()

    /**
     * Monitors the application [ThemeMode].
     */
    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    private val snackbarHostState = SnackbarHostState()

    private var photoBottomSheet: PhotoBottomSheetDialogFragment? = null
    private var phoneNumberBottomSheet: PhoneNumberBottomSheetDialogFragment? = null

    private val selectPhotoLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { viewModel.handleAvatarChange(it) }
        }

    private val selectPhotoFromCloudDriveLauncher =
        registerForActivityResult(SelectProfilePictureActivityContract()) { nodeId ->
            nodeId?.let { viewModel.handleAvatarChange(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (shouldRefreshSessionDueToSDK(true)) return

        setContent {
            val themeMode by monitorThemeModeUseCase().collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val myAccountState by viewModel.state.collectAsStateWithLifecycle()
            val editProfileState by editProfileViewModel.state.collectAsStateWithLifecycle()
            val canAddPhoneNumber =
                myAccountState.canVerifyPhoneNumber && myAccountState.verifiedPhoneNumber == null

            LaunchedEffect(myAccountState.changeUserNameResult) {
                myAccountState.changeUserNameResult?.let {
                    snackbarHostState.showSnackbar(
                        getString(
                            if (it.isSuccess) R.string.success_changing_user_attributes
                            else R.string.error_changing_user_attributes
                        )
                    )
                    viewModel.markHandleChangeUserNameResult()
                }
            }
            LaunchedEffect(myAccountState.shouldNavigateToSmsVerification) {
                if (myAccountState.shouldNavigateToSmsVerification) {
                    startActivity(Intent(this@EditProfileComposeActivity, SMSVerificationActivity::class.java))
                    viewModel.onNavigatedToSmsVerification()
                }
            }
            LaunchedEffect(myAccountState.openTestPasswordScreenEvent) {
                if (myAccountState.openTestPasswordScreenEvent) {
                    startActivity(
                        Intent(this@EditProfileComposeActivity, TestPasswordActivity::class.java)
                            .putExtra(TestPasswordActivity.KEY_IS_LOGOUT, true)
                    )
                    viewModel.resetOpenTestPasswordScreenEvent()
                }
            }

            AndroidTheme(isDark = themeMode.isDarkMode()) {
                CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                    EditProfileScreen(
                        avatarFile = editProfileState.avatarFile,
                        avatarColor = editProfileState.avatarColor,
                        name = myAccountState.name,
                        email = myAccountState.email,
                        userChatStatus = editProfileState.userChatStatus,
                        firstName = editProfileState.firstName,
                        lastName = editProfileState.lastName,
                        canEditNameAndEmail = editProfileState.canEditNameAndEmail,
                        isPhoneNumberRegistered = myAccountState.verifiedPhoneNumber != null,
                        canAddPhoneNumber = canAddPhoneNumber,
                        offlineFilesExist = editProfileState.offlineFilesExist,
                        transfersExist = editProfileState.transfersExist,
                        isLoading = myAccountState.isLoading,
                        dialog = editProfileState.dialog,
                        changeEmailResult = myAccountState.changeEmailResult,
                        onNavigateBack = onBackPressedDispatcher::onBackPressed,
                        onChangeNameClick = {
                            editProfileViewModel.showDialog(EditProfileDialog.ChangeName)
                        },
                        onChangePictureClick = ::showPhotoBottomSheet,
                        onChangeEmailClick = {
                            viewModel.checkMultiFactorAuthenticationState()
                            editProfileViewModel.showDialog(EditProfileDialog.ChangeEmail)
                        },
                        onChangePasswordClick = {
                            startActivity(Intent(this, ChangePasswordActivity::class.java))
                        },
                        onPhoneNumberClick = { onPhoneNumberClick(canAddPhoneNumber) },
                        onBackUpRecoveryKeyClick = {
                            startActivity(Intent(this, ExportRecoveryKeyActivity::class.java))
                        },
                        onLogoutClick = viewModel::logout,
                        onConfirmChangeName = { firstName, lastName ->
                            viewModel.changeName(
                                editProfileState.firstName,
                                editProfileState.lastName,
                                firstName,
                                lastName,
                            )
                            editProfileViewModel.dismissDialog()
                        },
                        onConfirmChangeEmail = ::onConfirmChangeEmail,
                        onConfirmDeletePhoto = {
                            viewModel.deleteProfileAvatar(this, this)
                            editProfileViewModel.dismissDialog()
                        },
                        onConfirmRemovePhoneNumber = { isModify ->
                            viewModel.resetPhoneNumber(isModify, this)
                            editProfileViewModel.dismissDialog()
                        },
                        onDismissDialog = editProfileViewModel::dismissDialog,
                        onChangeEmailResultShown = viewModel::markHandleChangeEmailResult,
                    )
                    if (myAccountState.showLogoutConfirmationDialog) {
                        // LogoutViewModel starts the logout in init when there are no Offline files
                        // and no transfers, so it must be created only after the user taps "Log out".
                        val logoutState by logoutViewModel.state.collectAsStateWithLifecycle()
                        LogoutConfirmationDialogM3(
                            logoutState = logoutState,
                            onLogout = logoutViewModel::logout,
                            onDismissed = viewModel::dismissLogoutConfirmationDialog,
                        )
                    }
                }
            }
        }
    }

    private fun onConfirmChangeEmail(newEmail: String) {
        when (val result = viewModel.requestEmailChange(newEmail)) {
            is ChangeEmailRequestResult.Requires2FA -> startActivity(
                Intent(this, VerifyTwoFactorActivity::class.java)
                    .putExtra(VerifyTwoFactorActivity.KEY_VERIFY_TYPE, CHANGE_MAIL_2FA)
                    .putExtra(VerifyTwoFactorActivity.KEY_NEW_EMAIL, result.newEmail)
            )

            ChangeEmailRequestResult.Started -> Unit
            // ChangeEmailDialog calls onConfirm only for a valid new email, so requestEmailChange
            // must not return SameAsCurrentEmail or InvalidEmail. Log these results so that a
            // difference between the email check in the dialog and in requestEmailChange is visible.
            ChangeEmailRequestResult.SameAsCurrentEmail,
            ChangeEmailRequestResult.InvalidEmail,
                -> Timber.w("Change email request rejected: $result")
        }
        editProfileViewModel.dismissDialog()
    }

    private fun showPhotoBottomSheet() {
        if (photoBottomSheet.isBottomSheetDialogShown()) return

        photoBottomSheet = PhotoBottomSheetDialogFragment().also {
            it.show(supportFragmentManager, it.tag)
        }
    }

    private fun onPhoneNumberClick(canAddPhoneNumber: Boolean) {
        if (canAddPhoneNumber) {
            startActivity(Intent(this, SMSVerificationActivity::class.java))
        } else if (!phoneNumberBottomSheet.isBottomSheetDialogShown()) {
            phoneNumberBottomSheet = PhoneNumberBottomSheetDialogFragment().also {
                it.show(supportFragmentManager, it.tag)
            }
        }
    }

    @Suppress("deprecation")
    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        super.onActivityResult(requestCode, resultCode, intent)
        viewModel.manageActivityResult(requestCode, resultCode, this)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (grantResults.isEmpty()) {
            Timber.w("Permission request $requestCode was interrupted")
            return
        }

        if (requestCode == REQUEST_CAMERA && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (hasPermissions(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                checkTakePicture(this, TAKE_PICTURE_PROFILE_CODE)
            } else {
                showSnackbar(getString(R.string.denied_write_permissions))
            }
        }
    }

    override fun capturePhoto() {
        viewModel.capturePhoto(this)
    }

    override fun choosePhoto() {
        selectPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    override fun choosePhotoFromCloudDrive() {
        selectPhotoFromCloudDriveLauncher.launch(Unit)
    }

    override fun deletePhoto() {
        editProfileViewModel.showDialog(EditProfileDialog.DeletePhoto)
    }

    override fun showRemovePhoneNumberConfirmation(isModify: Boolean) {
        editProfileViewModel.showDialog(EditProfileDialog.RemovePhoneNumber(isModify))
    }

    private fun showSnackbar(message: String) {
        lifecycleScope.launch { snackbarHostState.showSnackbar(message) }
    }

    override fun showSnackbar(type: Int, content: String?, chatId: Long) {
        content?.let { showSnackbar(it) }
    }

    companion object {
        /**
         * Get the intent to open [EditProfileComposeActivity]
         */
        fun getIntent(context: Context) = Intent(context, EditProfileComposeActivity::class.java)
    }
}
