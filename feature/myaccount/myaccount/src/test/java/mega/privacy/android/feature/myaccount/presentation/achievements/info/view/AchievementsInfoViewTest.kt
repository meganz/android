package mega.privacy.android.feature.myaccount.presentation.achievements.info.view

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.domain.entity.achievement.AchievementType
import mega.privacy.android.feature.myaccount.presentation.achievements.info.model.AchievementsInfoUIState
import mega.privacy.android.feature.myaccount.presentation.achievements.util.toUnitString
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1280dp-xhdpi")
class AchievementsInfoViewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `test that title shows the storage and duration when the achievement is not awarded`() {
        setupComposeContent(uiState(isAwarded = false, durationInDays = DURATION_IN_DAYS))

        composeTestRule.onNodeWithTag(AchievementsInfoViewTestTags.TITLE)
            .assertTextEquals(
                context.getString(
                    sharedR.string.figures_storage_achievements_text,
                    AWARD_STORAGE_IN_BYTES.toUnitString(context),
                    DURATION_IN_DAYS,
                )
            )
    }

    @Test
    fun `test that title shows the permanent storage text when the achievement is not awarded and has no duration`() {
        setupComposeContent(uiState(isAwarded = false, durationInDays = 0))

        composeTestRule.onNodeWithTag(AchievementsInfoViewTestTags.TITLE)
            .assertTextEquals(
                context.getString(
                    sharedR.string.figures_storage_achievements_text_permanent,
                    AWARD_STORAGE_IN_BYTES.toUnitString(context),
                )
            )
    }

    @Test
    fun `test that title shows the remaining days when the achievement is awarded and not expired`() {
        setupComposeContent(uiState(isAwarded = true, isExpired = false))

        composeTestRule.onNodeWithTag(AchievementsInfoViewTestTags.TITLE)
            .assertTextEquals(
                context.resources.getQuantityString(
                    sharedR.plurals.account_achievements_bonus_expiration_date,
                    REMAINING_DAYS.toInt(),
                    REMAINING_DAYS,
                )
            )
    }

    @Test
    fun `test that title shows expired when the achievement is awarded and expired`() {
        setupComposeContent(
            uiState(isAwarded = true, isExpired = true, isAlmostExpired = true)
        )

        composeTestRule.onNodeWithTag(AchievementsInfoViewTestTags.TITLE)
            .assertTextEquals(context.getString(sharedR.string.expired_label))
    }

    @Test
    fun `test that check icon is shown when the achievement is awarded`() {
        setupComposeContent(uiState(isAwarded = true))

        composeTestRule.onNodeWithTag(AchievementsInfoViewTestTags.CHECK_ICON)
            .assertIsDisplayed()
    }

    @Test
    fun `test that check icon is not shown when the achievement is not awarded`() {
        setupComposeContent(uiState(isAwarded = false))

        composeTestRule.onNodeWithTag(AchievementsInfoViewTestTags.CHECK_ICON)
            .assertDoesNotExist()
    }

    @Test
    fun `test that back arrow calls onBack when it is tapped`() {
        var backCalls = 0
        setupComposeContent(uiState(isAwarded = false), onBack = { backCalls++ })

        composeTestRule.onNodeWithContentDescription(BACK_BUTTON_CONTENT_DESCRIPTION)
            .performClick()

        assertThat(backCalls).isEqualTo(1)
    }

    private fun setupComposeContent(
        uiState: AchievementsInfoUIState,
        onBack: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            AndroidTheme(isDark = false) {
                AchievementsInfoView(uiState = uiState, onBack = onBack)
            }
        }
    }

    private fun uiState(
        isAwarded: Boolean,
        isExpired: Boolean = false,
        isAlmostExpired: Boolean = false,
        durationInDays: Int = DURATION_IN_DAYS,
    ) = AchievementsInfoUIState(
        awardId = -1,
        achievementType = AchievementType.MEGA_ACHIEVEMENT_MOBILE_INSTALL,
        achievementRemainingDays = REMAINING_DAYS,
        awardStorageInBytes = AWARD_STORAGE_IN_BYTES,
        isAchievementAwarded = isAwarded,
        isAchievementExpired = isExpired,
        isAchievementAlmostExpired = isAlmostExpired,
        durationInDays = durationInDays,
    )

    private companion object {
        const val BACK_BUTTON_CONTENT_DESCRIPTION = "Navigation Icon"
        const val AWARD_STORAGE_IN_BYTES = 5L * 1024 * 1024 * 1024
        const val REMAINING_DAYS = 16L
        const val DURATION_IN_DAYS = 365
    }
}
