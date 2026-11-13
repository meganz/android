package mega.privacy.android.feature.settings.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.login.CheckPasswordReminderUseCase
import mega.privacy.android.feature.settings.presentation.about.AboutSettingsItem
import mega.privacy.android.feature.settings.presentation.home.model.LogoutStep
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState
import mega.privacy.android.navigation.contract.settings.MyAccountSettingsItem
import mega.privacy.android.navigation.contract.settings.RootSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem
import timber.log.Timber
import java.util.Optional
import javax.inject.Inject

/**
 * ViewModel for the settings landing screen.
 *
 * @param rootItems Items that features contribute to the "Features" section
 * @param myAccountItem Item of the "My account" section, if a feature contributes it
 */
@HiltViewModel
class SettingsHomeViewModel @Inject constructor(
    @RootSettings rootItems: Set<@JvmSuppressWildcards SettingsItem>,
    @MyAccountSettingsItem myAccountItem: Optional<SettingsItem>,
    private val checkPasswordReminderUseCase: CheckPasswordReminderUseCase,
) : ViewModel() {

    private val featureItems = rootItems.sortedBy { it.preferredOrdinal }.toImmutableList()
    private val accountItem = myAccountItem.orElse(null)

    // `:feature:settings` owns every row of the "More" section, so the rows are not a multibinding.
    private val moreItems = persistentListOf<SettingsItem>(AboutSettingsItem)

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
            myAccountItem = accountItem,
            featureItems = featureItems,
            moreItems = moreItems,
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
