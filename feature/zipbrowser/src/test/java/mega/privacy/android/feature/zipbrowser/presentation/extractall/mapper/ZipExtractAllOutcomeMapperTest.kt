package mega.privacy.android.feature.zipbrowser.presentation.extractall.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllFailureReason
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipExtractAllOutcomeMapperTest {

    private val underTest = ZipExtractAllOutcomeMapper()

    @Test
    fun `test that invoke counts files and names the failed ones without their folders`() {
        val outcome = underTest(
            ZipBatchExtractionState.Finished(
                extractedPaths = List(26) { "file$it" },
                failures = mapOf(
                    "Videos/clip_01.mov" to ZipArchiveException.EntryExtractionFailed("a"),
                    "Videos/clip_02.mov" to ZipArchiveException.EntryExtractionFailed("b"),
                ),
                filesTotal = 28,
            )
        ) as ZipExtractAllOutcome.Finished

        assertThat(outcome.totalCount).isEqualTo(28)
        assertThat(outcome.succeededCount).isEqualTo(26)
        assertThat(outcome.failedCount).isEqualTo(2)
        assertThat(outcome.failedNames).containsExactly("clip_01.mov", "clip_02.mov").inOrder()
        assertThat(outcome.failureReason).isEqualTo(ZipExtractAllFailureReason.Damaged)
    }

    @ParameterizedTest(name = "{0} is reported as {1}")
    @MethodSource("failureReasons")
    fun `test that invoke words a failure by its kind`(
        cause: ZipArchiveException,
        expected: ZipExtractAllFailureReason,
    ) {
        val outcome = underTest(
            ZipBatchExtractionState.Finished(emptyList(), mapOf("a.txt" to cause))
        ) as ZipExtractAllOutcome.Finished

        assertThat(outcome.failureReason).isEqualTo(expected)
    }

    private fun failureReasons(): Stream<Arguments> = Stream.of(
        Arguments.of(ZipArchiveException.PasswordRequired, ZipExtractAllFailureReason.PasswordProtected),
        Arguments.of(ZipArchiveException.WrongPassword, ZipExtractAllFailureReason.PasswordProtected),
        Arguments.of(ZipArchiveException.UnsafeEntryPath("../a"), ZipExtractAllFailureReason.Unsafe),
        Arguments.of(ZipArchiveException.EntryCopyFailed("a"), ZipExtractAllFailureReason.NotSaved),
        Arguments.of(ZipArchiveException.EntryExtractionFailed("a"), ZipExtractAllFailureReason.Damaged),
        Arguments.of(ZipArchiveException.Corrupted(), ZipExtractAllFailureReason.Damaged),
    )

    @Test
    fun `test that invoke reports mixed reasons when the failures differ`() {
        val outcome = underTest(
            ZipBatchExtractionState.Finished(
                extractedPaths = emptyList(),
                failures = mapOf(
                    "a" to ZipArchiveException.PasswordRequired,
                    "b" to ZipArchiveException.EntryExtractionFailed("b"),
                ),
            )
        ) as ZipExtractAllOutcome.Finished

        assertThat(outcome.failureReason).isEqualTo(ZipExtractAllFailureReason.Mixed)
    }

    @Test
    fun `test that invoke has no reason when nothing failed`() {
        val outcome = underTest(
            ZipBatchExtractionState.Finished(listOf("a"), emptyMap())
        ) as ZipExtractAllOutcome.Finished

        assertThat(outcome.hasFailures).isFalse()
        assertThat(outcome.failureReason).isNull()
    }

    @ParameterizedTest(name = "{0} stops with {1}")
    @MethodSource("stopReasons")
    fun `test that invoke words a batch that could not finish`(
        cause: ZipArchiveException,
        expected: ZipExtractAllStopReason,
    ) {
        assertThat(underTest(ZipBatchExtractionState.Failed(cause)))
            .isEqualTo(ZipExtractAllOutcome.Stopped(expected))
    }

    private fun stopReasons(): Stream<Arguments> = Stream.of(
        Arguments.of(ZipArchiveException.RemoteReadFailed(), ZipExtractAllStopReason.NoConnection),
        Arguments.of(
            ZipArchiveException.InsufficientStorage(10L, 1L),
            ZipExtractAllStopReason.NotEnoughSpace,
        ),
        Arguments.of(ZipArchiveException.Corrupted(), ZipExtractAllStopReason.Unreadable),
    )

    @Test
    fun `test that invoke treats a batch without an ending as unreadable`() {
        assertThat(underTest(null))
            .isEqualTo(ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.Unreadable))
    }
}
