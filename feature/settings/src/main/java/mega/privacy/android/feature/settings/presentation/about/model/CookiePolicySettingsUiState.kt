package mega.privacy.android.feature.settings.presentation.about.model

import de.palm.composestateevents.StateEventWithContent

/**
 * UI state for the Cookie policy row of the About settings screen.
 *
 * @property openCookiePolicyEvent Event that opens the Cookie Policy web page at the URL of the
 * event
 */
data class CookiePolicySettingsUiState(
    val openCookiePolicyEvent: StateEventWithContent<String>,
)
