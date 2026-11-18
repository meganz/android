package mega.privacy.android.feature.chat.components.attach

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack

/**
 * An option of the chat attach panel: a round icon with a label below it.
 *
 * @param icon Icon of the option.
 * @param name Label of the option.
 * @param onClick Runs the option.
 */
@Composable
fun ChatAttachCell(
    icon: ImageVector,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .size(width = CHAT_ATTACH_CELL_WIDTH, height = CHAT_ATTACH_CELL_HEIGHT)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(color = DSTokens.colors.button.secondary, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            MegaIcon(
                imageVector = icon,
                tint = IconColor.Primary,
                modifier = Modifier.size(24.dp),
            )
        }
        MegaText(
            text = name,
            textColor = TextColor.Primary,
            style = AppTheme.typography.bodySmall,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/**
 * An empty space with the size of a [ChatAttachCell], so that a row with fewer options keeps the
 * same columns as a full row.
 */
@Composable
fun ChatAttachCellPlaceholder(modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier.size(width = CHAT_ATTACH_CELL_WIDTH, height = CHAT_ATTACH_CELL_HEIGHT)
    )
}

/**
 * A tile of the device gallery of the chat attach panel, with a border and a rounded shape.
 *
 * @param content Content of the tile, for example an image or an icon.
 */
@Composable
fun ChatGalleryTile(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(DSTokens.colors.background.surface2)
            .border(1.dp, DSTokens.colors.border.strong, RoundedCornerShape(4.dp)),
        content = content,
    )
}

@CombinedThemePreviews
@Composable
private fun ChatAttachCellPreview() {
    AndroidThemeForPreviews {
        ChatAttachCell(icon = IconPack.Medium.Thin.Outline.Images, name = "Gallery", onClick = {})
    }
}

@CombinedThemePreviews
@Composable
private fun ChatGalleryTilePreview() {
    AndroidThemeForPreviews {
        ChatGalleryTile(modifier = Modifier.size(88.dp)) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.Camera,
                tint = IconColor.Primary,
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.Center),
            )
        }
    }
}

private val CHAT_ATTACH_CELL_WIDTH = 64.dp
private val CHAT_ATTACH_CELL_HEIGHT = 66.dp
