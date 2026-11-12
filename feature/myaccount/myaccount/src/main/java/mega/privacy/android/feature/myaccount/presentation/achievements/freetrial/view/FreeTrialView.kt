package mega.privacy.android.feature.myaccount.presentation.achievements.freetrial.view

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.divider.StrongDivider
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.myaccount.snowflakecomponents.FreeTrailAchievementAwardedText
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Free trial screen for an achievement that the user gets by installing another MEGA app.
 *
 * @param icon the illustration of the app to install
 * @param freeTrialText the storage or award status text below the illustration
 * @param installButtonText the label of the install button
 * @param howItWorksText the explanation below the "how it works" title
 * @param onBack called when the user taps the Back arrow in the top app bar
 * @param modifier the modifier for the scaffold
 * @param isReceivedAward true when the award is granted, which disables the install button
 * @param isExpired true when the granted award has expired
 * @param isPermanent true when the award has no expiry date
 * @param installButtonClicked called when the user taps the install button
 */
@Composable
internal fun FreeTrialView(
    @DrawableRes icon: Int,
    freeTrialText: String,
    @StringRes installButtonText: Int,
    howItWorksText: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isReceivedAward: Boolean = false,
    isExpired: Boolean = false,
    isPermanent: Boolean = false,
    installButtonClicked: () -> Unit = {},
) {
    MegaScaffold(
        modifier = modifier,
        topBar = {
            MegaTopAppBar(
                modifier = Modifier.testTag(FreeTrialViewTestTags.TOOLBAR),
                title = stringResource(id = sharedR.string.general_section_achievements),
                navigationType = AppBarNavigationType.Back(onBack),
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .testTag(FreeTrialViewTestTags.ROOT)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 20.dp)
                ) {
                    Image(
                        modifier = Modifier
                            .size(120.dp)
                            .testTag(FreeTrialViewTestTags.IMAGE_MAIN),
                        painter = painterResource(id = icon),
                        contentDescription = "Free Trial Image"
                    )

                    if (isReceivedAward) {
                        Image(
                            modifier = Modifier
                                .size(32.dp)
                                .testTag(FreeTrialViewTestTags.CHECK_ICON),
                            painter = painterResource(id = iconPackR.drawable.ic_achievements_check),
                            contentDescription = "Check icon"
                        )
                    }
                }

                FreeTrailAchievementAwardedText(
                    freeTrialText = freeTrialText,
                    isReceivedAward = isReceivedAward,
                    isExpired = isReceivedAward && isExpired,
                    isPermanent = isPermanent,
                    modifier = Modifier
                        .padding(top = 30.dp, start = 24.dp, end = 24.dp, bottom = 30.dp)
                        .align(Alignment.CenterHorizontally)
                        .testTag(FreeTrialViewTestTags.DESCRIPTION)
                )
            }

            StrongDivider()

            ColumnSurface(
                surfaceColor = SurfaceColor.Surface1,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (!isReceivedAward) {
                        MegaText(
                            modifier = Modifier
                                .testTag(FreeTrialViewTestTags.HOW_IT_WORKS_TITLE)
                                .padding(top = 24.dp)
                                .align(Alignment.CenterHorizontally),
                            text = stringResource(id = sharedR.string.title_how_it_works_free_trial),
                            textColor = TextColor.Info,
                            style = AppTheme.typography.titleMedium,
                        )
                    }

                    MegaText(
                        modifier = Modifier
                            .testTag(FreeTrialViewTestTags.HOW_IT_WORKS_DESCRIPTION)
                            .padding(all = 24.dp)
                            .fillMaxWidth()
                            .align(Alignment.CenterHorizontally),
                        text = howItWorksText,
                        textColor = TextColor.Secondary,
                        style = AppTheme.typography.bodyMedium,
                    )
                }

                PrimaryFilledButton(
                    modifier = Modifier
                        .testTag(FreeTrialViewTestTags.INSTALL_APP_BUTTON)
                        .padding(bottom = 26.dp)
                        .align(Alignment.CenterHorizontally),
                    text = stringResource(id = installButtonText),
                    onClick = installButtonClicked,
                    enabled = !isReceivedAward,
                )
            }
        }
    }
}

internal object FreeTrialViewTestTags {
    private const val FREE_TRIAL_VIEW = "achievement_free_trial"
    const val ROOT = "$FREE_TRIAL_VIEW:root"
    const val TOOLBAR = "$FREE_TRIAL_VIEW:toolbar"
    const val IMAGE_MAIN = "$FREE_TRIAL_VIEW:image_main"
    const val CHECK_ICON = "$FREE_TRIAL_VIEW:image_check_icon"
    const val DESCRIPTION = "$FREE_TRIAL_VIEW:description"
    const val INSTALL_APP_BUTTON = "$FREE_TRIAL_VIEW:install_app_button"
    const val HOW_IT_WORKS_TITLE = "$FREE_TRIAL_VIEW:how_it_works_title"
    const val HOW_IT_WORKS_DESCRIPTION = "$FREE_TRIAL_VIEW:how_it_works_description"
}

@CombinedThemePreviews
@Composable
private fun FreeTrialViewPreview() {
    AndroidThemeForPreviews {
        FreeTrialView(
            icon = iconPackR.drawable.ic_mega_vpn_free_trial,
            freeTrialText = stringResource(sharedR.string.text_start_mega_vpn_free_trial, "5 GB"),
            installButtonText = sharedR.string.button_text_install_mega_vpn,
            howItWorksText = stringResource(sharedR.string.text_how_it_works_mega_vpn_free_trial),
            onBack = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun FreeTrialViewDisableButtonPreview() {
    AndroidThemeForPreviews {
        FreeTrialView(
            icon = iconPackR.drawable.ic_mega_vpn_free_trial,
            freeTrialText = LocalResources.current.getQuantityString(
                sharedR.plurals.trial_awarded_achievement_days_left_detail_title,
                100,
                100
            ),
            installButtonText = sharedR.string.button_text_install_mega_vpn,
            howItWorksText = stringResource(
                sharedR.string.text_how_it_works_mega_vpn_free_trial,
                "5 GB"
            ),
            onBack = {},
            isReceivedAward = true,
            isPermanent = true
        )
    }
}

@CombinedThemePreviews
@Composable
private fun FreeTrialViewDisableButtonExpiredPreview() {
    AndroidThemeForPreviews {
        FreeTrialView(
            icon = iconPackR.drawable.ic_mega_vpn_free_trial,
            freeTrialText = stringResource(sharedR.string.expired_label),
            installButtonText = sharedR.string.button_text_install_mega_vpn,
            howItWorksText = stringResource(
                sharedR.string.text_how_it_works_mega_vpn_free_trial,
                "5 GB"
            ),
            onBack = {},
            isReceivedAward = true,
            isExpired = true
        )
    }
}
