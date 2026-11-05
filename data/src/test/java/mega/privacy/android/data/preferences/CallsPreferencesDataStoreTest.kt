package mega.privacy.android.data.preferences

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CallsPreferencesDataStoreTest {

    private lateinit var underTest: CallsPreferencesDataStore

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun setUp() = runTest {
        underTest = CallsPreferencesDataStore(
            context = context,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
        underTest.clearPreferences()
    }

    @Test
    fun `test that monitorSystemCallIntegrationPreference emits true when no value is set`() =
        runTest {
            assertThat(underTest.monitorSystemCallIntegrationPreference().first()).isTrue()
        }

    @Test
    fun `test that monitorSystemCallIntegrationPreference emits false when the preference is set to false`() =
        runTest {
            underTest.setSystemCallIntegrationPreference(false)

            assertThat(underTest.monitorSystemCallIntegrationPreference().first()).isFalse()
        }

    @Test
    fun `test that monitorSystemCallIntegrationPreference emits true when the preference is set to true again`() =
        runTest {
            underTest.setSystemCallIntegrationPreference(false)
            underTest.setSystemCallIntegrationPreference(true)

            assertThat(underTest.monitorSystemCallIntegrationPreference().first()).isTrue()
        }

    @Test
    fun `test that clearPreferences resets the system call integration preference to true`() =
        runTest {
            underTest.setSystemCallIntegrationPreference(false)

            underTest.clearPreferences()

            assertThat(underTest.monitorSystemCallIntegrationPreference().first()).isTrue()
        }
}
