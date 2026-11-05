package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatGeolocation
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.meta.ChatGeolocationInfo
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.feature.chat.components.message.location.LocationMessageView
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Shows a location message: a map preview with the coordinates of the location.
 *
 * A tap opens the location in a map app with a `geo:` URI. If no app can open it, the row shows
 * [noLocationAppText] in a snackbar.
 *
 * @param item The message of the row.
 * @param message The location message of [item].
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param noLocationAppText Text of the snackbar when no app can open the location.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun LocationMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: LocationMessage,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    noLocationAppText: String,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    ChatMessageRow(
        item = item,
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        modifier = modifier,
        avatarAlignment = avatarAlignment,
    ) {
        message.chatGeolocationInfo?.let { location ->
            LocationContent(
                isMine = message.isMine,
                isEdited = message.isEdited,
                location = location,
                noLocationAppText = noLocationAppText,
            )
        }
    }
}

@Composable
private fun ChatMessageRowContentScope.LocationContent(
    isMine: Boolean,
    isEdited: Boolean,
    location: ChatGeolocationInfo,
    noLocationAppText: String,
) {
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val map = remember(location.image) { decodeBase64Image(location.image) }
    val geolocation = remember(location.latitude, location.longitude) {
        formatGeolocation(latitude = location.latitude, longitude = location.longitude)
    }

    LocationMessageView(
        isMine = isMine,
        geolocation = geolocation,
        mapPreview = map,
        isEdited = isEdited,
        modifier = Modifier.messageClickable {
            // A plain string, because Float.toString gives an exponent for small values and the
            // geo URI does not accept it.
            val coordinates = "${location.latitude.toBigDecimal().stripTrailingZeros().toPlainString()}," +
                    location.longitude.toBigDecimal().stripTrailingZeros().toPlainString()
            runCatching { uriHandler.openUri("geo:$coordinates?q=$coordinates") }.onFailure {
                coroutineScope.launch {
                    snackbarHostState?.showAutoDurationSnackbar(noLocationAppText)
                }
            }
        },
    )
}

/**
 * Formats a location as degrees, minutes and seconds, for example `41°8'50''N 8°37'4''W`.
 *
 * The seconds are rounded to the nearest whole second, and a rounded value of 60 seconds adds
 * one minute.
 *
 * @param latitude Latitude in degrees. A negative value is south.
 * @param longitude Longitude in degrees. A negative value is west.
 */
internal fun formatGeolocation(latitude: Float, longitude: Float): String =
    "${formatCoordinate(latitude)}${if (latitude < 0) "S" else "N"} " +
            "${formatCoordinate(longitude)}${if (longitude < 0) "W" else "E"}"

private fun formatCoordinate(coordinate: Float): String {
    val totalSeconds = (abs(coordinate.toDouble()) * SECONDS_PER_DEGREE).roundToLong()
    val degrees = totalSeconds / SECONDS_PER_DEGREE
    val minutes = totalSeconds % SECONDS_PER_DEGREE / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return "$degrees°$minutes'$seconds''"
}

@CombinedThemePreviews
@Composable
private fun LocationMessageRowPreview() {
    AndroidThemeForPreviews {
        val message = LocationMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = false,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            rowId = 4L,
            chatGeolocationInfo = ChatGeolocation(
                longitude = -8.6179f,
                latitude = 41.1472f,
                image = null,
            ),
            isEdited = false,
        )
        LocationMessageRow(
            item = ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = true,
            ),
            message = message,
            isSelectMode = false,
            isSelected = false,
            senderAvatar = ChatSenderAvatar(name = "Ann", imageFilePath = null, color = null),
            callbacks = ChatMessageRowCallbacks(
                onLongClick = {},
                onSelectionChanged = { _, _ -> },
                onForwardClick = {},
                onNotSentClick = {},
                onReactionClick = { _, _ -> },
                onReactionLongClick = { _, _ -> },
                onMoreReactionsClick = {},
            ),
            noLocationAppText = "There are no apps available on your device to open this location",
        )
    }
}

private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_DEGREE = 3600L
