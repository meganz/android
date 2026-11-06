package mega.privacy.android.feature.sync.domain.entity.progress

/**
 * The state of the current run that the progress figure is folded from.
 * The fraction never decreases within an episode; only a new [episodeId] resets it.
 * [fullSinceMillis] is when the fraction first became full at a stats sample with no pending
 * file; null until then. [completions] keeps what the transfer store reported, so files that
 * finish while the stats are frozen still count.
 */
internal data class SyncProgressEpisode(
    val episodeId: Long,
    val counters: Map<Long, Counter>,
    val retiredProcessed: Int,
    val interruptions: Map<Long, Interruption>,
    val fraction: Float?,
    val idleSinceMillis: Long?,
    val fullSinceMillis: Long? = null,
    val completions: Completions = Completions.None,
) {
    /**
     * Files a live sync has discovered and still has pending in this run.
     */
    data class Counter(val discovered: Int, val pending: Int, val awaitingScanEnd: Boolean)

    /**
     * Files a sync left pending when it was suspended during this run.
     */
    data class Interruption(val pendingItems: Int, val sinceMillis: Long)

    /**
     * What the store reported for the episode, kept between stats samples.
     * [counted] is the completions since the episode started and [processed] the larger of that and
     * the stats' count; it never decreases. [processedAtSample] and [remainingAtSample] are the two
     * values when the stats' pending count last changed, and [pendingRows] the store's active rows
     * at the last reading. [hasReading] is false until a reading is applied: the episode then
     * follows the stats alone.
     */
    data class Completions(
        val counted: Int,
        val processed: Int,
        val processedAtSample: Int,
        val remainingAtSample: Int,
        val pendingRows: Int,
        val hasReading: Boolean,
    ) {
        companion object {
            val None = Completions(0, 0, 0, 0, 0, false)
        }
    }

    val statsProcessedItems: Int
        get() = retiredProcessed + counters.values.sumOf { it.discovered - it.pending }

    val pendingItems: Int
        get() = counters.values.sumOf { it.pending }

    val processedItems: Int
        get() = if (completions.hasReading) {
            maxOf(statsProcessedItems, completions.processed)
        } else {
            statsProcessedItems
        }

    // Rows count only while the stats report pending files: a stale row would otherwise keep a
    // finished run below full.
    val remainingItems: Int
        get() {
            if (!completions.hasReading) return pendingItems
            if (pendingItems == 0) return 0
            val sinceSample = processedItems - completions.processedAtSample
            return maxOf(completions.remainingAtSample - sinceSample, completions.pendingRows, 0)
        }

    /**
     * Returns the episode with its fraction moved to the share of files done. Interrupted files stay
     * in the denominator so a pause keeps its percentage instead of reading as done, and with
     * nothing live there is nothing to measure, so the fraction is held. It never falls.
     */
    fun withFraction(): SyncProgressEpisode {
        if (counters.isEmpty() || counters.values.any { it.awaitingScanEnd }) return this
        val interrupted = interruptions.values.sumOf { it.pendingItems }
        val denominator = processedItems + remainingItems + interrupted
        if (denominator == 0) return this
        return copy(fraction = maxOf(fraction ?: 0f, processedItems.toFloat() / denominator))
    }

    /**
     * Returns the progress figure the widget and the screen read.
     */
    fun toProgress(): SyncEpisodeProgress = SyncEpisodeProgress(
        episodeId = episodeId,
        processedItems = processedItems,
        pendingItems = pendingItems,
        interruptedItems = interruptions.values.sumOf { it.pendingItems },
        fraction = fraction,
        remainingItems = remainingItems,
        finishingItems = (processedItems - statsProcessedItems).coerceAtLeast(0),
    )

    companion object {
        val Initial = SyncProgressEpisode(
            episodeId = 0,
            counters = emptyMap(),
            retiredProcessed = 0,
            interruptions = emptyMap(),
            fraction = null,
            idleSinceMillis = null,
        )
    }
}
