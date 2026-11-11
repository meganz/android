package mega.privacy.android.feature.chat.room.view.row

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.domain.entity.chat.ChatGeolocation
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Screenshot tests for the row of a chat room location message.
 *
 * Coil does not load images in preview rendering, so a preview handler supplies the map.
 */
@OptIn(ExperimentalCoilApi::class)
class LocationMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageRowOtherWithMap() {
        Row(isMine = false, withMap = true, isEdited = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageRowMineEditedWithoutMap() {
        Row(isMine = true, withMap = false, isEdited = true)
    }

    /**
     * The snackbar animates in from the snackbar host, so [WeblateSnackbarScreenshot] pins it over
     * the row to give translators the message in context.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageRowNoLocationAppSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(sharedR.string.intent_not_available_location),
            ) {
                Row(isMine = false, withMap = true, isEdited = false)
            }
        }
    }

    @Composable
    private fun Row(isMine: Boolean, withMap: Boolean, isEdited: Boolean) {
        val message = LocationMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = true,
            isMine = isMine,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            rowId = 4L,
            chatGeolocationInfo = ChatGeolocation(
                longitude = -8.6179f,
                latitude = 41.1472f,
                image = MAP.takeIf { withMap },
            ),
            isEdited = isEdited,
        )
        AndroidThemeForPreviews {
            CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler) {
                LocationMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = true,
                    ),
                    message = message,
                    isSelectMode = false,
                    isSelected = false,
                    senderAvatar = ChatSenderAvatar(
                        name = "Ann",
                        imageFilePath = null,
                        color = 0xFF00ACC1.toInt(),
                    ),
                    callbacks = ChatMessageRowCallbacks(
                        onLongClick = {},
                        onSelectionChanged = { _, _ -> },
                        onForwardClick = {},
                        onNotSentClick = {},
                        onReactionClick = { _, _ -> },
                        onReactionLongClick = { _, _ -> },
                        onMoreReactionsClick = {},
                    ),
                )
            }
        }
    }

    private val previewHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(512, 240, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        512f,
                        240f,
                        0xFF8BC34A.toInt(),
                        0xFF2BA6DE.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private companion object {
        const val MAP = "AQIDBA=="
    }
}
