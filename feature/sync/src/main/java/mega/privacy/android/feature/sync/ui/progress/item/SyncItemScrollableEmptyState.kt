package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import mega.android.core.ui.components.state.EmptyStateView

/**
 * An empty state of a tab of the progress screen of one sync.
 *
 * [EmptyStateView] fills the height and does not scroll, so it would clip at a large font or in
 * landscape with a banner. The scrolling column with a minimum height of the viewport keeps it
 * centred when it fits and scrollable when it does not.
 *
 * @param contentModifier applied to the [EmptyStateView] itself
 */
@Composable
internal fun SyncItemScrollableEmptyState(
    imagePainter: Painter,
    title: String,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyStateView(
                imagePainter = imagePainter,
                title = title,
                modifier = contentModifier,
            )
        }
    }
}
