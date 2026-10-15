package mega.privacy.android.feature.chat.components.message.richlink

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.R as iconPackR

/**
 * Preview card of a link, for example a web page, a chat link or a folder link.
 *
 * The card shows an optional image next to the title and the description, and below them the
 * optional site icon and the host. If an image or the icon cannot load, the card does not show it.
 *
 * @param contentTitle Title of the linked content.
 * @param icon Coil model of the site icon, for example a Bitmap or a drawable resource, or null
 * to show no icon.
 * @param host Host of the link, for example "mega.io".
 * @param modifier [Modifier]
 * @param contentDescription Description of the linked content, or null to show no description.
 * @param image Coil model of the content image, or null to show no image.
 * @param isFullImage True to fill the 80 dp image area with the image. False to show a smaller
 * image, for example a file type icon, in the centre of the area.
 */
@Composable
fun RichLinkContentView(
    contentTitle: String,
    icon: Any?,
    host: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    image: Any? = null,
    isFullImage: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RichLinkImage(
                model = image,
                areaSize = IMAGE_AREA_SIZE,
                imageSize = if (isFullImage) IMAGE_AREA_SIZE else SMALL_IMAGE_SIZE,
                testTag = RICH_LINK_CONTENT_VIEW_IMAGE_TAG,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MegaText(
                    text = contentTitle,
                    textColor = TextColor.Primary,
                    style = AppTheme.typography.titleSmall,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                    modifier = Modifier.testTag(RICH_LINK_CONTENT_VIEW_TITLE_TAG),
                )
                contentDescription?.let {
                    MegaText(
                        text = it,
                        textColor = TextColor.Secondary,
                        style = AppTheme.typography.bodySmall,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 2,
                        modifier = Modifier.testTag(RICH_LINK_CONTENT_VIEW_DESCRIPTION_TAG),
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RichLinkImage(
                model = icon,
                areaSize = ICON_SIZE,
                imageSize = ICON_SIZE,
                testTag = RICH_LINK_CONTENT_VIEW_ICON_TAG,
            )
            MegaText(
                text = host,
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodySmall,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                modifier = Modifier.testTag(RICH_LINK_CONTENT_VIEW_HOST_TAG),
            )
        }
    }
}

/**
 * Image of the card. The image area stays empty while the image loads, so that the layout does
 * not move. If the image cannot load, the area is removed.
 */
@Composable
private fun RichLinkImage(
    model: Any?,
    areaSize: Dp,
    imageSize: Dp,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    var hasError by remember(model) { mutableStateOf(false) }
    if (model == null || hasError) return
    Box(
        modifier = Modifier.size(areaSize),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { hasError = true },
            modifier = modifier
                .size(imageSize)
                .testTag(testTag),
        )
    }
}

private val IMAGE_AREA_SIZE = 80.dp
private val SMALL_IMAGE_SIZE = 48.dp
private val ICON_SIZE = 16.dp

/**
 * Test tag for the content image of the rich link card.
 */
const val RICH_LINK_CONTENT_VIEW_IMAGE_TAG = "rich_link_content_view:image"

/**
 * Test tag for the site icon of the rich link card.
 */
const val RICH_LINK_CONTENT_VIEW_ICON_TAG = "rich_link_content_view:icon"

/**
 * Test tag for the content title of the rich link card.
 */
const val RICH_LINK_CONTENT_VIEW_TITLE_TAG = "rich_link_content_view:title"

/**
 * Test tag for the content description of the rich link card.
 */
const val RICH_LINK_CONTENT_VIEW_DESCRIPTION_TAG = "rich_link_content_view:description"

/**
 * Test tag for the host of the rich link card.
 */
const val RICH_LINK_CONTENT_VIEW_HOST_TAG = "rich_link_content_view:host"

@CombinedThemePreviews
@Composable
private fun RichLinkContentViewPreview() {
    AndroidThemeForPreviews {
        RichLinkContentView(
            contentTitle = "Title",
            contentDescription = "Description",
            host = "mega.io",
            image = iconPackR.drawable.ic_folder_medium_solid,
            icon = iconPackR.drawable.ic_mega_medium_regular_outline,
            isFullImage = false,
        )
    }
}
