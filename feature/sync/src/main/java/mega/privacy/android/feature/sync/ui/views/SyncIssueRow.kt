package mega.privacy.android.feature.sync.ui.views

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.IconPack

/**
 * One issue row: a 32 dp file icon, a one-line title, an optional one-line folder [path], an
 * optional reason or outcome, and a chevron when the row is clickable. The row has no background;
 * the caller places it on a surface.
 */
@Composable
internal fun SyncIssueRow(
    title: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    path: String? = null,
    onClick: (() -> Unit)? = null,
) {
    GenericListItem(
        modifier = modifier.defaultMinSize(minHeight = 58.dp),
        title = {
            MegaText(
                text = title,
                textColor = TextColor.Primary,
                style = AppTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
        },
        subtitle = {
            Column {
                path?.takeIf { it.isNotBlank() }?.let {
                    // The start is cut so that the nearest folder stays, because it is the part
                    // that tells two rows with the same name apart.
                    MegaText(
                        text = it,
                        textColor = TextColor.Secondary,
                        style = AppTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.StartEllipsis,
                        modifier = Modifier.testTag(TEST_TAG_SYNC_ISSUE_ROW_PATH),
                    )
                }
                subtitle?.let {
                    MegaText(
                        text = it,
                        textColor = TextColor.Secondary,
                        style = AppTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        leadingElement = {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        },
        trailingElement = onClick?.let {
            {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.ChevronRight,
                    tint = IconColor.Secondary,
                    modifier = Modifier.testTag(TEST_TAG_SYNC_ISSUE_ROW_CHEVRON),
                )
            }
        },
        enableClick = onClick != null,
        onClickListener = { onClick?.invoke() },
        horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.x16),
    )
}

internal const val TEST_TAG_SYNC_ISSUE_ROW_CHEVRON = "sync_issue_row:chevron"
internal const val TEST_TAG_SYNC_ISSUE_ROW_PATH = "sync_issue_row:path"
