package mega.privacy.android.feature.chat.components.message.location

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.request.ImageRequest
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.BooleanProvider
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Chat message for a shared location: a map preview above the title and the coordinates.
 *
 * While [mapPreview] loads, when it fails, or when it is null, the map area shows a pin icon, so
 * that the message keeps the same size.
 *
 * @param isMine True when the message was sent by the current user.
 * @param geolocation Formatted latitude and longitude, for example "41°8'50'' N 8°37'4'' W".
 * @param mapPreview Coil model of the map image, for example a Bitmap or a ByteArray, or null
 * when there is no map image.
 * @param modifier [Modifier]
 * @param editedIndicator Label that shows the message was edited, for example "(edited)", or
 * null if the message was not edited.
 * @param mapContentDescription Content description of the map image, or null to not announce it.
 */
@Composable
fun LocationMessageView(
    isMine: Boolean,
    geolocation: String,
    mapPreview: Any?,
    modifier: Modifier = Modifier,
    editedIndicator: String? = null,
    mapContentDescription: String? = null,
) {
    ChatBubble(
        isMine = isMine,
        modifier = modifier,
        subContent = {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Text(
                    text = getTitle(
                        title = stringResource(sharedR.string.title_geolocation_message),
                        editedIndicator = editedIndicator,
                    ),
                    style = AppTheme.typography.bodyLarge,
                    modifier = Modifier.testTag(LOCATION_MESSAGE_VIEW_TITLE_TAG),
                )
                MegaText(
                    text = geolocation,
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodySmall,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag(LOCATION_MESSAGE_VIEW_GEOLOCATION_TAG),
                )
            }
        },
    ) {
        LocationMap(
            isMine = isMine,
            mapPreview = mapPreview,
            mapContentDescription = mapContentDescription,
        )
    }
}

@Composable
private fun LocationMap(
    isMine: Boolean,
    mapPreview: Any?,
    mapContentDescription: String?,
) {
    val placeholder: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.MapPin,
                tint = if (isMine) IconColor.Inverse else IconColor.Secondary,
                modifier = Modifier.testTag(LOCATION_MESSAGE_VIEW_MAP_PLACEHOLDER_TAG),
            )
        }
    }
    Box(modifier = Modifier.size(width = MAP_WIDTH, height = MAP_HEIGHT)) {
        if (mapPreview != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(mapPreview)
                    .build(),
                contentDescription = mapContentDescription,
                contentScale = ContentScale.Crop,
                loading = { placeholder() },
                error = { placeholder() },
                success = {
                    SubcomposeAsyncImageContent(
                        modifier = Modifier.testTag(LOCATION_MESSAGE_VIEW_MAP_TAG),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            placeholder()
        }
    }
}

private fun getTitle(title: String, editedIndicator: String?): AnnotatedString =
    buildAnnotatedString {
        append(title)
        editedIndicator?.let {
            append(" ")
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, fontSize = 8.sp)) {
                append(it)
            }
        }
    }

@CombinedThemePreviews
@Composable
private fun LocationMessageViewPreview(
    @PreviewParameter(BooleanProvider::class) isMine: Boolean,
) {
    AndroidThemeForPreviews {
        LocationMessageView(
            isMine = isMine,
            geolocation = "41°8'50'' N 8°37'4'' W",
            mapPreview = null,
            editedIndicator = "(edited)".takeIf { isMine },
        )
    }
}

private val MAP_WIDTH = 256.dp
private val MAP_HEIGHT = 120.dp

/**
 * Test tag for the title of the location message.
 */
const val LOCATION_MESSAGE_VIEW_TITLE_TAG = "chat_location_message_view:title"

/**
 * Test tag for the coordinates of the location message.
 */
const val LOCATION_MESSAGE_VIEW_GEOLOCATION_TAG = "chat_location_message_view:geolocation"

/**
 * Test tag for the map image of the location message.
 */
const val LOCATION_MESSAGE_VIEW_MAP_TAG = "chat_location_message_view:map"

/**
 * Test tag for the pin icon that shows while the map image is not loaded.
 */
const val LOCATION_MESSAGE_VIEW_MAP_PLACEHOLDER_TAG = "chat_location_message_view:map_placeholder"
