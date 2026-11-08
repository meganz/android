package mega.privacy.android.feature.settings.presentation.security

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SettingsItem
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SecuritySettingsViewModelTest {

    @Test
    fun `test that uiState sorts the items by preferredOrdinal`() = runTest {
        val first = FakeSettingsItem(key = "first", preferredOrdinal = 1)
        val second = FakeSettingsItem(key = "second", preferredOrdinal = 2)
        val third = FakeSettingsItem(key = "third", preferredOrdinal = 3)
        val underTest = SecuritySettingsViewModel(items = linkedSetOf(third, first, second))

        underTest.uiState.test {
            assertThat(awaitItem().items).containsExactly(first, second, third).inOrder()
        }
    }

    @Test
    fun `test that uiState has no items when no feature contributes an item`() = runTest {
        val underTest = SecuritySettingsViewModel(items = emptySet())

        underTest.uiState.test {
            assertThat(awaitItem().items).isEmpty()
        }
    }

    private class FakeSettingsItem(
        override val key: String,
        override val preferredOrdinal: Int,
    ) : SettingsItem {
        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) = Unit
    }
}
