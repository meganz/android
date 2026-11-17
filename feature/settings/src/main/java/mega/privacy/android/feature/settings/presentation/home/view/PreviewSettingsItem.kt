package mega.privacy.android.feature.settings.presentation.home.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import mega.privacy.android.shared.resources.R as sharedR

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

internal val previewRootSections = listOf(
    SettingsSectionUiState(
        section = RootSettingsSection.Account,
        titleId = sharedR.string.settings_section_header_account,
        items = previewItems(RootSettingsSection.Account, "Security"),
    ),
    SettingsSectionUiState(
        section = RootSettingsSection.Features,
        titleId = sharedR.string.settings_section_features,
        items = previewItems(
            RootSettingsSection.Features,
            "Camera uploads",
            "Sync",
            "Chat and meetings",
        ),
    ),
    SettingsSectionUiState(
        section = RootSettingsSection.General,
        titleId = sharedR.string.settings_section_header_general,
        items = previewItems(
            RootSettingsSection.General,
            "Appearance",
            "File management",
            "Advanced",
        ),
    ),
    SettingsSectionUiState(
        section = RootSettingsSection.Support,
        titleId = sharedR.string.settings_section_header_support,
        items = previewItems(RootSettingsSection.Support, "Help and feedback", "About"),
    ),
).toImmutableList()

internal val previewSecuritySections = listOf(
    SettingsSectionUiState(
        section = SecuritySettingsSection.SignIn,
        titleId = sharedR.string.settings_section_header_sign_in,
        items = previewItems(
            SecuritySettingsSection.SignIn,
            "Change password",
            "Two-factor authentication",
        ),
    ),
    SettingsSectionUiState(
        section = SecuritySettingsSection.Recovery,
        titleId = sharedR.string.settings_section_header_recovery,
        items = previewItems(SecuritySettingsSection.Recovery, "Back up recovery key"),
    ),
    SettingsSectionUiState(
        section = SecuritySettingsSection.AppLock,
        titleId = sharedR.string.settings_section_header_app_lock,
        items = previewItems(SecuritySettingsSection.AppLock, "Passcode lock"),
    ),
).toImmutableList()

private fun previewItems(section: SettingsSection, vararg titles: String) =
    titles.mapIndexed { index, title ->
        PreviewSettingsItem(key = title, preferredOrdinal = index, section = section)
    }.toImmutableList()
