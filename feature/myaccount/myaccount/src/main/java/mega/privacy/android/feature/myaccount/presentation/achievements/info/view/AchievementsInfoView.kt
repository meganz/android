package mega.privacy.android.feature.myaccount.presentation.achievements.info.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.supportColor
import mega.android.core.ui.theme.surfaceColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.achievement.AchievementType
import mega.privacy.android.feature.myaccount.presentation.achievements.info.model.AchievementsInfoUIState
import mega.privacy.android.feature.myaccount.presentation.achievements.info.util.toAchievementsInfoAttribute
import mega.privacy.android.feature.myaccount.presentation.achievements.util.getTextByDurationInDays
import mega.privacy.android.feature.myaccount.presentation.achievements.util.toUnitString
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

internal object AchievementsInfoViewTestTags {
    private const val ACHIEVEMENTS_INFO_VIEW = "achievements_info_view"
    const val TOOLBAR = "$ACHIEVEMENTS_INFO_VIEW:toolbar"
    const val MAIN_ICON = "$ACHIEVEMENTS_INFO_VIEW:main_icon"
    const val CHECK_ICON = "$ACHIEVEMENTS_INFO_VIEW:check_icon"
    const val TITLE = "$ACHIEVEMENTS_INFO_VIEW:title"
    const val SUBTITLE = "$ACHIEVEMENTS_INFO_VIEW:subtitle"
    const val HOW_IT_WORKS = "$ACHIEVEMENTS_INFO_VIEW:how_it_works"
}

/**
 * Achievements Information Screen in Jetpack Compose
 *
 * @param uiState the achievement to show
 * @param onBack called when the user taps the Back arrow in the top app bar
 * @param modifier the modifier for the scrollable content
 */
@Composable
internal fun AchievementsInfoView(
    uiState: AchievementsInfoUIState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val attributes = uiState.achievementType.toAchievementsInfoAttribute(
        uiState.isAchievementAwarded,
        uiState.durationInDays
    )

    val scrollState = rememberScrollState()

    MegaScaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            MegaTopAppBar(
                modifier = Modifier.testTag(AchievementsInfoViewTestTags.TOOLBAR),
                title = stringResource(id = sharedR.string.general_section_achievements),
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 48.dp)
                        .align(Alignment.CenterHorizontally)
                        .wrapContentSize()
                ) {
                    Image(
                        modifier = Modifier
                            .semantics {
                                contentDescription = attributes.name
                            }
                            .testTag(AchievementsInfoViewTestTags.MAIN_ICON)
                            .wrapContentSize()
                            .align(Alignment.Center),
                        painter = painterResource(id = attributes.iconResourceId),
                        contentDescription = null
                    )

                    if (uiState.isAchievementAwarded) {
                        Image(
                            modifier = Modifier
                                .testTag(AchievementsInfoViewTestTags.CHECK_ICON)
                                .wrapContentSize()
                                .align(Alignment.TopStart),
                            painter = painterResource(id = iconPackR.drawable.ic_check_achievements),
                            contentDescription = null
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(24.dp)
                        .wrapContentSize()
                        .align(Alignment.CenterHorizontally)
                        .then(achievementTitleFrame(uiState))
                ) {
                    MegaText(
                        modifier = Modifier
                            .testTag(AchievementsInfoViewTestTags.TITLE)
                            .padding(vertical = 8.dp, horizontal = 12.dp)
                            .align(Alignment.Center),
                        text = getAchievementTitle(uiState = uiState),
                        textColor = if (uiState.isAchievementAwarded && uiState.isAchievementAlmostExpired) {
                            TextColor.Error
                        } else {
                            TextColor.Secondary
                        },
                        style = AppTheme.typography.bodyMedium,
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                MegaText(
                    modifier = Modifier
                        .testTag(AchievementsInfoViewTestTags.HOW_IT_WORKS)
                        .padding(top = 24.dp)
                        .align(Alignment.CenterHorizontally),
                    text = stringResource(id = sharedR.string.title_achievement_invite_friends),
                    textColor = TextColor.Info,
                    style = AppTheme.typography.titleMedium,
                )
                MegaText(
                    modifier = Modifier
                        .testTag(AchievementsInfoViewTestTags.SUBTITLE)
                        .padding(24.dp)
                        .align(Alignment.CenterHorizontally),
                    text = if (uiState.isAchievementAwarded) {
                        stringResource(
                            id = attributes.subtitleTextResourceId,
                            uiState.awardStorageInBytes.toUnitString(LocalContext.current)
                        )
                    } else {
                        val durationInDays = uiState.durationInDays
                        val storage = uiState.awardStorageInBytes.toUnitString(LocalContext.current)
                        if (durationInDays == 0) {
                            stringResource(attributes.subtitleTextResourceId, storage)
                        } else {
                            stringResource(
                                attributes.subtitleTextResourceId,
                                storage,
                                durationInDays
                            )
                        }
                    },
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun achievementTitleFrame(uiState: AchievementsInfoUIState): Modifier {
    val shape = RoundedCornerShape(5.dp)
    return when {
        !uiState.isAchievementAwarded -> Modifier
        uiState.isAchievementAlmostExpired -> Modifier.border(
            width = 1.dp,
            color = supportColor(SupportColor.Error),
            shape = shape,
        )

        else -> Modifier
            .background(color = surfaceColor(SurfaceColor.PageBackground), shape = shape)
            .border(width = 1.dp, color = surfaceColor(SurfaceColor.Surface3), shape = shape)
    }
}

@Composable
private fun getAchievementTitle(uiState: AchievementsInfoUIState): String {
    return when {
        uiState.isAchievementAwarded.not() -> {
            val durationInDays = uiState.durationInDays
            val storage = uiState.awardStorageInBytes.toUnitString(LocalContext.current)
            durationInDays.getTextByDurationInDays(
                context = LocalContext.current,
                daysStringId = sharedR.string.figures_storage_achievements_text,
                permanentStringId = sharedR.string.figures_storage_achievements_text_permanent,
                storage = storage
            )
        }

        uiState.isAchievementExpired.not() -> pluralStringResource(
            id = sharedR.plurals.account_achievements_bonus_expiration_date,
            count = uiState.achievementRemainingDays.toInt(),
            uiState.achievementRemainingDays
        )

        else -> stringResource(id = sharedR.string.expired_label)
    }
}

@Composable
@CombinedThemePreviews
internal fun AchievementsInfoViewPreview() {
    AndroidThemeForPreviews {
        AchievementsInfoView(
            uiState = AchievementsInfoUIState(
                awardId = -1,
                achievementType = AchievementType.MEGA_ACHIEVEMENT_MOBILE_INSTALL,
                achievementRemainingDays = 16,
                awardStorageInBytes = 1 * 1024 * 1024 * 1024,
                isAchievementAwarded = false,
                isAchievementExpired = false,
                isAchievementAlmostExpired = false,
                durationInDays = 365
            ),
            onBack = {},
        )
    }
}
