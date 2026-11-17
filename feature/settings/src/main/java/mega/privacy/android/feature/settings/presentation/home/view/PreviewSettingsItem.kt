package mega.privacy.android.feature.settings.presentation.home.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection

/**
 * [SettingsItem] for previews and screenshot tests, so that the landing screen can be rendered
 * without the items that features contribute. The [key] is also the title of the row.
 */
internal class PreviewSettingsItem(
    override val key: String,
    override val preferredOrdinal: Int,
    override val section: SettingsSection,
) : SettingsItem {

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        PreviewSettingsRow(item = this, modifier = modifier)
    }
}

/**
 * Renders an item without a [NavigationHandler], because a preview has no back stack.
 */
internal val previewItemContent: @Composable (SettingsItem, Modifier) -> Unit = { item, modifier ->
    PreviewSettingsRow(item = item, modifier = modifier)
}

@Composable
private fun PreviewSettingsRow(item: SettingsItem, modifier: Modifier) {
    SettingsNavigationItem(
        key = item.key,
        title = item.key,
        modifier = modifier,
        onClicked = {},
    )
}

internal val previewFeatureItems = listOf(
    "Appearance",
    "File management",
    "Camera uploads",
    "Sync",
    "Media",
    "Chat and meetings",
    "Security",
    "Advanced",
).mapIndexed { index, title ->
    PreviewSettingsItem(
        key = title,
        preferredOrdinal = index,
        section = RootSettingsSection.Features,
    )
}

internal val previewMoreItems = listOf(
    "Help and feedback",
    "About",
).mapIndexed { index, title ->
    PreviewSettingsItem(
        key = title,
        preferredOrdinal = index,
        section = RootSettingsSection.Support,
    )
}

internal val previewSecurityItems = listOf(
    "Passcode lock",
    "Recovery key",
    "QR code",
    "Two-factor authentication",
).mapIndexed { index, title ->
    PreviewSettingsItem(
        key = title,
        preferredOrdinal = index,
        section = SecuritySettingsSection.SignIn,
    )
}
