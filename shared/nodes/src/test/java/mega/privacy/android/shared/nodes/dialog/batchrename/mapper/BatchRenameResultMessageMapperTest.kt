package mega.privacy.android.shared.nodes.dialog.batchrename.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameResult
import org.junit.jupiter.api.Test

class BatchRenameResultMessageMapperTest {

    private val underTest = BatchRenameResultMessageMapper(
        successMessage = { renamedCount -> "$renamedCount renamed" },
        partialFailureMessage = { renamedCount, failedCount ->
            "$renamedCount renamed, $failedCount failed"
        },
    )

    @Test
    fun `test that invoke returns the success message when no rename failed`() {
        val actual = underTest(BatchRenameResult(renamedCount = 3, failedCount = 0, unchangedCount = 1))

        assertThat(actual).isEqualTo("3 renamed")
    }

    @Test
    fun `test that invoke returns the partial failure message when a rename failed`() {
        val actual = underTest(BatchRenameResult(renamedCount = 2, failedCount = 1, unchangedCount = 0))

        assertThat(actual).isEqualTo("2 renamed, 1 failed")
    }
}
