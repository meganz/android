package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Completions
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Counter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Interruption
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreProgress
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ApplySyncTransferCompletionsUseCaseTest {

    private lateinit var underTest: ApplySyncTransferCompletionsUseCase

    @BeforeAll
    fun setUp() {
        underTest = ApplySyncTransferCompletionsUseCase()
    }

    @Test
    fun `test that invoke adds no completion when the previous completions are unknown`() {
        val result = read(episode(), completions = 250, previous = null)

        assertThat(result.completions.counted).isEqualTo(0)
        assertThat(result.completions.hasReading).isTrue()
        assertThat(result.toProgress().processedItems).isEqualTo(0)
        assertThat(result.toProgress().remainingItems).isEqualTo(1_000)
    }

    @Test
    fun `test that invoke anchors an episode that has no completions yet at its counters`() {
        val result = read(
            episode(counters = mapOf(1L to Counter(1_000, 700, false))),
            completions = 0,
            previous = 0,
        )

        assertThat(result.completions).isEqualTo(
            Completions(
                counted = 0,
                processed = 300,
                processedAtSample = 300,
                remainingAtSample = 700,
                pendingRows = 0,
                hasReading = true,
            )
        )
    }

    @Test
    fun `test that invoke adds new completions to processed between samples`() {
        val result = read(read(episode(), completions = 0, previous = null), completions = 40, previous = 0)

        assertThat(result.completions.counted).isEqualTo(40)
        assertThat(result.completions.processed).isEqualTo(40)
        assertThat(result.toProgress().processedItems).isEqualTo(40)
    }

    @Test
    fun `test that invoke lowers the remaining items by the growth of processed since the sample`() {
        val progress = read(read(episode(), completions = 0, previous = null), completions = 40, previous = 0)
            .toProgress()

        assertThat(progress.remainingItems).isEqualTo(960)
        assertThat(progress.pendingItems).isEqualTo(1_000)
    }

    @Test
    fun `test that invoke never lowers the remaining items below the pending rows`() {
        val progress = read(
            read(episode(), completions = 0, previous = null),
            completions = 990,
            previous = 0,
            pendingRows = 30,
        ).toProgress()

        assertThat(progress.remainingItems).isEqualTo(30)
    }

    @Test
    fun `test that invoke counts from zero when the store counter goes backwards`() {
        val first = read(episode(), completions = 0, previous = null)
        val second = read(first, completions = 250, previous = 0)
        val reset = read(second, completions = 30, previous = 250)

        assertThat(reset.completions.counted).isEqualTo(280)
        assertThat(reset.toProgress().processedItems).isEqualTo(280)
    }

    @Test
    fun `test that invoke keeps the fraction held when a sync awaits its scan end`() {
        val result = read(
            episode(counters = mapOf(1L to Counter(1_000, 1_000, true)), fraction = null),
            completions = 500,
            previous = 0,
        )

        assertThat(result.fraction).isNull()
        assertThat(result.toProgress().processedItems).isEqualTo(500)
        assertThat(result.toProgress().remainingItems).isEqualTo(500)
        assertThat(result.counters.getValue(1L).awaitingScanEnd).isTrue()
    }

    @Test
    fun `test that invoke keeps the fraction held when no sync is live`() {
        val result = read(
            episode(
                counters = emptyMap(),
                retiredProcessed = 40,
                interruptions = mapOf(2L to Interruption(60, 1_000)),
                fraction = 0.4f,
            ),
            completions = 100,
            previous = 0,
        )

        assertFraction(result.fraction, 0.4f)
        assertThat(result.completions.counted).isEqualTo(100)
        assertThat(result.toProgress().processedItems).isEqualTo(100)
        assertThat(result.toProgress().remainingItems).isEqualTo(0)
    }

    @Test
    fun `test that invoke never lowers the fraction`() {
        val result = read(episode(fraction = 0.5f), completions = 100, previous = 0)

        assertFraction(result.fraction, 0.5f)
    }

    @Test
    fun `test that invoke reaches a full fraction when every remaining file completed`() {
        val result = read(
            episode(counters = mapOf(1L to Counter(10, 10, false)), fraction = 0f),
            completions = 10,
            previous = 0,
        )

        assertFraction(result.fraction, 1f)
        assertThat(result.toProgress().remainingItems).isEqualTo(0)
    }

    @Test
    fun `test that invoke does not start a new episode or change the idle start`() {
        val result = read(episode(episodeId = 3, idleSinceMillis = 7_000), completions = 100, previous = 0)

        assertThat(result.episodeId).isEqualTo(3L)
        assertThat(result.idleSinceMillis).isEqualTo(7_000L)
    }

    @Test
    fun `test that invoke does not set or clear the full start`() {
        val counters = mapOf(1L to Counter(10, 10, false))
        val notFull = read(episode(counters = counters, fullSinceMillis = null), completions = 10, previous = 0)
        val full = read(episode(counters = counters, fullSinceMillis = 4_000), completions = 10, previous = 0)

        assertFraction(notFull.fraction, 1f)
        assertThat(notFull.fullSinceMillis).isNull()
        assertThat(full.fullSinceMillis).isEqualTo(4_000L)
    }

    @Test
    fun `test that invoke keeps the counters and interruptions of the episode`() {
        val counters = mapOf(
            1L to Counter(1_000, 600, false),
            2L to Counter(50, 50, true),
        )
        val interruptions = mapOf(3L to Interruption(5, 2_000))
        val result = read(
            episode(counters = counters, retiredProcessed = 20, interruptions = interruptions),
            completions = 100,
            previous = 0,
        )

        assertThat(result.counters).isEqualTo(counters)
        assertThat(result.retiredProcessed).isEqualTo(20)
        assertThat(result.interruptions).isEqualTo(interruptions)
    }

    @Test
    fun `test that invoke keeps the counted completions when only the pending rows changed`() {
        val first = read(episode(), completions = 40, previous = 0)
        val result = read(first, completions = 40, previous = 40, pendingRows = 12)

        assertThat(result.completions.counted).isEqualTo(40)
        assertThat(result.completions.pendingRows).isEqualTo(12)
        assertThat(result.toProgress().remainingItems).isEqualTo(960)
    }

    @Test
    fun `test that invoke keeps the anchor of a later sample when a reading already exists`() {
        val anchored = episode(
            counters = mapOf(1L to Counter(1_000, 900, false)),
            completions = Completions(
                counted = 250,
                processed = 250,
                processedAtSample = 250,
                remainingAtSample = 900,
                pendingRows = 0,
                hasReading = true,
            ),
        )
        val result = read(anchored, completions = 300, previous = 250)

        assertThat(result.completions.processedAtSample).isEqualTo(250)
        assertThat(result.completions.remainingAtSample).isEqualTo(900)
        assertThat(result.toProgress().remainingItems).isEqualTo(850)
    }

    private fun episode(
        counters: Map<Long, Counter> = mapOf(1L to Counter(1_000, 1_000, false)),
        retiredProcessed: Int = 0,
        interruptions: Map<Long, Interruption> = emptyMap(),
        fraction: Float? = 0f,
        idleSinceMillis: Long? = null,
        episodeId: Long = 0,
        fullSinceMillis: Long? = null,
        completions: Completions = Completions.None,
    ) = SyncProgressEpisode(
        episodeId = episodeId,
        counters = counters,
        retiredProcessed = retiredProcessed,
        interruptions = interruptions,
        fraction = fraction,
        idleSinceMillis = idleSinceMillis,
        fullSinceMillis = fullSinceMillis,
        completions = completions,
    )

    private fun read(
        episode: SyncProgressEpisode,
        completions: Long,
        previous: Long?,
        pendingRows: Int = 0,
    ) = underTest(episode, SyncTransferStoreProgress(completions, pendingRows), previous)

    private fun assertFraction(actual: Float?, expected: Float) {
        assertThat(actual).isNotNull()
        assertThat(actual!!).isWithin(1e-6f).of(expected)
    }
}
