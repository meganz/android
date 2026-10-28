package mega.privacy.android.app.presentation.migrationtool

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class MigrationToolLauncherTest {

    private val appPackage = "mega.privacy.android.app"
    private val chrome = "com.android.chrome"
    private val firefox = "org.mozilla.firefox"

    @Test
    fun `test that selectMigrationToolBrowser returns the Custom Tabs provider when one exists`() {
        val actual = selectMigrationToolBrowser(
            customTabsPackage = chrome,
            defaultBrowserPackage = firefox,
            browserPackages = listOf(firefox, chrome),
            appPackage = appPackage,
        )

        assertThat(actual).isEqualTo(MigrationToolBrowser.CustomTab(chrome))
    }

    @Test
    fun `test that selectMigrationToolBrowser returns the default browser when no Custom Tabs provider exists`() {
        val actual = selectMigrationToolBrowser(
            customTabsPackage = null,
            defaultBrowserPackage = firefox,
            browserPackages = listOf(chrome, firefox),
            appPackage = appPackage,
        )

        assertThat(actual).isEqualTo(MigrationToolBrowser.Browser(firefox))
    }

    @Test
    fun `test that selectMigrationToolBrowser returns an installed browser when no default browser is selected`() {
        val actual = selectMigrationToolBrowser(
            customTabsPackage = null,
            defaultBrowserPackage = "android",
            browserPackages = listOf(appPackage, firefox),
            appPackage = appPackage,
        )

        assertThat(actual).isEqualTo(MigrationToolBrowser.Browser(firefox))
    }

    @Test
    fun `test that selectMigrationToolBrowser does not return this app when it is the Custom Tabs provider`() {
        val actual = selectMigrationToolBrowser(
            customTabsPackage = appPackage,
            defaultBrowserPackage = appPackage,
            browserPackages = listOf(appPackage, chrome),
            appPackage = appPackage,
        )

        assertThat(actual).isEqualTo(MigrationToolBrowser.Browser(chrome))
    }

    @Test
    fun `test that selectMigrationToolBrowser returns null when only this app can open the URL`() {
        val actual = selectMigrationToolBrowser(
            customTabsPackage = null,
            defaultBrowserPackage = appPackage,
            browserPackages = listOf(appPackage),
            appPackage = appPackage,
        )

        assertThat(actual).isNull()
    }
}
