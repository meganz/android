package mega.privacy.android.app.mediaplayer.facade

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock

@OptIn(UnstableApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MediaDataSourceFactoryProviderTest {

    private val context = mock<Context>()

    @Test
    fun `test that create returns a caching factory when the shared cache is available`() {
        val underTest = MediaDataSourceFactoryProvider(context, mock<SimpleCache>())

        assertThat(underTest.create()).isInstanceOf(CacheDataSource.Factory::class.java)
    }

    @Test
    fun `test that create returns the upstream factory when there is no cache`() {
        val underTest = MediaDataSourceFactoryProvider(context, null)

        assertThat(underTest.create()).isInstanceOf(DefaultDataSource.Factory::class.java)
    }
}
