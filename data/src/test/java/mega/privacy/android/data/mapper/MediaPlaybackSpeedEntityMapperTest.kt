package mega.privacy.android.data.mapper

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.database.entity.MediaPlaybackSpeedEntity
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MediaPlaybackSpeedEntityMapperTest {
    private lateinit var underTest: MediaPlaybackSpeedEntityMapper

    private val expectedHandle = 123456L
    private val expectedSpeed = 1.5f
    private val expectedMediaType = MediaType.Audio
    private val expectedUpdatedAt = 1735689600000L

    private val expectedMediaPlaybackSpeed = MediaPlaybackSpeed(
        mediaHandle = expectedHandle,
        speed = expectedSpeed,
        mediaType = expectedMediaType,
    )

    @BeforeAll
    fun setUp() {
        underTest = MediaPlaybackSpeedEntityMapper()
    }

    @Test
    fun `test that MediaPlaybackSpeedEntity can be mapped correctly`() = runTest {
        val item: MediaPlaybackSpeedEntity = underTest(expectedMediaPlaybackSpeed, expectedUpdatedAt)

        assertAll(
            "Grouped Assertions of ${MediaPlaybackSpeedEntity::class.simpleName}",
            { assertThat(item.mediaHandle).isEqualTo(expectedHandle) },
            { assertThat(item.speed).isEqualTo(expectedSpeed) },
            { assertThat(item.mediaType).isEqualTo(expectedMediaType) },
            { assertThat(item.updatedAt).isEqualTo(expectedUpdatedAt) },
        )
    }

    @Test
    fun `test that the mapped updatedAt is the value passed by the caller`() = runTest {
        val first = underTest(expectedMediaPlaybackSpeed, 1L)
        val second = underTest(expectedMediaPlaybackSpeed, 2L)

        assertAll(
            { assertThat(first.updatedAt).isEqualTo(1L) },
            { assertThat(second.updatedAt).isEqualTo(2L) },
        )
    }
}
