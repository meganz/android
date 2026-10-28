package mega.privacy.android.feature.myaccount.presentation.settings.mapper

import androidx.compose.ui.unit.sp
import mega.privacy.android.domain.entity.UserAccount
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.shared.account.presentation.mapper.AvatarContentMapper
import java.io.File
import javax.inject.Inject

/**
 * Maps a [UserAccount] and the avatar of the user to [MyAccountSettingsItemUiState.Data].
 */
internal class MyAccountSettingsItemUiStateMapper @Inject constructor(
    private val avatarContentMapper: AvatarContentMapper,
) {

    /**
     * @return The mapped state, or null when the account has no user id because the user is not
     * logged in yet
     */
    suspend operator fun invoke(
        userAccount: UserAccount,
        avatarFile: File?,
        avatarColor: Int,
    ): MyAccountSettingsItemUiState.Data? {
        userAccount.userId ?: return null
        val name = userAccount.fullName?.takeIf { it.isNotBlank() } ?: userAccount.email
        return MyAccountSettingsItemUiState.Data(
            name = name,
            email = userAccount.email,
            avatarContent = avatarContentMapper(
                fullName = name,
                localFile = avatarFile,
                showBorder = false,
                textSize = 18.sp,
                backgroundColor = avatarColor,
            ),
        )
    }
}
