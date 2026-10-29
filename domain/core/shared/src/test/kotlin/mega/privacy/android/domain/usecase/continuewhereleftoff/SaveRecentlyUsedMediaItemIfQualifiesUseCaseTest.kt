package mega.privacy.android.domain.usecase.continuewhereleftoff

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_NEAR_COMPLETION_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SaveRecentlyUsedMediaItemIfQualifiesUseCaseTest {

    private lateinit var underTest: SaveRecentlyUsedMediaItemIfQualifiesUseCase

    private val saveRecentlyUsedItemUseCase = mock<SaveRecentlyUsedItemUseCase>()
    private val removeRecentlyUsedItemUseCase = mock<RemoveRecentlyUsedItemUseCase>()

    private val testHandle = 123L
    private val testFileName = "track.mp3"
    private val testDuration = 180_000L

    @BeforeAll
    fun setUp() {
        underTest = SaveRecentlyUsedMediaItemIfQualifiesUseCase(
            saveRecentlyUsedItemUseCase = saveRecentlyUsedItemUseCase,
            removeRecentlyUsedItemUseCase = removeRecentlyUsedItemUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(saveRecentlyUsedItemUseCase, removeRecentlyUsedItemUseCase)
    }

    @ParameterizedTest(name = "stopped at {0} ms of {1} ms: saved = {2}")
    @MethodSource("membershipBoundaries")
    fun `test that invoke saves the item only when it is played past the minimum and short of the end`(
        positionMs: Long,
        durationMs: Long,
        expectSaved: Boolean,
    ) = runTest {
        val result = underTest(
            nodeHandle = testHandle,
            type = RecentlyUsedType.Audio,
            fileName = testFileName,
            durationMs = durationMs,
            positionMs = positionMs,
        )

        assertThat(result).isEqualTo(expectSaved)
        if (expectSaved) {
            verify(saveRecentlyUsedItemUseCase)(testHandle, RecentlyUsedType.Audio, testFileName)
            verifyNoInteractions(removeRecentlyUsedItemUseCase)
        } else {
            verify(removeRecentlyUsedItemUseCase)(testHandle)
            verifyNoInteractions(saveRecentlyUsedItemUseCase)
        }
    }

    private fun membershipBoundaries(): Stream<Arguments> = Stream.of(
        Arguments.of(CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS + 1, testDuration, true),
        Arguments.of(CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS, testDuration, false),
        Arguments.of(testDuration - CWLO_NEAR_COMPLETION_THRESHOLD_MS, testDuration, true),
        Arguments.of(testDuration - CWLO_NEAR_COMPLETION_THRESHOLD_MS + 1, testDuration, false),
    )

    @ParameterizedTest(name = "duration {0} ms")
    // 0 is an unprepared player; Long.MIN_VALUE + 1 is what Media3 reports as C.TIME_UNSET.
    @ValueSource(longs = [0L, Long.MIN_VALUE + 1])
    fun `test that invoke touches nothing and returns false when the duration is not known`(
        durationMs: Long,
    ) = runTest {
        val result = underTest(
            nodeHandle = testHandle,
            type = RecentlyUsedType.Audio,
            fileName = testFileName,
            durationMs = durationMs,
            positionMs = 30_000L,
        )

        assertThat(result).isFalse()
        verifyNoInteractions(saveRecentlyUsedItemUseCase, removeRecentlyUsedItemUseCase)
    }
}
