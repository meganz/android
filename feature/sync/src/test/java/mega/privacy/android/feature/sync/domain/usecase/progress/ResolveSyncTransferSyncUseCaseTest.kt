package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRoot
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ResolveSyncTransferSyncUseCaseTest {

    private lateinit var underTest: ResolveSyncTransferSyncUseCase

    @BeforeAll
    fun setUp() {
        underTest = ResolveSyncTransferSyncUseCase()
    }

    @Test
    fun `test that invoke returns the sync whose root holds the path`() {
        val roots = listOf(OUTER, SyncRoot(9L, "/storage/emulated/0/Other"))

        assertThat(underTest("/storage/emulated/0/Sync/a.jpg", roots)).isEqualTo(1L)
    }

    @Test
    fun `test that invoke returns null when no root holds the path`() {
        assertThat(underTest("/storage/emulated/0/Elsewhere/a.jpg", listOf(OUTER))).isNull()
    }

    @Test
    fun `test that invoke returns the sync with the longest root when roots are nested`() {
        val path = "/storage/emulated/0/Sync/Photos/a.jpg"

        assertThat(underTest(path, listOf(OUTER, INNER))).isEqualTo(2L)
        assertThat(underTest(path, listOf(INNER, OUTER))).isEqualTo(2L)
    }

    @Test
    fun `test that invoke returns the sync with the shorter root for a path outside the nested root`() {
        assertThat(underTest("/storage/emulated/0/Sync/Docs/a.txt", listOf(OUTER, INNER))).isEqualTo(1L)
    }

    @Test
    fun `test that invoke does not match a sibling root that shares a name prefix`() {
        assertThat(underTest("/storage/emulated/0/Sync2/a.jpg", listOf(OUTER))).isNull()
    }

    @Test
    fun `test that invoke returns the sync whose root equals the path`() {
        assertThat(underTest(OUTER.path, listOf(OUTER))).isEqualTo(1L)
    }

    @Test
    fun `test that invoke compares the path and the root case sensitively`() {
        assertThat(underTest("/storage/emulated/0/sync/a.jpg", listOf(OUTER))).isNull()
    }

    @Test
    fun `test that invoke ignores a trailing slash on the root`() {
        val roots = listOf(SyncRoot(1L, "/storage/emulated/0/Sync/"))

        assertThat(underTest("/storage/emulated/0/Sync/a.jpg", roots)).isEqualTo(1L)
    }

    @Test
    fun `test that invoke returns null for a null path`() {
        assertThat(underTest(null, listOf(OUTER))).isNull()
    }

    @Test
    fun `test that invoke returns null for a blank path`() {
        assertThat(underTest("  ", listOf(OUTER))).isNull()
    }

    @Test
    fun `test that invoke returns null without roots`() {
        assertThat(underTest(PATH_A, emptyList())).isNull()
    }

    @Test
    fun `test that invoke resolves a path whose leaf holds a hash, a question mark and an invalid percent escape`() {
        assertThat(underTest("$SAF_ROOT_A/a#b?c%zz.jpg", SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
    }

    @Test
    fun `test that invoke ignores a root with a blank path`() {
        val roots = listOf(SyncRoot(5L, ""), SyncRoot(6L, "  "), OUTER)

        assertThat(underTest("/storage/emulated/0/Sync/a.jpg", roots)).isEqualTo(1L)
    }

    @Test
    fun `test that invoke ignores a root that is only a slash`() {
        val roots = listOf(SyncRoot(7L, "/"), OUTER)

        assertThat(underTest("/storage/emulated/0/Sync/a.jpg", roots)).isEqualTo(1L)
        assertThat(underTest("/other/a.jpg", roots)).isNull()
    }

    @Test
    fun `test that invoke matches a path below a document form saf root`() {
        assertThat(underTest("$SAF_ROOT_A/probe/u-c%3.bin", SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
        assertThat(underTest("$SAF_ROOT_A/probe/u-e %2F 5.bin", SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
        assertThat(underTest("$SAF_ROOT_A/probe/sub/u-inner.bin", SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
        assertThat(underTest("$SAF_ROOT_A%2Fprobe%2Fu-plain.bin", SAF_ROOTS)).isNull()
    }

    @Test
    fun `test that invoke matches a path below a bare tree saf root`() {
        val roots = SAF_ROOTS + SyncRoot(SAF_SYNC_C, SAF_BARE_TREE_ROOT_C)

        assertThat(underTest("$SAF_BARE_TREE_ROOT_C/c.jpg", roots)).isEqualTo(SAF_SYNC_C)
        assertThat(underTest("$SAF_BARE_TREE_ROOT_C/sub/c.jpg", roots)).isEqualTo(SAF_SYNC_C)
    }

    @Test
    fun `test that invoke resolves the start and the finish path of a download to the same sync`() {
        val start = "$SAF_ROOT_A/probe/dl-probe.txt"
        val finish = "$SAF_ROOT_A/probe/dl-probe.txt"

        assertThat(underTest(start, SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
        assertThat(underTest(finish, SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
    }

    @Test
    fun `test that invoke resolves the start and the finish path of an upload to the same sync`() {
        val start = "$SAF_ROOT_A/probe/big#seed.bin"
        val finish = "$SAF_ROOT_A/probe/big#seed.bin"

        assertThat(underTest(start, SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
        assertThat(underTest(finish, SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
    }

    @Test
    fun `test that invoke resolves the path of a snapshot entry to its sync`() {
        assertThat(underTest("$SAF_ROOT_A/probe/u-a#1.bin", SAF_ROOTS)).isEqualTo(SAF_SYNC_A)
    }

    private companion object {
        const val PATH_A = "/storage/emulated/0/SyncA/photos/a.jpg"
        val OUTER = SyncRoot(1L, "/storage/emulated/0/Sync")
        val INNER = SyncRoot(2L, "/storage/emulated/0/Sync/Photos")

        // Device strings from MegaSync.getLocalFolder() and MegaTransfer.getPath(); folder names are neutral.
        const val SAF_SYNC_A = -3379080672914143295L
        const val SAF_SYNC_B = -3996957935840308769L
        const val SAF_ROOT_A =
            "content://com.android.externalstorage.documents/tree/primary%3ASyncA/document/primary%3ASyncA"
        const val SAF_ROOT_B =
            "content://com.android.externalstorage.documents/tree/primary%3ASyncB/document/primary%3ASyncB"
        val SAF_ROOTS = listOf(SyncRoot(SAF_SYNC_A, SAF_ROOT_A), SyncRoot(SAF_SYNC_B, SAF_ROOT_B))

        // Synthetic: the raw picker form was not seen on a device.
        const val SAF_SYNC_C = 33L
        const val SAF_BARE_TREE_ROOT_C = "content://com.android.externalstorage.documents/tree/primary%3ASyncC"
    }
}
