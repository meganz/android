package mega.privacy.android.feature.myaccount.presentation.settings.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.settings.SkeletonPreferenceItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import mega.privacy.android.shared.account.presentation.widget.view.Avatar
import mega.privacy.android.thirdpartylib.twemoji.EmojiUtilsShortcodes

/**
 * Row that shows the avatar, the name and the email of the user on the settings landing screen.
 *
 * @param uiState State of the row
 * @param onClick Called when the user taps the row
 * @param modifier Modifier of the row
 */
@Composable
internal fun MyAccountSettingsItemView(
    uiState: MyAccountSettingsItemUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        MyAccountSettingsItemUiState.Loading -> Box(
            modifier = modifier.testTag(MY_ACCOUNT_SETTINGS_ITEM_LOADING_TAG),
        ) {
            SkeletonPreferenceItem(showFooter = true)
        }

        is MyAccountSettingsItemUiState.Data -> {
            val emojifiedName = remember(uiState.name) {
                EmojiUtilsShortcodes.emojify(uiState.name)
            }
            FlexibleLineListItem(
                modifier = modifier.testTag(MY_ACCOUNT_SETTINGS_ITEM_TAG),
                title = emojifiedName,
                subtitle = uiState.email,
                titleMaxLines = 1,
                subtitleMaxLines = 1,
                leadingElement = {
                    Avatar(
                        modifier = Modifier.testTag(MY_ACCOUNT_SETTINGS_ITEM_AVATAR_TAG),
                        content = uiState.avatarContent,
                    )
                },
                trailingElement = {
                    MegaIcon(
                        painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.ChevronRight),
                        tint = IconColor.Secondary,
                        contentDescription = null,
                    )
                },
                onClickListener = onClick,
            )
        }
    }
}

internal const val MY_ACCOUNT_SETTINGS_ITEM_TAG = "my_account_settings_item"
internal const val MY_ACCOUNT_SETTINGS_ITEM_AVATAR_TAG = "my_account_settings_item:avatar"
internal const val MY_ACCOUNT_SETTINGS_ITEM_LOADING_TAG = "my_account_settings_item:loading"

@CombinedThemePreviews
@Composable
private fun MyAccountSettingsItemViewPreview() {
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

@CombinedThemePreviews
@Composable
private fun MyAccountSettingsItemViewLoadingPreview() {
    AndroidThemeForPreviews {
        MyAccountSettingsItemView(
            uiState = MyAccountSettingsItemUiState.Loading,
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
