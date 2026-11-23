package mega.privacy.android.app.mediaplayer

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.mediaplayer.model.AudioPlayQueueParams
import mega.privacy.android.app.utils.Constants.FROM_CHAT
import mega.privacy.android.app.utils.Constants.OFFLINE_ADAPTER
import mega.privacy.android.app.utils.Constants.RECENTS_ADAPTER
import mega.privacy.android.app.utils.Constants.SEARCH_BY_ADAPTER
import mega.privacy.android.app.utils.Constants.ZIP_ADAPTER
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedAudioNode
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetLocalFilePathUseCase
import mega.privacy.android.domain.usecase.GetLocalFolderLinkFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetLocalFolderLinkFromMegaApiUseCase
import mega.privacy.android.domain.usecase.GetLocalLinkFromMegaApiUseCase
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.GetParentNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.GetRubbishNodeUseCase
import mega.privacy.android.domain.usecase.HasCredentialsUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.file.GetFingerprintUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiFolderHttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiFolderHttpServerStartUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerStartUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodeByHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesByEmailUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesByHandlesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesByParentHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesFromInSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesFromOutSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesFromPublicLinksUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudiosByParentHandleFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.node.backup.GetBackupsNodeUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.feature.mediaplayer.data.mapper.AudioNodeToMediaItemMapper
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.EXTERNAL_FILE_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.INCOMING_SHARES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.LINKS_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AudioPlayQueueBuilderTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val megaApiHttpServerIsRunningUseCase: MegaApiHttpServerIsRunningUseCase = mock()
    private val megaApiHttpServerStartUseCase: MegaApiHttpServerStartUseCase = mock()
    private val megaApiFolderHttpServerIsRunningUseCase: MegaApiFolderHttpServerIsRunningUseCase =
        mock()
    private val megaApiFolderHttpServerStartUseCase: MegaApiFolderHttpServerStartUseCase = mock()
    private val getLocalFilePathUseCase: GetLocalFilePathUseCase = mock()
    private val getLocalLinkFromMegaApiUseCase: GetLocalLinkFromMegaApiUseCase = mock()
    private val getLocalFolderLinkFromMegaApiUseCase: GetLocalFolderLinkFromMegaApiUseCase = mock()
    private val getLocalFolderLinkFromMegaApiFolderUseCase: GetLocalFolderLinkFromMegaApiFolderUseCase =
        mock()
    private val getAudioNodeByHandleUseCase: GetAudioNodeByHandleUseCase = mock()
    private val getAudioNodesUseCase: GetAudioNodesUseCase = mock()
    private val getAudioNodesByParentHandleUseCase: GetAudioNodesByParentHandleUseCase = mock()
    private val getAudioNodesByHandlesUseCase: GetAudioNodesByHandlesUseCase = mock()
    private val getAudioNodesByEmailUseCase: GetAudioNodesByEmailUseCase = mock()
    private val getAudioNodesFromPublicLinksUseCase: GetAudioNodesFromPublicLinksUseCase = mock()
    private val getAudioNodesFromInSharesUseCase: GetAudioNodesFromInSharesUseCase = mock()
    private val getAudioNodesFromOutSharesUseCase: GetAudioNodesFromOutSharesUseCase = mock()
    private val getAudiosByParentHandleFromMegaApiFolderUseCase: GetAudiosByParentHandleFromMegaApiFolderUseCase =
        mock()
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase = mock()
    private val getRootNodeUseCase: GetRootNodeUseCase = mock()
    private val getRubbishNodeUseCase: GetRubbishNodeUseCase = mock()
    private val getBackupsNodeUseCase: GetBackupsNodeUseCase = mock()
    private val getRootNodeFromMegaApiFolderUseCase: GetRootNodeFromMegaApiFolderUseCase = mock()
    private val getParentNodeFromMegaApiFolderUseCase: GetParentNodeFromMegaApiFolderUseCase =
        mock()
    private val hasCredentialsUseCase: HasCredentialsUseCase = mock()
    private val getFingerprintUseCase: GetFingerprintUseCase = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase = mock()
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase = mock()
    private val audioNodeToMediaItemMapper: AudioNodeToMediaItemMapper = mock()

    private lateinit var underTest: AudioPlayQueueBuilder

    @BeforeEach
    fun setUp() = runTest(testDispatcher) {
        clearInvocations(megaApiHttpServerStartUseCase, megaApiFolderHttpServerStartUseCase)
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(mock<AccountDetail>()))
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)
        whenever(getAudioNodesUseCase(any())).thenReturn(emptyList())
        whenever(getAudioNodesByHandlesUseCase(any())).thenReturn(emptyList())
        whenever(getAudioNodesFromPublicLinksUseCase(any())).thenReturn(emptyList())
        whenever(getAudioNodesFromInSharesUseCase(any())).thenReturn(emptyList())
        whenever(getAudioNodesFromOutSharesUseCase(any<Long>(), any<SortOrder>())).thenReturn(
            emptyList()
        )
        whenever(getOfflineNodesByParentIdUseCase(any<Int>(), anyOrNull())).thenReturn(emptyList())
        whenever(
            audioNodeToMediaItemMapper(
                any<Long>(),
                any<Uri>(),
                anyOrNull(),
                anyOrNull(),
            )
        ).thenReturn(mock())

        underTest = AudioPlayQueueBuilder(
            ioDispatcher = testDispatcher,
            megaApiHttpServerIsRunningUseCase = megaApiHttpServerIsRunningUseCase,
            megaApiHttpServerStartUseCase = megaApiHttpServerStartUseCase,
            megaApiFolderHttpServerIsRunningUseCase = megaApiFolderHttpServerIsRunningUseCase,
            megaApiFolderHttpServerStartUseCase = megaApiFolderHttpServerStartUseCase,
            getLocalFilePathUseCase = getLocalFilePathUseCase,
            getLocalLinkFromMegaApiUseCase = getLocalLinkFromMegaApiUseCase,
            getLocalFolderLinkFromMegaApiUseCase = getLocalFolderLinkFromMegaApiUseCase,
            getLocalFolderLinkFromMegaApiFolderUseCase = getLocalFolderLinkFromMegaApiFolderUseCase,
            getAudioNodeByHandleUseCase = getAudioNodeByHandleUseCase,
            getAudioNodesUseCase = getAudioNodesUseCase,
            getAudioNodesByParentHandleUseCase = getAudioNodesByParentHandleUseCase,
            getAudioNodesByHandlesUseCase = getAudioNodesByHandlesUseCase,
            getAudioNodesByEmailUseCase = getAudioNodesByEmailUseCase,
            getAudioNodesFromPublicLinksUseCase = getAudioNodesFromPublicLinksUseCase,
            getAudioNodesFromInSharesUseCase = getAudioNodesFromInSharesUseCase,
            getAudioNodesFromOutSharesUseCase = getAudioNodesFromOutSharesUseCase,
            getAudiosByParentHandleFromMegaApiFolderUseCase = getAudiosByParentHandleFromMegaApiFolderUseCase,
            getOfflineNodesByParentIdUseCase = getOfflineNodesByParentIdUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            getBackupsNodeUseCase = getBackupsNodeUseCase,
            getRootNodeFromMegaApiFolderUseCase = getRootNodeFromMegaApiFolderUseCase,
            getParentNodeFromMegaApiFolderUseCase = getParentNodeFromMegaApiFolderUseCase,
            hasCredentialsUseCase = hasCredentialsUseCase,
            getFingerprintUseCase = getFingerprintUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            audioNodeToMediaItemMapper = audioNodeToMediaItemMapper,
            getDownloadLocationOrDefaultUseCase = mock(),
        )
    }

    @Test
    fun `test that invoke emits first item with single media item and correct metadata`() =
        runTest {
            val params = buildParams(adapterType = AUDIO_BROWSE_ADAPTER, fileName = "song.mp3")

            underTest(params).test {
                val first = awaitItem()
                assertThat(first.mediaItems).hasSize(1)
                assertThat(first.newIndexForCurrentItem).isEqualTo(0)
                assertThat(first.nameToDisplay).isEqualTo("song.mp3")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke emits the file without a handle when the launch is an external file`() =
        runTest {
            val params = buildParams(
                adapterType = EXTERNAL_FILE_ADAPTER,
                handle = null,
                fileName = "song.mp3",
            )

            underTest(params).test {
                val first = awaitItem()
                assertThat(first.mediaItems).hasSize(1)
                assertThat(first.nameToDisplay).isEqualTo("song.mp3")
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits only one item when isPlayQueue is false`() = runTest {
        val params = buildParams(adapterType = AUDIO_BROWSE_ADAPTER, isPlayQueue = false)

        underTest(params).test {
            awaitItem()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke does not start streaming server when adapter is OFFLINE_ADAPTER`() =
        runTest {
            val params = buildParams(adapterType = OFFLINE_ADAPTER, isPlayQueue = true)

            underTest(params).test { cancelAndIgnoreRemainingEvents() }

            verify(megaApiHttpServerStartUseCase, never()).invoke()
            verify(megaApiFolderHttpServerStartUseCase, never()).invoke()
        }

    @Test
    fun `test that an offline item passes the duration from its file type info to the mapper`() =
        runTest {
            whenever(getOfflineNodesByParentIdUseCase(any<Int>(), anyOrNull()))
                .thenReturn(listOf(offlineAudioItem(duration = 295.seconds)))
            val params = buildParams(adapterType = OFFLINE_ADAPTER, isPlayQueue = true)

            // The offline branch resolves each item's absolute path through Uri.parse, which is
            // unavailable in JVM unit tests; without the static mock every item is skipped.
            Mockito.mockStatic(Uri::class.java).use { _ ->
                whenever(Uri.parse(any())).thenReturn(mock())

                underTest(params).test { cancelAndIgnoreRemainingEvents() }
            }

            val durationCaptor = argumentCaptor<Long?>()
            verify(audioNodeToMediaItemMapper, atLeastOnce()).invoke(
                any<Long>(),
                any<Uri>(),
                anyOrNull(),
                durationCaptor.capture(),
            )
            assertThat(durationCaptor.allValues).contains(295_000L)
        }

    @Test
    fun `test that an offline item with no length leaves the duration unset`() = runTest {
        whenever(getOfflineNodesByParentIdUseCase(any<Int>(), anyOrNull()))
            .thenReturn(listOf(offlineAudioItem(duration = Duration.ZERO)))
        val params = buildParams(adapterType = OFFLINE_ADAPTER, isPlayQueue = true)

        Mockito.mockStatic(Uri::class.java).use { _ ->
            whenever(Uri.parse(any())).thenReturn(mock())

            underTest(params).test { cancelAndIgnoreRemainingEvents() }
        }

        val durationCaptor = argumentCaptor<Long?>()
        verify(audioNodeToMediaItemMapper, atLeastOnce()).invoke(
            any<Long>(),
            any<Uri>(),
            anyOrNull(),
            durationCaptor.capture(),
        )
        assertThat(durationCaptor.allValues.filterNotNull()).isEmpty()
    }

    @Test
    fun `test that invoke does not start streaming server when adapter is ZIP_ADAPTER`() =
        runTest {
            val params = buildParams(adapterType = ZIP_ADAPTER, isPlayQueue = true, zipPath = null)

            underTest(params).test { cancelAndIgnoreRemainingEvents() }

            verify(megaApiHttpServerStartUseCase, never()).invoke()
            verify(megaApiFolderHttpServerStartUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke starts http server when adapter requires streaming and server is not running`() =
        runTest {
            whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)
            whenever(hasCredentialsUseCase()).thenReturn(true)
            val params = buildParams(adapterType = AUDIO_BROWSE_ADAPTER, isPlayQueue = true)

            underTest(params).test { cancelAndIgnoreRemainingEvents() }

            verify(megaApiHttpServerStartUseCase).invoke()
        }

    @Test
    fun `test that invoke does not start http server when server is already running`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(1)
        whenever(hasCredentialsUseCase()).thenReturn(true)
        val params = buildParams(adapterType = AUDIO_BROWSE_ADAPTER, isPlayQueue = true)

        underTest(params).test { cancelAndIgnoreRemainingEvents() }

        verify(megaApiHttpServerStartUseCase, never()).invoke()
    }

    @Test
    fun `test that invoke routes AUDIO_BROWSE_ADAPTER to getAudioNodesUseCase`() = runTest {
        val params = buildParams(adapterType = AUDIO_BROWSE_ADAPTER, isPlayQueue = true)

        underTest(params).test { cancelAndIgnoreRemainingEvents() }

        verify(getAudioNodesUseCase).invoke(params.sortOrder)
    }

    @Test
    fun `test that invoke routes LINKS_ADAPTER with invalid parent to getAudioNodesFromPublicLinksUseCase`() =
        runTest {
            val params = buildParams(
                adapterType = LINKS_ADAPTER,
                isPlayQueue = true,
                parentHandle = INVALID_HANDLE,
            )

            underTest(params).test { cancelAndIgnoreRemainingEvents() }

            verify(getAudioNodesFromPublicLinksUseCase).invoke(params.sortOrder)
        }

    @Test
    fun `test that invoke routes INCOMING_SHARES_ADAPTER with invalid parent to getAudioNodesFromInSharesUseCase`() =
        runTest {
            val params = buildParams(
                adapterType = INCOMING_SHARES_ADAPTER,
                isPlayQueue = true,
                parentHandle = INVALID_HANDLE,
            )

            underTest(params).test { cancelAndIgnoreRemainingEvents() }

            verify(getAudioNodesFromInSharesUseCase).invoke(params.sortOrder)
        }

    @Test
    fun `test that invoke routes OUTGOING_SHARES_ADAPTER with invalid parent to getAudioNodesFromOutSharesUseCase`() =
        runTest {
            val params = buildParams(
                adapterType = OUTGOING_SHARES_ADAPTER,
                isPlayQueue = true,
                parentHandle = INVALID_HANDLE,
            )

            underTest(params).test { cancelAndIgnoreRemainingEvents() }

            verify(getAudioNodesFromOutSharesUseCase).invoke(
                lastHandle = INVALID_HANDLE,
                order = params.sortOrder,
            )
        }

    @Test
    fun `test that invoke routes RECENTS_ADAPTER to getAudioNodesByHandlesUseCase`() = runTest {
        val handles = listOf(1L, 2L, 3L)
        val params = buildParams(
            adapterType = RECENTS_ADAPTER,
            isPlayQueue = true,
            handles = handles,
        )

        underTest(params).test { cancelAndIgnoreRemainingEvents() }

        verify(getAudioNodesByHandlesUseCase).invoke(handles)
    }

    @Test
    fun `test that invoke emits only first item when RECENTS_ADAPTER has null handles`() =
        runTest {
            val params = buildParams(
                adapterType = RECENTS_ADAPTER,
                isPlayQueue = true,
                handles = null,
            )

            underTest(params).test {
                awaitItem()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke routes SEARCH_BY_ADAPTER to getAudioNodesByHandlesUseCase`() = runTest {
        val searchHandles = listOf(4L, 5L)
        val params = buildParams(
            adapterType = SEARCH_BY_ADAPTER,
            isPlayQueue = true,
            searchHandles = searchHandles,
        )

        underTest(params).test { cancelAndIgnoreRemainingEvents() }

        verify(getAudioNodesByHandlesUseCase).invoke(searchHandles)
    }

    @Test
    fun `test that invoke emits only first item when SEARCH_BY_ADAPTER has null searchHandles`() =
        runTest {
            val params = buildParams(
                adapterType = SEARCH_BY_ADAPTER,
                isPlayQueue = true,
                searchHandles = null,
            )

            underTest(params).test {
                awaitItem()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke passes handle and uri to mapper on first emit`() = runTest {
        val params = buildParams(adapterType = AUDIO_BROWSE_ADAPTER, fileName = "song.mp3")

        underTest(params).test { cancelAndIgnoreRemainingEvents() }

        verify(audioNodeToMediaItemMapper, atLeastOnce()).invoke(
            any<Long>(),
            any<Uri>(),
            anyOrNull(),
            anyOrNull(),
        )
    }

    @Test
    fun `test that second emission reuses the first-emit media item for the current item`() =
        runTest {
            // The UUID-reuse fix saves `firstMediaItem` before the full queue build, then
            // substitutes it back at firstPlayIndex so the mediaId stays stable across both
            // emissions.  Full end-to-end verification of the second emission requires
            // Robolectric because Android's Uri.parse() is unavailable in JVM unit tests and
            // is called during full queue URL resolution.  This test covers the precondition:
            // the first emission stores and emits exactly the mapper instance.
            val handle = 123L
            val firstMediaItem = mock<MediaItem>()
            val secondCallItem = mock<MediaItem>()
            whenever(audioNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), anyOrNull()))
                .thenReturn(firstMediaItem, secondCallItem)
            val params = buildParams(
                adapterType = AUDIO_BROWSE_ADAPTER,
                handle = handle,
                isPlayQueue = true,
            )

            underTest(params).test {
                val first = awaitItem()
                assertThat(first.mediaItems).hasSize(1)
                assertThat(first.mediaItems[0]).isSameInstanceAs(firstMediaItem)
                // Full queue is empty (no nodes stubbed), so the flow completes after
                // the first emission.  cancelAndIgnoreRemainingEvents() handles any
                // residual events from the streaming-server setup coroutines.
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that firstPlayIndex tracks the built list when a preceding node fails to resolve`() =
        runTest {
            // Uri.parse is unavailable in JVM unit tests, but the full-queue URL resolution
            // path calls String.toUri(); a static mock keeps the flow on the streaming branch.
            Mockito.mockStatic(Uri::class.java).use { _ ->
                whenever(Uri.parse(any())).thenReturn(mock())
                val node1 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(1L)) }
                val node2 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(2L)) }
                val node3 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(3L)) }
                whenever(getAudioNodesUseCase(any())).thenReturn(listOf(node1, node2, node3))
                // node1's stream URL cannot be resolved, so it is skipped from the built queue.
                whenever(getLocalLinkFromMegaApiUseCase(1L)).thenReturn(null)
                whenever(getLocalLinkFromMegaApiUseCase(2L)).thenReturn("http://server/2")
                whenever(getLocalLinkFromMegaApiUseCase(3L)).thenReturn("http://server/3")
                // Real items rather than mocks: mediaMetadata is a field, and the substitution
                // of the first-emit item reads it to carry the resolved length over.
                whenever(audioNodeToMediaItemMapper(any<TypedAudioNode>(), any<Uri>()))
                    .thenReturn(MediaItem.Builder().setMediaId("sibling").build())
                val params = buildParams(
                    adapterType = AUDIO_BROWSE_ADAPTER,
                    handle = 2L,
                    isPlayQueue = true,
                )

                underTest(params).test {
                    awaitItem() // fast single-item emission

                    val full = awaitItem()

                    assertThat(full.mediaItems).hasSize(2)
                    assertThat(full.newIndexForCurrentItem).isEqualTo(0)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that the full queue substitutes the first-emit item at the tapped track position`() =
        runTest {
            Mockito.mockStatic(Uri::class.java).use { _ ->
                whenever(Uri.parse(any())).thenReturn(mock())
                val node1 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(1L)) }
                val node2 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(2L)) }
                val node3 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(3L)) }
                whenever(getAudioNodesUseCase(any())).thenReturn(listOf(node1, node2, node3))
                whenever(getLocalLinkFromMegaApiUseCase(any())).thenReturn("http://server/track")
                // Real items rather than mocks: mediaMetadata is a field, and the substitution
                // reads it to carry the resolved length over.
                val firstMediaItem = MediaItem.Builder().setMediaId("first-emit").build()
                whenever(audioNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), anyOrNull()))
                    .thenReturn(firstMediaItem)
                whenever(audioNodeToMediaItemMapper(any<TypedAudioNode>(), any<Uri>()))
                    .thenReturn(MediaItem.Builder().setMediaId("sibling").build())
                val params = buildParams(
                    adapterType = AUDIO_BROWSE_ADAPTER,
                    handle = 2L,
                    isPlayQueue = true,
                )

                underTest(params).test {
                    awaitItem() // fast single-item emission

                    val full = awaitItem()

                    assertThat(full.mediaItems).hasSize(3)
                    assertThat(full.mediaItems[1]).isSameInstanceAs(firstMediaItem)
                    assertThat(full.newIndexForCurrentItem).isEqualTo(1)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that the substituted first-emit item keeps the length the full queue resolved`() =
        runTest {
            Mockito.mockStatic(Uri::class.java).use { _ ->
                whenever(Uri.parse(any())).thenReturn(mock())
                val node1 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(1L)) }
                val node2 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(2L)) }
                whenever(getAudioNodesUseCase(any())).thenReturn(listOf(node1, node2))
                whenever(getLocalLinkFromMegaApiUseCase(any())).thenReturn("http://server/track")
                // Real items rather than mocks: mediaMetadata is a field, so a mock always
                // reports it as null and the substitution could not be observed.
                val firstMediaItem = MediaItem.Builder().setMediaId("first-emit").build()
                whenever(
                    audioNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), anyOrNull())
                ).thenReturn(firstMediaItem)
                whenever(audioNodeToMediaItemMapper(any<TypedAudioNode>(), any<Uri>()))
                    .thenReturn(
                        MediaItem.Builder()
                            .setMediaId("resolved")
                            .setMediaMetadata(
                                MediaMetadata.Builder().setDurationMs(295_000L).build()
                            )
                            .build()
                    )
                val params = buildParams(
                    adapterType = AUDIO_BROWSE_ADAPTER,
                    handle = 2L,
                    isPlayQueue = true,
                )

                underTest(params).test {
                    awaitItem() // fast single-item emission

                    val full = awaitItem()

                    // The tapped track keeps the first emit's media id, so the player expands the
                    // queue instead of resetting it, and still carries the resolved length.
                    assertThat(full.mediaItems[1].mediaId).isEqualTo("first-emit")
                    assertThat(full.mediaItems[1].mediaMetadata.durationMs).isEqualTo(295_000L)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that the full queue keeps every sibling when the tapped track is not among them`() =
        runTest {
            Mockito.mockStatic(Uri::class.java).use { _ ->
                whenever(Uri.parse(any())).thenReturn(mock())
                val node1 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(1L)) }
                val node2 = mock<TypedAudioNode> { on { id }.thenReturn(NodeId(2L)) }
                whenever(getAudioNodesUseCase(any())).thenReturn(listOf(node1, node2))
                whenever(getLocalLinkFromMegaApiUseCase(any())).thenReturn("http://server/track")
                val firstMediaItem = mock<MediaItem>()
                val sibling1 = mock<MediaItem>()
                val sibling2 = mock<MediaItem>()
                whenever(audioNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), anyOrNull()))
                    .thenReturn(firstMediaItem)
                whenever(audioNodeToMediaItemMapper(any<TypedAudioNode>(), any<Uri>()))
                    .thenReturn(sibling1, sibling2)
                // The tapped handle is not in the sibling list (e.g. filtered out after launch).
                val params = buildParams(
                    adapterType = AUDIO_BROWSE_ADAPTER,
                    handle = 99L,
                    isPlayQueue = true,
                )

                underTest(params).test {
                    awaitItem() // fast single-item emission

                    val full = awaitItem()

                    assertThat(full.mediaItems)
                        .containsExactly(firstMediaItem, sibling1, sibling2)
                        .inOrder()
                    assertThat(full.newIndexForCurrentItem).isEqualTo(0)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that buildFullQueue emits an empty result when filtering removes every node`() =
        runTest {
            val levelDetail = mock<AccountLevelDetail> {
                on { accountType }.thenReturn(AccountType.PRO_I)
            }
            val accountDetail = mock<AccountDetail> {
                on { this.levelDetail }.thenReturn(levelDetail)
            }
            whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(accountDetail))
            val sensitiveNode = mock<TypedAudioNode> {
                on { id }.thenReturn(NodeId(1L))
                on { isMarkedSensitive }.thenReturn(true)
            }
            whenever(getAudioNodesUseCase(any())).thenReturn(listOf(sensitiveNode))
            val params = buildParams(
                adapterType = AUDIO_BROWSE_ADAPTER,
                handle = 1L,
                isPlayQueue = true,
            )

            underTest.buildFullQueue(params).test {
                val emitted = awaitItem()

                assertThat(emitted.mediaItems).isEmpty()
                awaitComplete()
            }
        }

    @Test
    fun `test that buildFullQueue emits nothing when the source cannot build a queue`() =
        runTest {
            val params = buildParams(adapterType = FROM_CHAT, isPlayQueue = true)

            underTest.buildFullQueue(params).test {
                awaitComplete()
            }
        }

    private fun offlineAudioItem(duration: Duration) = OfflineFileInformation(
        nodeInfo = OtherOfflineNodeInformation(
            id = 1,
            path = "/offline",
            name = "track.mp3",
            handle = "123",
            isFolder = false,
            lastModifiedTime = null,
            parentId = -1,
        ),
        fileTypeInfo = AudioFileTypeInfo(
            mimeType = "audio/mpeg",
            extension = "mp3",
            duration = duration,
        ),
        absolutePath = "/offline/track.mp3",
    )

    private fun buildParams(
        adapterType: Int = AUDIO_BROWSE_ADAPTER,
        handle: Long? = 123L,
        fileName: String = "track.mp3",
        isPlayQueue: Boolean = false,
        parentHandle: Long = INVALID_HANDLE,
        handles: List<Long>? = null,
        searchHandles: List<Long>? = null,
        zipPath: String? = null,
    ) = AudioPlayQueueParams(
        adapterType = adapterType,
        handle = handle,
        fileName = fileName,
        uri = mock<Uri>(),
        parentHandle = parentHandle,
        isPlayQueue = isPlayQueue,
        offlineParentId = -1,
        zipPath = zipPath,
        contactEmail = null,
        handles = handles,
        searchHandles = searchHandles,
        sortOrder = SortOrder.ORDER_DEFAULT_ASC,
        needStopHttpServer = false,
        resumeFromSavedPosition = false,
    )
}
