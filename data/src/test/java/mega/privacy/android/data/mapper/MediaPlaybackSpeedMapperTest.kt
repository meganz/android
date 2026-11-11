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
class MediaPlaybackSpeedMapperTest {
    private lateinit var underTest: MediaPlaybackSpeedMapper

    private val expectedHandle = 123456L
    private val expectedSpeed = 0.75f
    private val expectedMediaType = MediaType.Video

    @BeforeAll
    fun setUp() {
        underTest = MediaPlaybackSpeedMapper()
    }

    @Test
    fun `test that MediaPlaybackSpeed can be mapped correctly`() = runTest {
        val item: MediaPlaybackSpeed = underTest(
            MediaPlaybackSpeedEntity(
                mediaHandle = expectedHandle,
                speed = expectedSpeed,
                mediaType = expectedMediaType,
                updatedAt = 1735689600000L,
            )
        )

        assertAll(
            "Grouped Assertions of ${MediaPlaybackSpeed::class.simpleName}",
            { assertThat(item.mediaHandle).isEqualTo(expectedHandle) },
            { assertThat(item.speed).isEqualTo(expectedSpeed) },
            { assertThat(item.mediaType).isEqualTo(expectedMediaType) },
        )
    }
}
