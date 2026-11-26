package mega.privacy.android.feature.sync.data.gateway

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.backup.SyncErrorMapper
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.exception.MegaSyncException
import mega.privacy.android.feature.sync.domain.exception.BackupAlreadyExistsException
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaListenerInterface
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaSync
import nz.mega.sdk.MegaSyncList
import nz.mega.sdk.MegaSyncStats
import nz.mega.sdk.StalledIssuesReceiver
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncGatewayImplTest {

    private lateinit var underTest: SyncGatewayImpl
    private val megaApi = mock<MegaApiAndroid>()
    private val appScope = CoroutineScope(Dispatchers.Unconfined)

    @BeforeEach
    fun setUp() {
        underTest = SyncGatewayImpl({ megaApi }, appScope, SyncErrorMapper())
    }

    @AfterEach
    fun tearDown() {
        reset(megaApi)
    }

    @Test
    fun `test that removeFolderPair calls removeSync on MegaApi`() = runTest {
        val folderPairId = 123L

        underTest.removeFolderPair(folderPairId)

        verify(megaApi).removeSync(folderPairId)
    }

    @Test
    fun `test that resumeSync calls resumeSync on MegaApi`() = runTest {
        val folderPairId = 123L

        underTest.resumeSync(folderPairId)

        verify(megaApi).resumeSync(folderPairId)
    }

    @Test
    fun `test that pauseSync calls pauseSync on MegaApi`() = runTest {
        val folderPairId = 123L

        underTest.pauseSync(folderPairId)

        verify(megaApi).pauseSync(folderPairId)
    }

    @Test
    fun `test that getFolderPairs returns mega sync list from the API`() = runTest {
        val megaSyncList: MegaSyncList = mock()
        whenever(megaApi.syncs).thenReturn(megaSyncList)

        val actual = underTest.getFolderPairs()

        assertThat(actual).isEqualTo(megaSyncList)
    }

    @Test
    fun `test that monitorOnSyncDeleted emits OnSyncDeleted events`() = runTest {
        val sync: MegaSync = mock()
        val megaApiJava: MegaApiJava = mock()
        val listenerCaptor = argumentCaptor<MegaListenerInterface>()

        whenever(megaApi.addListener(listenerCaptor.capture())).thenAnswer {
            listenerCaptor.firstValue.onSyncDeleted(megaApiJava, sync)
            null
        }

        underTest.monitorOnSyncDeleted().test {
            assertThat(awaitItem()).isEqualTo(sync)
        }
    }

    @Test
    fun `test that monitorOnSyncStatsUpdated emits OnSyncStatsUpdated events`() = runTest {
        val syncStats: MegaSyncStats = mock()
        val megaApiJava: MegaApiJava = mock()
        val listenerCaptor = argumentCaptor<MegaListenerInterface>()

        whenever(megaApi.addListener(listenerCaptor.capture())).thenAnswer {
            listenerCaptor.firstValue.onSyncStatsUpdated(megaApiJava, syncStats)
            null
        }

        underTest.monitorOnSyncStatsUpdated().test {
            assertThat(awaitItem()).isEqualTo(syncStats)
        }
    }

    @Test
    fun `test that monitorOnSyncStateChanged emits OnSyncStateChanged events`() = runTest {
        val sync: MegaSync = mock()
        val megaApiJava: MegaApiJava = mock()
        val listenerCaptor = argumentCaptor<MegaListenerInterface>()
        whenever(megaApi.addListener(listenerCaptor.capture())).thenAnswer {
            listenerCaptor.firstValue.onSyncStateChanged(megaApiJava, sync)
            null
        }

        underTest.monitorOnSyncStateChanged().test {
            assertThat(awaitItem()).isEqualTo(sync)
        }
    }

    @Test
    fun `test that getSyncStalledIssues returns empty list when stall list is null`() =
        runTest {
            val mockRequest = mock<MegaRequest>().apply {
                whenever(type).thenReturn(MegaRequest.TYPE_GET_SYNC_STALL_LIST)
                whenever(megaSyncStallList).thenReturn(null)
            }

            whenever(megaApi.isSyncStalled).thenReturn(true)

            val receiverCaptor = argumentCaptor<StalledIssuesReceiver>()
            whenever(megaApi.requestMegaSyncStallList(receiverCaptor.capture())).thenAnswer {
                receiverCaptor.firstValue.onRequestFinish(
                    megaApi,
                    mockRequest,
                    mock<MegaError>().apply { whenever(errorCode).thenReturn(MegaError.API_OK) }
                )
            }

            val result = underTest.getSyncStalledIssues()

            assertThat(result).isEmpty()
        }

    @Test
    fun `test that getSyncStalledIssues returns null when sync is not stalled`() = runTest {
        whenever(megaApi.isSyncStalled).thenReturn(false)
        val result = underTest.getSyncStalledIssues()
        assertThat(result).isNull()
    }

    @Test
    fun `test that isNodeSyncableWithError calls isNodeSyncableWithError on MegaApi`() = runTest {
        val megaNode: MegaNode = mock()
        val megaError: MegaError = mock()
        whenever(megaApi.isNodeSyncableWithError(megaNode)).thenReturn(megaError)

        val result = underTest.isNodeSyncableWithError(megaNode)

        assertThat(result).isEqualTo(megaError)
    }

    @Test
    fun `test that rescanSync calls rescanSync on MegaApi with the re-fingerprint flag`() =
        runTest {
            val folderPairId = 123L

            underTest.rescanSync(folderPairId, reFingerprint = true)

            verify(megaApi).rescanSync(folderPairId, true)
        }

    @Test
    fun `test that rescanSync passes the re-fingerprint flag through when it is turned off`() =
        runTest {
            val folderPairId = 123L

            underTest.rescanSync(folderPairId, reFingerprint = false)

            verify(megaApi).rescanSync(folderPairId, false)
        }

    @ParameterizedTest(name = "stalled {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isSyncStalled returns the sdk flag`(value: Boolean) {
        whenever(megaApi.isSyncStalled).thenReturn(value)

        assertThat(underTest.isSyncStalled()).isEqualTo(value)
    }

    @ParameterizedTest(name = "type {0}, error {1}, sync error {2}")
    @MethodSource("syncFolderRefusedParameters")
    fun `test that syncFolderPair throws MegaSyncException with the sync error when the SDK refuses the folder pair`(
        syncType: MegaSync.SyncType,
        errorCode: Int,
        sdkSyncError: MegaSync.Error,
        expectedSyncError: SyncError,
    ) = runTest {
        stubSyncFolder(syncType, errorCode, sdkSyncError)

        val exception = assertThrows<MegaSyncException> {
            underTest.syncFolderPair(syncType, "name", LOCAL_PATH, REMOTE_FOLDER_ID)
        }

        assertThat(exception.errorCode).isEqualTo(errorCode)
        assertThat(exception.syncError).isEqualTo(expectedSyncError)
    }

    @Test
    fun `test that syncFolderPair throws BackupAlreadyExistsException when a backup is refused with access denied and no sync error`() =
        runTest {
            stubSyncFolder(
                MegaSync.SyncType.TYPE_BACKUP,
                MegaError.API_EACCESS,
                MegaSync.Error.NO_SYNC_ERROR,
            )

            assertThrows<BackupAlreadyExistsException> {
                underTest.syncFolderPair(
                    MegaSync.SyncType.TYPE_BACKUP,
                    "name",
                    LOCAL_PATH,
                    REMOTE_FOLDER_ID,
                )
            }
        }

    @Test
    fun `test that syncFolderPair returns the backup id when the SDK adds the folder pair`() =
        runTest {
            val backupId = 456L
            val request = mock<MegaRequest> { on { parentHandle }.thenReturn(backupId) }
            stubSyncFolder(
                MegaSync.SyncType.TYPE_TWOWAY,
                MegaError.API_OK,
                MegaSync.Error.NO_SYNC_ERROR,
                request,
            )

            val actual = underTest.syncFolderPair(
                MegaSync.SyncType.TYPE_TWOWAY,
                "name",
                LOCAL_PATH,
                REMOTE_FOLDER_ID,
            )

            assertThat(actual).isEqualTo(backupId)
        }

    private fun stubSyncFolder(
        syncType: MegaSync.SyncType,
        errorCode: Int,
        sdkSyncError: MegaSync.Error,
        request: MegaRequest = mock(),
    ) {
        val megaError = mock<MegaError> {
            on { this.errorCode }.thenReturn(errorCode)
            on { syncError }.thenReturn(sdkSyncError.swigValue())
        }
        whenever(
            megaApi.syncFolder(
                eq(syncType),
                eq(LOCAL_PATH),
                anyOrNull(),
                eq(REMOTE_FOLDER_ID),
                anyOrNull(),
                any(),
            )
        ).thenAnswer {
            (it.arguments[5] as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                request,
                megaError,
            )
            null
        }
    }

    private fun syncFolderRefusedParameters() = listOf(
        Arguments.of(
            MegaSync.SyncType.TYPE_TWOWAY,
            MegaError.API_EARGS,
            MegaSync.Error.LOCAL_PATH_SYNC_COLLISION,
            SyncError.LOCAL_PATH_SYNC_COLLISION,
        ),
        Arguments.of(
            MegaSync.SyncType.TYPE_TWOWAY,
            MegaError.API_ENOENT,
            MegaSync.Error.LOCAL_PATH_UNAVAILABLE,
            SyncError.LOCAL_PATH_UNAVAILABLE,
        ),
        Arguments.of(
            MegaSync.SyncType.TYPE_TWOWAY,
            MegaError.API_EACCESS,
            MegaSync.Error.REMOTE_NODE_INSIDE_RUBBISH,
            SyncError.REMOTE_NODE_INSIDE_RUBBISH,
        ),
        Arguments.of(
            MegaSync.SyncType.TYPE_BACKUP,
            MegaError.API_EACCESS,
            MegaSync.Error.REMOTE_NODE_INSIDE_RUBBISH,
            SyncError.REMOTE_NODE_INSIDE_RUBBISH,
        ),
        Arguments.of(
            MegaSync.SyncType.TYPE_TWOWAY,
            MegaError.API_EACCESS,
            MegaSync.Error.NO_SYNC_ERROR,
            SyncError.NO_SYNC_ERROR,
        ),
    )

    private companion object {
        const val LOCAL_PATH = "content://com.android.externalstorage.documents/tree/primary%3APodcasts"
        const val REMOTE_FOLDER_ID = 123L
    }
}
