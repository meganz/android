package mega.privacy.android.feature.mediaplayer.videoplayer.data

import android.net.Uri
import androidx.media3.common.MediaItem
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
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
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodeByHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesByEmailUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesByHandlesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesByParentHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesFromInSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesFromOutSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesFromPublicLinksUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideosByParentHandleFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideosBySearchTypeUseCase
import mega.privacy.android.domain.usecase.node.backup.GetBackupsNodeUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.setting.MonitorSubFolderMediaDiscoverySettingsUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetOrCreateDownloadLocationUseCase
import mega.privacy.android.feature.mediaplayer.videoplayer.data.mapper.VideoNodeToMediaItemMapper
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.time.Duration.Companion.seconds

/**
 * Tests for [VideoPlayQueueBuilder].
 *
 * The queue contents are asserted through a mocked [VideoNodeToMediaItemMapper] rather than real
 * media items: resolving a sibling's stream ends in `Uri.parse`, which is not available in a JVM
 * test, so the tests that reach that far stub it with `Mockito.mockStatic`. Same approach the audio
 * builder's tests take, for the same reason.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class VideoPlayQueueBuilderTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    /** The zip tests list a real folder, so they need real files to list. */
    @TempDir
    lateinit var tempDir: File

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
    private val getVideoNodeByHandleUseCase: GetVideoNodeByHandleUseCase = mock()
    private val getVideoNodesUseCase: GetVideoNodesUseCase = mock()
    private val getVideoNodesByParentHandleUseCase: GetVideoNodesByParentHandleUseCase = mock()
    private val getVideoNodesByHandlesUseCase: GetVideoNodesByHandlesUseCase = mock()
    private val getVideoNodesByEmailUseCase: GetVideoNodesByEmailUseCase = mock()
    private val getVideoNodesFromPublicLinksUseCase: GetVideoNodesFromPublicLinksUseCase = mock()
    private val getVideoNodesFromInSharesUseCase: GetVideoNodesFromInSharesUseCase = mock()
    private val getVideoNodesFromOutSharesUseCase: GetVideoNodesFromOutSharesUseCase = mock()
    private val getVideosByParentHandleFromMegaApiFolderUseCase: GetVideosByParentHandleFromMegaApiFolderUseCase =
        mock()
    private val getVideosBySearchTypeUseCase: GetVideosBySearchTypeUseCase = mock()
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase = mock()
    private val getRootNodeUseCase: GetRootNodeUseCase = mock()
    private val getRubbishNodeUseCase: GetRubbishNodeUseCase = mock()
    private val getBackupsNodeUseCase: GetBackupsNodeUseCase = mock()
    private val getRootNodeFromMegaApiFolderUseCase: GetRootNodeFromMegaApiFolderUseCase = mock()
    private val getParentNodeFromMegaApiFolderUseCase: GetParentNodeFromMegaApiFolderUseCase =
        mock()
    private val hasCredentialsUseCase: HasCredentialsUseCase = mock()
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase = mock()
    private val getFingerprintUseCase: GetFingerprintUseCase = mock()
    private val getOrCreateDownloadLocationUseCase: GetOrCreateDownloadLocationUseCase = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val monitorSubFolderMediaDiscoverySettingsUseCase: MonitorSubFolderMediaDiscoverySettingsUseCase =
        mock()
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase = mock()
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase = mock()
    private val videoNodeToMediaItemMapper: VideoNodeToMediaItemMapper = mock()

    private lateinit var underTest: VideoPlayQueueBuilder

    @BeforeEach
    fun setUp() = runTest(testDispatcher) {
        reset(
            megaApiHttpServerIsRunningUseCase,
            megaApiHttpServerStartUseCase,
            megaApiFolderHttpServerIsRunningUseCase,
            megaApiFolderHttpServerStartUseCase,
            getLocalFilePathUseCase,
            getLocalLinkFromMegaApiUseCase,
            getLocalFolderLinkFromMegaApiUseCase,
            getLocalFolderLinkFromMegaApiFolderUseCase,
            getVideoNodeByHandleUseCase,
            getVideoNodesUseCase,
            getVideoNodesByParentHandleUseCase,
            getVideoNodesByHandlesUseCase,
            getVideoNodesByEmailUseCase,
            getVideoNodesFromPublicLinksUseCase,
            getVideoNodesFromInSharesUseCase,
            getVideoNodesFromOutSharesUseCase,
            getVideosByParentHandleFromMegaApiFolderUseCase,
            getVideosBySearchTypeUseCase,
            getOfflineNodesByParentIdUseCase,
            getRootNodeUseCase,
            getRubbishNodeUseCase,
            getBackupsNodeUseCase,
            getRootNodeFromMegaApiFolderUseCase,
            getParentNodeFromMegaApiFolderUseCase,
            hasCredentialsUseCase,
            getFileTypeInfoByNameUseCase,
            getFingerprintUseCase,
            getOrCreateDownloadLocationUseCase,
            monitorShowHiddenItemsUseCase,
            monitorSubFolderMediaDiscoverySettingsUseCase,
            monitorAccountDetailUseCase,
            getBusinessStatusUseCase,
            videoNodeToMediaItemMapper,
        )
        // The server is already up unless a test says otherwise, so nothing starts one by accident.
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(1)
        whenever(megaApiFolderHttpServerIsRunningUseCase()).thenReturn(1)
        // Logged in unless a test is about the unauthenticated folder link.
        whenever(hasCredentialsUseCase()).thenReturn(true)
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))
        whenever(monitorSubFolderMediaDiscoverySettingsUseCase()).thenReturn(flowOf(true))
        val freeAccount = AccountDetail()
        whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(freeAccount))
        whenever(getVideoNodesUseCase(any())).thenReturn(emptyList())
        whenever(getLocalFilePathUseCase(any())).thenReturn(null)
        whenever(getLocalLinkFromMegaApiUseCase(any())).thenReturn("http://127.0.0.1/video")
        whenever(getLocalFolderLinkFromMegaApiUseCase(any())).thenReturn("http://127.0.0.1/folder")
        whenever(getLocalFolderLinkFromMegaApiFolderUseCase(any()))
            .thenReturn("http://127.0.0.1/folder-api")
        whenever(getOfflineNodesByParentIdUseCase(any(), anyOrNull())).thenReturn(emptyList())
        // A zip entry is classified by name, the same way the live player classifies one.
        whenever(getFileTypeInfoByNameUseCase(any(), any())).thenAnswer { invocation ->
            val name = invocation.getArgument<String>(0)
            val extension = name.substringAfterLast('.', "")
            if (extension in VIDEO_EXTENSIONS) {
                VideoFileTypeInfo("video/$extension", extension, 1.seconds)
            } else {
                UnknownFileTypeInfo("application/$extension", extension)
            }
        }
        val defaultItem = mock<MediaItem>()
        val defaultNodeItem = mock<MediaItem>()
        whenever(videoNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), any()))
            .thenReturn(defaultItem)
        whenever(videoNodeToMediaItemMapper(any<TypedVideoNode>(), any<Uri>()))
            .thenReturn(defaultNodeItem)

        underTest = VideoPlayQueueBuilder(
            ioDispatcher = testDispatcher,
            megaApiHttpServerIsRunningUseCase = megaApiHttpServerIsRunningUseCase,
            megaApiHttpServerStartUseCase = megaApiHttpServerStartUseCase,
            megaApiFolderHttpServerIsRunningUseCase = megaApiFolderHttpServerIsRunningUseCase,
            megaApiFolderHttpServerStartUseCase = megaApiFolderHttpServerStartUseCase,
            getLocalFilePathUseCase = getLocalFilePathUseCase,
            getLocalLinkFromMegaApiUseCase = getLocalLinkFromMegaApiUseCase,
            getLocalFolderLinkFromMegaApiUseCase = getLocalFolderLinkFromMegaApiUseCase,
            getLocalFolderLinkFromMegaApiFolderUseCase = getLocalFolderLinkFromMegaApiFolderUseCase,
            getVideoNodeByHandleUseCase = getVideoNodeByHandleUseCase,
            getVideoNodesUseCase = getVideoNodesUseCase,
            getVideoNodesByParentHandleUseCase = getVideoNodesByParentHandleUseCase,
            getVideoNodesByHandlesUseCase = getVideoNodesByHandlesUseCase,
            getVideoNodesByEmailUseCase = getVideoNodesByEmailUseCase,
            getVideoNodesFromPublicLinksUseCase = getVideoNodesFromPublicLinksUseCase,
            getVideoNodesFromInSharesUseCase = getVideoNodesFromInSharesUseCase,
            getVideoNodesFromOutSharesUseCase = getVideoNodesFromOutSharesUseCase,
            getVideosByParentHandleFromMegaApiFolderUseCase = getVideosByParentHandleFromMegaApiFolderUseCase,
            getVideosBySearchTypeUseCase = getVideosBySearchTypeUseCase,
            getOfflineNodesByParentIdUseCase = getOfflineNodesByParentIdUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
            getRubbishNodeUseCase = getRubbishNodeUseCase,
            getBackupsNodeUseCase = getBackupsNodeUseCase,
            getRootNodeFromMegaApiFolderUseCase = getRootNodeFromMegaApiFolderUseCase,
            getParentNodeFromMegaApiFolderUseCase = getParentNodeFromMegaApiFolderUseCase,
            hasCredentialsUseCase = hasCredentialsUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            getFingerprintUseCase = getFingerprintUseCase,
            getOrCreateDownloadLocationUseCase = getOrCreateDownloadLocationUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            monitorSubFolderMediaDiscoverySettingsUseCase = monitorSubFolderMediaDiscoverySettingsUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            videoNodeToMediaItemMapper = videoNodeToMediaItemMapper,
        )
    }

    private fun launchSource(
        contentUri: Uri? = mock(),
        handle: Long = TAPPED_HANDLE,
        sourceType: VideoPlayerLaunchSourceType = VideoPlayerLaunchSourceType.VideoBrowse,
        isPlaylist: Boolean = true,
        rebuildPlaylist: Boolean = true,
        parentHandle: Long = INVALID_HANDLE,
        parentId: Int = OFFLINE_PARENT_ID,
        localFilePath: String? = null,
    ) = VideoPlayerLaunchSource(
        contentUri = contentUri,
        handle = handle,
        fileName = "video.mp4",
        sourceType = sourceType,
        isPlaylist = isPlaylist,
        rebuildPlaylist = rebuildPlaylist,
        parentHandle = parentHandle,
        parentId = parentId,
        localFilePath = localFilePath,
        sortOrder = SortOrder.ORDER_DEFAULT_ASC,
    )

    /**
     * [extension] decides whether the entry counts as a playable video: `VideoFileTypeInfo` works
     * out `isSupported` from it, and anything that is not a video gets an unknown type instead.
     */
    private fun offlineNode(
        handle: Long,
        name: String = "offline-$handle.mp4",
        extension: String = "mp4",
        isVideo: Boolean = true,
    ) = OfflineFileInformation(
        nodeInfo = OtherOfflineNodeInformation(
            id = handle.toInt(),
            path = "/offline",
            name = name,
            handle = handle.toString(),
            isFolder = false,
            lastModifiedTime = null,
            parentId = OFFLINE_PARENT_ID,
        ),
        fileTypeInfo = if (isVideo) {
            VideoFileTypeInfo("video/$extension", extension, 1.seconds)
        } else {
            UnknownFileTypeInfo("application/$extension", extension)
        },
        absolutePath = "/offline/$name",
    )

    private fun videoNode(
        handle: Long,
        isTakenDown: Boolean = false,
        isMarkedSensitive: Boolean = false,
        isSensitiveInherited: Boolean = false,
    ) = mock<TypedVideoNode> {
        on { id }.thenReturn(NodeId(handle))
        on { name }.thenReturn("video-$handle.mp4")
        on { this.isTakenDown }.thenReturn(isTakenDown)
        on { this.isMarkedSensitive }.thenReturn(isMarkedSensitive)
        on { this.isSensitiveInherited }.thenReturn(isSensitiveInherited)
    }

    private fun paidAccount() = AccountDetail(
        levelDetail = AccountLevelDetail(
            accountType = AccountType.PRO_I,
            subscriptionStatus = null,
            subscriptionRenewTime = 0L,
            accountSubscriptionCycle = mock(),
            proExpirationTime = 0L,
            accountPlanDetail = null,
            accountSubscriptionDetailList = emptyList(),
        )
    )

    @Test
    fun `test that invoke emits the tapped video on its own first`() = runTest {
        val firstItem = mock<MediaItem>()
        whenever(videoNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), any()))
            .thenReturn(firstItem)

        underTest(launchSource()).test {
            val emitted = awaitItem()

            assertThat(emitted.mediaItems).containsExactly(firstItem)
            assertThat(emitted.currentIndex).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke gives the tapped video its handle as the media id`() = runTest {
        underTest(launchSource(isPlaylist = false)).test {
            awaitItem()
            awaitComplete()
        }

        verify(videoNodeToMediaItemMapper)
            .invoke(eq(TAPPED_HANDLE), any(), anyOrNull(), eq(TAPPED_HANDLE.toString()))
    }

    @Test
    fun `test that invoke gives videos from other apps different media ids`() = runTest {
        val firstUri = mock<Uri> { on { toString() }.thenReturn(FIRST_EXTERNAL_URI) }
        val secondUri = mock<Uri> { on { toString() }.thenReturn(SECOND_EXTERNAL_URI) }

        listOf(firstUri, secondUri).forEach { uri ->
            underTest(
                launchSource(
                    contentUri = uri,
                    handle = 0L,
                    sourceType = VideoPlayerLaunchSourceType.External,
                    isPlaylist = false,
                )
            ).test {
                awaitItem()
                awaitComplete()
            }
        }

        verify(videoNodeToMediaItemMapper)
            .invoke(eq(0L), eq(firstUri), anyOrNull(), eq("external:$FIRST_EXTERNAL_URI"))
        verify(videoNodeToMediaItemMapper)
            .invoke(eq(0L), eq(secondUri), anyOrNull(), eq("external:$SECOND_EXTERNAL_URI"))
    }

    @Test
    fun `test that invoke emits nothing when the launch has no content URI`() = runTest {
        underTest(launchSource(contentUri = null)).test {
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke stops after the tapped video when the launch is not a playlist`() =
        runTest {
            underTest(launchSource(isPlaylist = false)).test {
                awaitItem()
                awaitComplete()
            }

            verify(getVideoNodesUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke stops after the tapped video when the caller wants no rebuild`() =
        runTest {
            underTest(launchSource(rebuildPlaylist = false)).test {
                awaitItem()
                awaitComplete()
            }

            verify(getVideoNodesUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke gathers the siblings a VideoBrowse launch sits among`() = runTest {
        val source = launchSource()

        underTest(source).test { cancelAndIgnoreRemainingEvents() }

        verify(getVideoNodesUseCase).invoke(source.sortOrder)
    }

    @Test
    fun `test that invoke gathers the siblings a Search launch sits among`() = runTest {
        whenever(getVideoNodesByHandlesUseCase(any())).thenReturn(emptyList())
        val source = launchSource(sourceType = VideoPlayerLaunchSourceType.Search)
            .copy(searchedItems = listOf(1L, 2L))

        underTest(source).test { cancelAndIgnoreRemainingEvents() }

        verify(getVideoNodesByHandlesUseCase).invoke(listOf(1L, 2L))
    }

    @Test
    fun `test that invoke follows the media discovery setting into sub-folders`() = runTest {
        whenever(monitorSubFolderMediaDiscoverySettingsUseCase()).thenReturn(flowOf(false))
        whenever(
            getVideosBySearchTypeUseCase(any(), any(), any(), any())
        ).thenReturn(emptyList())
        val source = launchSource(
            sourceType = VideoPlayerLaunchSourceType.MediaDiscovery,
            parentHandle = 99L,
        )

        underTest(source).test { cancelAndIgnoreRemainingEvents() }

        // The queue has to cover the same ground the grid behind it showed.
        verify(getVideosBySearchTypeUseCase).invoke(
            handle = 99L,
            searchString = "*",
            recursive = false,
            order = source.sortOrder,
        )
    }

    @Test
    fun `test that invoke starts the streaming server when it is not running`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)
        val nodes = listOf(videoNode(TAPPED_HANDLE))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(launchSource()).test {
                awaitItem()
                // Ownership goes out before the siblings are resolved, not with the finished
                // queue: a player closed in between would otherwise never learn it owns the
                // server.
                assertThat(awaitItem().startedStreamingServer).isTrue()
                assertThat(awaitItem().startedStreamingServer).isTrue()
                awaitComplete()
            }
        }
        verify(megaApiHttpServerStartUseCase).invoke()
    }

    @Test
    fun `test that invoke hands the streaming server over before the siblings resolve`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)
        // Every sibling is dropped, so the queue never reaches a second item. The hand-over still
        // has to arrive, or nothing is left to stop the server this build started.
        val nodes = listOf(videoNode(TAPPED_HANDLE, isTakenDown = true))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        underTest(launchSource()).test {
            awaitItem()
            val handOver = awaitItem()
            assertThat(handOver.startedStreamingServer).isTrue()
            assertThat(handOver.mediaItems).hasSize(1)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke leaves a streaming server someone else started alone`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(1)
        val nodes = listOf(videoNode(TAPPED_HANDLE))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(launchSource()).test {
                awaitItem()
                assertThat(awaitItem().startedStreamingServer).isFalse()
                awaitComplete()
            }
        }
        verify(megaApiHttpServerStartUseCase, never()).invoke()
    }

    @Test
    fun `test that the full queue keeps the item the tapped video started on`() = runTest {
        val firstItem = mock<MediaItem>()
        whenever(videoNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), any()))
            .thenReturn(firstItem)
        val nodes = listOf(videoNode(1L), videoNode(TAPPED_HANDLE), videoNode(3L))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(launchSource()).test {
                awaitItem()
                val full = awaitItem()

                // What the player needs is the media id it is already on, sitting at the index it
                // is told to start from; reusing the item the first emission was built with is
                // how the builder guarantees it.
                assertThat(full.mediaItems).hasSize(3)
                assertThat(full.mediaItems[1]).isSameInstanceAs(firstItem)
                assertThat(full.currentIndex).isEqualTo(1)
                awaitComplete()
            }
        }
    }

    @Test
    fun `test that the full queue puts the tapped video first when it is not among the siblings`() =
        runTest {
            val firstItem = mock<MediaItem>()
            whenever(videoNodeToMediaItemMapper(any<Long>(), any<Uri>(), anyOrNull(), any()))
                .thenReturn(firstItem)
            val nodes = listOf(videoNode(1L), videoNode(3L))
            whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

            Mockito.mockStatic(Uri::class.java).use {
                val parsedUri = mock<Uri>()
                whenever(Uri.parse(any())).thenReturn(parsedUri)

                underTest(launchSource()).test {
                    awaitItem()
                    val full = awaitItem()

                    assertThat(full.mediaItems).hasSize(3)
                    assertThat(full.mediaItems[0]).isSameInstanceAs(firstItem)
                    assertThat(full.currentIndex).isEqualTo(0)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that a taken down video is left out of the queue`() = runTest {
        val nodes = listOf(videoNode(TAPPED_HANDLE), videoNode(5L, isTakenDown = true))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(launchSource()).test {
                awaitItem()
                assertThat(awaitItem().mediaItems).hasSize(1)
                awaitComplete()
            }
        }
        verify(getLocalLinkFromMegaApiUseCase, never()).invoke(5L)
    }

    @Test
    fun `test that a sensitive video is left out when a paid account hides hidden items`() =
        runTest {
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
            val paid = paidAccount()
            whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(paid))
            val nodes = listOf(videoNode(TAPPED_HANDLE), videoNode(5L, isMarkedSensitive = true))
            whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

            Mockito.mockStatic(Uri::class.java).use {
                val parsedUri = mock<Uri>()
                whenever(Uri.parse(any())).thenReturn(parsedUri)

                underTest(launchSource()).test {
                    awaitItem()
                    assertThat(awaitItem().mediaItems).hasSize(1)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that a sensitive video is kept when the account cannot hide items`() = runTest {
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(AccountDetail()))
        val nodes = listOf(videoNode(TAPPED_HANDLE), videoNode(5L, isMarkedSensitive = true))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(launchSource()).test {
                awaitItem()
                // Hiding is a paid feature; a free account has nothing to filter by.
                assertThat(awaitItem().mediaItems).hasSize(2)
                awaitComplete()
            }
        }
    }

    @Test
    fun `test that a video whose stream cannot be resolved is left out of the queue`() = runTest {
        val nodes = listOf(videoNode(TAPPED_HANDLE), videoNode(5L))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)
        whenever(getLocalLinkFromMegaApiUseCase(5L)).thenReturn(null)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(launchSource()).test {
                awaitItem()
                assertThat(awaitItem().mediaItems).hasSize(1)
                awaitComplete()
            }
        }
    }

    @Test
    fun `test that the tapped video keeps playing when every sibling is filtered out`() = runTest {
        val nodes = listOf(videoNode(TAPPED_HANDLE, isTakenDown = true))
        whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

        underTest(launchSource()).test {
            awaitItem()
            // Nothing follows: an empty sibling search says the video has no queue, not that it
            // should stop. The server was already running here, so there is no hand-over either.
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke gathers the siblings under the folder a launch names`() = runTest {
        val parent = mock<TypedVideoNode> { on { id }.thenReturn(NodeId(PARENT_HANDLE)) }
        whenever(getVideoNodeByHandleUseCase(PARENT_HANDLE)).thenReturn(parent)
        val nodes = listOf(videoNode(TAPPED_HANDLE))
        whenever(getVideoNodesByParentHandleUseCase(any(), any())).thenReturn(nodes)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)

            underTest(
                launchSource(
                    sourceType = VideoPlayerLaunchSourceType.FileBrowser,
                    parentHandle = PARENT_HANDLE,
                )
            ).test {
                awaitItem()
                assertThat(awaitItem().mediaItems).hasSize(1)
                awaitComplete()
            }
        }
        verify(getVideoNodesByParentHandleUseCase)(
            parentHandle = PARENT_HANDLE,
            order = SortOrder.ORDER_DEFAULT_ASC,
        )
    }

    @Test
    fun `test that invoke falls back to the root folder when the launch names no parent`() =
        runTest {
            val root = mock<TypedVideoNode> { on { id }.thenReturn(NodeId(ROOT_HANDLE)) }
            whenever(getRootNodeUseCase()).thenReturn(root)
            whenever(getVideoNodesByParentHandleUseCase(any(), any())).thenReturn(emptyList())

            underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.FileBrowser)).test {
                awaitItem()
                awaitComplete()
            }

            verify(getVideoNodesByParentHandleUseCase)(
                parentHandle = ROOT_HANDLE,
                order = SortOrder.ORDER_DEFAULT_ASC,
            )
        }

    @Test
    fun `test that invoke hides sensitive videos when the hidden items setting cannot be read`() =
        runTest {
            whenever(monitorShowHiddenItemsUseCase())
                .thenReturn(flow { throw IllegalStateException() })
            // Hiding is a paid feature, so the account has to be able to hide before the failed
            // setting read decides anything.
            val paid = paidAccount()
            whenever(monitorAccountDetailUseCase()).thenReturn(flowOf(paid))
            val nodes = listOf(videoNode(TAPPED_HANDLE), videoNode(3L, isMarkedSensitive = true))
            whenever(getVideoNodesUseCase(any())).thenReturn(nodes)

            Mockito.mockStatic(Uri::class.java).use {
                val parsedUri = mock<Uri>()
                whenever(Uri.parse(any())).thenReturn(parsedUri)

                underTest(launchSource()).test {
                    awaitItem()
                    // Failing open would be this filter putting back the very content it exists
                    // to keep out of sight.
                    assertThat(awaitItem().mediaItems).hasSize(1)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that invoke gathers the offline siblings under the folder a launch names`() =
        runTest {
            val tapped = mock<MediaItem>()
            val sibling = mock<MediaItem>()
            whenever(getOfflineNodesByParentIdUseCase(OFFLINE_PARENT_ID, null)).thenReturn(
                listOf(offlineNode(TAPPED_HANDLE), offlineNode(OFFLINE_SIBLING_HANDLE))
            )
            whenever(videoNodeToMediaItemMapper(eq(TAPPED_HANDLE), any<Uri>(), anyOrNull(), any()))
                .thenReturn(tapped)
            whenever(videoNodeToMediaItemMapper(eq(OFFLINE_SIBLING_HANDLE), any<Uri>(), anyOrNull(), any()))
                .thenReturn(sibling)

            Mockito.mockStatic(Uri::class.java).use {
                whenever(Uri.parse(any())).thenReturn(mock<Uri>())

                underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.Offline)).test {
                    awaitItem()
                    val full = awaitItem()

                    assertThat(full.mediaItems).containsExactly(tapped, sibling).inOrder()
                    assertThat(full.currentIndex).isEqualTo(0)
                    awaitComplete()
                }
            }
        }

    @Test
    fun `test that invoke leaves a non video offline file out of the queue`() = runTest {
        whenever(getOfflineNodesByParentIdUseCase(OFFLINE_PARENT_ID, null)).thenReturn(
            listOf(
                offlineNode(TAPPED_HANDLE),
                offlineNode(5L, name = "notes.pdf", extension = "pdf", isVideo = false),
                // A video the player cannot decode; VideoFileTypeInfo reads that off the extension.
                offlineNode(6L, name = "ancient.wmv", extension = "wmv"),
            )
        )

        Mockito.mockStatic(Uri::class.java).use {
            whenever(Uri.parse(any())).thenReturn(mock<Uri>())

            underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.Offline)).test {
                awaitItem()

                assertThat(awaitItem().mediaItems).hasSize(1)
                awaitComplete()
            }
        }
    }

    @Test
    fun `test that invoke does not start a streaming server for an offline launch`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)

        underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.Offline)).test {
            cancelAndIgnoreRemainingEvents()
        }

        // Offline files are read off disk; a server would be started for nothing and left running.
        verify(megaApiHttpServerStartUseCase, never())()
        verify(megaApiFolderHttpServerStartUseCase, never())()
    }

    @Test
    fun `test that invoke gathers the video files sitting beside an unzipped video`() = runTest {
        val folder = File(tempDir, "unzipped").also { it.mkdirs() }
        val tappedFile = File(folder, "a.mp4").also { it.writeText("a") }
        File(folder, "b.mkv").writeText("b")
        File(folder, "readme.txt").writeText("not a video")

        val tapped = mock<MediaItem>()
        val sibling = mock<MediaItem>()
        whenever(videoNodeToMediaItemMapper(eq(ZIP_TAPPED_HANDLE), any<Uri>(), anyOrNull(), any()))
            .thenReturn(tapped)
        whenever(videoNodeToMediaItemMapper(eq(ZIP_SIBLING_HANDLE), any<Uri>(), anyOrNull(), any()))
            .thenReturn(sibling)

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)
            // A zip entry becomes a URI through Uri.fromFile, not Uri.parse.
            whenever(Uri.fromFile(any())).thenReturn(parsedUri)

            val source = launchSource(
                sourceType = VideoPlayerLaunchSourceType.Zip,
                handle = ZIP_TAPPED_HANDLE,
                localFilePath = tappedFile.absolutePath,
            )
            underTest(source).test {
                awaitItem()
                val full = awaitItem()

                // readme.txt is left out by extension — a zip folder carries no node to ask.
                assertThat(full.mediaItems).containsExactly(tapped, sibling)
                awaitComplete()
            }
        }
    }

    @Test
    fun `test that invoke does not start a streaming server for a zip launch`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)
        val folder = File(tempDir, "zip-no-server").also { it.mkdirs() }
        val tappedFile = File(folder, "a.mp4").also { it.writeText("a") }

        Mockito.mockStatic(Uri::class.java).use {
            val parsedUri = mock<Uri>()
            whenever(Uri.parse(any())).thenReturn(parsedUri)
            whenever(Uri.fromFile(any())).thenReturn(parsedUri)

            val source = launchSource(
                sourceType = VideoPlayerLaunchSourceType.Zip,
                handle = ZIP_TAPPED_HANDLE,
                localFilePath = tappedFile.absolutePath,
            )
            underTest(source).test { cancelAndIgnoreRemainingEvents() }
        }

        // An unzipped video is already on disk, same as an offline one.
        verify(megaApiHttpServerStartUseCase, never())()
        verify(megaApiFolderHttpServerStartUseCase, never())()
    }

    @Test
    fun `test that invoke keeps a zip launch on its own when it carries no local path`() = runTest {
        underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.Zip)).test {
            awaitItem()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke gathers the folder link children under the root when no parent is named`() =
        runTest {
            stubFolderLinkChildren(emptyList())

            underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.FolderLink)).test {
                cancelAndIgnoreRemainingEvents()
            }

            verify(getVideosByParentHandleFromMegaApiFolderUseCase)(
                parentHandle = ROOT_HANDLE,
                order = SortOrder.ORDER_DEFAULT_ASC,
            )
        }

    @Test
    fun `test that invoke gathers the folder link children under the parent a launch names`() =
        runTest {
            val parent = folderNode(PARENT_HANDLE)
            whenever(getParentNodeFromMegaApiFolderUseCase(PARENT_HANDLE)).thenReturn(parent)
            whenever(getVideosByParentHandleFromMegaApiFolderUseCase(any(), any()))
                .thenReturn(emptyList())

            val source = launchSource(
                sourceType = VideoPlayerLaunchSourceType.FolderLink,
                parentHandle = PARENT_HANDLE,
            )
            underTest(source).test { cancelAndIgnoreRemainingEvents() }

            verify(getVideosByParentHandleFromMegaApiFolderUseCase)(
                parentHandle = PARENT_HANDLE,
                order = SortOrder.ORDER_DEFAULT_ASC,
            )
        }

    @Test
    fun `test that invoke asks the folder API for a stream when the folder link is not logged in`() =
        runTest {
            whenever(hasCredentialsUseCase()).thenReturn(false)
            stubFolderLinkChildren(listOf(videoNode(TAPPED_HANDLE)))

            Mockito.mockStatic(Uri::class.java).use {
                whenever(Uri.parse(any())).thenReturn(mock<Uri>())

                underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.FolderLink)).test {
                    cancelAndIgnoreRemainingEvents()
                }
            }

            // Logged out, only the folder instance holds the node, so only it can hand out a link.
            verify(getLocalFolderLinkFromMegaApiFolderUseCase)(TAPPED_HANDLE)
            verify(getLocalFolderLinkFromMegaApiUseCase, never())(any())
        }

    @Test
    fun `test that invoke asks the main API for a stream when the folder link is logged in`() =
        runTest {
            stubFolderLinkChildren(listOf(videoNode(TAPPED_HANDLE)))

            Mockito.mockStatic(Uri::class.java).use {
                whenever(Uri.parse(any())).thenReturn(mock<Uri>())

                underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.FolderLink)).test {
                    cancelAndIgnoreRemainingEvents()
                }
            }

            verify(getLocalFolderLinkFromMegaApiUseCase)(TAPPED_HANDLE)
            verify(getLocalFolderLinkFromMegaApiFolderUseCase, never())(any())
        }

    @Test
    fun `test that invoke starts the folder API server when the folder link is not logged in`() =
        runTest {
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(megaApiFolderHttpServerIsRunningUseCase()).thenReturn(0)
            whenever(getRootNodeFromMegaApiFolderUseCase()).thenReturn(null)

            underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.FolderLink)).test {
                awaitItem()
                // Ownership goes out before the siblings resolve, so it is not lost if the player
                // is closed while they are still being fetched.
                assertThat(awaitItem().startedStreamingServer).isTrue()
                awaitComplete()
            }

            verify(megaApiFolderHttpServerStartUseCase)()
            verify(megaApiHttpServerStartUseCase, never())()
        }

    @Test
    fun `test that invoke starts the main server when the folder link is logged in`() = runTest {
        whenever(megaApiHttpServerIsRunningUseCase()).thenReturn(0)
        whenever(getRootNodeFromMegaApiFolderUseCase()).thenReturn(null)

        underTest(launchSource(sourceType = VideoPlayerLaunchSourceType.FolderLink)).test {
            cancelAndIgnoreRemainingEvents()
        }

        verify(megaApiHttpServerStartUseCase)()
        verify(megaApiFolderHttpServerStartUseCase, never())()
    }

    /** Built on its own line: a mock stubbed inside `thenReturn` breaks the outer stubbing. */
    private fun folderNode(handle: Long) = mock<FileNode> {
        on { id }.thenReturn(NodeId(handle))
    }

    private suspend fun stubFolderLinkChildren(children: List<TypedVideoNode>) {
        val root = folderNode(ROOT_HANDLE)
        whenever(getRootNodeFromMegaApiFolderUseCase()).thenReturn(root)
        whenever(getVideosByParentHandleFromMegaApiFolderUseCase(any(), any()))
            .thenReturn(children)
    }

    private companion object {
        const val TAPPED_HANDLE = 2L
        const val PARENT_HANDLE = 77L
        const val ROOT_HANDLE = 99L
        const val OFFLINE_PARENT_ID = 42
        const val OFFLINE_SIBLING_HANDLE = 5L
        const val FIRST_EXTERNAL_URI = "content://provider/first.mp4"
        const val SECOND_EXTERNAL_URI = "content://provider/second.mp4"

        /** A zip entry's id is its file name's hash, which is what the builder keys it on. */
        val ZIP_TAPPED_HANDLE = "a.mp4".hashCode().toLong()
        val ZIP_SIBLING_HANDLE = "b.mkv".hashCode().toLong()

        /** Stands in for the real name classifier, which is not available in a JVM test. */
        val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm")
    }
}
