package mega.privacy.android.feature.photos.presentation.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.chip.MegaChip
import mega.android.core.ui.components.chip.SelectionChipStyle
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod

/**
 * How long [MediaTimePeriodSelector] takes to slide out of view. Callers that show something else
 * anchored to the bottom of the screen wait this long before animating it in, so the two never
 * cross each other.
 */
internal const val MEDIA_TIME_PERIOD_SELECTOR_EXIT_DURATION_MS = 150

@Composable
internal fun MediaTimePeriodSelector(
    isVisible: Boolean,
    selectedTimePeriod: MediaTimePeriod,
    onMediaTimePeriodSelected: (MediaTimePeriod) -> Unit,
    modifier: Modifier = Modifier,
    periods: List<MediaTimePeriod> = MediaTimePeriod.entries,
    scrollState: ScrollState = rememberScrollState(),
) {
    AnimatedVisibility(
        modifier = modifier,
        visible = isVisible,
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = MEDIA_TIME_PERIOD_SELECTOR_EXIT_DURATION_MS),
        ) { it },
        enter = slideInVertically { it },
    ) {
        // The Box centres the chips when they fit. At large font scales the chips are wider than
        // the screen, so the Row scrolls horizontally and every chip stays reachable.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                periods.forEach { timePeriod ->
                    MegaChip(
                        onClick = { onMediaTimePeriodSelected(timePeriod) },
                        selected = selectedTimePeriod == timePeriod,
                        text = stringResource(id = timePeriod.stringResId),
                        style = SelectionChipStyle,
                    )
                }
            }
        }
    }
}

@CombinedThemePreviews
@Composable
private fun MediaTimePeriodSelectorPreview() {
    AndroidThemeForPreviews {
        MediaTimePeriodSelector(
            isVisible = true,
            selectedTimePeriod = MediaTimePeriod.All,
            onMediaTimePeriodSelected = {},
        )
    }
}
