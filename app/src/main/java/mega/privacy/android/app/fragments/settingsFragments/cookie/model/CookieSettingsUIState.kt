package mega.privacy.android.app.fragments.settingsFragments.cookie.model

import mega.privacy.android.domain.entity.settings.cookie.CookieType

/**
 * UI state for Cookie Settings
 *
 * @property showAdsCookiePreference Show Ads cookie preference
 * @property enabledCookies Set of enabled cookies
 */
data class CookieSettingsUIState(
    val showAdsCookiePreference: Boolean = false,
    val enabledCookies: Set<CookieType> = setOf(CookieType.ESSENTIAL),
)
