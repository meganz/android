package mega.privacy.android.shared.original.core.ui.controls.chat.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.LocalContentColor
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.shared.original.core.ui.preview.BooleanProvider
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Chat bubble
 *
 * @param isMe Whether the message is sent by me
 * @param modifier Modifier
 * @param subContent Sub content
 * @param content Content
 */
@Composable
fun ChatBubble(
    isMe: Boolean,
    modifier: Modifier = Modifier,
    subContent: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .then(modifier)
            .background(
                color = if (isMe) DSTokens.colors.button.primary else DSTokens.colors.background.surface2,
            )
    ) {
        Column(modifier = Modifier.widthOfWidestChild()) {
            CompositionLocalProvider(
                LocalContentColor provides if (isMe) DSTokens.colors.text.inverse else DSTokens.colors.text.primary,
                LocalTextStyle provides MaterialTheme.typography.subtitle2,
            ) {
                content()
            }
            CompositionLocalProvider(
                LocalContentColor provides DSTokens.colors.text.primary,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(1.dp)
                        .background(
                            color = DSTokens.colors.background.pageBackground,
                            shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                        ),
                ) {
                    subContent()
                }
            }
        }
    }
}

/**
 * Sets the width to the largest max intrinsic width of the children, limited to the incoming
 * constraints, so that all children get the same width.
 *
 * `Modifier.width(IntrinsicSize.Max)` must not be used here, because it creates fixed width
 * constraints from the max intrinsic width before it limits the width. The max intrinsic width of
 * a long text on one line can be more than 262143 px, which `Constraints` cannot represent, and
 * the measure then throws.
 */
private fun Modifier.widthOfWidestChild() = layout { measurable, constraints ->
    val width = measurable.maxIntrinsicWidth(constraints.maxHeight)
        .coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

@CombinedThemePreviews
@Composable
private fun ChatBubblePreview(
    @PreviewParameter(BooleanProvider::class) isMe: Boolean,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        ChatBubble(isMe = isMe) {
            Text(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                text = "Hello world!"
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun ChatBubbleWithSubContentPreview(
    @PreviewParameter(BooleanProvider::class) isMe: Boolean,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        ChatBubble(isMe = isMe, subContent = {
            Text(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                text = "Second Text"
            )
        }) {
            Text(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                text = "Hello world!"
            )
        }
    }
}