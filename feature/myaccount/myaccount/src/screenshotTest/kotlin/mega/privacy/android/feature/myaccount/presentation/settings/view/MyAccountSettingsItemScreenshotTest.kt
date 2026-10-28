package mega.privacy.android.feature.myaccount.presentation.settings.view

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent

class MyAccountSettingsItemScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MyAccountSettingsItemData() {
        AndroidThemeForPreviews {
            MyAccountSettingsItemView(
                uiState = MyAccountSettingsItemUiState.Data(
                    name = "John Doe",
                    email = "john.doe@mega.nz",
                    avatarContent = TextAvatarContent(
                        avatarText = "J",
                        backgroundColor = 0xFF00A886.toInt(),
                        showBorder = false,
                        textSize = 18.sp,
                    ),
                ),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MyAccountSettingsItemLongNameAndEmail() {
        AndroidThemeForPreviews {
            MyAccountSettingsItemView(
                uiState = MyAccountSettingsItemUiState.Data(
                    name = "Johnathan Alexander Maximilian Doe-Montgomery the Third",
                    email = "johnathan.alexander.maximilian.doe-montgomery@example-mega.nz",
                    avatarContent = TextAvatarContent(
                        avatarText = "J",
                        backgroundColor = 0xFF00A886.toInt(),
                        showBorder = false,
                        textSize = 18.sp,
                    ),
                ),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MyAccountSettingsItemLoading() {
        AndroidThemeForPreviews {
            MyAccountSettingsItemView(
                uiState = MyAccountSettingsItemUiState.Loading,
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
