package mega.privacy.android.app

import androidx.test.uiautomator.By
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Test

/**
 * Saving a selection with more than the maximum items shows a snackbar. The snackbar must be
 * shown above the save button, so that the user can still see and tap the button.
 */
@HiltAndroidTest
class CustomiseNavigationSnackbarTest : BottomNavigationTestBase() {

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.CustomisableBottomNavigation, enabled = true)
        runBlocking { setCustomiseNavigationTooltipShownUseCase() }
    }

    @Test
    fun maxItemsSnackbarIsShownAboveSaveButton() {
        launchCustomiseNavigationScreen()

        toggleNavigationItem(CHAT_ID)
        toggleNavigationItem(FAVOURITES_ID)
        click(CUSTOMISE_SAVE_BUTTON_TAG, "save-button")

        val snackbar = awaitObject(
            By.text(
                targetContext.getString(
                    sharedR.string.settings_customise_navigation_max_items_snackbar,
                    MAX_ITEMS,
                )
            ),
            LOAD_TIMEOUT,
            "max-items-snackbar",
        )
        val saveButton = awaitObject(By.res(CUSTOMISE_SAVE_BUTTON_TAG), LOAD_TIMEOUT, "save-button")
        assertThat(snackbar.visibleBounds.bottom).isAtMost(saveButton.visibleBounds.top)
    }

    private companion object {
        const val MAX_ITEMS = 5
    }
}
