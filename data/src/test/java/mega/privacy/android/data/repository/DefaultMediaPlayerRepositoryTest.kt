package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.gateway.preferences.MediaPlayerPreferencesGateway
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.audios.TypedAudioNodeMapper
import mega.privacy.android.data.mapper.mediaplayer.RepeatToggleModeMapper
import mega.privacy.android.data.mapper.mediaplayer.SubtitleFileInfoMapper
import mega.privacy.android.data.mapper.node.FileNodeMapper
import mega.privacy.android.data.mapper.search.MegaSearchFilterMapper
import mega.privacy.android.data.mapper.videos.TypedVideoNodeMapper
import mega.privacy.android.data.repository.files.LocalNodeFileFinder
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.entity.mediaplayer.PlaybackInformation
import mega.privacy.android.domain.entity.mediaplayer.RepeatToggleMode
import mega.privacy.android.domain.entity.mediaplayer.SubtitleFileInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedAudioNode
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.repository.MediaPlayerRepository
import nz.mega.sdk.MegaCancelToken
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSearchFilter
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.util.stream.Stream

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DefaultMediaPlayerRepositoryTest {
    private lateinit var underTest: MediaPlayerRepository

    private val megaApi = mock<MegaApiGateway>()
    private val megaApiFolder = mock<MegaApiFolderGateway>()
    private val localNodeFileFinder = mock<LocalNodeFileFinder>()
    private val sortOrderIntMapper = mock<SortOrderIntMapper>()
    private val appPreferencesGateway = mock<AppPreferencesGateway>()
    private val subtitleFileInfoMapper = mock<SubtitleFileInfoMapper>()
    private val mediaPlayerPreferencesGateway = mock<MediaPlayerPreferencesGateway>()
    private val megaLocalRoomGateway = mock<MegaLocalRoomGateway>()
    private val fileNodeMapper = mock<FileNodeMapper>()
    private val typedAudioNodeMapper = mock<TypedAudioNodeMapper>()
    private val typedVideoNodeMapper = mock<TypedVideoNodeMapper>()
    private val cancelTokenProvider = mock<CancelTokenProvider>()
    private val searchFilterMapper = mock<MegaSearchFilterMapper>()

    private val expectedHandle = 100L
    private val expectedMediaId: Long = 1234567
    private val expectedTotalDuration: Long = 200000
    private val expectedCurrentPosition: Long = 16000

    @BeforeAll
    fun initialise() {
        underTest = DefaultMediaPlayerRepository(
            megaApi = megaApi,
            megaApiFolder = megaApiFolder,
            megaLocalRoomGateway = megaLocalRoomGateway,
            fileNodeMapper = fileNodeMapper,
            typedAudioNodeMapper = typedAudioNodeMapper,
            typedVideoNodeMapper = typedVideoNodeMapper,
            localNodeFileFinder = localNodeFileFinder,
            sortOrderIntMapper = sortOrderIntMapper,
            appPreferencesGateway = appPreferencesGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
            subtitleFileInfoMapper = subtitleFileInfoMapper,
            mediaPlayerPreferencesGateway = mediaPlayerPreferencesGateway,
            repeatToggleModeMapper = RepeatToggleModeMapper(),
            searchFilterMapper = searchFilterMapper,
            cancelTokenProvider = cancelTokenProvider,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            megaApi,
            megaApiFolder,
            localNodeFileFinder,
            sortOrderIntMapper,
            appPreferencesGateway,
            subtitleFileInfoMapper,
            mediaPlayerPreferencesGateway,
            fileNodeMapper,
            typedAudioNodeMapper,
            typedVideoNodeMapper,
            megaLocalRoomGateway,
        )
    }

    @Test
    fun `test that getLocalFilePath returns the path of the file that matches the node fingerprint`() =
        runTest {
            val node = mock<TypedFileNode> {
                on { name } doReturn "video.mp4"
                on { size } doReturn 2048L
                on { modificationTime } doReturn 1767225600L
                on { fingerprint } doReturn "fingerprint"
            }
            whenever(
                localNodeFileFinder(
                    name = "video.mp4",
                    size = 2048L,
                    modificationTime = 1767225600L,
                    fingerprint = "fingerprint",
                )
            ).thenReturn(File("/storage/emulated/0/Movies/video.mp4"))

            assertThat(underTest.getLocalFilePath(node))
                .isEqualTo("/storage/emulated/0/Movies/video.mp4")
        }

    @Test
    fun `test that getLocalFilePath returns null when no local file matches the node fingerprint`() =
        runTest {
            val node = mock<TypedFileNode> {
                on { name } doReturn "video.mp4"
                on { size } doReturn 2048L
                on { modificationTime } doReturn 1767225600L
                on { fingerprint } doReturn "fingerprint"
            }

            assertThat(underTest.getLocalFilePath(node)).isNull()
        }

    @Test
    fun `test that updatePlayback information that there is no local data`() = runTest {
        val expectedPlaybackInfo = createPlaybackInformation()

        underTest.updatePlaybackInformation(expectedPlaybackInfo)
        whenever(
            appPreferencesGateway.monitorString(
                anyOrNull(),
                anyOrNull()
            )
        ).thenReturn(flowOf("{}"))
        val actual = underTest.monitorPlaybackTimes().firstOrNull()

        assertThat(actual?.get(expectedMediaId)?.mediaId).isEqualTo(expectedMediaId)
        assertThat(actual?.get(expectedMediaId)?.totalDuration).isEqualTo(expectedTotalDuration)
        assertThat(actual?.get(expectedMediaId)?.currentPosition).isEqualTo(expectedCurrentPosition)
    }

    @Test
    fun `test that monitorPlaybackTimes`() = runTest {
        val expectedPlaybackInfo = createPlaybackInformation()

        whenever(
            appPreferencesGateway.monitorString(
                anyOrNull(),
                anyOrNull()
            )
        ).thenReturn(
            flowOf(
                Gson().toJson(
                    mapOf(
                        Pair(
                            expectedMediaId,
                            expectedPlaybackInfo
                        )
                    )
                )
            )
        )
        val actual = underTest.monitorPlaybackTimes().firstOrNull()

        assertThat(actual?.get(expectedMediaId)?.mediaId).isEqualTo(expectedMediaId)
        assertThat(actual?.get(expectedMediaId)?.totalDuration).isEqualTo(expectedTotalDuration)
        assertThat(actual?.get(expectedMediaId)?.currentPosition).isEqualTo(expectedCurrentPosition)
    }

    @Test
    fun `test that deletePlaybackInformation that playbackInfoMap doesn't include deleted item even local data includes it`() =
        runTest {
            val expectedPlaybackInfo = createPlaybackInformation()
            val expectedDeleteMediaId: Long = 7654321
            val expectedDeleteTotalDuration: Long = 300000
            val expectedDeleteCurrentPosition: Long = 20000
            val expectedDeletePlaybackInfo = PlaybackInformation(
                expectedDeleteMediaId,
                expectedDeleteTotalDuration,
                expectedDeleteCurrentPosition
            )

            val expectedPlaybackInfoMap = mapOf(
                Pair(expectedMediaId, expectedPlaybackInfo),
                Pair(expectedDeleteMediaId, expectedDeletePlaybackInfo)
            )

            underTest.updatePlaybackInformation(expectedPlaybackInfo)
            underTest.updatePlaybackInformation(expectedDeletePlaybackInfo)
            underTest.deletePlaybackInformation(expectedDeleteMediaId)

            whenever(appPreferencesGateway.monitorString(anyOrNull(), anyOrNull())).thenReturn(
                flowOf(
                    Gson().toJson(expectedPlaybackInfoMap)
                )
            )
            val actual = underTest.monitorPlaybackTimes().firstOrNull()

            assertThat(actual?.containsKey(expectedDeleteMediaId)).isFalse()
        }

    @Test
    fun `test that clearPlaybackInformation function is invoked as expected`() =
        runTest {
            underTest.clearPlaybackInformation()
            verify(appPreferencesGateway).putString(
                "PREFERENCE_KEY_VIDEO_EXIT_TIME",
                Json.encodeToString(emptyMap<Long, PlaybackInformation>())
            )
        }

    @ParameterizedTest(name = "when audio repeatMode is {0}, the result of monitorAudioRepeatMode is {1}")
    @MethodSource("provideRepeatModeParameters")
    fun `test that the result of monitorAudioRepeatMode functions are correct`(
        repeatMode: Int,
        repeatToggleMode: RepeatToggleMode,
    ) =
        runTest {
            whenever(mediaPlayerPreferencesGateway.monitorAudioRepeatMode()).thenReturn(
                flowOf(
                    repeatMode
                )
            )
            assertThat(
                underTest.monitorAudioRepeatMode().firstOrNull()
            ).isEqualTo(repeatToggleMode)
        }

    @ParameterizedTest(name = "when video repeatMode is {0}, the result of monitorVideoRepeatMode is {1}")
    @MethodSource("provideRepeatModeParameters")
    fun `test that the result of monitorVideoRepeatMode functions are correct`(
        repeatMode: Int,
        repeatToggleMode: RepeatToggleMode,
    ) = runTest {
        whenever(mediaPlayerPreferencesGateway.monitorVideoRepeatMode()).thenReturn(
            flowOf(
                repeatMode
            )
        )
        assertThat(
            underTest.monitorVideoRepeatMode().firstOrNull()
        ).isEqualTo(repeatToggleMode)
    }

    @Test
    fun `test that getAudioNodes returns list of audio nodes`() = runTest {
        setUpMocksForGettingVideOrAudioNode(isVideo = false)
        val actual = underTest.getAudioNodes(SortOrder.ORDER_DEFAULT_DESC)

        assertThat(actual).isNotEmpty()
        assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
    }

    @Test
    fun `test that getVideoNodes returns list of video nodes`() = runTest {
        setUpMocksForGettingVideOrAudioNode(isVideo = true)
        val actual = underTest.getVideoNodes(SortOrder.ORDER_DEFAULT_DESC)

        assertThat(actual).isNotEmpty()
        assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
    }

    @Test
    fun `test that getAudioNodesByParentHandle returns list of audio nodes`() = runTest {
        setUpMocksForGettingVideOrAudioNode(
            isVideo = false,
            parentId = NodeId(expectedHandle)
        )
        val actual =
            underTest.getAudioNodesByParentHandle(expectedHandle, SortOrder.ORDER_DEFAULT_DESC)

        assertThat(actual).isNotEmpty()
        assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
    }

    @Test
    fun `test that getVideoNodesByParentHandle by parent handle returns list of video nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = true,
                parentId = NodeId(expectedHandle)
            )
            val actual =
                underTest.getVideoNodesByParentHandle(expectedHandle, SortOrder.ORDER_DEFAULT_DESC)

            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getAudiosByParentHandleFromMegaApiFolder returns list of audio nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = false,
                parentId = NodeId(expectedHandle)
            )
            val actual =
                underTest.getAudiosByParentHandleFromMegaApiFolder(
                    expectedHandle,
                    SortOrder.ORDER_DEFAULT_DESC
                )

            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getVideosByParentHandleFromMegaApiFolder by parent handle returns list of video nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = true,
                parentId = NodeId(expectedHandle)
            )
            val actual =
                underTest.getVideosByParentHandleFromMegaApiFolder(
                    expectedHandle,
                    SortOrder.ORDER_DEFAULT_DESC
                )

            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getAudioNodesFromPublicLinks returns list of audio nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = false,
                target = SearchTarget.LINKS_SHARE,
            )
            val actual = underTest.getAudioNodesFromPublicLinks(SortOrder.ORDER_DEFAULT_DESC)
            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getVideoNodesFromPublicLinks returns list of video nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = true,
                target = SearchTarget.LINKS_SHARE,
            )
            val actual = underTest.getVideoNodesFromPublicLinks(SortOrder.ORDER_DEFAULT_DESC)

            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    private suspend fun setUpMocksForGettingVideOrAudioNode(
        isVideo: Boolean,
        target: SearchTarget = SearchTarget.ROOT_NODES,
        parentId: NodeId? = null,
    ) {
        val query = ""
        val searchCategory = if (isVideo) SearchCategory.VIDEO else SearchCategory.AUDIO
        val token = mock<MegaCancelToken>()
        val filter = mock<MegaSearchFilter>()
        val megaNode = mock<MegaNode> {
            on { handle } doReturn expectedHandle
            on { duration } doReturn 100
        }
        val fileNode = mock<FileNode>()
        val typedVideoNode = mock<TypedVideoNode> {
            on { id } doReturn NodeId(expectedHandle)
        }
        val typedAudioNode = mock<TypedAudioNode> {
            on { id } doReturn NodeId(expectedHandle)
        }
        val expectedNodes = listOf(megaNode)
        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
        whenever(
            searchFilterMapper(
                searchQuery = query,
                parentHandle = parentId,
                searchTarget = target,
                searchCategory = searchCategory
            )
        ).thenReturn(filter)
        whenever(
            megaApi.searchWithFilter(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_DEFAULT_DESC),
                token
            )
        ).thenReturn(expectedNodes)
        whenever(
            megaApi.getChildren(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_DEFAULT_DESC),
                token
            )
        ).thenReturn(expectedNodes)
        whenever(
            megaApiFolder.search(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_DEFAULT_DESC),
                token
            )
        ).thenReturn(expectedNodes)
        whenever(
            megaApiFolder.getChildren(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_DEFAULT_DESC),
                token
            )
        ).thenReturn(expectedNodes)
        whenever(fileNodeMapper(megaNode, true, null)).thenReturn(fileNode)
        whenever(typedVideoNodeMapper(fileNode, 100)).thenReturn(typedVideoNode)
        whenever(typedAudioNodeMapper(fileNode, 100)).thenReturn(typedAudioNode)
    }

    @Test
    fun `test that getAudioNodesFromInShares returns list of audio nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = false,
                target = SearchTarget.INCOMING_SHARE
            )
            val actual = underTest.getAudioNodesFromInShares(SortOrder.ORDER_DEFAULT_DESC)
            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getVideoNodesFromInShares returns list of video nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = true,
                target = SearchTarget.INCOMING_SHARE
            )
            val actual = underTest.getVideoNodesFromInShares(SortOrder.ORDER_DEFAULT_DESC)

            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getAudioNodesFromOutShares returns list of audio nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = false,
                parentId = NodeId(expectedHandle),
                target = SearchTarget.OUTGOING_SHARE
            )
            val actual =
                underTest.getAudioNodesFromOutShares(expectedHandle, SortOrder.ORDER_DEFAULT_DESC)
            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that getVideoNodesFromOutShares returns list of video nodes`() =
        runTest {
            setUpMocksForGettingVideOrAudioNode(
                isVideo = true,
                parentId = NodeId(expectedHandle),
                target = SearchTarget.OUTGOING_SHARE
            )
            val actual =
                underTest.getVideoNodesFromOutShares(expectedHandle, SortOrder.ORDER_DEFAULT_DESC)

            assertThat(actual).isNotEmpty()
            assertThat(actual[0].id.longValue).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that megaApiHttpServerStop invokes repository function`() = runTest {
        underTest.megaApiHttpServerStop()
        verify(megaApi).httpServerStop()
    }

    @Test
    fun `test that megaApiFolderHttpServerStop invokes repository function`() = runTest {
        underTest.megaApiFolderHttpServerStop()
        verify(megaApiFolder).httpServerStop()
    }

    @Test
    fun `test that megaApiHttpServerStart invokes repository function`() = runTest {
        underTest.megaApiHttpServerStart()
        verify(megaApi).httpServerStart()
    }

    @Test
    fun `test that megaApiFolderHttpServerStart invokes repository function`() = runTest {
        underTest.megaApiFolderHttpServerStart()
        verify(megaApiFolder).httpServerStart()
    }

    @Test
    fun `test that megaApiHttpServerIsRunning invokes repository function`() = runTest {
        underTest.megaApiHttpServerIsRunning()
        verify(megaApi).httpServerIsRunning()
    }

    @Test
    fun `test that megaApiFolderHttpServerIsRunning invokes repository function`() = runTest {
        underTest.megaApiFolderHttpServerIsRunning()
        verify(megaApiFolder).httpServerIsRunning()
    }

    @Test
    fun `test that megaApiHttpServerSetMaxBufferSize invokes repository function`() = runTest {
        val bufferSize = 100
        underTest.megaApiHttpServerSetMaxBufferSize(bufferSize)
        verify(megaApi).httpServerSetMaxBufferSize(bufferSize)
    }

    @Test
    fun `test that megaApiFolderHttpServerSetMaxBufferSize invokes repository function`() =
        runTest {
            val bufferSize = 100
            underTest.megaApiFolderHttpServerSetMaxBufferSize(bufferSize)
            verify(megaApiFolder).httpServerSetMaxBufferSize(bufferSize)
        }


    /**
     * Provides parameters for the test that the result of monitorAudioRepeatMode
     *
     * The parameters:
     * 1. Int value of repeat mode
     * 2. RepeatToggleMode
     */
    private fun provideRepeatModeParameters() = Stream.of(
        Arguments.of(RepeatToggleMode.REPEAT_ALL.ordinal, RepeatToggleMode.REPEAT_ALL),
        Arguments.of(RepeatToggleMode.REPEAT_NONE.ordinal, RepeatToggleMode.REPEAT_NONE),
        Arguments.of(RepeatToggleMode.REPEAT_ONE.ordinal, RepeatToggleMode.REPEAT_ONE),
    )

    private fun createPlaybackInformation() = PlaybackInformation(
        mediaId = expectedMediaId,
        totalDuration = expectedTotalDuration,
        currentPosition = expectedCurrentPosition
    )

    @Test
    fun `test that deletePlaybackInfo of megaLocalRoomGateway is invoked`() = runTest {
        underTest.deleteMediaPlaybackInfo(expectedHandle)
        verify(megaLocalRoomGateway).deletePlaybackInfo(expectedHandle)
    }

    @Test
    fun `test that deleteMediaPlaybackInfo drops the cached audio info when the handle matches`() =
        runTest {
            val playbackInfo = mock<MediaPlaybackInfo> {
                on { mediaHandle }.thenReturn(expectedHandle)
            }
            underTest.updateAudioPlaybackInfo(playbackInfo)

            underTest.deleteMediaPlaybackInfo(expectedHandle)
            underTest.saveAudioPlaybackInfo()

            verify(megaLocalRoomGateway, never()).insertOrUpdatePlaybackInfo(any())
        }

    @Test
    fun `test that deleteMediaPlaybackInfo keeps the cached audio info when another handle is deleted`() =
        runTest {
            val playbackInfo = mock<MediaPlaybackInfo> {
                on { mediaHandle }.thenReturn(expectedHandle)
            }
            underTest.updateAudioPlaybackInfo(playbackInfo)

            underTest.deleteMediaPlaybackInfo(expectedHandle + 1)
            underTest.saveAudioPlaybackInfo()

            verify(megaLocalRoomGateway).insertOrUpdatePlaybackInfo(playbackInfo)
        }

    @Test
    fun `test that getLegacyVideoPlaybackInfos maps the stored record to video playback infos`() =
        runTest {
            whenever(appPreferencesGateway.monitorString(anyOrNull(), anyOrNull())).thenReturn(
                flowOf(Gson().toJson(mapOf(expectedMediaId to createPlaybackInformation())))
            )

            val actual = underTest.getLegacyVideoPlaybackInfos()

            assertThat(actual).containsExactly(
                MediaPlaybackInfo(
                    mediaHandle = expectedMediaId,
                    totalDuration = expectedTotalDuration,
                    currentPosition = expectedCurrentPosition,
                    mediaType = MediaType.Video,
                )
            )
        }

    @Test
    fun `test that getLegacyVideoPlaybackInfos maps records with no progress without filtering them`() =
        runTest {
            val zeroPosition = createPlaybackInformation().copy(currentPosition = 0)
            whenever(appPreferencesGateway.monitorString(anyOrNull(), anyOrNull())).thenReturn(
                flowOf(Gson().toJson(mapOf(expectedMediaId to zeroPosition)))
            )

            assertThat(underTest.getLegacyVideoPlaybackInfos()).hasSize(1)
        }

    @Test
    fun `test that getLegacyVideoPlaybackInfos rethrows when the record cannot be read`() =
        runTest {
            whenever(appPreferencesGateway.monitorString(anyOrNull(), anyOrNull()))
                .thenReturn(flow { throw RuntimeException("read failed") })

            assertThrows<RuntimeException> { underTest.getLegacyVideoPlaybackInfos() }
        }

    @Test
    fun `test that getLegacyVideoPlaybackInfos returns null when the record is unreadable`() =
        runTest {
            whenever(appPreferencesGateway.monitorString(anyOrNull(), anyOrNull()))
                .thenReturn(flowOf("not json at all"))

            assertThat(underTest.getLegacyVideoPlaybackInfos()).isNull()
        }

    @Test
    fun `test that getLegacyVideoPlaybackInfos returns null when the record is absent`() = runTest {
        whenever(appPreferencesGateway.monitorString(anyOrNull(), anyOrNull()))
            .thenReturn(flowOf(null))

        assertThat(underTest.getLegacyVideoPlaybackInfos()).isNull()
    }

    @Test
    fun `test that isVideoPlaybackInfoMigrated rethrows when the flag cannot be read`() = runTest {
        whenever(appPreferencesGateway.monitorBoolean(anyOrNull(), anyOrNull()))
            .thenReturn(flow { throw RuntimeException("read failed") })

        assertThrows<RuntimeException> { underTest.isVideoPlaybackInfoMigrated() }
    }

    @Test
    fun `test that insertMigratedVideoPlaybackInfos delegates to megaLocalRoomGateway`() = runTest {
        val infos = listOf(mock<MediaPlaybackInfo>())

        underTest.insertMigratedVideoPlaybackInfos(infos)

        verify(megaLocalRoomGateway).insertMigratedPlaybackInfos(infos)
    }

    @Test
    fun `test that isVideoPlaybackInfoMigrated returns the stored flag`() = runTest {
        whenever(appPreferencesGateway.monitorBoolean(anyOrNull(), any())).thenReturn(flowOf(true))

        assertThat(underTest.isVideoPlaybackInfoMigrated()).isTrue()
    }

    @Test
    fun `test that isVideoPlaybackInfoMigrated returns false when the flag has never been set`() =
        runTest {
            whenever(appPreferencesGateway.monitorBoolean(anyOrNull(), any()))
                .thenReturn(flowOf(false))

            assertThat(underTest.isVideoPlaybackInfoMigrated()).isFalse()
        }

    @Test
    fun `test that setVideoPlaybackInfoMigrated stores the flag`() = runTest {
        underTest.setVideoPlaybackInfoMigrated()

        verify(appPreferencesGateway).putBoolean(any(), eq(true))
    }

    @Test
    fun `test that clearAllPlaybackInfos of megaLocalRoomGateway is invoked`() = runTest {
        underTest.clearAllPlaybackInfos()
        verify(megaLocalRoomGateway).clearAllPlaybackInfos()
    }

    @Test
    fun `test that saveAudioPlaybackInfo does not persist anything after clearAllPlaybackInfos`() =
        runTest {
            val playbackInfo = mock<MediaPlaybackInfo> {
                on { mediaHandle }.thenReturn(expectedHandle)
            }
            underTest.updateAudioPlaybackInfo(playbackInfo)

            underTest.clearAllPlaybackInfos()
            underTest.saveAudioPlaybackInfo()

            verify(megaLocalRoomGateway, never()).insertOrUpdatePlaybackInfo(any())
        }

    @Test
    fun `test that insertOrUpdatePlaybackInfo of megaLocalRoomGateway is invoked`() = runTest {
        val playbackInfo = mock<MediaPlaybackInfo> {
            on { mediaHandle }.thenReturn(expectedHandle)
        }
        underTest.updateAudioPlaybackInfo(playbackInfo)
        underTest.saveAudioPlaybackInfo()
        verify(megaLocalRoomGateway).insertOrUpdatePlaybackInfo(playbackInfo)
    }

    @Test
    fun `test that insertOrUpdatePlaybackInfo of megaLocalRoomGateway is not invoked when media handle is -1`() =
        runTest {
            val playbackInfo = mock<MediaPlaybackInfo> {
                on { mediaHandle }.thenReturn(-1)
            }
            underTest.updateAudioPlaybackInfo(playbackInfo)
            underTest.saveAudioPlaybackInfo()
            verify(megaLocalRoomGateway, never()).insertOrUpdatePlaybackInfo(any())
        }

    @Test
    fun `test that updateAndPersistPlaybackInfo persists the playback info immediately`() =
        runTest {
            val playbackInfo = mock<MediaPlaybackInfo> {
                on { mediaHandle }.thenReturn(expectedHandle)
            }
            underTest.updateAndPersistPlaybackInfo(playbackInfo)
            verify(megaLocalRoomGateway).insertOrUpdatePlaybackInfo(playbackInfo)
        }

    @Test
    fun `test that updateAndPersistPlaybackInfo does not persist when media handle is -1`() =
        runTest {
            val playbackInfo = mock<MediaPlaybackInfo> {
                on { mediaHandle }.thenReturn(-1)
            }
            underTest.updateAndPersistPlaybackInfo(playbackInfo)
            verify(megaLocalRoomGateway, never()).insertOrUpdatePlaybackInfo(any())
        }

    @Test
    fun `test that getMediaPlaybackInfo returns as expected`() = runTest {
        val expectedPlaybackInfo = mock<MediaPlaybackInfo> {
            on { mediaHandle }.thenReturn(expectedHandle)
        }
        whenever(megaLocalRoomGateway.getMediaPlaybackInfo(expectedHandle)).thenReturn(
            expectedPlaybackInfo
        )

        val actual = underTest.getMediaPlaybackInfo(expectedHandle)

        assertThat(actual).isEqualTo(expectedPlaybackInfo)
        verify(megaLocalRoomGateway).getMediaPlaybackInfo(expectedHandle)
    }

    @Test
    fun `test that getMediaPlaybackSpeed returns as expected`() = runTest {
        val expectedPlaybackSpeed = MediaPlaybackSpeed(
            mediaHandle = expectedHandle,
            speed = 1.5f,
            mediaType = MediaType.Audio,
        )
        whenever(megaLocalRoomGateway.getMediaPlaybackSpeed(expectedHandle)).thenReturn(
            expectedPlaybackSpeed
        )

        val actual = underTest.getMediaPlaybackSpeed(expectedHandle)

        assertThat(actual).isEqualTo(expectedPlaybackSpeed)
    }

    @Test
    fun `test that insertOrUpdateMediaPlaybackSpeed delegates to the gateway`() = runTest {
        val playbackSpeed = MediaPlaybackSpeed(
            mediaHandle = expectedHandle,
            speed = 1.5f,
            mediaType = MediaType.Audio,
        )

        underTest.insertOrUpdateMediaPlaybackSpeed(playbackSpeed)

        verify(megaLocalRoomGateway).insertOrUpdateMediaPlaybackSpeed(playbackSpeed)
    }

    @Test
    fun `test that deleteMediaPlaybackSpeed delegates to the gateway`() = runTest {
        underTest.deleteMediaPlaybackSpeed(expectedHandle)

        verify(megaLocalRoomGateway).deleteMediaPlaybackSpeed(expectedHandle)
    }

    @Test
    fun `test that clearAllMediaPlaybackSpeeds delegates to the gateway`() = runTest {
        underTest.clearAllMediaPlaybackSpeeds()

        verify(megaLocalRoomGateway).clearAllMediaPlaybackSpeeds()
    }

    @Test
    fun `test that getSubtitleFileInfoList does not create a local link for any file`() =
        runTest {
            val token = mock<MegaCancelToken>()
            val filter = mock<MegaSearchFilter>()
            val megaNode = mock<MegaNode> {
                on { handle } doReturn expectedHandle
                on { name } doReturn "subtitle.srt"
            }
            val subtitleFileInfo = mock<SubtitleFileInfo>()
            whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
            whenever(
                searchFilterMapper(
                    searchQuery = ".srt",
                    parentHandle = null,
                    searchTarget = SearchTarget.ROOT_NODES,
                    searchCategory = SearchCategory.ALL,
                )
            ).thenReturn(filter)
            whenever(
                megaApi.searchWithFilter(
                    filter,
                    sortOrderIntMapper(SortOrder.ORDER_DEFAULT_DESC),
                    token
                )
            ).thenReturn(listOf(megaNode))
            whenever(megaApi.isSensitiveInherited(megaNode)).thenReturn(false)
            whenever(
                subtitleFileInfoMapper(
                    id = expectedHandle,
                    name = "subtitle.srt",
                    parentName = null,
                    isMarkedSensitive = false,
                    isSensitiveInherited = false,
                )
            ).thenReturn(subtitleFileInfo)

            val actual = underTest.getSubtitleFileInfoList(".srt")

            assertThat(actual).containsExactly(subtitleFileInfo)
            verify(megaApi, never()).httpServerGetLocalLink(any())
        }

    @Test
    fun `test that getSubtitleFileLocalLink returns the local link of the node`() = runTest {
        val megaNode = mock<MegaNode>()
        val link = "http://127.0.0.1:4443/abc/subtitle.srt"
        whenever(megaApi.getMegaNodeByHandle(expectedHandle)).thenReturn(megaNode)
        whenever(megaApi.httpServerGetLocalLink(megaNode)).thenReturn(link)

        assertThat(underTest.getSubtitleFileLocalLink(expectedHandle)).isEqualTo(link)
    }

    @Test
    fun `test that getSubtitleFileLocalLink returns null when the node does not exist`() =
        runTest {
            whenever(megaApi.getMegaNodeByHandle(expectedHandle)).thenReturn(null)

            assertThat(underTest.getSubtitleFileLocalLink(expectedHandle)).isNull()
            verify(megaApi, never()).httpServerGetLocalLink(any())
        }
}
