package mega.privacy.android.feature.myaccount.navigation

import androidx.compose.runtime.Composable
import mega.android.core.ui.theme.thememode.LocalIsDark
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Supplies the Material 2 theme that the original-core-ui achievements composables read.
 *
 * The root [mega.android.core.ui.theme.AndroidTheme] in MegaActivity themes only the core-ui
 * Material 3 palette, so without this wrapper the Material 2 colours fall back to the light
 * defaults in dark mode. The root theme publishes the resolved mode as [LocalIsDark], so the entries
 * reuse it instead of each one subscribing to the theme preference again. Remove the wrapper from an
 * entry once its content is fully core-ui.
 */
@Composable
internal fun AchievementsLegacyTheme(content: @Composable () -> Unit) {
    OriginalTheme(isDark = LocalIsDark.current, content = content)
}
