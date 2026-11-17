package mega.privacy.android.feature.settings.presentation.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionTitleMapper
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.AboutSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SettingsItemListViewModelTest {

    private val settingsSectionTitleMapper = SettingsSectionTitleMapper()

    private fun createUnderTest(items: Set<SettingsItem>) = TestSettingsItemListViewModel(
        items = items,
        settingsSectionUiStateMapper = SettingsSectionUiStateMapper(settingsSectionTitleMapper),
    )

    @Test
    fun `test that uiState groups the items into the sections of the screen in design order`() =
        runTest {
            val passcode = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
            val password = FakeSettingsItem("password", 0, SecuritySettingsSection.SignIn)
            val underTest = createUnderTest(linkedSetOf(passcode, password))

            underTest.uiState.test {
                val sections = awaitItem().sections
                assertThat(sections.map { it.section }).containsExactly(
                    SecuritySettingsSection.SignIn,
                    SecuritySettingsSection.AppLock,
                ).inOrder()
                assertThat(sections.map { it.items }).containsExactly(
                    listOf(password),
                    listOf(passcode),
                ).inOrder()
            }
        }

    @Test
    fun `test that uiState sorts the items of a section by preferredOrdinal`() = runTest {
        val first = FakeSettingsItem("first", 1, SecuritySettingsSection.SignIn)
        val second = FakeSettingsItem("second", 2, SecuritySettingsSection.SignIn)
        val third = FakeSettingsItem("third", 3, SecuritySettingsSection.SignIn)
        val underTest = createUnderTest(linkedSetOf(third, first, second))

        underTest.uiState.test {
            assertThat(awaitItem().sections.single().items)
                .containsExactly(first, second, third)
                .inOrder()
        }
    }

    @Test
    fun `test that uiState omits the sections that have no items`() = runTest {
        val passcode = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
        val underTest = createUnderTest(setOf(passcode))

        underTest.uiState.test {
            assertThat(awaitItem().sections.map { it.section })
                .containsExactly(SecuritySettingsSection.AppLock)
        }
    }

    @Test
    fun `test that uiState sets the title of each section`() = runTest {
        val passcode = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
        val underTest = createUnderTest(setOf(passcode))

        underTest.uiState.test {
            assertThat(awaitItem().sections.single().titleId)
                .isEqualTo(settingsSectionTitleMapper(SecuritySettingsSection.AppLock))
        }
    }

    @Test
    fun `test that uiState drops an item when its section belongs to another screen`() = runTest {
        val passcode = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
        val foreign = FakeSettingsItem("cookies", 0, AboutSettingsSection.Legal)
        val underTest = createUnderTest(setOf(passcode, foreign))

        underTest.uiState.test {
            assertThat(awaitItem().sections.flatMap { it.items }).containsExactly(passcode)
        }
    }

    @Test
    fun `test that uiState has no sections when no feature contributes an item`() = runTest {
        val underTest = createUnderTest(emptySet())

        underTest.uiState.test {
            assertThat(awaitItem().sections).isEmpty()
        }
    }

    private class TestSettingsItemListViewModel(
        items: Set<SettingsItem>,
        settingsSectionUiStateMapper: SettingsSectionUiStateMapper,
    ) : SettingsItemListViewModel(
        items = items,
        sections = SecuritySettingsSection.entries,
        settingsSectionUiStateMapper = settingsSectionUiStateMapper,
    )

    private class FakeSettingsItem(
        override val key: String,
        override val preferredOrdinal: Int,
        override val section: SettingsSection,
    ) : SettingsItem {
        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) = Unit
    }
}
