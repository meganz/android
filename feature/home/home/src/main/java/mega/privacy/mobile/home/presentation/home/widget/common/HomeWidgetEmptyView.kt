package mega.privacy.mobile.home.presentation.home.widget.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.home.R

/**
 * Empty state shared by the Home widgets: a description, an optional underlined action and an
 * illustration on the trailing side.
 *
 * @param text Text that says what the section will show
 * @param illustration Drawable shown at 60dp on the trailing side
 * @param action Optional action shown under [text]; when null, no action is shown
 */
@Composable
internal fun HomeWidgetEmptyView(
    text: String,
    @DrawableRes illustration: Int,
    modifier: Modifier = Modifier,
    action: HomeWidgetEmptyAction? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = if (action == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MegaText(
                text = text,
                style = AppTheme.typography.titleSmall,
                textColor = TextColor.Secondary,
                modifier = Modifier.testTag(HOME_WIDGET_EMPTY_TEXT_TEST_TAG),
            )
            if (action != null) {
                TextButton(
                    onClick = action.onClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 30.dp)
                        .testTag(HOME_WIDGET_EMPTY_ACTION_TEST_TAG),
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 12.dp),
                ) {
                    MegaText(
                        text = action.text,
                        style = AppTheme.typography.labelLarge.copy(
                            textDecoration = TextDecoration.Underline,
                        ),
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Image(
            painter = painterResource(illustration),
            contentDescription = null,
            modifier = Modifier.size(60.dp),
        )
    }
}

/**
 * Action shown under the `text` of [HomeWidgetEmptyView].
 */
internal data class HomeWidgetEmptyAction(
    val text: String,
    val onClick: () -> Unit,
)

internal const val HOME_WIDGET_EMPTY_TEXT_TEST_TAG = "home_widget_empty:text"
internal const val HOME_WIDGET_EMPTY_ACTION_TEST_TAG = "home_widget_empty:action"

@CombinedThemePreviews
@Composable
private fun HomeWidgetEmptyViewPreview() {
    AndroidThemeForPreviews {
        HomeWidgetEmptyView(
            text = "Your pinned files and folders",
            illustration = R.drawable.illustration_pinned_items,
            action = HomeWidgetEmptyAction(text = "Choose files & folders", onClick = {}),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun HomeWidgetEmptyViewNoActionPreview() {
    AndroidThemeForPreviews {
        HomeWidgetEmptyView(
            text = "Viewed links will appear here",
            illustration = R.drawable.illustration_mega_secondary_link,
        )
    }
}
