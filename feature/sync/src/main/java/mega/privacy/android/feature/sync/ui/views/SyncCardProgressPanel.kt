package mega.privacy.android.feature.sync.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.ProgressBarIndicator
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.surfaceColor
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.core.formatter.formatSpeed
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.resources.R as sharedR
import java.text.NumberFormat

internal const val TEST_TAG_SYNC_CARD_PROGRESS_PANEL = "sync_card:progress_panel"
internal const val TEST_TAG_SYNC_CARD_REVIEW_ISSUES = "sync_card:review_issues"
internal const val TEST_TAG_SYNC_CARD_PROGRESS_BAR = "sync_card:progress_bar"

/**
 * The panel under the status line of a sync card. The whole panel is one button, so that
 * TalkBack reads its text and its bar as one target.
 */
@Composable
internal fun SyncCardProgressPanel(
    panel: SyncCardPanelUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = if (panel == SyncCardPanelUi.ReviewIssues) {
        TEST_TAG_SYNC_CARD_REVIEW_ISSUES
    } else {
        TEST_TAG_SYNC_CARD_PROGRESS_PANEL
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(surfaceColor(SurfaceColor.Surface1))
            .clickable(
                onClickLabel = stringResource(sharedR.string.sync_card_panel_open_description),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(12.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        when (panel) {
            is SyncCardPanelUi.Progress -> {
                panel.itemsLeft?.let { itemsLeft ->
                    PanelTextRow(
                        text = itemsLeftText(itemsLeft, panel.speedBytesPerSecond),
                        style = AppTheme.typography.bodySmall,
                        textColor = TextColor.Secondary,
                    )
                }
                panel.fraction?.let { fraction ->
                    SyncCardProgressBar(fraction = fraction, tone = panel.tone)
                }
            }

            SyncCardPanelUi.Checking -> {
                PanelTextRow(
                    text = stringResource(sharedR.string.sync_card_panel_checking),
                    style = AppTheme.typography.bodySmall,
                    textColor = TextColor.Secondary,
                )
                SyncCardProgressBar(fraction = null, tone = SyncCardBarTone.Success)
            }

            SyncCardPanelUi.ReviewIssues -> PanelTextRow(
                text = stringResource(sharedR.string.sync_card_panel_review_issues),
                style = AppTheme.typography.bodyMedium,
                textColor = TextColor.Primary,
            )

            SyncCardPanelUi.Upgrade -> PanelTextRow(
                text = stringResource(sharedR.string.sync_card_panel_upgrade),
                style = AppTheme.typography.bodyMedium,
                textColor = TextColor.Primary,
            )
        }
    }
}

@Composable
private fun itemsLeftText(itemsLeft: Int, speedBytesPerSecond: Long?): String {
    // The plural takes the count as text so that it is grouped for the locale ("1,204").
    val count = remember(itemsLeft) { NumberFormat.getIntegerInstance().format(itemsLeft) }
    return if (speedBytesPerSecond == null) {
        pluralStringResource(sharedR.plurals.sync_card_panel_items_left, itemsLeft, count)
    } else {
        pluralStringResource(
            sharedR.plurals.sync_card_panel_items_left_with_speed,
            itemsLeft,
            count,
            formatSpeed(speedBytesPerSecond, LocalContext.current),
        )
    }
}

@Composable
private fun PanelTextRow(text: String, style: TextStyle, textColor: TextColor) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MegaText(
            text = text,
            modifier = Modifier.weight(1f),
            textColor = textColor,
            style = style,
        )
        // The icon pack chevron is not auto-mirrored, so it must be flipped for RTL here.
        MegaIcon(
            painter = painterResource(IconPackR.drawable.ic_chevron_right_medium_thin_outline),
            tint = IconColor.Secondary,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { scaleX = if (isRtl) -1f else 1f },
        )
    }
}

/**
 * The bar sits on a Surface1 panel, so its track is Surface3 to stay visible. A null [fraction]
 * draws the track only and hides the progress from accessibility, because nothing is measured yet.
 */
@Composable
private fun SyncCardProgressBar(fraction: Float?, tone: SyncCardBarTone) {
    if (fraction == null) {
        Box(modifier = Modifier.testTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR).clearAndSetSemantics {}) {
            SyncCardProgressIndicator(fraction = 0f, tone = tone, modifier = Modifier)
        }
    } else {
        SyncCardProgressIndicator(
            fraction = fraction,
            tone = tone,
            modifier = Modifier.testTag(TEST_TAG_SYNC_CARD_PROGRESS_BAR),
        )
    }
}

@Composable
private fun SyncCardProgressIndicator(fraction: Float, tone: SyncCardBarTone, modifier: Modifier) {
    val barModifier = modifier.clip(RoundedCornerShape(2.dp))
    when (tone) {
        SyncCardBarTone.Success -> ProgressBarIndicator(
            modifier = barModifier,
            progressPercentage = fraction * 100f,
            supportColor = SupportColor.Success,
            surfaceColor = SurfaceColor.Surface3,
        )

        SyncCardBarTone.Neutral -> ProgressBarIndicator(
            modifier = barModifier,
            progressPercentage = fraction * 100f,
            iconColor = IconColor.Secondary,
            surfaceColor = SurfaceColor.Surface3,
        )
    }
}
