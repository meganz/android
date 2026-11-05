package mega.privacy.android.feature.auth.presentation.accountswitch.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.auth.presentation.accountswitch.model.RegisteredAccountItem
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent

/**
 * Renders the content of the switch account sheet without the modal sheet, because the
 * screenshot renderer cannot draw the separate window of a modal bottom sheet. Normal mode and
 * edit mode have different toolbar buttons, trailing icons and disabled rows, so each mode has
 * its own golden. The loading state also has its own golden.
 */
class SwitchAccountBottomSheetScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SwitchAccountSheetNormalMode() {
        SwitchAccountSheetContent(isEditing = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SwitchAccountSheetEditMode() {
        SwitchAccountSheetContent(isEditing = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SwitchAccountSheetLoading() {
        AndroidThemeForPreviews {
            ColumnSurface(surfaceColor = SurfaceColor.Surface1) {
                SwitchAccountSheetToolbar(
                    isEditMode = false,
                    canEdit = false,
                    enabled = true,
                    onEditClicked = {},
                    onCloseEditClicked = {},
                )
                SwitchAccountListLoading()
            }
        }
    }

    @Composable
    private fun SwitchAccountSheetContent(isEditing: Boolean) {
        AndroidThemeForPreviews {
            ColumnSurface(surfaceColor = SurfaceColor.Surface1) {
                SwitchAccountSheetToolbar(
                    isEditMode = isEditing,
                    canEdit = true,
                    enabled = true,
                    onEditClicked = {},
                    onCloseEditClicked = {},
                )
                SwitchAccountList(
                    accounts = persistentListOf(
                        RegisteredAccountItem(
                            handle = "1",
                            displayName = "John Doe",
                            email = "john.doe@example.com",
                            avatar = avatar(text = "J", color = 0xFF00A382),
                        ),
                        RegisteredAccountItem(
                            handle = "2",
                            displayName = "Frank",
                            email = "frank@example.com",
                            avatar = avatar(text = "F", color = 0xFFF288C7),
                        ),
                    ),
                    currentAccountHandle = "1",
                    switchingAccountHandle = null,
                    isEditing = isEditing,
                    onAccountSelected = {},
                    onRemoveAccountClicked = {},
                    onAddNewAccountClicked = {},
                )
            }
        }
    }

    private fun avatar(text: String, color: Long) = TextAvatarContent(
        avatarText = text,
        backgroundColor = color.toInt(),
        showBorder = false,
        textSize = 18.sp,
    )
}
