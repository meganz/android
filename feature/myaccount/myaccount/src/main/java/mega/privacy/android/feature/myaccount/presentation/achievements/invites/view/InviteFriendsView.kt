package mega.privacy.android.feature.myaccount.presentation.achievements.invites.view

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.dialogs.BasicImageDialog
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.myaccount.presentation.achievements.invites.model.InviteFriendsUIState
import mega.privacy.android.feature.myaccount.presentation.achievements.util.getTextByDurationInDays
import mega.privacy.android.feature.myaccount.presentation.achievements.util.toUnitString
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

internal object InviteFriendsViewTestTags {
    // InviteFriendsView
    private const val INVITE_FRIENDS_VIEW = "invite_friends_view"
    const val TOOLBAR = "$INVITE_FRIENDS_VIEW:toolbar"
    const val IMAGE_MAIN = "$INVITE_FRIENDS_VIEW:image_main"
    const val DESCRIPTION = "$INVITE_FRIENDS_VIEW:description"
    const val INVITE_CONTACTS_BUTTON = "$INVITE_FRIENDS_VIEW:invite_contacts_button"
    const val HOW_IT_WORKS_TITLE = "$INVITE_FRIENDS_VIEW:how_it_works_title"
    const val HOW_IT_WORKS_DESCRIPTION = "$INVITE_FRIENDS_VIEW:how_it_works_description"
    const val FOOTER = "$INVITE_FRIENDS_VIEW:footer"

    // InviteConfirmationDialog
    private const val INVITE_CONFIRMATION_DIALOG = "invite_friends_confirmation_dialog"
    const val DIALOG_CONTAINER = "$INVITE_CONFIRMATION_DIALOG:dialog_container"
}

/**
 * Invite Friends Screen in Jetpack Compose.
 *
 * @param uiState the referral storage state driving the explainer copy.
 * @param sentInvitesCount the number of invitations returned by the invite-contact flow, or null
 * when no invitations were sent; a non-null value shows the confirmation dialog.
 * @param onInviteClick invoked when the invite-contacts button is tapped.
 * @param onConfirmationDismiss invoked when the confirmation dialog is dismissed.
 * @param onBack invoked when the toolbar back arrow is tapped.
 */
@Composable
internal fun InviteFriendsView(
    uiState: InviteFriendsUIState,
    sentInvitesCount: Int?,
    onInviteClick: () -> Unit,
    onConfirmationDismiss: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val storageFormatted = remember(uiState.grantStorageInBytes) {
        uiState.grantStorageInBytes.toUnitString(context)
    }
    val scrollState = rememberScrollState()

    MegaScaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            MegaTopAppBar(
                modifier = Modifier.testTag(InviteFriendsViewTestTags.TOOLBAR),
                title = stringResource(id = sharedR.string.title_referral_bonuses),
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
    ) { padding ->
        Column(
            modifier = modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            ColumnSurface(
                surfaceColor = SurfaceColor.Surface1,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .wrapContentHeight(),
            ) {
                Image(
                    modifier = Modifier
                        .testTag(InviteFriendsViewTestTags.IMAGE_MAIN)
                        .padding(top = 20.dp)
                        .align(Alignment.CenterHorizontally),
                    painter = painterResource(id = iconPackR.drawable.ic_invite_friends_big),
                    contentDescription = "Invite Friends Image"
                )
                MegaText(
                    modifier = Modifier
                        .testTag(InviteFriendsViewTestTags.DESCRIPTION)
                        .padding(top = 24.dp, start = 24.dp, end = 24.dp)
                        .align(Alignment.CenterHorizontally),
                    text = uiState.durationInDays.getTextByDurationInDays(
                        context = context,
                        daysStringId = sharedR.string.figures_storage_referrals_achievements_text,
                        permanentStringId = sharedR.string.figures_storage_referrals_achievements_text_permanent,
                        storage = storageFormatted
                    ),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                PrimaryFilledButton(
                    modifier = Modifier
                        .testTag(InviteFriendsViewTestTags.INVITE_CONTACTS_BUTTON)
                        .padding(top = 16.dp, bottom = 26.dp)
                        .align(Alignment.CenterHorizontally),
                    text = stringResource(id = sharedR.string.invite_contacts),
                    onClick = onInviteClick,
                )
            }

            ColumnSurface(
                surfaceColor = SurfaceColor.Surface1,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .wrapContentHeight(),
            ) {
                MegaText(
                    modifier = Modifier
                        .testTag(InviteFriendsViewTestTags.HOW_IT_WORKS_TITLE)
                        .padding(top = 24.dp)
                        .align(Alignment.CenterHorizontally),
                    text = stringResource(id = sharedR.string.title_achievement_invite_friends),
                    textColor = TextColor.Info,
                    style = AppTheme.typography.titleMedium,
                )
                MegaText(
                    modifier = Modifier
                        .testTag(InviteFriendsViewTestTags.HOW_IT_WORKS_DESCRIPTION)
                        .padding(top = 24.dp, start = 24.dp, end = 24.dp)
                        .align(Alignment.CenterHorizontally),
                    text = stringResource(id = sharedR.string.first_paragraph_achievement_invite_friends),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium,
                )
                MegaText(
                    modifier = Modifier
                        .testTag(InviteFriendsViewTestTags.FOOTER)
                        .padding(top = 40.dp, start = 24.dp, end = 24.dp, bottom = 24.dp)
                        .align(Alignment.CenterHorizontally),
                    text = stringResource(id = sharedR.string.second_paragraph_achievement_invite_friends),
                    textColor = TextColor.Placeholder,
                    style = AppTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                )
            }

            InviteConfirmationDialog(
                isDialogVisible = sentInvitesCount != null,
                description = if ((sentInvitesCount ?: 0) > 1) {
                    sharedR.string.invite_sent_text_multi
                } else {
                    sharedR.string.invite_sent_text
                },
                onDismiss = onConfirmationDismiss
            )
        }
    }
}

/**
 * Confirmation Dialog to be shown after success sending invites
 */
@Composable
internal fun InviteConfirmationDialog(
    isDialogVisible: Boolean,
    @StringRes description: Int,
    onDismiss: () -> Unit,
) {
    if (isDialogVisible) {
        BasicImageDialog(
            modifier = Modifier.testTag(InviteFriendsViewTestTags.DIALOG_CONTAINER),
            title = stringResource(id = sharedR.string.subtitle_confirmation_invite_friends),
            imagePainter = painterResource(id = iconPackR.drawable.ic_success_invite),
            contentScale = ContentScale.Inside,
            description = stringResource(id = description),
            positiveButtonText = stringResource(id = sharedR.string.general_close),
            onPositiveButtonClicked = onDismiss,
            onDismiss = onDismiss,
        )
    }
}

@Composable
@CombinedThemePreviews
internal fun InviteFriendsViewPreview() {
    AndroidThemeForPreviews {
        InviteFriendsView(
            uiState = InviteFriendsUIState(
                grantStorageInBytes = 5368709120,
                durationInDays = 365,
            ),
            sentInvitesCount = null,
            onInviteClick = {},
            onConfirmationDismiss = {},
            onBack = {},
        )
    }
}

@Composable
@CombinedThemePreviews
internal fun InviteConfirmationDialogPreview() {
    AndroidThemeForPreviews {
        InviteConfirmationDialog(
            isDialogVisible = true,
            description = sharedR.string.invite_sent_text_multi,
            onDismiss = {}
        )
    }
}
