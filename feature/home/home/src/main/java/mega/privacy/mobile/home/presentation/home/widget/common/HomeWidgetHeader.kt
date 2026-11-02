package mega.privacy.mobile.home.presentation.home.widget.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.icon.pack.IconPack

/**
 * Section header shared by the Home widgets: the section title and, when the section has a
 * "View all" page, a chevron. A tap on the header opens that page while [showChevron] is true.
 *
 * @param title Section title
 * @param showChevron Whether the section has more content than the widget shows
 * @param onClick Called when the header is tapped while [showChevron] is true
 * @param trailingContent Content after the title and the chevron, for a section with its own
 * control there, such as the Recents options button
 */
@Composable
internal fun HomeWidgetHeader(
    title: String,
    showChevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = showChevron, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MegaText(
            text = title,
            style = AppTheme.typography.titleMedium.copy(fontSize = 18.sp),
            modifier = Modifier
                .weight(1f)
                .testTag(HOME_WIDGET_HEADER_TITLE_TEST_TAG),
        )

        if (showChevron) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .wrapContentSize(unbounded = true, align = Alignment.Center)
                    .size(48.dp)
                    .testTag(HOME_WIDGET_HEADER_CHEVRON_TEST_TAG),
                contentAlignment = Alignment.Center,
            ) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.ChevronRight,
                    contentDescription = null,
                    tint = IconColor.Secondary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        trailingContent()
    }
}

internal const val HOME_WIDGET_HEADER_TITLE_TEST_TAG = "home_widget_header:title"
internal const val HOME_WIDGET_HEADER_CHEVRON_TEST_TAG = "home_widget_header:chevron"

@CombinedThemePreviews
@Composable
private fun HomeWidgetHeaderPreview() {
    AndroidThemeForPreviews {
        HomeWidgetHeader(
            title = "Pinned items",
            showChevron = false,
            onClick = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun HomeWidgetHeaderWithChevronPreview() {
    AndroidThemeForPreviews {
        HomeWidgetHeader(
            title = "Pinned items",
            showChevron = true,
            onClick = {},
        )
    }
}
