package mega.privacy.android.app.presentation.versions.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.app.presentation.versions.model.VersionItemUiModel
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import mega.privacy.android.shared.nodes.model.text

/**
 * One row of the file versions list. The layout is the same as the legacy `item_version_file`
 * row: a 48 dp thumbnail that changes to a check mark when the version is selected, the name and
 * the subtitle, the more button, and a divider that starts at the text.
 *
 * @param item The version to show
 * @param isSelected True when the version is selected
 * @param isInSelectionMode True when the list is in selection mode. The current version cannot
 * be selected, so a click on it does nothing in this mode.
 * @param onItemClicked Called when the row is clicked
 * @param onLongClicked Called when the row is long-clicked, or null when a long click must not
 * start the selection mode
 * @param onMoreClicked Called when the more button is clicked
 * @param modifier [Modifier]
 */
@Composable
fun VersionListItem(
    item: VersionItemUiModel,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    onItemClicked: () -> Unit,
    onLongClicked: (() -> Unit)?,
    onMoreClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        GenericListItem(
            modifier = Modifier
                .heightIn(min = ROW_HEIGHT)
                .testTag(VERSION_LIST_ITEM_ROW_TAG)
                .semantics { if (isInSelectionMode) selected = isSelected },
            contentPadding = PaddingValues(start = DSTokens.spacings.s4),
            horizontalArrangement = Arrangement.spacedBy(DSTokens.spacings.s2),
            enableClick = !(isInSelectionMode && item.isCurrentVersion),
            onClickListener = onItemClicked,
            onLongClickListener = onLongClicked,
            leadingElement = {
                Box(modifier = Modifier.size(LEADING_SIZE), contentAlignment = Alignment.Center) {
                    if (isInSelectionMode && isSelected) {
                        SelectedIndicator()
                    } else {
                        val thumbnailSize =
                            if (item.thumbnailData != null) THUMBNAIL_SIZE else LEADING_SIZE
                        NodeThumbnailView(
                            modifier = Modifier
                                .size(thumbnailSize)
                                .testTag(VERSION_LIST_ITEM_THUMBNAIL_TAG),
                            layoutType = ThumbnailLayoutType.List,
                            data = item.thumbnailData,
                            defaultImage = item.iconRes,
                            contentDescription = null,
                        )
                    }
                }
            },
            title = {
                MegaText(
                    text = item.name,
                    textColor = TextColor.Primary,
                    style = AppTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            },
            subtitle = {
                MegaText(
                    text = item.subtitle.text(),
                    textColor = TextColor.Secondary,
                    style = AppTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingElement = {
                Box(
                    modifier = Modifier
                        .size(MORE_BUTTON_SIZE)
                        .clickable(onClick = onMoreClicked)
                        .testTag(VERSION_LIST_ITEM_MORE_TAG),
                    contentAlignment = Alignment.Center,
                ) {
                    MegaIcon(
                        imageVector = IconPack.Medium.Thin.Outline.MoreVertical,
                        tint = IconColor.Secondary,
                        contentDescription = "More",
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        )
        SubtleDivider(modifier = Modifier.padding(start = DIVIDER_START_PADDING))
    }
}

@Composable
private fun SelectedIndicator() {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(color = DSTokens.colors.icon.primary, shape = CircleShape)
            .testTag(VERSION_LIST_ITEM_SELECTED_TAG),
        contentAlignment = Alignment.Center,
    ) {
        MegaIcon(
            imageVector = IconPack.Medium.Thin.Outline.Check,
            tint = IconColor.Inverse,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun VersionListItemPreview() {
    AndroidThemeForPreviews {
        VersionListItem(
            item = previewVersionItem(isCurrentVersion = false),
            isSelected = false,
            isInSelectionMode = false,
            onItemClicked = {},
            onLongClicked = {},
            onMoreClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun VersionListItemSelectedPreview() {
    AndroidThemeForPreviews {
        VersionListItem(
            item = previewVersionItem(isCurrentVersion = false),
            isSelected = true,
            isInSelectionMode = true,
            onItemClicked = {},
            onLongClicked = {},
            onMoreClicked = {},
        )
    }
}

internal fun previewVersionItem(isCurrentVersion: Boolean) = VersionItemUiModel(
    id = NodeId(1L),
    name = "Quarterly report.pdf",
    subtitle = NodeSubtitleText.FileSubtitle(
        fileSizeValue = 1_572_864L,
        modificationTime = 0L,
        showPublicLinkCreationTime = false,
    ),
    iconRes = IconPackR.drawable.ic_pdf_medium_solid,
    thumbnailData = null,
    isCurrentVersion = isCurrentVersion,
)

private val ROW_HEIGHT = 72.dp
private val LEADING_SIZE = 48.dp

/**
 * A preview image is smaller than the 48 dp file type icon, as in the legacy screen, so that the
 * rounded image does not touch the name.
 */
private val THUMBNAIL_SIZE = 36.dp
private val MORE_BUTTON_SIZE = 48.dp

/**
 * The divider starts at the text: start padding (16 dp) + leading element (48 dp) + gap (8 dp)
 */
private val DIVIDER_START_PADDING = 72.dp

internal const val VERSION_LIST_ITEM_ROW_TAG = "version_list_item:row"
internal const val VERSION_LIST_ITEM_THUMBNAIL_TAG = "version_list_item:thumbnail"
internal const val VERSION_LIST_ITEM_SELECTED_TAG = "version_list_item:selected"
internal const val VERSION_LIST_ITEM_MORE_TAG = "version_list_item:more"
