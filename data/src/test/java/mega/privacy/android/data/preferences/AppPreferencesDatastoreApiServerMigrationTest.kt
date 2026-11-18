package mega.privacy.android.data.preferences

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.apiserver.ApiServer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppPreferencesDatastoreApiServerMigrationTest {

    @Test
    fun test_that_the_api_server_is_moved_from_the_shared_preferences_to_the_datastore() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val sharedPreferences =
                context.getSharedPreferences(API_SERVER_PREFERENCES, Context.MODE_PRIVATE)
            sharedPreferences.edit(commit = true) { putInt(API_SERVER, ApiServer.Staging.value) }
            val underTest = AppPreferencesDatastore(
                context = context,
                ioDispatcher = Dispatchers.IO,
            )

            val actual = underTest.monitorInt(API_SERVER, ApiServer.Production.value).first()

            assertThat(actual).isEqualTo(ApiServer.Staging.value)
            assertThat(sharedPreferences.contains(API_SERVER)).isFalse()
        }
}
