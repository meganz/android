package mega.privacy.android.feature.settings.presentation.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.login.CheckPasswordReminderUseCase
import mega.privacy.android.feature.settings.presentation.about.AboutSettingsItem
import mega.privacy.android.feature.settings.presentation.home.model.LogoutStep
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SettingsItem
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import java.util.Optional

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SettingsHomeViewModelTest {

    private lateinit var underTest: SettingsHomeViewModel

    private val checkPasswordReminderUseCase = mock<CheckPasswordReminderUseCase>()

    private fun initUnderTest(
        rootItems: Set<SettingsItem> = emptySet(),
        myAccountItem: Optional<SettingsItem> = Optional.empty(),
    ) {
        underTest = SettingsHomeViewModel(
            rootItems = rootItems,
            myAccountItem = myAccountItem,
            checkPasswordReminderUseCase = checkPasswordReminderUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(checkPasswordReminderUseCase)
    }

    @Test
    fun `test that uiState sorts the feature items by preferredOrdinal`() = runTest {
        val first = FakeSettingsItem(key = "first", preferredOrdinal = 1)
        val second = FakeSettingsItem(key = "second", preferredOrdinal = 2)
        val third = FakeSettingsItem(key = "third", preferredOrdinal = 3)
        initUnderTest(rootItems = linkedSetOf(third, first, second))

        underTest.uiState.test {
            assertThat(awaitItem().featureItems).containsExactly(first, second, third).inOrder()
        }
    }

    @Test
    fun `test that uiState has no feature items when no feature contributes an item`() = runTest {
        initUnderTest(rootItems = emptySet())

        underTest.uiState.test {
            assertThat(awaitItem().featureItems).isEmpty()
        }
    }

    @Test
    fun `test that uiState contains the my account item when the optional binding is present`() =
        runTest {
            val myAccountItem = FakeSettingsItem(key = "my_account", preferredOrdinal = 0)
            initUnderTest(myAccountItem = Optional.of(myAccountItem))

            underTest.uiState.test {
                assertThat(awaitItem().myAccountItem).isEqualTo(myAccountItem)
            }
        }

    @Test
    fun `test that uiState has no my account item when the optional binding is absent`() =
        runTest {
            initUnderTest(myAccountItem = Optional.empty())

            underTest.uiState.test {
                assertThat(awaitItem().myAccountItem).isNull()
            }
        }

    @Test
    fun `test that uiState contains the about item in the more items`() = runTest {
        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().moreItems).containsExactly(AboutSettingsItem)
        }
    }

    @Test
    fun `test that uiState has a consumed logout event initially`() = runTest {
        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().logoutEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onLogoutClick triggers TestPassword when the password reminder is due`() =
        runTest {
            checkPasswordReminderUseCase.stub {
                onBlocking { invoke(true) } doReturn true
            }
            initUnderTest()

            underTest.uiState.test {
                awaitItem()
                underTest.onLogoutClick()

                val event = awaitItem().logoutEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((event as StateEventWithContentTriggered).content)
                    .isEqualTo(LogoutStep.TestPassword)
            }
            verify(checkPasswordReminderUseCase).invoke(true)
        }

    @Test
    fun `test that onLogoutClick triggers ConfirmLogout when the password reminder is not due`() =
        runTest {
            checkPasswordReminderUseCase.stub {
                onBlocking { invoke(true) } doReturn false
            }
            initUnderTest()

            underTest.uiState.test {
                awaitItem()
                underTest.onLogoutClick()

                val event = awaitItem().logoutEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((event as StateEventWithContentTriggered).content)
                    .isEqualTo(LogoutStep.ConfirmLogout)
            }
        }

    @Test
    fun `test that onLogoutClick does not trigger an event when the password reminder check fails`() =
        runTest {
            checkPasswordReminderUseCase.stub {
                onBlocking { invoke(true) } doThrow RuntimeException()
            }
            initUnderTest()

            underTest.uiState.test {
                awaitItem()
                underTest.onLogoutClick()

                expectNoEvents()
            }
        }

    @Test
    fun `test that onLogoutEventConsumed consumes the logout event`() = runTest {
        checkPasswordReminderUseCase.stub {
            onBlocking { invoke(true) } doReturn false
        }
        initUnderTest()

        underTest.uiState.test {
            awaitItem()
            underTest.onLogoutClick()
            assertThat(awaitItem().logoutEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)

            underTest.onLogoutEventConsumed()

            assertThat(awaitItem().logoutEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    private class FakeSettingsItem(
        override val key: String,
        override val preferredOrdinal: Int,
    ) : SettingsItem {
        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        }
    }
}
