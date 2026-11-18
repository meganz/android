package mega.privacy.android.app.presentation.versions.view

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.app.R

/**
 * Section header of the file versions list. It has the style of `SecondaryHeaderListItem`, which
 * cannot show a text at the end.
 *
 * @param title Section title, see [versionSectionTitle]
 * @param size Formatted size shown at the end, or null to show no size
 * @param modifier [Modifier]
 */
@Composable
fun VersionSectionHeader(
    title: String,
    size: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 36.dp)
            .padding(horizontal = LocalSpacing.current.x16, vertical = LocalSpacing.current.x8)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MegaText(
            modifier = Modifier
                .weight(1f)
                .testTag(VERSION_SECTION_HEADER_TITLE_TAG),
            text = title,
            textColor = TextColor.Secondary,
            style = AppTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (size != null) {
            Spacer(modifier = Modifier.width(8.dp))
            MegaText(
                modifier = Modifier.testTag(VERSION_SECTION_HEADER_SIZE_TAG),
                text = size,
                textColor = TextColor.Secondary,
                style = AppTheme.typography.titleSmall,
                maxLines = 1,
            )
        }
    }
}

/**
 * Title of a section of the file versions list
 *
 * @param isCurrentVersion True for the section of the current version
 * @param previousVersionsCount Number of previous versions, used for the plural
 */
@Composable
fun versionSectionTitle(isCurrentVersion: Boolean, previousVersionsCount: Int): String =
    if (isCurrentVersion) {
        stringResource(R.string.header_current_section_item)
    } else {
        pluralStringResource(R.plurals.header_previous_section_item, previousVersionsCount)
    }

@CombinedThemePreviews
@Composable
private fun VersionSectionHeaderPreview() {
    AndroidThemeForPreviews {
        VersionSectionHeader(
            title = versionSectionTitle(isCurrentVersion = false, previousVersionsCount = 3),
            size = "4.5 MB",
        )
    }
}

internal const val VERSION_SECTION_HEADER_TITLE_TAG = "version_section_header:title"
internal const val VERSION_SECTION_HEADER_SIZE_TAG = "version_section_header:size"
