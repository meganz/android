package mega.privacy.android.feature.settings.presentation.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SettingsItemListViewModelTest {

    @Test
    fun `test that uiState sorts the items by preferredOrdinal`() = runTest {
        val first = FakeSettingsItem(key = "first", preferredOrdinal = 1)
        val second = FakeSettingsItem(key = "second", preferredOrdinal = 2)
        val third = FakeSettingsItem(key = "third", preferredOrdinal = 3)
        val underTest = TestSettingsItemListViewModel(items = linkedSetOf(third, first, second))

        underTest.uiState.test {
            assertThat(awaitItem().items).containsExactly(first, second, third).inOrder()
        }
    }

    @Test
    fun `test that uiState has no items when no feature contributes an item`() = runTest {
        val underTest = TestSettingsItemListViewModel(items = emptySet())

        underTest.uiState.test {
            assertThat(awaitItem().items).isEmpty()
        }
    }

    private class TestSettingsItemListViewModel(
        items: Set<SettingsItem>,
    ) : SettingsItemListViewModel(items)

    private class FakeSettingsItem(
        override val key: String,
        override val preferredOrdinal: Int,
        override val section: SettingsSection = SecuritySettingsSection.SignIn,
    ) : SettingsItem {
        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) = Unit
    }
}
