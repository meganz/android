package mega.privacy.android.feature.sync.domain.entity.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Companion.Initial
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Completions
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Counter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode.Interruption
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncProgressEpisodeTest {

    @Test
    fun `test that toProgress reports the episode totals`() {
        val episode = SyncProgressEpisode(
            episodeId = 0,
            counters = mapOf(1L to Counter(discovered = 10, pending = 4, awaitingScanEnd = false)),
            retiredProcessed = 0,
            interruptions = mapOf(2L to Interruption(pendingItems = 5, sinceMillis = 1_000)),
            fraction = 0.4f,
            idleSinceMillis = null,
        )

        val progress = episode.toProgress()

        assertThat(progress.episodeId).isEqualTo(0L)
        assertThat(progress.processedItems).isEqualTo(6)
        assertThat(progress.pendingItems).isEqualTo(4)
        assertThat(progress.interruptedItems).isEqualTo(5)
        assertThat(progress.fraction).isNotNull()
        assertThat(progress.fraction).isEqualTo(episode.fraction)
    }

    @Test
    fun `test that Initial has no counters and an indeterminate fraction`() {
        assertThat(Initial).isEqualTo(
            SyncProgressEpisode(
                episodeId = 0,
                counters = emptyMap(),
                retiredProcessed = 0,
                interruptions = emptyMap(),
                fraction = null,
                idleSinceMillis = null,
            )
        )
    }

    @Test
    fun `test that None has no items and an indeterminate fraction`() {
        assertThat(SyncEpisodeProgress.None).isEqualTo(
            SyncEpisodeProgress(
                episodeId = 0,
                processedItems = 0,
                pendingItems = 0,
                interruptedItems = 0,
                fraction = null,
            )
        )
    }

    @Test
    fun `test that totalItems is processed plus pending items`() {
        val progress = SyncEpisodeProgress(
            episodeId = 0,
            processedItems = 3,
            pendingItems = 4,
            interruptedItems = 9,
            fraction = null,
        )

        assertThat(progress.totalItems).isEqualTo(7)
    }

    @Test
    fun `test that toProgress reports the larger of the stats processed and the completions processed`() {
        val counters = mapOf(1L to Counter(discovered = 10, pending = 4, awaitingScanEnd = false))
        val ahead = episodeWith(
            counters = counters,
            completions = reading(counted = 9, processed = 9, processedAtSample = 6, remainingAtSample = 4),
        )
        val behind = episodeWith(
            counters = counters,
            completions = reading(counted = 2, processed = 2, processedAtSample = 6, remainingAtSample = 4),
        )

        assertThat(ahead.toProgress().processedItems).isEqualTo(9)
        assertThat(behind.toProgress().processedItems).isEqualTo(6)
    }

    @Test
    fun `test that toProgress reports finishingItems when store completions lead the stats`() {
        val progress = episodeWith(
            counters = mapOf(1L to Counter(discovered = 20, pending = 8, awaitingScanEnd = false)),
            completions = reading(counted = 16, processed = 16, processedAtSample = 12, remainingAtSample = 8),
        ).toProgress()

        assertThat(progress.finishingItems).isEqualTo(4)
    }

    @Test
    fun `test that toProgress reports zero finishingItems when there is no reading`() {
        val progress = episodeWith(
            counters = mapOf(1L to Counter(discovered = 20, pending = 8, awaitingScanEnd = false)),
            completions = reading(
                counted = 16,
                processed = 16,
                processedAtSample = 12,
                remainingAtSample = 8,
            ).copy(hasReading = false),
        ).toProgress()

        assertThat(progress.finishingItems).isEqualTo(0)
    }

    @Test
    fun `test that toProgress reports the pending items as the remaining items when no store reading was applied`() {
        val progress = episodeWith(
            counters = mapOf(1L to Counter(discovered = 10, pending = 4, awaitingScanEnd = false)),
            completions = Completions.None,
        ).toProgress()

        assertThat(progress.remainingItems).isEqualTo(4)
        assertThat(progress.pendingItems).isEqualTo(4)
        assertThat(progress.processedItems).isEqualTo(6)
    }

    @Test
    fun `test that toProgress lowers the remaining items by the growth of processed since the sample`() {
        val progress = episodeWith(
            counters = mapOf(1L to Counter(discovered = 1_000, pending = 1_000, awaitingScanEnd = false)),
            completions = reading(
                counted = 300,
                processed = 300,
                processedAtSample = 0,
                remainingAtSample = 1_000,
            ),
        ).toProgress()

        assertThat(progress.remainingItems).isEqualTo(700)
        assertThat(progress.pendingItems).isEqualTo(1_000)
        assertThat(progress.processedItems).isEqualTo(300)
    }

    @Test
    fun `test that toProgress keeps the remaining items at the pending rows`() {
        val progress = episodeWith(
            counters = mapOf(1L to Counter(discovered = 1_000, pending = 1_000, awaitingScanEnd = false)),
            completions = reading(
                counted = 990,
                processed = 990,
                processedAtSample = 0,
                remainingAtSample = 1_000,
                pendingRows = 50,
            ),
        ).toProgress()

        assertThat(progress.remainingItems).isEqualTo(50)
    }

    @Test
    fun `test that toProgress reports no remaining items while no sync is live`() {
        val progress = episodeWith(
            counters = emptyMap(),
            retiredProcessed = 12,
            completions = reading(
                counted = 12,
                processed = 12,
                processedAtSample = 12,
                remainingAtSample = 500,
                pendingRows = 20,
            ),
        ).toProgress()

        assertThat(progress.remainingItems).isEqualTo(0)
        assertThat(progress.processedItems).isEqualTo(12)
    }

    @Test
    fun `test that toProgress ignores the pending rows when the stats report nothing pending`() {
        val progress = episodeWith(
            counters = mapOf(1L to Counter(discovered = 10, pending = 0, awaitingScanEnd = false)),
            completions = reading(
                counted = 10,
                processed = 10,
                processedAtSample = 10,
                remainingAtSample = 0,
                pendingRows = 7,
            ),
        ).toProgress()

        assertThat(progress.remainingItems).isEqualTo(0)
    }

    @Test
    fun `test that totalItems is processed plus remaining items when the remaining items differ from the pending items`() {
        val progress = SyncEpisodeProgress(
            episodeId = 0,
            processedItems = 3,
            pendingItems = 4,
            interruptedItems = 9,
            fraction = null,
            remainingItems = 1,
        )

        assertThat(progress.totalItems).isEqualTo(4)
    }

    @Test
    fun `test that remainingItems defaults to pendingItems`() {
        val progress = SyncEpisodeProgress(
            episodeId = 0,
            processedItems = 3,
            pendingItems = 4,
            interruptedItems = 9,
            fraction = null,
        )

        assertThat(progress.remainingItems).isEqualTo(4)
    }

    private fun episodeWith(
        counters: Map<Long, Counter>,
        retiredProcessed: Int = 0,
        completions: Completions,
    ) = SyncProgressEpisode(
        episodeId = 0,
        counters = counters,
        retiredProcessed = retiredProcessed,
        interruptions = emptyMap(),
        fraction = null,
        idleSinceMillis = null,
        completions = completions,
    )

    private fun reading(
        counted: Int,
        processed: Int,
        processedAtSample: Int,
        remainingAtSample: Int,
        pendingRows: Int = 0,
    ) = Completions(
        counted = counted,
        processed = processed,
        processedAtSample = processedAtSample,
        remainingAtSample = remainingAtSample,
        pendingRows = pendingRows,
        hasReading = true,
    )
}
