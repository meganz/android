package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toPersistentMap
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncCardSpeedsUseCaseTest {

    private lateinit var underTest: GetSyncCardSpeedsUseCase

    private val unknownAppSpeeds = SyncTransferSpeeds(uploadSpeed = null, downloadSpeed = null)

    @BeforeAll
    fun setUp() {
        underTest = GetSyncCardSpeedsUseCase()
    }

    @Test
    fun `test that invoke sums the active rows of each sync per direction`() {
        val state = store(
            row(1, syncId = 1, SyncTransferDirection.Upload, 300),
            row(2, syncId = 1, SyncTransferDirection.Upload, 200),
            row(3, syncId = 1, SyncTransferDirection.Download, 100),
            row(4, syncId = 2, SyncTransferDirection.Upload, 900),
            row(5, syncId = null, SyncTransferDirection.Download, 700),
        )

        val actual = underTest(state, unknownAppSpeeds)

        assertThat(actual).containsExactly(
            1L, SyncTransferSpeeds(uploadSpeed = 500, downloadSpeed = 100),
            2L, SyncTransferSpeeds(uploadSpeed = 900, downloadSpeed = null),
        )
    }

    @Test
    fun `test that invoke leaves a direction null when the sync has no active row in it`() {
        val actual = underTest(
            store(row(1, syncId = 1, SyncTransferDirection.Upload, 300)),
            unknownAppSpeeds,
        )

        assertThat(actual[1L]?.uploadSpeed).isEqualTo(300)
        assertThat(actual[1L]?.downloadSpeed).isNull()
    }

    @Test
    fun `test that invoke returns no entry for a sync without an active row`() {
        val actual = underTest(
            store(
                row(1, syncId = 1, SyncTransferDirection.Upload, 300),
                row(2, syncId = null, SyncTransferDirection.Upload, 300),
            ),
            unknownAppSpeeds,
        )

        assertThat(actual.containsKey(2L)).isFalse()
        assertThat(underTest(store(), unknownAppSpeeds)).isEmpty()
    }

    @Test
    fun `test that invoke ignores rows that are not active`() {
        val state = store(
            row(1, syncId = 1, SyncTransferDirection.Upload, 900, TransferState.STATE_QUEUED),
            row(2, syncId = 1, SyncTransferDirection.Upload, 700, TransferState.STATE_PAUSED),
            row(3, syncId = 1, SyncTransferDirection.Download, 800, TransferState.STATE_RETRYING),
            row(4, syncId = 1, SyncTransferDirection.Download, 600, TransferState.STATE_COMPLETING),
            row(5, syncId = 1, SyncTransferDirection.Upload, 50),
        )

        assertThat(underTest(state, unknownAppSpeeds)[1L])
            .isEqualTo(SyncTransferSpeeds(uploadSpeed = 50, downloadSpeed = null))
    }

    @Test
    fun `test that invoke ignores rows that no sync owns`() {
        val state = store(
            row(1, syncId = null, SyncTransferDirection.Upload, 400),
            row(2, syncId = 1, SyncTransferDirection.Upload, 100),
        )

        val actual = underTest(state, unknownAppSpeeds)

        assertThat(actual.keys).isEqualTo(setOf(1L))
        assertThat(actual[1L]?.uploadSpeed).isEqualTo(100)
    }

    @Test
    fun `test that invoke caps a direction at the app wide speed`() {
        val state = store(
            row(1, syncId = 1, SyncTransferDirection.Upload, 800),
            row(2, syncId = 1, SyncTransferDirection.Download, 800),
        )

        assertThat(underTest(state, SyncTransferSpeeds(600, 900))[1L])
            .isEqualTo(SyncTransferSpeeds(uploadSpeed = 600, downloadSpeed = 800))
    }

    @Test
    fun `test that invoke keeps the row sum when the app wide speed is not known`() {
        val state = store(row(1, syncId = 1, SyncTransferDirection.Upload, 300))

        assertThat(underTest(state, unknownAppSpeeds)[1L]?.uploadSpeed).isEqualTo(300)
    }

    @Test
    fun `test that invoke keeps a zero speed for an active row that reports none`() {
        val state = store(row(1, syncId = 1, SyncTransferDirection.Upload, 0))

        assertThat(underTest(state, unknownAppSpeeds)[1L]?.uploadSpeed).isEqualTo(0)
    }

    private fun row(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection,
        speed: Long,
        state: TransferState = TransferState.STATE_ACTIVE,
    ) = SyncTransferRow(
        entry = SyncTransferEntry(
            tag = tag,
            direction = direction,
            state = state,
            fileName = "file$tag.jpg",
            totalBytes = 100,
            transferredBytes = 10,
            speed = speed,
            meanSpeed = 0,
            priority = tag.toLong(),
            notificationNumber = tag.toLong(),
            lastError = null,
            isForeignOverQuota = false,
            path = null,
            syncId = syncId,
        ),
        mediaType = SyncMediaType.Image,
        optimisticPause = null,
    )

    private fun store(vararg rows: SyncTransferRow) = SyncTransferStoreState.NotSeeded.copy(
        isSeeded = true,
        active = rows.associateBy { it.entry.tag }.toPersistentMap(),
    )
}
