package mega.privacy.android.feature.settings.presentation.section.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.contract.settings.AboutSettingsSection
import mega.privacy.android.navigation.contract.settings.AdvancedSettingsSection
import mega.privacy.android.navigation.contract.settings.AppearanceSettingsSection
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsSection
import mega.privacy.android.navigation.contract.settings.HelpAndFeedbackSettingsSection
import mega.privacy.android.navigation.contract.settings.MediaSettingsSection
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsSection
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SettingsSectionTitleMapperTest {

    private val underTest = SettingsSectionTitleMapper()

    @ParameterizedTest(name = "{0}")
    @MethodSource("headerlessSections")
    fun `test that invoke returns null when the section has no header`(section: SettingsSection) {
        assertThat(underTest(section)).isNull()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("headedSections")
    fun `test that invoke returns a title when the section has a header`(section: SettingsSection) {
        assertThat(underTest(section)).isNotNull()
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("screens")
    fun `test that invoke returns a different title for each section of a screen`(
        sections: List<SettingsSection>,
    ) {
        val titles = sections.mapNotNull { underTest(it) }

        assertThat(titles).containsNoDuplicates()
    }

    private fun headerlessSections() =
        listOf(HelpAndFeedbackSettingsSection.Main, MediaSettingsSection.Main)

    private fun headedSections() = screens().flatten() - headerlessSections().toSet()

    private fun screens(): List<List<SettingsSection>> = listOf(
        RootSettingsSection.entries,
        AppearanceSettingsSection.entries,
        FileManagementSettingsSection.entries,
        MediaSettingsSection.entries,
        SecuritySettingsSection.entries,
        AdvancedSettingsSection.entries,
        HelpAndFeedbackSettingsSection.entries,
        AboutSettingsSection.entries,
    )
}
