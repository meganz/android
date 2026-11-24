package mega.privacy.android.app

import androidx.test.uiautomator.By
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Test

/**
 * A selection with more items than the navigation bar can show cannot be saved. The warning
 * replaces the preview bar and Save is disabled until the user turns off enough items.
 */
@HiltAndroidTest
class CustomiseNavigationTooManyItemsTest : BottomNavigationTestBase() {

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.CustomisableBottomNavigation, enabled = true)
        runBlocking { setCustomiseNavigationTooltipShownUseCase() }
    }

    @Test
    fun tooManyItemsWarningReplacesPreviewBarUntilAnItemIsTurnedOff() {
        launchCustomiseNavigationScreen()

        toggleNavigationItem(CHAT_ID)
        toggleNavigationItem(FAVOURITES_ID)

        awaitObject(
            By.res(CUSTOMISE_TOO_MANY_ITEMS_WARNING_TAG),
            LOAD_TIMEOUT,
            "too-many-items-warning",
        )
        awaitObject(
            By.text(
                targetContext.resources.getQuantityString(
                    sharedR.plurals.settings_customise_navigation_too_many_items_body,
                    MAX_ITEMS,
                    MAX_ITEMS,
                    1,
                )
            ),
            LOAD_TIMEOUT,
            "too-many-items-warning-body",
        )
        assertThat(saveButton().isEnabled).isFalse()

        toggleNavigationItem(FAVOURITES_ID)

        awaitGone(By.res(CUSTOMISE_TOO_MANY_ITEMS_WARNING_TAG), "too-many-items-warning")
        awaitObject(By.res(CUSTOMISE_PREVIEW_BAR_TAG), LOAD_TIMEOUT, "preview-bar")
        assertThat(saveButton().isEnabled).isTrue()
    }

    private fun saveButton() =
        awaitObject(By.res(CUSTOMISE_SAVE_BUTTON_TAG), LOAD_TIMEOUT, "save-button")

    private companion object {
        const val MAX_ITEMS = 5
    }
}
