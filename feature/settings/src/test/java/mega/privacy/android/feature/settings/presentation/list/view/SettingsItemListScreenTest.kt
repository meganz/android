package mega.privacy.android.feature.settings.presentation.list.view

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class SettingsItemListScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onBack = mock<() -> Unit>()
    private val navigationHandler = mock<NavigationHandler>()

    private fun getString(resId: Int): String = composeRule.activity.getString(resId)

    private fun initComposeRuleContent(
        title: String = "Title",
        sections: List<SettingsSectionUiState> = emptyList(),
    ) {
        composeRule.setContent {
            SettingsItemListScreen(
                title = title,
                sections = sections.toImmutableList(),
                onBack = onBack,
                itemContent = { item, modifier -> item.Content(navigationHandler, modifier) },
            )
        }
    }

    @Test
    fun `test that the screen and the title are displayed`() {
        initComposeRuleContent(title = "Security")

        composeRule.onNodeWithTag(SETTINGS_ITEM_LIST_SCREEN_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Security").assertIsDisplayed()
    }

    @Test
    fun `test that every item is rendered in the given order`() {
        val items = listOf(
            TaggedSettingsItem("first"),
            TaggedSettingsItem("second"),
            TaggedSettingsItem("third"),
        )
        initComposeRuleContent(
            sections = listOf(section(SecuritySettingsSection.SignIn, null, items)),
        )

        val tops = items.map {
            composeRule.onNodeWithTag(itemTag(it.key)).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot.top
        }

        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that each section header is displayed above the items of its section`() {
        val password = TaggedSettingsItem("password")
        val passcode = TaggedSettingsItem("passcode")
        initComposeRuleContent(
            sections = listOf(
                section(
                    SecuritySettingsSection.SignIn,
                    sharedR.string.settings_section_header_sign_in,
                    listOf(password),
                ),
                section(
                    SecuritySettingsSection.AppLock,
                    sharedR.string.settings_section_header_app_lock,
                    listOf(passcode),
                ),
            ),
        )

        composeRule.onNodeWithText(getString(sharedR.string.settings_section_header_sign_in))
            .assertIsDisplayed()
        composeRule.onNodeWithText(getString(sharedR.string.settings_section_header_app_lock))
            .assertIsDisplayed()
        val tops = listOf(
            settingsSectionHeaderTag(SecuritySettingsSection.SignIn),
            itemTag(password.key),
            settingsSectionHeaderTag(SecuritySettingsSection.AppLock),
            itemTag(passcode.key),
        ).map { composeRule.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot.top }

        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that no header is displayed when the section has no title`() {
        initComposeRuleContent(
            sections = listOf(
                section(HelpAndFeedbackSettingsSection.Main, null, listOf(TaggedSettingsItem("help"))),
            ),
        )

        composeRule.onNodeWithTag(itemTag("help")).assertIsDisplayed()
        composeRule.onNodeWithTag(settingsSectionHeaderTag(HelpAndFeedbackSettingsSection.Main))
            .assertDoesNotExist()
    }

    @Test
    fun `test that an item is not displayed when it is not visible`() {
        initComposeRuleContent(
            sections = listOf(
                section(
                    SecuritySettingsSection.SignIn,
                    sharedR.string.settings_section_header_sign_in,
                    listOf(
                        TaggedSettingsItem("password"),
                        TaggedSettingsItem("two_factor", visible = { false }),
                    ),
                ),
            ),
        )

        composeRule.onNodeWithTag(itemTag("password")).assertIsDisplayed()
        composeRule.onNodeWithTag(itemTag("two_factor")).assertDoesNotExist()
        composeRule.onNodeWithTag(settingsSectionHeaderTag(SecuritySettingsSection.SignIn))
            .assertIsDisplayed()
    }

    @Test
    fun `test that a section is not displayed when no item of the section is visible`() {
        initComposeRuleContent(
            sections = listOf(
                section(
                    SecuritySettingsSection.SignIn,
                    sharedR.string.settings_section_header_sign_in,
                    listOf(TaggedSettingsItem("two_factor", visible = { false })),
                ),
                section(
                    SecuritySettingsSection.AppLock,
                    sharedR.string.settings_section_header_app_lock,
                    listOf(TaggedSettingsItem("passcode")),
                ),
            ),
        )

        composeRule.onNodeWithTag(settingsSectionHeaderTag(SecuritySettingsSection.SignIn))
            .assertDoesNotExist()
        composeRule.onNodeWithText(getString(sharedR.string.settings_section_header_sign_in))
            .assertDoesNotExist()
        composeRule.onNodeWithTag(itemTag("two_factor")).assertDoesNotExist()
        composeRule.onNodeWithTag(settingsSectionHeaderTag(SecuritySettingsSection.AppLock))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(itemTag("passcode")).assertIsDisplayed()
    }

    @Test
    fun `test that visibleSettingsSections returns only the visible items so that the card positions count only them`() {
        val password = TaggedSettingsItem("password")
        val twoFactor = TaggedSettingsItem("two_factor", visible = { false })
        val signIn = section(SecuritySettingsSection.SignIn, null, listOf(password, twoFactor))
        val hiddenOnly = section(SecuritySettingsSection.AppLock, null, listOf(twoFactor))
        var result: List<SettingsSectionUiState>? = null

        composeRule.setContent {
            result = visibleSettingsSections(listOf(signIn, hiddenOnly).toImmutableList())
        }

        composeRule.runOnIdle {
            assertThat(result).containsExactly(signIn.copy(items = persistentListOf(password)))
        }
    }

    @Test
    fun `test that an item is displayed when it becomes visible`() {
        var visible by mutableStateOf(false)
        initComposeRuleContent(
            sections = listOf(
                section(
                    SecuritySettingsSection.SignIn,
                    null,
                    listOf(TaggedSettingsItem("two_factor", visible = { visible })),
                ),
            ),
        )
        composeRule.onNodeWithTag(itemTag("two_factor")).assertDoesNotExist()

        visible = true

        composeRule.onNodeWithTag(itemTag("two_factor")).assertIsDisplayed()
    }

    @Test
    fun `test that onBack is invoked when the navigation icon is clicked`() {
        initComposeRuleContent()

        composeRule.onNodeWithContentDescription(
            label = "Navigation Icon",
            substring = true,
            ignoreCase = true,
            useUnmergedTree = true,
        ).performClick()

        verify(onBack).invoke()
    }

    private fun section(
        section: SettingsSection,
        titleId: Int?,
        items: List<SettingsItem>,
    ) = SettingsSectionUiState(
        section = section,
        titleId = titleId,
        items = items.toImmutableList(),
    )

    private class TaggedSettingsItem(
        override val key: String,
        private val visible: () -> Boolean = { true },
    ) : SettingsItem {
        override val preferredOrdinal = 0
        override val section = SecuritySettingsSection.SignIn

        @Composable
        override fun isVisible() = visible()

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
            Box(modifier = modifier.height(56.dp).testTag(itemTag(key)))
        }
    }

    companion object {
        private fun itemTag(key: String) = "fake_item:$key"
    }
}
