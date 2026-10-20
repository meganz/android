package mega.privacy.android.shared.nodes.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.button.TextOnlyButton
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shown in place of a node list when its first page could not be loaded, so that a failure is not
 * read as an empty folder.
 *
 * @param onRetry asks for the first page again
 */
@Composable
fun NodeListLoadError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyStateView(
        modifier = modifier.testTag(NODE_LIST_LOAD_ERROR_TAG),
        imagePainter = painterResource(id = iconPackR.drawable.glass_error_circle),
        title = stringResource(sharedR.string.node_list_load_error_title),
        primaryAction = {
            PrimaryFilledButton(
                modifier = Modifier
                    .wrapContentSize()
                    .testTag(NODE_LIST_LOAD_ERROR_RETRY_TAG),
                text = stringResource(sharedR.string.general_try_again),
                onClick = onRetry,
            )
        },
    )
}

/**
 * Shown at the end of a node list when the next page could not be loaded, so that the list does
 * not simply stop growing without a reason.
 *
 * @param onRetry asks for the failed page again
 */
@Composable
internal fun NodeListLoadMoreError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .testTag(NODE_LIST_LOAD_MORE_ERROR_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MegaText(
            text = stringResource(sharedR.string.node_list_load_more_error_message),
            textColor = TextColor.Secondary,
            style = AppTheme.typography.bodyMedium,
        )
        TextOnlyButton(
            text = stringResource(sharedR.string.general_try_again),
            onClick = onRetry,
            modifier = Modifier.testTag(NODE_LIST_LOAD_MORE_RETRY_TAG),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun NodeListLoadErrorPreview() {
    AndroidThemeForPreviews {
        NodeListLoadError(onRetry = {})
    }
}

@CombinedThemePreviews
@Composable
private fun NodeListLoadMoreErrorPreview() {
    AndroidThemeForPreviews {
        NodeListLoadMoreError(onRetry = {})
    }
}

/**
 * Test tag of the error state shown in place of the list
 */
const val NODE_LIST_LOAD_ERROR_TAG = "node_list:load_error"

/**
 * Test tag of the retry button of [NodeListLoadError]
 */
const val NODE_LIST_LOAD_ERROR_RETRY_TAG = "node_list:load_error_retry"

internal const val NODE_LIST_LOAD_MORE_ERROR_TAG = "node_list:load_more_error"
internal const val NODE_LIST_LOAD_MORE_RETRY_TAG = "node_list:load_more_retry"
