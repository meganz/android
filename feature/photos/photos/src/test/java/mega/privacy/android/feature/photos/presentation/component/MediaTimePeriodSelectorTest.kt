package mega.privacy.android.feature.photos.presentation.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class MediaTimePeriodSelectorTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that the last chip can be scrolled fully into view when fontScale is 2`() {
        val allText = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(MediaTimePeriod.All.stringResId)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = 2f),
            ) {
                Box(modifier = Modifier.requiredWidth(SCREEN_WIDTH_DP.dp)) {
                    MediaTimePeriodSelector(
                        isVisible = true,
                        selectedTimePeriod = MediaTimePeriod.All,
                        onMediaTimePeriodSelected = {},
                    )
                }
            }
        }

        val allChip = composeRule.onNode(
            matcher = hasText(allText) or hasContentDescription(allText),
            useUnmergedTree = false,
        )
        allChip.performScrollTo().assertIsDisplayed()
        assertThat(allChip.getUnclippedBoundsInRoot().right.value)
            .isAtMost(SCREEN_WIDTH_DP.toFloat())
    }
}

private const val SCREEN_WIDTH_DP = 360
