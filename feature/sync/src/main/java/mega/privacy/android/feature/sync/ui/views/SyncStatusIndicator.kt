package mega.privacy.android.feature.sync.ui.views

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor

/**
 * Status line of a sync or issue card: an optional icon followed by the status text, both
 * tinted by [statusColor]. core-ui has no status-indicator component, so this composes the
 * same look from core-ui primitives.
 *
 * Status tints live in [SupportColor] while the neutral tint lives in [IconColor], and
 * [MegaIcon] takes them through separate overloads, hence the branch.
 *
 * @param statusText  Status text
 * @param modifier    Modifier
 * @param statusIcon  Status icon
 * @param statusColor Colour applied to [statusText] and [statusIcon]; [neutralTone] when null
 * @param neutralTone Colour used when [statusColor] is null
 * @param maxLines    Maximum number of lines of [statusText]
 * @param textStyle   Style of [statusText]
 * @param iconAlignment Vertical alignment of the icon; [Alignment.Top] keeps it on the first line
 */
@Composable
internal fun SyncStatusIndicator(
    statusText: String,
    modifier: Modifier = Modifier,
    @DrawableRes statusIcon: Int? = null,
    statusColor: SupportColor? = null,
    neutralTone: SyncStatusNeutralTone = SyncStatusNeutralTone.Secondary,
    maxLines: Int = Int.MAX_VALUE,
    textStyle: TextStyle = AppTheme.typography.titleSmall,
    iconAlignment: Alignment.Vertical = Alignment.CenterVertically,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = iconAlignment,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        statusIcon?.let {
            val iconModifier = if (iconAlignment == Alignment.Top && textStyle.lineHeight.isSp) {
                // a top-aligned icon is centred on the first line, whose height follows the font scale
                val firstLineHeight = with(LocalDensity.current) { textStyle.lineHeight.toDp() }
                Modifier
                    .padding(top = ((firstLineHeight - 16.dp) / 2).coerceAtLeast(0.dp))
                    .size(16.dp)
            } else {
                Modifier.size(16.dp)
            }
            val painter = painterResource(id = it)
            if (statusColor != null) {
                MegaIcon(
                    painter = painter,
                    supportTint = statusColor,
                    contentDescription = null,
                    modifier = iconModifier,
                )
            } else {
                MegaIcon(
                    painter = painter,
                    tint = when (neutralTone) {
                        SyncStatusNeutralTone.Primary -> IconColor.Primary
                        SyncStatusNeutralTone.Secondary -> IconColor.Secondary
                    },
                    contentDescription = null,
                    modifier = iconModifier,
                )
            }
        }
        MegaText(
            text = statusText,
            textColor = statusColor.toTextColor(neutralTone),
            overflow = TextOverflow.Ellipsis,
            maxLines = maxLines,
            style = textStyle,
        )
    }
}

/** The colour of a status line that has no status tint. */
internal enum class SyncStatusNeutralTone {
    Primary,
    Secondary,
}

private fun SupportColor?.toTextColor(neutralTone: SyncStatusNeutralTone): TextColor = when (this) {
    SupportColor.Error -> TextColor.Error
    SupportColor.Success -> TextColor.Success
    SupportColor.Info -> TextColor.Info
    SupportColor.Warning -> TextColor.Warning
    null -> when (neutralTone) {
        SyncStatusNeutralTone.Primary -> TextColor.Primary
        SyncStatusNeutralTone.Secondary -> TextColor.Secondary
    }
}
