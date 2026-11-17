package mega.privacy.android.feature.settings.presentation.section.mapper

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.AboutSettingsSection
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import timber.log.Timber

class SettingsSectionUiStateMapperTest {

    private val settingsSectionTitleMapper = mock<SettingsSectionTitleMapper>()
    private val logTree = RecordingTree()

    private val underTest = SettingsSectionUiStateMapper(settingsSectionTitleMapper)

    @BeforeEach
    fun setUp() {
        Timber.plant(logTree)
    }

    @AfterEach
    fun tearDown() {
        Timber.uproot(logTree)
        reset(settingsSectionTitleMapper)
    }

    @Test
    fun `test that invoke returns the sections in the order of the given sections`() {
        val appLock = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
        val signIn = FakeSettingsItem("password", 0, SecuritySettingsSection.SignIn)

        val actual = underTest(
            items = linkedSetOf(appLock, signIn),
            sections = SecuritySettingsSection.entries,
        )

        assertThat(actual.map { it.section })
            .containsExactly(SecuritySettingsSection.SignIn, SecuritySettingsSection.AppLock)
            .inOrder()
    }

    @Test
    fun `test that invoke sorts the items of each section by preferredOrdinal`() {
        val first = FakeSettingsItem("first", 1, SecuritySettingsSection.SignIn)
        val second = FakeSettingsItem("second", 2, SecuritySettingsSection.SignIn)
        val third = FakeSettingsItem("third", 3, SecuritySettingsSection.SignIn)

        val actual = underTest(
            items = linkedSetOf(third, first, second),
            sections = SecuritySettingsSection.entries,
        )

        assertThat(actual.single().items).containsExactly(first, second, third).inOrder()
    }

    @Test
    fun `test that invoke omits a section when no item has that section`() {
        val item = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)

        val actual = underTest(items = setOf(item), sections = SecuritySettingsSection.entries)

        assertThat(actual.map { it.section }).containsExactly(SecuritySettingsSection.AppLock)
    }

    @Test
    fun `test that invoke returns no sections when there are no items`() {
        val actual = underTest(items = emptySet(), sections = SecuritySettingsSection.entries)

        assertThat(actual).isEmpty()
    }

    @Test
    fun `test that invoke sets the title of each section from the title mapper`() {
        whenever(settingsSectionTitleMapper(SecuritySettingsSection.AppLock)).thenReturn(42)
        val item = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)

        val actual = underTest(items = setOf(item), sections = SecuritySettingsSection.entries)

        assertThat(actual.single().titleId).isEqualTo(42)
    }

    @Test
    fun `test that invoke drops and logs an item when its section is not on the screen`() {
        val valid = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)
        val foreign = FakeSettingsItem("cookies", 0, AboutSettingsSection.Legal)

        val actual = underTest(
            items = setOf(valid, foreign),
            sections = SecuritySettingsSection.entries,
        )

        assertThat(actual.flatMap { it.items }).containsExactly(valid)
        assertThat(logTree.errors).hasSize(1)
        assertThat(logTree.errors.single()).contains("cookies")
    }

    @Test
    fun `test that invoke does not log when every item is on the screen`() {
        val item = FakeSettingsItem("passcode", 0, SecuritySettingsSection.AppLock)

        underTest(items = setOf(item), sections = SecuritySettingsSection.entries)

        assertThat(logTree.errors).isEmpty()
    }

    private class RecordingTree : Timber.Tree() {
        val errors = mutableListOf<String>()

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            if (priority == Log.ERROR) errors.add(message)
        }
    }

    private class FakeSettingsItem(
        override val key: String,
        override val preferredOrdinal: Int,
        override val section: SettingsSection,
    ) : SettingsItem {
        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) = Unit
    }
}
