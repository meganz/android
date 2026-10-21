package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.theme.values.TextColor

/**
 * Title and artist of the playing track.
 *
 * The artist line is always drawn, as a space when the track has no artist, so that both states
 * measure the same height. A track is first shown by its file name alone and gains an artist once
 * the tags are read, and the artwork above this takes whatever height is left, so a line
 * appearing here would move and resize the artwork a moment after every track change.
 *
 * `minLines = 1` does not reserve that height: it is already MegaText's default, and Compose
 * reserves no height at that value, so an empty string collapses the line away.
 */
@Composable
internal fun AudioMetadataSection(
    title: String,
    artist: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        MegaText(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            textColor = TextColor.Primary,
            modifier = Modifier.basicMarquee(),
        )
        Spacer(modifier = Modifier.height(4.dp))
        val artistText = artist?.takeIf { it.isNotBlank() }
        MegaText(
            text = artistText ?: " ",
            style = MaterialTheme.typography.bodyMedium,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            textColor = TextColor.Secondary,
            // The space is there to hold the line's height, so it is hidden from accessibility
            // services rather than read out as a blank line.
            modifier = if (artistText == null) Modifier.clearAndSetSemantics { } else Modifier,
        )
    }
}
