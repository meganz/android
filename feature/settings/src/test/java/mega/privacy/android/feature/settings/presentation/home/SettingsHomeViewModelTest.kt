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
import mega.privacy.android.feature.settings.presentation.home.model.LogoutStep
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionTitleMapper
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SettingsHomeViewModelTest {

    private lateinit var underTest: SettingsHomeViewModel

    private val checkPasswordReminderUseCase = mock<CheckPasswordReminderUseCase>()

    private fun initUnderTest(
        rootItems: Set<SettingsItem> = emptySet(),
    ) {
        underTest = SettingsHomeViewModel(
            rootItems = rootItems,
            settingsSectionUiStateMapper = SettingsSectionUiStateMapper(SettingsSectionTitleMapper()),
            checkPasswordReminderUseCase = checkPasswordReminderUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(checkPasswordReminderUseCase)
    }

    @Test
    fun `test that uiState groups the root items into the landing sections in design order`() =
        runTest {
            val about = FakeSettingsItem("about", 0, RootSettingsSection.Support)
            val security = FakeSettingsItem("security", 0, RootSettingsSection.Account)
            val sync = FakeSettingsItem("sync", 0, RootSettingsSection.Features)
            initUnderTest(rootItems = linkedSetOf(about, sync, security))

            underTest.uiState.test {
                val sections = awaitItem().sections
                assertThat(sections.map { it.section }).containsExactly(
                    RootSettingsSection.Account,
                    RootSettingsSection.Features,
                    RootSettingsSection.Support,
                ).inOrder()
                assertThat(sections.map { it.items })
                    .containsExactly(listOf(security), listOf(sync), listOf(about))
                    .inOrder()
            }
        }

    @Test
    fun `test that uiState sorts the items of a section by preferredOrdinal`() = runTest {
        val first = FakeSettingsItem("first", 1)
        val second = FakeSettingsItem("second", 2)
        val third = FakeSettingsItem("third", 3)
        initUnderTest(rootItems = linkedSetOf(third, first, second))

        underTest.uiState.test {
            assertThat(awaitItem().sections.single().items)
                .containsExactly(first, second, third)
                .inOrder()
        }
    }

    @Test
    fun `test that uiState has no sections when no feature contributes an item`() = runTest {
        initUnderTest(rootItems = emptySet())

        underTest.uiState.test {
            assertThat(awaitItem().sections).isEmpty()
        }
    }

    @Test
    fun `test that uiState drops a root item when its section belongs to another screen`() =
        runTest {
            val security = FakeSettingsItem("security", 0, RootSettingsSection.Account)
            val foreign = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
            initUnderTest(rootItems = setOf(security, foreign))

            underTest.uiState.test {
                assertThat(awaitItem().sections.flatMap { it.items }).containsExactly(security)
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
        override val section: SettingsSection = RootSettingsSection.Features,
    ) : SettingsItem {
        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        }
    }
}
