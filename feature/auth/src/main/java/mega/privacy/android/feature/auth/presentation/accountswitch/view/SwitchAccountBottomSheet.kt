package mega.privacy.android.feature.auth.presentation.accountswitch.view

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.SmallInfiniteSpinnerIndicator
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.RowSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.modifiers.shimmerEffect
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.auth.presentation.accountswitch.model.RegisteredAccountItem
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import mega.privacy.android.shared.account.presentation.widget.view.Avatar
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Bottom sheet that lists every account registered on this device. The user can switch to
 * one of them, or open the login screen to add a new account.
 *
 * The sheet has an edit mode, opened from the toolbar, in which the accounts that are not
 * signed in show a remove button. The current account and the add new account row are disabled
 * in edit mode, because neither of them can be removed.
 *
 * @param accounts Accounts registered on this device.
 * @param currentAccountHandle Handle of the account currently signed in, or null if it is not
 * known yet. Edit mode is not available while it is null.
 * @param isLoading True while the accounts are loading. The sheet then shows placeholder rows
 * instead of the accounts.
 * @param switchingAccountHandle Handle of the account that the user is switching to, or null if
 * no switch is in progress. The row of this account shows a progress indicator, and no row can
 * be selected until the switch ends.
 * @param isRemoveAccountEnabled True if the user can remove accounts, showing the edit button.
 * @param onAccountSelected Called with the handle of the selected account.
 * @param onRemoveAccountClicked Called with the handle of the account whose remove button is
 * clicked.
 * @param onAddNewAccountClicked Called when the add new account row is clicked.
 * @param onDismissSheet Called when the sheet is dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwitchAccountBottomSheet(
    accounts: ImmutableList<RegisteredAccountItem>,
    currentAccountHandle: String?,
    isLoading: Boolean,
    switchingAccountHandle: String?,
    isRemoveAccountEnabled: Boolean,
    onAccountSelected: (handle: String) -> Unit,
    onRemoveAccountClicked: (handle: String) -> Unit,
    onAddNewAccountClicked: () -> Unit,
    onDismissSheet: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
) {
    var isEditMode by rememberSaveable { mutableStateOf(false) }
    val isSwitching = switchingAccountHandle != null
    // Edit mode is not available without the current account handle, because the sheet cannot
    // identify the current account and would show a remove button for it.
    val canEdit = !isLoading && isRemoveAccountEnabled && currentAccountHandle != null &&
            accounts.any { it.handle != currentAccountHandle }
    val isEditing = isEditMode && canEdit

    // Leaves edit mode when no account can be removed, so that the sheet does not open in edit
    // mode again when an account that can be removed is added.
    LaunchedEffect(canEdit) {
        if (!canEdit) isEditMode = false
    }

    MegaModalBottomSheet(
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        onDismissRequest = onDismissSheet,
        modifier = modifier
            .statusBarsPadding()
            .semantics { testTagsAsResourceId = true }
            .testTag(SwitchAccountBottomSheetTestTags.SHEET),
        sheetState = sheetState,
        windowInsets = WindowInsets.navigationBars,
        topBar = {
            SwitchAccountSheetToolbar(
                isEditMode = isEditing,
                canEdit = canEdit,
                enabled = !isSwitching,
                onEditClicked = { isEditMode = true },
                onCloseEditClicked = { isEditMode = false },
            )
        },
    ) {
        if (isLoading) {
            SwitchAccountListLoading()
        } else {
            SwitchAccountList(
                accounts = accounts,
                currentAccountHandle = currentAccountHandle,
                switchingAccountHandle = switchingAccountHandle,
                isEditing = isEditing,
                onAccountSelected = onAccountSelected,
                onRemoveAccountClicked = onRemoveAccountClicked,
                onAddNewAccountClicked = onAddNewAccountClicked,
            )
        }
    }
}

/**
 * Toolbar of the switch account sheet. It shows the edit button, or the close button when the
 * sheet is in edit mode.
 */
@Composable
internal fun SwitchAccountSheetToolbar(
    isEditMode: Boolean,
    canEdit: Boolean,
    enabled: Boolean,
    onEditClicked: () -> Unit,
    onCloseEditClicked: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isEditMode) {
            IconButton(
                modifier = Modifier.testTag(SwitchAccountBottomSheetTestTags.CLOSE_EDIT),
                onClick = onCloseEditClicked,
            ) {
                MegaIcon(
                    painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.X),
                    tint = IconColor.Primary,
                    contentDescription = stringResource(sharedR.string.general_close),
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (!isEditMode && canEdit) {
            IconButton(
                modifier = Modifier.testTag(SwitchAccountBottomSheetTestTags.EDIT),
                enabled = enabled,
                onClick = onEditClicked,
            ) {
                MegaIcon(
                    painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Pen1),
                    tint = IconColor.Primary,
                    contentDescription = stringResource(sharedR.string.general_edit),
                )
            }
        }
    }
}

/**
 * Account rows and the add new account row of the switch account sheet.
 */
@Composable
internal fun SwitchAccountList(
    accounts: ImmutableList<RegisteredAccountItem>,
    currentAccountHandle: String?,
    switchingAccountHandle: String?,
    isEditing: Boolean,
    onAccountSelected: (handle: String) -> Unit,
    onRemoveAccountClicked: (handle: String) -> Unit,
    onAddNewAccountClicked: () -> Unit,
) {
    val isSwitching = switchingAccountHandle != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        accounts.forEach { item ->
            val isCurrentAccount = item.handle == currentAccountHandle
            AccountSwitcherCard(
                modifier = Modifier.testTag(
                    SwitchAccountBottomSheetTestTags.accountItem(item.handle)
                ),
                title = item.displayName,
                subtitle = item.email?.takeIf { it != item.displayName },
                isDisabled = isEditing && isCurrentAccount,
                isClickable = !isSwitching && !isEditing,
                onClick = { onAccountSelected(item.handle) },
                leadingElement = {
                    Avatar(
                        modifier = Modifier.size(32.dp),
                        content = item.avatar,
                    )
                },
                trailingElement = {
                    if (item.handle == switchingAccountHandle) {
                        SmallInfiniteSpinnerIndicator(
                            modifier = Modifier.testTag(
                                SwitchAccountBottomSheetTestTags.switchingProgress(item.handle)
                            ),
                        )
                    } else if (isCurrentAccount) {
                        MegaIcon(
                            painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Check),
                            supportTint = SupportColor.Success,
                            contentDescription = null,
                        )
                    } else if (isEditing) {
                        MegaIcon(
                            modifier = Modifier
                                .clickable(
                                    enabled = !isSwitching,
                                    role = Role.Button,
                                    onClick = { onRemoveAccountClicked(item.handle) },
                                )
                                .testTag(
                                    SwitchAccountBottomSheetTestTags.removeAccount(item.handle)
                                ),
                            painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Trash),
                            supportTint = SupportColor.Error,
                            contentDescription = stringResource(sharedR.string.general_remove),
                        )
                    }
                },
            )
        }
        AccountSwitcherCard(
            modifier = Modifier.testTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT),
            title = stringResource(sharedR.string.switch_account_sheet_add_new_account_title),
            subtitle = stringResource(
                sharedR.string.switch_account_sheet_add_new_account_subtitle
            ),
            isDisabled = isEditing,
            isClickable = !isSwitching && !isEditing,
            onClick = onAddNewAccountClicked,
            leadingElement = {
                MegaIcon(
                    painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.PlusCircle),
                    tint = IconColor.Secondary,
                    contentDescription = null,
                )
            },
        )
    }
}

/**
 * Placeholder rows of the switch account sheet, shown while the accounts are loading.
 */
@Composable
internal fun SwitchAccountListLoading() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
            .testTag(SwitchAccountBottomSheetTestTags.LOADING),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The rows have no card background, because the shimmer draws with the Surface2 color
        // and would not be visible on a Surface2 card.
        repeat(LOADING_ROW_COUNT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Spacer(
                    modifier = Modifier
                        .size(32.dp)
                        .shimmerEffect(shape = CircleShape)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Spacer(
                        modifier = Modifier
                            .width(140.dp)
                            .height(14.dp)
                            .shimmerEffect(shape = RoundedCornerShape(4.dp))
                    )
                    Spacer(
                        modifier = Modifier
                            .width(220.dp)
                            .height(12.dp)
                            .shimmerEffect(shape = RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

/**
 * Card row of the switch account sheet.
 *
 * @param isDisabled True to show the row with reduced opacity, as a row that cannot be used.
 * @param isClickable True if a click on the row calls [onClick]. A row that is not clickable
 * and not disabled has no click action, so that the screen reader does not read it as disabled.
 */
@Composable
private fun AccountSwitcherCard(
    title: String,
    subtitle: String?,
    isDisabled: Boolean,
    isClickable: Boolean,
    onClick: () -> Unit,
    leadingElement: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailingElement: (@Composable () -> Unit)? = null,
) {
    RowSurface(
        surfaceColor = SurfaceColor.Surface2,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isDisabled) DISABLED_ALPHA else 1f)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (isClickable && !isDisabled) Modifier.clickable(onClick = onClick) else Modifier
            )
            // Merges the row, so that the screen reader reads it as one item whether or not it
            // is clickable, and reads the disabled state of the row.
            .semantics(mergeDescendants = true) { if (isDisabled) disabled() },
    ) {
        // The padding is on this inner row, because RowSurface adds the background after the
        // modifier, and the background must also fill the padding.
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                leadingElement()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MegaText(
                    text = title,
                    textColor = TextColor.Primary,
                    style = AppTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    MegaText(
                        text = it,
                        textColor = TextColor.Secondary,
                        style = AppTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailingElement != null) {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    trailingElement()
                }
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.4f

// The number of placeholder rows in the loading state of the Figma design.
private const val LOADING_ROW_COUNT = 4

internal object SwitchAccountBottomSheetTestTags {
    private const val SWITCH_ACCOUNT_SHEET = "switch_account_bottom_sheet"
    const val SHEET = SWITCH_ACCOUNT_SHEET
    const val ACCOUNT_ITEM = "$SWITCH_ACCOUNT_SHEET:account_item"
    const val ADD_NEW_ACCOUNT = "$SWITCH_ACCOUNT_SHEET:add_new_account"
    const val REMOVE_ACCOUNT = "$SWITCH_ACCOUNT_SHEET:remove_account"
    const val EDIT = "$SWITCH_ACCOUNT_SHEET:edit"
    const val CLOSE_EDIT = "$SWITCH_ACCOUNT_SHEET:close_edit"
    const val LOADING = "$SWITCH_ACCOUNT_SHEET:loading"
    const val SWITCHING_PROGRESS = "$SWITCH_ACCOUNT_SHEET:switching_progress"

    fun accountItem(handle: String) = "$ACCOUNT_ITEM:$handle"
    fun removeAccount(handle: String) = "$REMOVE_ACCOUNT:$handle"
    fun switchingProgress(handle: String) = "$SWITCHING_PROGRESS:$handle"
}

// The avatar colors are user data, not theme colors, so the preview uses fixed values. The text
// size is the size that the Menu uses for the 32dp avatar.
private fun previewAvatar(text: String, color: Long) = TextAvatarContent(
    avatarText = text,
    backgroundColor = color.toInt(),
    showBorder = false,
    textSize = 18.sp,
)

// Previews the content of the sheet without MegaModalBottomSheet, because the static preview
// cannot render the separate window of a modal bottom sheet.
@CombinedThemePreviews
@Composable
private fun SwitchAccountBottomSheetPreview(
    @PreviewParameter(BooleanProvider::class) isEditMode: Boolean,
) {
    AndroidThemeForPreviews {
        ColumnSurface(surfaceColor = SurfaceColor.Surface1) {
            SwitchAccountSheetToolbar(
                isEditMode = isEditMode,
                canEdit = true,
                enabled = true,
                onEditClicked = {},
                onCloseEditClicked = {},
            )
            SwitchAccountList(
                accounts = previewAccounts,
                currentAccountHandle = "1",
                switchingAccountHandle = null,
                isEditing = isEditMode,
                onAccountSelected = {},
                onRemoveAccountClicked = {},
                onAddNewAccountClicked = {},
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun SwitchAccountBottomSheetLoadingPreview() {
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

@CombinedThemePreviews
@Composable
private fun SwitchAccountBottomSheetSwitchingPreview() {
    AndroidThemeForPreviews {
        ColumnSurface(surfaceColor = SurfaceColor.Surface1) {
            SwitchAccountSheetToolbar(
                isEditMode = false,
                canEdit = true,
                enabled = false,
                onEditClicked = {},
                onCloseEditClicked = {},
            )
            SwitchAccountList(
                accounts = previewAccounts,
                currentAccountHandle = "1",
                switchingAccountHandle = "2",
                isEditing = false,
                onAccountSelected = {},
                onRemoveAccountClicked = {},
                onAddNewAccountClicked = {},
            )
        }
    }
}

private val previewAccounts = persistentListOf(
    RegisteredAccountItem(
        handle = "1",
        displayName = "John Doe",
        email = "john.doe@example.com",
        avatar = previewAvatar(text = "J", color = 0xFF00A382),
    ),
    RegisteredAccountItem(
        handle = "2",
        displayName = "Frank",
        email = "frank@example.com",
        avatar = previewAvatar(text = "F", color = 0xFFF288C7),
    ),
)
