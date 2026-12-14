package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.indicators.LargeHUD
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.feature.myaccount.presentation.editprofile.model.EditProfileDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.ChangeEmailDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.ChangeEmailResultDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.ChangeNameDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.DeletePhotoDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.RemovePhoneNumberDialog
import mega.privacy.android.shared.resources.R as sharedR
import java.io.File

/**
 * Screen to edit the profile of the current user.
 *
 * @param avatarFile avatar image, or null to show only [avatarColor]
 * @param avatarFileLastModified last modified time of [avatarFile], in milliseconds
 * @param avatarColor background color behind the avatar image, as an ARGB value
 * @param name full name of the current user
 * @param email email of the current user
 * @param userChatStatus chat online status of the current user
 * @param firstName first name that the change name dialog shows when it opens
 * @param lastName last name that the change name dialog shows when it opens
 * @param canEditNameAndEmail false to hide the options to change the name and the email
 * @param isPhoneNumberRegistered true if the account has a verified phone number
 * @param canAddPhoneNumber true if the user can verify a phone number. The phone number option is
 * hidden when this value and [isPhoneNumberRegistered] are both false.
 * @param canChoosePictureFromCloudDrive true to show the option to choose the profile picture from
 * the Cloud Drive
 * @param canDeletePicture true to show the option to delete the profile picture
 * @param offlineFilesExist true to show the warning that logout deletes the Offline files
 * @param transfersExist true to show the warning that logout cancels the transfers
 * @param isLoading true to show the loading indicator
 * @param dialog dialog to show, or null if no dialog is shown
 * @param changeEmailResult result of the last email change, or null if there is no result to show
 * @param onNavigateBack
 * @param onChangeNameClick
 * @param onChangeEmailClick
 * @param onChangePasswordClick
 * @param onPhoneNumberClick
 * @param onTakePictureClick
 * @param onChoosePictureClick
 * @param onChoosePictureFromCloudDriveClick
 * @param onDeletePictureClick
 * @param onBackUpRecoveryKeyClick
 * @param onLogoutClick
 * @param onConfirmChangeName invoked with the new first name and last name
 * @param onConfirmChangeEmail invoked with a valid new email
 * @param onConfirmDeletePhoto
 * @param onConfirmRemovePhoneNumber invoked with true to modify the phone number, false to remove it
 * @param onDismissDialog invoked when the dialog in [dialog] is closed
 * @param onChangeEmailResultShown invoked when the change email result dialog is closed
 * @param modifier
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    avatarFile: File?,
    avatarFileLastModified: Long,
    avatarColor: Int,
    name: String,
    email: String,
    userChatStatus: UserChatStatus,
    firstName: String,
    lastName: String,
    canEditNameAndEmail: Boolean,
    isPhoneNumberRegistered: Boolean,
    canAddPhoneNumber: Boolean,
    canChoosePictureFromCloudDrive: Boolean,
    canDeletePicture: Boolean,
    offlineFilesExist: Boolean,
    transfersExist: Boolean,
    isLoading: Boolean,
    dialog: EditProfileDialog?,
    changeEmailResult: Result<String>?,
    onNavigateBack: () -> Unit,
    onChangeNameClick: () -> Unit,
    onChangeEmailClick: () -> Unit,
    onChangePasswordClick: () -> Unit,
    onPhoneNumberClick: () -> Unit,
    onTakePictureClick: () -> Unit,
    onChoosePictureClick: () -> Unit,
    onChoosePictureFromCloudDriveClick: () -> Unit,
    onDeletePictureClick: () -> Unit,
    onBackUpRecoveryKeyClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onConfirmChangeName: (firstName: String, lastName: String) -> Unit,
    onConfirmChangeEmail: (String) -> Unit,
    onConfirmDeletePhoto: () -> Unit,
    onConfirmRemovePhoneNumber: (isModify: Boolean) -> Unit,
    onDismissDialog: () -> Unit,
    onChangeEmailResultShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPictureSheet by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val collapseRangePx = with(LocalDensity.current) {
        (EXPANDED_HEIGHT - statusBarHeight - TOOLBAR_HEIGHT).toPx().coerceAtLeast(0f)
    }
    SideEffect {
        scrollBehavior.state.heightOffsetLimit = -collapseRangePx
    }

    MegaScaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(EDIT_PROFILE_SCREEN_TAG),
        topBar = {
            EditProfileHeader(
                avatarFile = avatarFile,
                avatarFileLastModified = avatarFileLastModified,
                avatarColor = Color(avatarColor),
                name = name,
                email = email,
                userChatStatus = userChatStatus,
                collapsedFraction = scrollBehavior.state.collapsedFraction,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                if (canEditNameAndEmail) {
                    EditProfileOption(
                        modifier = Modifier.testTag(EDIT_PROFILE_CHANGE_NAME_TAG),
                        text = stringResource(sharedR.string.edit_profile_change_name_title),
                        onClick = onChangeNameClick,
                    )
                }
                EditProfileOption(
                    modifier = Modifier.testTag(EDIT_PROFILE_CHANGE_PICTURE_TAG),
                    text = stringResource(sharedR.string.edit_profile_change_profile_picture_option),
                    onClick = { showPictureSheet = true },
                )
                if (canEditNameAndEmail) {
                    EditProfileOption(
                        modifier = Modifier.testTag(EDIT_PROFILE_CHANGE_EMAIL_TAG),
                        text = stringResource(sharedR.string.general_change_email_address),
                        onClick = onChangeEmailClick,
                    )
                }
                EditProfileOption(
                    modifier = Modifier.testTag(EDIT_PROFILE_CHANGE_PASSWORD_TAG),
                    text = stringResource(sharedR.string.edit_profile_change_password_option),
                    onClick = onChangePasswordClick,
                )
                if (isPhoneNumberRegistered || canAddPhoneNumber) {
                    EditProfileOption(
                        modifier = Modifier.testTag(EDIT_PROFILE_PHONE_NUMBER_TAG),
                        text = stringResource(
                            if (isPhoneNumberRegistered) sharedR.string.edit_profile_modify_phone_number_title
                            else sharedR.string.edit_profile_add_phone_number_option
                        ),
                        onClick = onPhoneNumberClick,
                    )
                }
                RecoveryKeySection(onBackUpRecoveryKeyClick = onBackUpRecoveryKeyClick)
                LogoutSection(
                    offlineFilesExist = offlineFilesExist,
                    transfersExist = transfersExist,
                    onLogoutClick = onLogoutClick,
                )
            }

            if (isLoading) {
                LargeHUD(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag(EDIT_PROFILE_LOADING_TAG)
                )
            }
        }
    }

    if (showPictureSheet) {
        EditProfilePictureBottomSheet(
            canChooseFromCloudDrive = canChoosePictureFromCloudDrive,
            canDeletePicture = canDeletePicture,
            onDismiss = { showPictureSheet = false },
            onTakePictureClick = onTakePictureClick,
            onChoosePictureClick = onChoosePictureClick,
            onChooseFromCloudDriveClick = onChoosePictureFromCloudDriveClick,
            onDeletePictureClick = onDeletePictureClick,
        )
    }

    EditProfileDialogs(
        dialog = dialog,
        firstName = firstName,
        lastName = lastName,
        email = email,
        onConfirmChangeName = onConfirmChangeName,
        onConfirmChangeEmail = onConfirmChangeEmail,
        onConfirmDeletePhoto = onConfirmDeletePhoto,
        onConfirmRemovePhoneNumber = onConfirmRemovePhoneNumber,
        onDismissDialog = onDismissDialog,
    )

    changeEmailResult?.let {
        ChangeEmailResultDialog(result = it, onDismiss = onChangeEmailResultShown)
    }
}

@Composable
private fun EditProfileDialogs(
    dialog: EditProfileDialog?,
    firstName: String,
    lastName: String,
    email: String,
    onConfirmChangeName: (firstName: String, lastName: String) -> Unit,
    onConfirmChangeEmail: (String) -> Unit,
    onConfirmDeletePhoto: () -> Unit,
    onConfirmRemovePhoneNumber: (isModify: Boolean) -> Unit,
    onDismissDialog: () -> Unit,
) {
    when (dialog) {
        EditProfileDialog.ChangeName -> ChangeNameDialog(
            firstName = firstName,
            lastName = lastName,
            onConfirm = onConfirmChangeName,
            onDismiss = onDismissDialog,
        )

        EditProfileDialog.ChangeEmail -> ChangeEmailDialog(
            email = email,
            onConfirm = onConfirmChangeEmail,
            onDismiss = onDismissDialog,
        )

        EditProfileDialog.DeletePhoto -> DeletePhotoDialog(
            onConfirm = onConfirmDeletePhoto,
            onDismiss = onDismissDialog,
        )

        is EditProfileDialog.RemovePhoneNumber -> RemovePhoneNumberDialog(
            isModify = dialog.isModify,
            onConfirm = { onConfirmRemovePhoneNumber(dialog.isModify) },
            onDismiss = onDismissDialog,
        )

        null -> Unit
    }
}

@CombinedThemePreviews
@Composable
private fun EditProfileScreenPreview() {
    AndroidThemeForPreviews {
        EditProfileScreenForPreview(
            name = "Alice Anderson",
            email = "alice@example.com",
            canEditNameAndEmail = true,
            isPhoneNumberRegistered = true,
            canAddPhoneNumber = false,
            offlineFilesExist = true,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun EditProfileScreenBusinessSubUserPreview() {
    AndroidThemeForPreviews {
        EditProfileScreenForPreview(
            name = "Bob Brown",
            email = "bob@example.com",
            canEditNameAndEmail = false,
            isPhoneNumberRegistered = false,
            canAddPhoneNumber = true,
            offlineFilesExist = false,
        )
    }
}

@Composable
internal fun EditProfileScreenForPreview(
    name: String,
    email: String,
    canEditNameAndEmail: Boolean,
    isPhoneNumberRegistered: Boolean,
    canAddPhoneNumber: Boolean,
    offlineFilesExist: Boolean,
) {
    EditProfileScreen(
        avatarFile = null,
        avatarFileLastModified = 0L,
        avatarColor = 0xFF2E7D32.toInt(),
        name = name,
        email = email,
        userChatStatus = UserChatStatus.Online,
        firstName = name.substringBefore(" "),
        lastName = name.substringAfter(" "),
        canEditNameAndEmail = canEditNameAndEmail,
        isPhoneNumberRegistered = isPhoneNumberRegistered,
        canAddPhoneNumber = canAddPhoneNumber,
        canChoosePictureFromCloudDrive = true,
        canDeletePicture = true,
        offlineFilesExist = offlineFilesExist,
        transfersExist = false,
        isLoading = false,
        dialog = null,
        changeEmailResult = null,
        onNavigateBack = {},
        onChangeNameClick = {},
        onChangeEmailClick = {},
        onChangePasswordClick = {},
        onPhoneNumberClick = {},
        onTakePictureClick = {},
        onChoosePictureClick = {},
        onChoosePictureFromCloudDriveClick = {},
        onDeletePictureClick = {},
        onBackUpRecoveryKeyClick = {},
        onLogoutClick = {},
        onConfirmChangeName = { _, _ -> },
        onConfirmChangeEmail = {},
        onConfirmDeletePhoto = {},
        onConfirmRemovePhoneNumber = {},
        onDismissDialog = {},
        onChangeEmailResultShown = {},
    )
}

internal const val EDIT_PROFILE_SCREEN_TAG = "edit_profile_screen"
internal const val EDIT_PROFILE_CHANGE_NAME_TAG = "edit_profile_screen:option_change_name"
internal const val EDIT_PROFILE_CHANGE_PICTURE_TAG = "edit_profile_screen:option_change_picture"
internal const val EDIT_PROFILE_CHANGE_EMAIL_TAG = "edit_profile_screen:option_change_email"
internal const val EDIT_PROFILE_CHANGE_PASSWORD_TAG = "edit_profile_screen:option_change_password"
internal const val EDIT_PROFILE_PHONE_NUMBER_TAG = "edit_profile_screen:option_phone_number"
internal const val EDIT_PROFILE_LOADING_TAG = "edit_profile_screen:loading"
