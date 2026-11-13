package mega.privacy.android.app.presentation.settings

import android.content.Context
import android.content.Intent
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class SettingsComposeActivityTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `test that getNavKeys returns the keys of getIntent in order`() {
        val navKeys = listOf(
            SettingsHomeNavKey,
            SecuritySettingsNavKey,
            CustomiseNavigationNavKey(returnToSettings = true),
        )

        val intent = SettingsComposeActivity.getIntent(context, navKeys).parcelled()

        assertThat(intent.component?.className)
            .isEqualTo(SettingsComposeActivity::class.java.name)
        assertThat(SettingsComposeActivity.getNavKeys(intent))
            .containsExactlyElementsIn(navKeys)
            .inOrder()
    }

    @Test
    @Config(sdk = [32])
    fun `test that getNavKeys returns the keys of getIntent when the SDK is below 33`() {
        val navKeys = listOf(SettingsHomeNavKey, SecuritySettingsNavKey)

        val intent = SettingsComposeActivity.getIntent(context, navKeys).parcelled()

        assertThat(SettingsComposeActivity.getNavKeys(intent))
            .containsExactlyElementsIn(navKeys)
            .inOrder()
    }

    @Test
    fun `test that getNavKeys returns the landing screen when the intent has no keys`() {
        val intent = Intent(context, SettingsComposeActivity::class.java)

        assertThat(SettingsComposeActivity.getNavKeys(intent)).containsExactly(SettingsHomeNavKey)
    }

    @Test
    fun `test that getNavKeys returns the landing screen when the intent has an empty key list`() {
        val intent = SettingsComposeActivity.getIntent(context, emptyList()).parcelled()

        assertThat(SettingsComposeActivity.getNavKeys(intent)).containsExactly(SettingsHomeNavKey)
    }

    /**
     * Writes the intent to a parcel and reads it back, so that the keys are read as the started
     * activity reads them, and not as the same objects that were put in the intent.
     */
    private fun Intent.parcelled(): Intent {
        val parcel = Parcel.obtain()
        return try {
            writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            Intent.CREATOR.createFromParcel(parcel).apply {
                setExtrasClassLoader(SettingsComposeActivity::class.java.classLoader)
            }
        } finally {
            parcel.recycle()
        }
    }
}
