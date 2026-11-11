package mega.privacy.android.feature.myaccount.presentation.achievements.view

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.TextOnlyButtonM3
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.supportColor
import mega.android.core.ui.theme.surfaceColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.shared.resources.R as sharedR

@Composable
internal fun AchievementListItem(
    @DrawableRes iconId: Int,
    @StringRes titleId: Int,
    alphaLevel: Float = 1.0f,
    zeroFiguresTitle: String? = null,
    hasFiguresTitle: String? = null,
    @StringRes buttonTitleId: Int? = null,
    onButtonClick: () -> Unit = {},
    daysLeft: Long? = null,
    applied: Boolean = false,
) {
    Row(
        modifier = Modifier
            .padding(start = 20.dp, top = 16.dp, bottom = 16.dp)
            .fillMaxWidth()
            .wrapContentHeight(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            modifier = Modifier
                .requiredSize(32.dp)
                .alpha(alphaLevel),
            painter = painterResource(id = iconId),
            contentScale = ContentScale.Fit,
            contentDescription = "Icon",
        )

        Column(
            modifier = Modifier
                .padding(start = 20.dp, end = 16.dp)
                .fillMaxSize()
                .weight(1f),
        ) {
            MegaText(
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .wrapContentSize(),
                text = stringResource(id = titleId),
                textColor = TextColor.Primary,
                style = AppTheme.typography.bodyLarge,
            )

            zeroFiguresTitle?.let {
                MegaText(
                    modifier = Modifier.wrapContentSize(),
                    text = it,
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium,
                )
            }

            hasFiguresTitle?.let {
                MegaText(
                    modifier = Modifier
                        .wrapContentSize()
                        .alpha(alphaLevel),
                    text = it,
                    textColor = TextColor.Info,
                    style = AppTheme.typography.bodyMedium,
                )

                MegaText(
                    modifier = Modifier
                        .wrapContentSize()
                        .alpha(alphaLevel),
                    text = stringResource(id = sharedR.string.storage_space).lowercase(),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.labelSmall,
                )
            }
        }

        buttonTitleId?.let {
            TextOnlyButtonM3(
                modifier = Modifier
                    .wrapContentSize()
                    .padding(end = 16.dp),
                text = stringResource(id = it),
                onClick = onButtonClick,
            )
        }

        daysLeft?.let { days ->
            val isExpired = days <= 0
            Box(
                modifier = Modifier
                    .padding(end = 16.dp)
                    .wrapContentSize()
                    .then(
                        if (isExpired) {
                            Modifier.border(
                                width = 1.dp,
                                color = supportColor(SupportColor.Error),
                                shape = RoundedCornerShape(4.dp),
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                MegaText(
                    text = if (isExpired) {
                        stringResource(id = sharedR.string.expired_label)
                    } else {
                        stringResource(id = sharedR.string.general_num_days_left, days.toInt())
                    },
                    textColor = if (days <= DAYS_LEFT_WARNING_THRESHOLD) {
                        TextColor.Error
                    } else {
                        TextColor.Secondary
                    },
                    style = AppTheme.typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
            }
        }

        if (applied) {
            Box(
                modifier = Modifier
                    .wrapContentSize()
                    .padding(end = 16.dp)
                    .background(
                        color = surfaceColor(SurfaceColor.Surface3),
                        shape = RoundedCornerShape(4.dp),
                    ),
            ) {
                MegaText(
                    modifier = Modifier.padding(all = 5.dp),
                    text = stringResource(id = sharedR.string.applied_label),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyLarge,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
            }
        }
    }
}

private const val DAYS_LEFT_WARNING_THRESHOLD = 15
