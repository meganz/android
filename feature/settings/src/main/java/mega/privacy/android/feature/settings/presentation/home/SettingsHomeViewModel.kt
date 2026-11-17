package mega.privacy.android.feature.settings.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.login.CheckPasswordReminderUseCase
import mega.privacy.android.feature.settings.presentation.home.model.LogoutStep
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for the settings landing screen.
 *
 * @param rootItems Items that features contribute to the landing screen
 * @param settingsSectionUiStateMapper Groups the items into the sections of the landing screen
 */
@HiltViewModel
class SettingsHomeViewModel @Inject constructor(
    @RootSettings rootItems: Set<@JvmSuppressWildcards SettingsItem>,
    settingsSectionUiStateMapper: SettingsSectionUiStateMapper,
    private val checkPasswordReminderUseCase: CheckPasswordReminderUseCase,
) : ViewModel() {

    private val sections = settingsSectionUiStateMapper(
        items = rootItems,
        sections = RootSettingsSection.entries,
    )

    private val logoutEventChannel = Channel<StateEventWithContent<LogoutStep>>(Channel.BUFFERED)

    /**
     * UI state of the screen.
     */
    val uiState: StateFlow<SettingsHomeUiState> by lazy(LazyThreadSafetyMode.NONE) {
        logoutEventChannel.receiveAsFlow()
            .onStart { emit(consumed()) }
            .map { logoutEvent -> createUiState(logoutEvent) }
            .asUiStateFlow(viewModelScope, createUiState(consumed()))
    }

    private fun createUiState(logoutEvent: StateEventWithContent<LogoutStep>) =
        SettingsHomeUiState(
            sections = sections,
            logoutEvent = logoutEvent,
        )

    /**
     * Starts the logout flow. The user must test the password first if the password reminder is
     * due, otherwise the user must confirm the logout.
     */
    fun onLogoutClick() {
        viewModelScope.launch {
            runCatching { checkPasswordReminderUseCase(atLogout = true) }
                .onSuccess { isReminderDue ->
                    val step = if (isReminderDue) LogoutStep.TestPassword else LogoutStep.ConfirmLogout
                    logoutEventChannel.send(triggered(step))
                }
                .onFailure { Timber.e(it, "Failed to check the password reminder before logout") }
        }
    }

    /**
     * Marks the logout event as consumed.
     */
    fun onLogoutEventConsumed() {
        logoutEventChannel.trySend(consumed())
    }
}
