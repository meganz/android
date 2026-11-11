package mega.privacy.android.data.database.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.database.MegaDatabase
import mega.privacy.android.data.database.entity.MediaPlaybackSpeedEntity
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MediaPlaybackSpeedDaoTest {
    private lateinit var underTest: MediaPlaybackSpeedDao
    private lateinit var db: MegaDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(
            context, MegaDatabase::class.java
        ).build()
        underTest = db.mediaPlaybackSpeedDao()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        db.close()
    }

    @Test
    fun `test that getMediaPlaybackSpeed returns the inserted speed`() = runTest {
        underTest.insertAndPrune(entity(handle = 1L, speed = 1.5f))

        assertThat(underTest.getMediaPlaybackSpeed(1L)?.speed).isEqualTo(1.5f)
    }

    @Test
    fun `test that getMediaPlaybackSpeed returns null when the handle is not stored`() = runTest {
        assertThat(underTest.getMediaPlaybackSpeed(1L)).isNull()
    }

    @Test
    fun `test that insertAndPrune replaces the speed of a handle already stored`() = runTest {
        underTest.insertAndPrune(entity(handle = 1L, speed = 1.5f))
        underTest.insertAndPrune(entity(handle = 1L, speed = 0.75f))

        assertThat(underTest.getMediaPlaybackSpeed(1L)?.speed).isEqualTo(0.75f)
    }

    @Test
    fun `test that removeMediaPlaybackSpeed deletes only the given handle`() = runTest {
        underTest.insertAndPrune(entity(handle = 1L, speed = 1.5f))
        underTest.insertAndPrune(entity(handle = 2L, speed = 1.5f))

        underTest.removeMediaPlaybackSpeed(1L)

        assertThat(underTest.getMediaPlaybackSpeed(1L)).isNull()
        assertThat(underTest.getMediaPlaybackSpeed(2L)).isNotNull()
    }

    @Test
    fun `test that clearAllMediaPlaybackSpeeds deletes every media type`() = runTest {
        underTest.insertAndPrune(entity(handle = 1L, mediaType = MediaType.Audio))
        underTest.insertAndPrune(entity(handle = 2L, mediaType = MediaType.Video))

        underTest.clearAllMediaPlaybackSpeeds()

        assertThat(underTest.getMediaPlaybackSpeed(1L)).isNull()
        assertThat(underTest.getMediaPlaybackSpeed(2L)).isNull()
    }

    @Test
    fun `test that insertAndPrune drops the least recently written speed when the limit is reached`() =
        runTest {
            underTest.insertAndPrune(entity(handle = 1L, updatedAt = 10L), maxItems = 2)
            underTest.insertAndPrune(entity(handle = 2L, updatedAt = 20L), maxItems = 2)
            underTest.insertAndPrune(entity(handle = 3L, updatedAt = 30L), maxItems = 2)

            assertThat(underTest.getMediaPlaybackSpeed(1L)).isNull()
            assertThat(underTest.getMediaPlaybackSpeed(2L)).isNotNull()
            assertThat(underTest.getMediaPlaybackSpeed(3L)).isNotNull()
        }

    @Test
    fun `test that insertAndPrune keeps a speed rewritten with a newer timestamp`() = runTest {
        underTest.insertAndPrune(entity(handle = 1L, updatedAt = 10L), maxItems = 2)
        underTest.insertAndPrune(entity(handle = 2L, updatedAt = 20L), maxItems = 2)
        underTest.insertAndPrune(entity(handle = 1L, updatedAt = 30L), maxItems = 2)
        underTest.insertAndPrune(entity(handle = 3L, updatedAt = 40L), maxItems = 2)

        assertThat(underTest.getMediaPlaybackSpeed(1L)).isNotNull()
        assertThat(underTest.getMediaPlaybackSpeed(2L)).isNull()
        assertThat(underTest.getMediaPlaybackSpeed(3L)).isNotNull()
    }

    @Test
    fun `test that insertAndPrune counts each media type against its own limit`() = runTest {
        underTest.insertAndPrune(
            entity(handle = 1L, mediaType = MediaType.Audio, updatedAt = 10L),
            maxItems = 1,
        )
        underTest.insertAndPrune(
            entity(handle = 2L, mediaType = MediaType.Video, updatedAt = 20L),
            maxItems = 1,
        )

        assertThat(underTest.getMediaPlaybackSpeed(1L)).isNotNull()
        assertThat(underTest.getMediaPlaybackSpeed(2L)).isNotNull()
    }

    @Test
    fun `test that insertAndPrune keeps a speed when another media type has newer speeds`() =
        runTest {
            underTest.insertAndPrune(
                entity(handle = 2L, mediaType = MediaType.Video, updatedAt = 100L),
                maxItems = 1,
            )

            underTest.insertAndPrune(
                entity(handle = 1L, mediaType = MediaType.Audio, updatedAt = 50L),
                maxItems = 1,
            )

            assertThat(underTest.getMediaPlaybackSpeed(1L)).isNotNull()
            assertThat(underTest.getMediaPlaybackSpeed(2L)).isNotNull()
        }

    @Test
    fun `test that insertAndPrune does not prune when it replaces an existing speed`() = runTest {
        underTest.insertAndPrune(entity(handle = 1L, updatedAt = 10L), maxItems = 2)
        underTest.insertAndPrune(entity(handle = 2L, updatedAt = 20L), maxItems = 2)
        underTest.insertOrUpdateMediaPlaybackSpeed(entity(handle = 3L, updatedAt = 30L))

        underTest.insertAndPrune(entity(handle = 1L, updatedAt = 40L), maxItems = 2)

        assertThat(underTest.getMediaPlaybackSpeed(1L)).isNotNull()
        assertThat(underTest.getMediaPlaybackSpeed(2L)).isNotNull()
        assertThat(underTest.getMediaPlaybackSpeed(3L)).isNotNull()
    }

    private fun entity(
        handle: Long,
        speed: Float = 1.5f,
        mediaType: MediaType = MediaType.Audio,
        updatedAt: Long = 0L,
    ) = MediaPlaybackSpeedEntity(
        mediaHandle = handle,
        speed = speed,
        mediaType = mediaType,
        updatedAt = updatedAt,
    )
}
