package mega.privacy.android.feature.sync.ui.views

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor

/**
 * A sync card footer action: icon stacked above its label.
 *
 * core-ui's [mega.android.core.ui.components.button.AccessoryBarButton] lays the icon beside
 * the label, adds dividers and a surface background, and its multi-button overload is private,
 * so it cannot express this row of three stacked actions.
 *
 * The disabled `clickable` is deliberate: the card this footer sits in can be clickable to
 * expand and collapse, so a tap on a greyed-out action has to be absorbed here rather than
 * collapsing the card, and keeping it also leaves the action announced to accessibility services
 * as disabled rather than dropping out of the tree.
 *
 * @param icon      Button icon
 * @param text      Button label
 * @param onClick   Action to perform on tap
 * @param modifier  Modifier
 * @param iconColor Status tint for the icon; the primary icon colour when null
 * @param textColor Label colour
 * @param enabled   Whether the action is enabled
 * @param textStyle Label style
 * @param iconLabelSpacing Space between the icon and the label
 */
@Suppress("DisabledInteractionModifier")
@Composable
internal fun SyncCardActionButton(
    @DrawableRes icon: Int,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconColor: SupportColor? = null,
    textColor: TextColor = TextColor.Primary,
    enabled: Boolean = true,
    textStyle: TextStyle = AppTheme.typography.bodySmall,
    iconLabelSpacing: Dp = 8.dp,
) {
    Column(
        modifier = modifier.clickable(enabled = enabled) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val iconModifier = Modifier
            .padding(bottom = iconLabelSpacing)
            .size(16.dp)
        val painter = painterResource(icon)
        when {
            !enabled -> MegaIcon(
                painter = painter,
                tint = IconColor.Disabled,
                contentDescription = null,
                modifier = iconModifier,
            )

            iconColor != null -> MegaIcon(
                painter = painter,
                supportTint = iconColor,
                contentDescription = null,
                modifier = iconModifier,
            )

            else -> MegaIcon(
                painter = painter,
                tint = IconColor.Primary,
                contentDescription = null,
                modifier = iconModifier,
            )
        }
        MegaText(
            text = text,
            textColor = if (enabled) textColor else TextColor.Disabled,
            style = textStyle,
        )
    }
}
