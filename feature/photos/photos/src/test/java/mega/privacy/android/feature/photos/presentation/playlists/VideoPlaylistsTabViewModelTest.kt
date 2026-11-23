package mega.privacy.android.feature.photos.presentation.playlists

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.videosection.SystemVideoPlaylist
import mega.privacy.android.domain.entity.videosection.UserVideoPlaylist
import mega.privacy.android.domain.entity.videosection.VideoPlaylist
import mega.privacy.android.domain.exception.account.PlaylistNameValidationException
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.photos.GetNextDefaultAlbumNameUseCase
import mega.privacy.android.domain.usecase.videosection.CreateVideoPlaylistUseCase
import mega.privacy.android.domain.usecase.videosection.GetVideoPlaylistsUseCase
import mega.privacy.android.domain.usecase.videosection.MonitorVideoPlaylistSetsUpdateUseCase
import mega.privacy.android.domain.usecase.videosection.RemoveVideoPlaylistsUseCase
import mega.privacy.android.domain.usecase.videosection.UpdateVideoPlaylistTitleUseCase
import mega.privacy.android.feature.photos.mapper.VideoPlaylistTitleValidationErrorMessageMapper
import mega.privacy.android.feature.photos.mapper.VideoPlaylistUiEntityMapper
import mega.privacy.android.feature.photos.presentation.playlists.model.VideoPlaylistUiEntity
import mega.privacy.android.feature_flags.AppFeatures
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import mega.privacy.android.domain.usecase.network.IsOfflineModeEnabledUseCase
import org.junit.jupiter.params.provider.CsvSource
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.eq
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import mega.privacy.mobile.analytics.event.MediaScreenVideoPlaylistDeletedEvent
import mega.privacy.mobile.analytics.event.MediaScreenVideoPlaylistRenamedEvent
import mega.privacy.mobile.analytics.event.MediaScreenVideoPlaylistsBulkDeletedEvent
import mega.privacy.mobile.analytics.event.PlaylistCreatedSuccessfullyEvent
import kotlin.time.Duration.Companion.minutes

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class VideoPlaylistsTabViewModelTest {
    private lateinit var underTest: VideoPlaylistsTabViewModel

    private val getVideoPlaylistsUseCase = mock<GetVideoPlaylistsUseCase>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val monitorVideoPlaylistSetsUpdateUseCase =
        mock<MonitorVideoPlaylistSetsUpdateUseCase>()
    private val videoPlaylistUiEntityMapper = mock<VideoPlaylistUiEntityMapper>()
    private val setCloudSortOrderUseCase = mock<SetCloudSortOrder>()
    private val monitorSortCloudOrderUseCase = mock<MonitorSortCloudOrderUseCase>()
    private val removeVideoPlaylistsUseCase = mock<RemoveVideoPlaylistsUseCase>()
    private val nodeSortConfigurationUiMapper = NodeSortConfigurationUiMapper()
    private val videoPlaylistTitleValidationErrorMessageMapper =
        mock<VideoPlaylistTitleValidationErrorMessageMapper>()
    private val updateVideoPlaylistTitleUseCase = mock<UpdateVideoPlaylistTitleUseCase>()
    private val createVideoPlaylistUseCase = mock<CreateVideoPlaylistUseCase>()
    private val getNextDefaultAlbumNameUseCase = mock<GetNextDefaultAlbumNameUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val isOfflineModeEnabledUseCase = mock<IsOfflineModeEnabledUseCase>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    private val expectedId = NodeId(1L)
    private val expectedPlaylist = VideoPlaylistUiEntity(
        id = expectedId,
        title = "Playlist 1",
        cover = null,
        creationTime = 1L,
        modificationTime = 1L,
        thumbnailList = null,
        numberOfVideos = 0,
        totalDuration = "",
        isSelected = false,
        isSystemVideoPlayer = false
    )

    private val sortOrderFlow = MutableStateFlow(SortOrder.ORDER_MODIFICATION_DESC)

    @BeforeEach
    fun setUp() {
        stubHiddenNodes(isHiddenNodesEnabled = false, isShowHiddenItems = false)
        underTest = createViewModel()
    }

    private fun createViewModel() = VideoPlaylistsTabViewModel(
        getVideoPlaylistsUseCase = getVideoPlaylistsUseCase,
        monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
        monitorVideoPlaylistSetsUpdateUseCase = monitorVideoPlaylistSetsUpdateUseCase,
        videoPlaylistUiEntityMapper = videoPlaylistUiEntityMapper,
        setCloudSortOrderUseCase = setCloudSortOrderUseCase,
        nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
        monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
        removeVideoPlaylistsUseCase = removeVideoPlaylistsUseCase,
        videoPlaylistTitleValidationErrorMessageMapper = videoPlaylistTitleValidationErrorMessageMapper,
        updateVideoPlaylistTitleUseCase = updateVideoPlaylistTitleUseCase,
        createVideoPlaylistUseCase = createVideoPlaylistUseCase,
        getNextDefaultAlbumNameUseCase = getNextDefaultAlbumNameUseCase,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
        isOfflineModeEnabledUseCase = isOfflineModeEnabledUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
    )

    private fun stubHiddenNodes(isHiddenNodesEnabled: Boolean, isShowHiddenItems: Boolean) {
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(isHiddenNodesEnabled))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(isShowHiddenItems))
    }

    @ParameterizedTest(name = "when the cloud explorer flag is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that createNewPlaylist reports the cloud explorer flag`(enabled: Boolean) =
        runTest {
            val playlist = mock<UserVideoPlaylist> { on { id }.thenReturn(NodeId(1L)) }
            whenever(createVideoPlaylistUseCase(any())).thenReturn(playlist)
            whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)).thenReturn(enabled)

            underTest.createNewPlaylist("new playlist")

            underTest.videoPlaylistEditState.test {
                val state = awaitItem()
                assertThat(state.createVideoPlaylistSuccessEvent).isInstanceOf(
                    StateEventWithContentTriggered::class.java
                )
                assertThat(state.isCloudExplorerAvailable).isEqualTo(enabled)
            }
        }

    @Test
    fun `test that createNewPlaylist reports the cloud explorer as unavailable when reading the flag fails`() =
        runTest {
            val playlist = mock<UserVideoPlaylist> { on { id }.thenReturn(NodeId(1L)) }
            whenever(createVideoPlaylistUseCase(any())).thenReturn(playlist)
            whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer))
                .thenThrow(RuntimeException("flag unavailable"))

            underTest.createNewPlaylist("new playlist")

            underTest.videoPlaylistEditState.test {
                assertThat(awaitItem().isCloudExplorerAvailable).isFalse()
            }
        }

    @AfterEach
    fun resetMocks() {
        reset(
            getVideoPlaylistsUseCase,
            monitorNodeUpdatesUseCase,
            monitorVideoPlaylistSetsUpdateUseCase,
            videoPlaylistUiEntityMapper,
            setCloudSortOrderUseCase,
            monitorSortCloudOrderUseCase,
            removeVideoPlaylistsUseCase,
            videoPlaylistTitleValidationErrorMessageMapper,
            updateVideoPlaylistTitleUseCase,
            createVideoPlaylistUseCase,
            getNextDefaultAlbumNameUseCase,
            getFeatureFlagValueUseCase,
            isOfflineModeEnabledUseCase,
            monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase,
        )
    }

    @ParameterizedTest(name = "offline mode: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that the playlists tab leaves loading only on an offline start`(
        isOfflineMode: Boolean,
    ) = runTest {
        // The playlists never arrive while offline, which is what leaves the tab on a skeleton, so
        // the sources are left to hang.
        whenever(monitorNodeUpdatesUseCase()).thenReturn(flow { awaitCancellation() })
        whenever(monitorVideoPlaylistSetsUpdateUseCase()).thenReturn(flow { awaitCancellation() })
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flow { awaitCancellation() })
        whenever(isOfflineModeEnabledUseCase()).thenReturn(isOfflineMode)

        underTest.uiState.test {
            val actual = awaitItem()

            if (isOfflineMode) {
                assertThat(actual).isInstanceOf(VideoPlaylistsTabUiState.Data::class.java)
                assertThat((actual as VideoPlaylistsTabUiState.Data).videoPlaylistEntities)
                    .isEmpty()
            } else {
                assertThat(actual).isInstanceOf(VideoPlaylistsTabUiState.Loading::class.java)
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that deleting one playlist reports the single delete event`() = runTest {
        stubInitialValues()
        val playlist = expectedPlaylist
        whenever(removeVideoPlaylistsUseCase(any())).thenReturn(listOf(playlist.id.longValue))

        underTest.removeVideoPlaylists(setOf(playlist))
        advanceUntilIdle()

        assertThat(analyticsExtension.events).contains(MediaScreenVideoPlaylistDeletedEvent)
        assertThat(analyticsExtension.events)
            .doesNotContain(MediaScreenVideoPlaylistsBulkDeletedEvent)
    }

    @Test
    fun `test that deleting several playlists reports the bulk delete event once`() = runTest {
        stubInitialValues()
        val first = expectedPlaylist
        val second = expectedPlaylist.copy(id = NodeId(999L), title = "Second")
        whenever(removeVideoPlaylistsUseCase(any()))
            .thenReturn(listOf(first.id.longValue, second.id.longValue))

        underTest.removeVideoPlaylists(setOf(first, second))
        advanceUntilIdle()

        assertThat(
            analyticsExtension.events.count { it == MediaScreenVideoPlaylistsBulkDeletedEvent }
        ).isEqualTo(1)
        assertThat(analyticsExtension.events).doesNotContain(MediaScreenVideoPlaylistDeletedEvent)
    }

    @Test
    fun `test that deleting reports nothing when no playlist was removed`() = runTest {
        stubInitialValues()
        whenever(removeVideoPlaylistsUseCase(any())).thenReturn(emptyList())

        underTest.removeVideoPlaylists(setOf(expectedPlaylist))
        advanceUntilIdle()

        assertThat(analyticsExtension.events).doesNotContain(MediaScreenVideoPlaylistDeletedEvent)
        assertThat(analyticsExtension.events)
            .doesNotContain(MediaScreenVideoPlaylistsBulkDeletedEvent)
    }

    @Test
    fun `test that renaming a playlist reports the renamed event`() = runTest {
        stubInitialValues()
        whenever(updateVideoPlaylistTitleUseCase(any(), any())).thenReturn("Renamed")

        underTest.updateVideoPlaylistTitle(NodeId(1L), "Renamed")
        advanceUntilIdle()

        assertThat(analyticsExtension.events).contains(MediaScreenVideoPlaylistRenamedEvent)
    }

    @Test
    fun `test that collecting selectionUiState does not load the playlists`() = runTest {
        stubInitialValues()

        underTest.selectionUiState.test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        advanceUntilIdle()

        verifyNoInteractions(getVideoPlaylistsUseCase)
    }

    @Test
    fun `test that selectionUiState reflects the selection and the search query`() = runTest {
        stubInitialValues()

        underTest.selectionUiState.test {
            assertThat(awaitItem().count).isEqualTo(0)

            underTest.searchQuery("holiday")
            assertThat(awaitItem().query).isEqualTo("holiday")

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that selectionUiState drives selection mode through select all and clear`() = runTest {
        val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
        val playlist2 = createVideoPlaylistUiEntity(handle = 2L)
        stubInitialValues(
            nodesAndEntities = mapOf(
                createVideoPlaylist(playlist1) to playlist1,
                createVideoPlaylist(playlist2) to playlist2
            )
        )
        // selectAllVideos reads uiState.value, which only leaves Loading once something collects it.
        backgroundScope.launch { underTest.uiState.collect { } }
        runCurrent()

        underTest.selectionUiState.test {
            assertThat(awaitItem().count).isEqualTo(0)

            underTest.selectAllVideos()
            awaitItem().let {
                assertThat(it.count).isEqualTo(2)
                assertThat(it.areAllSelected).isTrue()
            }

            underTest.onItemLongClicked(playlist1)
            awaitItem().let {
                assertThat(it.count).isEqualTo(1)
                assertThat(it.areAllSelected).isFalse()
            }

            underTest.clearSelection()
            awaitItem().let {
                assertThat(it.count).isEqualTo(0)
                assertThat(it.areAllSelected).isFalse()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that selectionUiState enters selection mode when a playlist is long clicked`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)
            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )
            backgroundScope.launch { underTest.uiState.collect { } }
            runCurrent()

            underTest.selectionUiState.test {
                assertThat(awaitItem().count).isEqualTo(0)

                underTest.onItemLongClicked(playlist1)
                awaitItem().let {
                    assertThat(it.count).isEqualTo(1)
                    assertThat(it.areAllSelected).isFalse()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that sortOptions is the sortOptions of the video playlists policy`() = runTest {
        stubInitialValues()
        underTest.uiState
            .filterIsInstance<VideoPlaylistsTabUiState.Data>()
            .test {
                assertThat(awaitItem().sortOptions).isEqualTo(
                    nodeSourceUiPolicyRegistry[NodeSourceType.VIDEO_PLAYLISTS].sortOptions
                )
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that Data state is returned if values found`() = runTest {
        stubInitialValues()
        underTest.uiState
            .filterIsInstance<VideoPlaylistsTabUiState.Data>()
            .test {
                val actual = awaitItem()
                assertThat(actual.videoPlaylistEntities).isNotEmpty()
                assertThat(actual.selectedSortConfiguration).isEqualTo(
                    nodeSortConfigurationUiMapper(
                        sortOrderFlow.value
                    )
                )
                assertThat(actual.selectedPlaylists).isEmpty()
                assertThat(actual.query).isNull()
                cancelAndIgnoreRemainingEvents()
            }
    }

    @ParameterizedTest(name = "hidden nodes enabled: {0}, show hidden items: {1}, expected: {2}")
    @CsvSource(
        "true, false, false",
        "true, true, true",
        "false, false, true",
        "false, true, true",
    )
    fun `test that uiState maps the playlists with showHiddenItems from the hidden node settings`(
        isHiddenNodesEnabled: Boolean,
        isShowHiddenItems: Boolean,
        expectedShowHiddenItems: Boolean,
    ) = runTest {
        stubInitialValues()
        stubHiddenNodes(isHiddenNodesEnabled, isShowHiddenItems)

        underTest.uiState
            .filterIsInstance<VideoPlaylistsTabUiState.Data>()
            .test {
                assertThat(awaitItem().isHiddenNodesEnabled).isEqualTo(isHiddenNodesEnabled)
                cancelAndIgnoreRemainingEvents()
            }
        verify(videoPlaylistUiEntityMapper, atLeastOnce()).invoke(any(), eq(expectedShowHiddenItems))
    }

    @Test
    fun `test that getVideoPlaylistsUseCase is invoked when monitorNodeUpdatesUseCase is triggered`() =
        runTest {
            val testNode = mock<FileNode> {
                on { id }.thenReturn(NodeId(1L))
                on { type }.thenReturn(VideoFileTypeInfo("video", "mp4", 1.minutes))
            }
            stubInitialValues()
            val nodeUpdateFlow = MutableStateFlow(NodeUpdate(emptyMap()))

            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(nodeUpdateFlow)
            }

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    advanceUntilIdle()
                    clearInvocations(getVideoPlaylistsUseCase)

                    nodeUpdateFlow.emit(NodeUpdate(mapOf(testNode to emptyList())))
                    advanceUntilIdle()
                    verify(getVideoPlaylistsUseCase).invoke()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that getVideoPlaylistsUseCase is invoked without waiting for the refresh debounce when a video node is updated`() =
        runTest {
            val testNode = mock<FileNode> {
                on { id }.thenReturn(NodeId(1L))
                on { type }.thenReturn(VideoFileTypeInfo("video", "mp4", 1.minutes))
            }
            stubInitialValues()
            val nodeUpdateFlow = MutableStateFlow(NodeUpdate(emptyMap()))

            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(nodeUpdateFlow)
            }

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    advanceUntilIdle()
                    clearInvocations(getVideoPlaylistsUseCase)

                    nodeUpdateFlow.emit(NodeUpdate(mapOf(testNode to emptyList())))
                    runCurrent()

                    verify(getVideoPlaylistsUseCase).invoke()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that getVideoPlaylistsUseCase should not be invoked when no video nodes updated`() =
        runTest {
            val testNode = mock<FileNode> {
                on { id }.thenReturn(NodeId(1L))
                on { type }.thenReturn(TextFileTypeInfo("document", "txt"))
            }
            stubInitialValues()
            val nodeUpdateFlow = MutableStateFlow(NodeUpdate(emptyMap()))

            monitorNodeUpdatesUseCase.stub {
                on { invoke() }.thenReturn(nodeUpdateFlow)
            }

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    advanceUntilIdle()
                    clearInvocations(getVideoPlaylistsUseCase)

                    nodeUpdateFlow.emit(NodeUpdate(mapOf(testNode to emptyList())))
                    advanceUntilIdle()
                    verifyNoInteractions(getVideoPlaylistsUseCase)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that getVideoPlaylistsUseCase is not invoked when monitorVideoPlaylistSetsUpdateUseCase emits no updated sets`() =
        runTest {
            stubInitialValues()
            val videoPlaylistSetsUpdateFlow = MutableStateFlow(listOf(1L))

            monitorVideoPlaylistSetsUpdateUseCase.stub {
                on { invoke() }.thenReturn(videoPlaylistSetsUpdateFlow)
            }

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    advanceUntilIdle()
                    clearInvocations(getVideoPlaylistsUseCase)

                    videoPlaylistSetsUpdateFlow.emit(emptyList())
                    advanceUntilIdle()
                    verifyNoInteractions(getVideoPlaylistsUseCase)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that getVideoPlaylistsUseCase is invoked when monitorVideoPlaylistSetsUpdateUseCase is triggered`() =
        runTest {
            stubInitialValues()
            val videoPlaylistSetsUpdateFlow = MutableStateFlow(emptyList<Long>())

            monitorVideoPlaylistSetsUpdateUseCase.stub {
                on { invoke() }.thenReturn(videoPlaylistSetsUpdateFlow)
            }

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    advanceUntilIdle()
                    clearInvocations(getVideoPlaylistsUseCase)

                    videoPlaylistSetsUpdateFlow.emit(listOf(1L))
                    advanceUntilIdle()
                    verify(getVideoPlaylistsUseCase).invoke()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that getVideoPlaylistsUseCase is invoked without waiting for the refresh debounce when the sort order changes`() =
        runTest {
            stubInitialValues()
            val sortCloudOrderFlow = MutableStateFlow<SortOrder?>(SortOrder.ORDER_MODIFICATION_DESC)

            monitorSortCloudOrderUseCase.stub {
                on { invoke() }.thenReturn(sortCloudOrderFlow)
            }

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    advanceUntilIdle()
                    clearInvocations(getVideoPlaylistsUseCase)

                    sortCloudOrderFlow.emit(SortOrder.ORDER_FAV_ASC)
                    runCurrent()

                    verify(getVideoPlaylistsUseCase).invoke()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that uiState is correctly updated when setCloudSortOrder is invoked`() =
        runTest {
            val initialConfiguration = nodeSortConfigurationUiMapper(sortOrderFlow.value)

            stubInitialValues()
            val newConfiguration = NodeSortConfiguration(
                NodeSortOption.Name,
                SortDirection.Ascending
            )
            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val initial = awaitItem()
                    assertThat(initial.videoPlaylistEntities).isNotEmpty()
                    assertThat(initial.videoPlaylistEntities.size).isEqualTo(2)
                    assertThat(initial.selectedSortConfiguration).isEqualTo(initialConfiguration)

                    underTest.setCloudSortOrder(newConfiguration)

                    val actual = awaitItem()
                    assertThat(actual.videoPlaylistEntities).isNotEmpty()
                    assertThat(actual.videoPlaylistEntities.size).isEqualTo(2)
                    assertThat(actual.selectedSortConfiguration).isEqualTo(newConfiguration)

                    cancelAndIgnoreRemainingEvents()
                }
        }

    @ParameterizedTest(name = "when sortOrder is {0}")
    @EnumSource(
        value = SortOrder::class,
        names = ["ORDER_LABEL_DESC", "ORDER_LABEL_ASC", "ORDER_FAV_DESC", "ORDER_FAV_ASC", "ORDER_SIZE_DESC", "ORDER_SIZE_ASC"]
    )
    fun `test that sortOrder is ORDER_DEFAULT_ASC when sortOrder is ORDER_LABEL_DESC`(
        sortOrder: SortOrder,
    ) =
        runTest {
            val initialConfiguration = nodeSortConfigurationUiMapper(SortOrder.ORDER_DEFAULT_ASC)
            stubInitialValues()
            whenever(monitorSortCloudOrderUseCase()).thenReturn(
                flowOf(sortOrder)
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    val actual = awaitItem()
                    assertThat(actual.selectedSortConfiguration).isEqualTo(initialConfiguration)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that selectedPlaylists are updated correctly`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    skipItems(1)

                    underTest.onItemLongClicked(playlist1)
                    var actual = awaitItem()
                    assertThat(actual.selectedPlaylists).hasSize(1)
                    assertThat(actual.selectedPlaylists.map { it.id }).containsExactly(playlist1.id)

                    underTest.onItemClicked(playlist2)
                    actual = awaitItem()
                    assertThat(actual.selectedPlaylists).hasSize(2)
                    assertThat(actual.selectedPlaylists.map { it.id }).containsExactly(
                        playlist1.id,
                        playlist2.id
                    )
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that selectedPlaylists are updated correctly after selectAllVideos is invoked`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    var actual = awaitItem()
                    assertThat(actual.videoPlaylistEntities).isNotEmpty()
                    assertThat(actual.selectedPlaylists).isEmpty()

                    underTest.selectAllVideos()
                    actual = awaitItem()
                    assertThat(actual.selectedPlaylists).hasSize(2)
                    assertThat(actual.selectedPlaylists.map { it.id }).containsExactly(
                        playlist1.id,
                        playlist2.id
                    )
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that selectedPlaylists are updated correctly after clearSelection is invoked`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    skipItems(1)
                    underTest.onItemLongClicked(playlist1)
                    var actual = awaitItem()
                    assertThat(actual.selectedPlaylists).hasSize(1)
                    assertThat(actual.selectedPlaylists.map { it.id }).containsExactly(playlist1.id)

                    underTest.clearSelection()
                    actual = awaitItem()
                    assertThat(actual.selectedPlaylists).isEmpty()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that areAllSelected is true after selectAllVideos is invoked`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.selectAllVideos()
                    awaitItem()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that areAllSelected resets to false after clearSelection`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.selectAllVideos()
                    awaitItem()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isTrue()
                underTest.clearSelection()
                assertThat(awaitItem().areAllSelected).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that areAllSelected resets to false when item is deselected`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.selectAllVideos()
                    awaitItem()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isTrue()
                underTest.onItemLongClicked(playlist1)
                assertThat(awaitItem().areAllSelected).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that areAllSelected is true when every playlist is selected one by one`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.onItemLongClicked(playlist1)
                    awaitItem()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isFalse()
                underTest.onItemLongClicked(playlist2)
                assertThat(awaitItem().areAllSelected).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that areAllSelected is true when every selectable playlist is selected one by one and a system playlist is present`() =
        runTest {
            val systemPlaylist =
                createVideoPlaylistUiEntity(handle = 1L, isSystemVideoPlayer = true)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)
            val playlist3 = createVideoPlaylistUiEntity(handle = 3L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(systemPlaylist) to systemPlaylist,
                    createVideoPlaylist(playlist2) to playlist2,
                    createVideoPlaylist(playlist3) to playlist3
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.onItemLongClicked(playlist2)
                    awaitItem()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isFalse()
                underTest.onItemLongClicked(playlist3)
                assertThat(awaitItem().areAllSelected).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that selectAllVideos leaves out the system playlist`() =
        runTest {
            val systemPlaylist =
                createVideoPlaylistUiEntity(handle = 1L, isSystemVideoPlayer = true)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(systemPlaylist) to systemPlaylist,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.selectAllVideos()
                    val actual = awaitItem()
                    assertThat(actual.selectedPlaylists.map { it.id })
                        .containsExactly(playlist2.id)
                    cancelAndIgnoreRemainingEvents()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that areAllSelected returns to true when the deselected item is selected again`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    underTest.selectAllVideos()
                    awaitItem()
                }

            underTest.selectionUiState.test {
                assertThat(awaitItem().areAllSelected).isTrue()
                underTest.onItemLongClicked(playlist1)
                assertThat(awaitItem().areAllSelected).isFalse()
                underTest.onItemLongClicked(playlist1)
                assertThat(awaitItem().areAllSelected).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that playlistsRemovedEvent is updated correctly`() =
        runTest {
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L)
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L)

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            whenever(
                removeVideoPlaylistsUseCase(any())
            ).thenReturn(listOf(playlist1.id.longValue, playlist2.id.longValue))

            underTest.removeVideoPlaylists(setOf(playlist1, playlist2))
            advanceUntilIdle()

            underTest.videoPlaylistEditState.test {
                val expectedEvent = triggered(listOf(playlist1.title, playlist2.title))
                assertThat(awaitItem().playlistsRemovedEvent).isEqualTo(expectedEvent)

                underTest.resetPlaylistsRemovedEvent()
                assertThat(awaitItem().playlistsRemovedEvent).isEqualTo(consumed())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that uiState is correctly updated when searchQuery is invoked`() = runTest {
        val query = "query"
        stubInitialValues()
        underTest.uiState
            .filterIsInstance<VideoPlaylistsTabUiState.Data>()
            .test {
                val initial = awaitItem()
                // Verify initial state has no query
                assertThat(initial.query).isNull()

                underTest.searchQuery(query)
                val actual = awaitItem()
                assertThat(actual.videoPlaylistEntities).isNotEmpty()
                assertThat(actual.query).isEqualTo(query)
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that updateVideoPlaylistTitle updates title successfully`() = runTest {
        val playlistId = NodeId(1L)
        val newTitle = "New Title"
        val trimmedTitle = newTitle.trim()
        whenever(updateVideoPlaylistTitleUseCase(playlistId, trimmedTitle)).thenReturn(trimmedTitle)

        underTest.updateVideoPlaylistTitle(playlistId, newTitle)

        underTest.videoPlaylistEditState.test {
            verify(updateVideoPlaylistTitleUseCase).invoke(playlistId, trimmedTitle)
            val actual = awaitItem()
            assertThat(actual.editVideoPlaylistErrorMessage).isNull()
            assertThat(actual.updateTitleSuccessEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that resetUpdateTitleSuccessEvent reset the updateTitleSuccessEvent`() = runTest {
        val playlistId = NodeId(1L)
        val newTitle = "New Title"
        val trimmedTitle = newTitle.trim()
        whenever(updateVideoPlaylistTitleUseCase(playlistId, trimmedTitle)).thenReturn(trimmedTitle)

        underTest.updateVideoPlaylistTitle(playlistId, newTitle)

        underTest.videoPlaylistEditState.test {
            assertThat(awaitItem().updateTitleSuccessEvent).isEqualTo(triggered)

            underTest.resetUpdateTitleSuccessEvent()
            assertThat(awaitItem().updateTitleSuccessEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that updateVideoPlaylistTitle sets error message when Empty exception is thrown`() =
        runTest {
            val playlistId = NodeId(1L)
            val newTitle = "   "
            val errorMessage = "Error message"
            whenever(updateVideoPlaylistTitleUseCase(any(), any())).thenAnswer {
                throw PlaylistNameValidationException.Empty
            }
            whenever(
                videoPlaylistTitleValidationErrorMessageMapper(
                    PlaylistNameValidationException.Empty
                )
            ).thenReturn(errorMessage)

            underTest.updateVideoPlaylistTitle(playlistId, newTitle)

            underTest.videoPlaylistEditState.test {
                assertThat(underTest.videoPlaylistEditState.value.editVideoPlaylistErrorMessage)
                    .isEqualTo(errorMessage)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that updateVideoPlaylistTitle sets error message when Exists exception is thrown`() =
        runTest {
            val playlistId = NodeId(1L)
            val newTitle = "Existing Title"
            val errorMessage = "Error message"
            whenever(updateVideoPlaylistTitleUseCase(any(), any())).thenAnswer {
                throw PlaylistNameValidationException.Exists
            }
            whenever(
                videoPlaylistTitleValidationErrorMessageMapper(
                    PlaylistNameValidationException.Exists
                )
            ).thenReturn(errorMessage)

            underTest.updateVideoPlaylistTitle(playlistId, newTitle)

            underTest.videoPlaylistEditState.test {
                assertThat(underTest.videoPlaylistEditState.value.editVideoPlaylistErrorMessage)
                    .isEqualTo(errorMessage)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that updateVideoPlaylistTitle sets error message when InvalidCharacters exception is thrown`() =
        runTest {
            val playlistId = NodeId(1L)
            val newTitle = "Invalid<Title>"
            val errorMessage = "Error message"
            val exception = PlaylistNameValidationException.InvalidCharacters("<>")
            whenever(updateVideoPlaylistTitleUseCase(any(), any())).thenAnswer {
                throw exception
            }
            whenever(
                videoPlaylistTitleValidationErrorMessageMapper(exception)
            ).thenReturn(errorMessage)

            underTest.updateVideoPlaylistTitle(playlistId, newTitle)

            underTest.videoPlaylistEditState.test {
                assertThat(underTest.videoPlaylistEditState.value.editVideoPlaylistErrorMessage)
                    .isEqualTo(errorMessage)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that resetEditVideoPlaylistErrorMessage clears error message`() = runTest {
        val playlistId = NodeId(1L)
        val newTitle = "   "
        val errorMessage = "Error message"
        whenever(updateVideoPlaylistTitleUseCase(any(), any())).thenAnswer {
            throw PlaylistNameValidationException.Empty
        }
        whenever(
            videoPlaylistTitleValidationErrorMessageMapper(
                PlaylistNameValidationException.Empty
            )
        ).thenReturn(errorMessage)

        underTest.updateVideoPlaylistTitle(playlistId, newTitle)

        underTest.videoPlaylistEditState.test {
            assertThat(underTest.videoPlaylistEditState.value.editVideoPlaylistErrorMessage)
                .isEqualTo(errorMessage)

            underTest.resetEditVideoPlaylistErrorMessage()
            assertThat(underTest.videoPlaylistEditState.value.editVideoPlaylistErrorMessage).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that showUpdateVideoPlaylist updated correctly`() = runTest {
        underTest.videoPlaylistEditState.test {
            assertThat(awaitItem().showUpdateVideoPlaylist).isFalse()

            underTest.showUpdateVideoPlaylistDialog()
            assertThat(awaitItem().showUpdateVideoPlaylist).isTrue()

            underTest.resetShowUpdateVideoPlaylist()
            assertThat(awaitItem().showUpdateVideoPlaylist).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that showCreateVideoPlaylistDialog sets showCreateVideoPlaylist to true`() =
        runTest {
            underTest.videoPlaylistEditState.test {
                assertThat(awaitItem().showCreateVideoPlaylist).isFalse()

                underTest.showCreateVideoPlaylistDialog()
                assertThat(awaitItem().showCreateVideoPlaylist).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that resetShowCreateVideoPlaylist sets showCreateVideoPlaylist to false`() =
        runTest {
            underTest.showCreateVideoPlaylistDialog()
            advanceUntilIdle()

            underTest.videoPlaylistEditState.test {
                assertThat(awaitItem().showCreateVideoPlaylist).isTrue()

                underTest.resetShowCreateVideoPlaylist()
                assertThat(awaitItem().showCreateVideoPlaylist).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that getPresetNewVideoPlaylistTitle returns result from getNextDefaultAlbumNameUseCase`() =
        runTest {
            val placeholderTitle = "New playlist"
            val expectedTitle = "New playlist (1)"
            stubInitialValues()
            val currentNames = listOf(expectedPlaylist.title, expectedPlaylist.title)
            whenever(
                getNextDefaultAlbumNameUseCase(
                    defaultName = placeholderTitle,
                    currentNames = currentNames
                )
            ).thenReturn(expectedTitle)

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    cancelAndIgnoreRemainingEvents()
                }

            val result = underTest.getPresetNewVideoPlaylistTitle(placeholderTitle)

            assertThat(result).isEqualTo(expectedTitle)
            verify(getNextDefaultAlbumNameUseCase).invoke(
                defaultName = placeholderTitle,
                currentNames = currentNames
            )
        }

    @Test
    fun `test that getPresetNewVideoPlaylistTitle returns empty string when use case throws`() =
        runTest {
            stubInitialValues()
            whenever(getNextDefaultAlbumNameUseCase(any(), any())).thenThrow(
                RuntimeException("test")
            )

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    cancelAndIgnoreRemainingEvents()
                }

            val result = underTest.getPresetNewVideoPlaylistTitle("New playlist")

            assertThat(result).isEmpty()
        }

    @Test
    fun `test that getPresetNewVideoPlaylistTitle excludes deleted playlists when OnSetsUpdate has not yet fired`() =
        runTest {
            val placeholderTitle = "New Playlist"
            val playlist1 = createVideoPlaylistUiEntity(handle = 1L, name = "New Playlist (1)")
            val playlist2 = createVideoPlaylistUiEntity(handle = 2L, name = "New Playlist (2)")

            stubInitialValues(
                nodesAndEntities = mapOf(
                    createVideoPlaylist(playlist1) to playlist1,
                    createVideoPlaylist(playlist2) to playlist2
                )
            )

            whenever(removeVideoPlaylistsUseCase(any()))
                .thenReturn(listOf(playlist1.id.longValue, playlist2.id.longValue))

            whenever(
                getNextDefaultAlbumNameUseCase(
                    defaultName = placeholderTitle,
                    currentNames = emptyList()
                )
            ).thenReturn(placeholderTitle)

            underTest.uiState.filterIsInstance<VideoPlaylistsTabUiState.Data>().test {
                awaitItem()

                underTest.removeVideoPlaylists(setOf(playlist1, playlist2))
                advanceUntilIdle()

                val result = underTest.getPresetNewVideoPlaylistTitle(placeholderTitle)

                assertThat(result).isEqualTo(placeholderTitle)
                verify(getNextDefaultAlbumNameUseCase).invoke(
                    defaultName = placeholderTitle,
                    currentNames = emptyList()
                )

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that getPresetNewVideoPlaylistTitle passes empty currentNames when no playlists exist`() =
        runTest {
            val placeholderTitle = "New playlist"
            whenever(getNextDefaultAlbumNameUseCase(placeholderTitle, emptyList()))
                .thenReturn(placeholderTitle)
            stubInitialValues(nodesAndEntities = emptyMap())

            underTest.uiState
                .filterIsInstance<VideoPlaylistsTabUiState.Data>()
                .test {
                    awaitItem()
                    cancelAndIgnoreRemainingEvents()
                }

            val result = underTest.getPresetNewVideoPlaylistTitle(placeholderTitle)

            assertThat(result).isEqualTo(placeholderTitle)
            verify(getNextDefaultAlbumNameUseCase).invoke(
                defaultName = placeholderTitle,
                currentNames = emptyList()
            )
        }

    @Test
    fun `test that createNewPlaylist invokes use case and triggers success event on UserVideoPlaylist`() =
        runTest {
            val title = " My New Playlist "
            val trimmedTitle = "My New Playlist"
            val createdPlaylist = createVideoPlaylist(expectedPlaylist)
            stubInitialValues()
            whenever(createVideoPlaylistUseCase(trimmedTitle)).thenReturn(createdPlaylist)

            underTest.createNewPlaylist(title)
            advanceUntilIdle()

            underTest.videoPlaylistEditState.test {
                val actual = awaitItem()
                assertThat(actual.createVideoPlaylistSuccessEvent).isEqualTo(
                    triggered(createdPlaylist)
                )
                cancelAndIgnoreRemainingEvents()
            }
            verify(createVideoPlaylistUseCase).invoke(trimmedTitle)
        }

    @Test
    fun `test that createNewPlaylist reports the playlist created event`() =
        runTest {
            val title = "My New Playlist"
            stubInitialValues()
            whenever(createVideoPlaylistUseCase(title))
                .thenReturn(createVideoPlaylist(expectedPlaylist))

            underTest.createNewPlaylist(title)
            advanceUntilIdle()

            assertThat(analyticsExtension.events).contains(PlaylistCreatedSuccessfullyEvent)
        }

    @Test
    fun `test that createNewPlaylist does not report the playlist created event when creation fails`() =
        runTest {
            whenever(createVideoPlaylistUseCase(any())).thenAnswer {
                throw PlaylistNameValidationException.Exists
            }
            whenever(
                videoPlaylistTitleValidationErrorMessageMapper(
                    PlaylistNameValidationException.Exists
                )
            ).thenReturn("Playlist already exists")

            underTest.createNewPlaylist("Duplicate")
            advanceUntilIdle()

            assertThat(analyticsExtension.events).doesNotContain(PlaylistCreatedSuccessfullyEvent)
        }

    @Test
    fun `test that createNewPlaylist sets error message when PlaylistNameValidationException is thrown`() =
        runTest {
            val title = "Duplicate"
            val errorMessage = "Playlist already exists"
            whenever(createVideoPlaylistUseCase(any())).thenAnswer {
                throw PlaylistNameValidationException.Exists
            }
            whenever(
                videoPlaylistTitleValidationErrorMessageMapper(
                    PlaylistNameValidationException.Exists
                )
            ).thenReturn(errorMessage)

            underTest.createNewPlaylist(title)
            advanceUntilIdle()

            underTest.videoPlaylistEditState.test {
                assertThat(awaitItem().editVideoPlaylistErrorMessage).isEqualTo(errorMessage)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that createNewPlaylist does not trigger success event when use case returns non-UserVideoPlaylist`() =
        runTest {
            whenever(createVideoPlaylistUseCase(any())).thenReturn(mock<SystemVideoPlaylist>())

            underTest.createNewPlaylist("New Playlist")
            advanceUntilIdle()

            underTest.videoPlaylistEditState.test {
                assertThat(awaitItem().createVideoPlaylistSuccessEvent).isEqualTo(consumed())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that resetCreateVideoPlaylistSuccessEvent consumes createVideoPlaylistSuccessEvent`() =
        runTest {
            val createdPlaylist = createVideoPlaylist(expectedPlaylist)
            stubInitialValues()
            whenever(createVideoPlaylistUseCase(any())).thenReturn(createdPlaylist)

            underTest.createNewPlaylist("New Playlist")
            advanceUntilIdle()

            underTest.videoPlaylistEditState.test {
                assertThat(awaitItem().createVideoPlaylistSuccessEvent).isEqualTo(
                    triggered(createdPlaylist)
                )

                underTest.resetCreateVideoPlaylistSuccessEvent()
                assertThat(awaitItem().createVideoPlaylistSuccessEvent).isEqualTo(consumed())
                cancelAndIgnoreRemainingEvents()
            }
        }

    private suspend fun stubInitialValues(
        nodesAndEntities: Map<VideoPlaylist, VideoPlaylistUiEntity> = mapOf(
            mock<VideoPlaylist>() to expectedPlaylist,
            mock<VideoPlaylist>() to expectedPlaylist
        ),
    ) {
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flow {
                emit(NodeUpdate(emptyMap()))
                awaitCancellation()
            }
        )
        whenever(monitorVideoPlaylistSetsUpdateUseCase()).thenReturn(
            flow {
                emit(emptyList())
                awaitCancellation()
            }
        )

        setCloudSortOrderUseCase.stub {
            on { invoke(any()) }.thenAnswer { invocation -> sortOrderFlow.tryEmit(invocation.arguments[0] as SortOrder) }
        }

        whenever(monitorSortCloudOrderUseCase()).thenReturn(
            sortOrderFlow
        )
        whenever(getVideoPlaylistsUseCase()).thenReturn(nodesAndEntities.keys.toList())

        whenever(
            videoPlaylistUiEntityMapper(any(), any())
        ).thenAnswer { invocation -> nodesAndEntities[invocation.arguments[0]] }
    }

    private fun createVideoPlaylistUiEntity(
        handle: Long,
        name: String = "video name $handle",
        isSelected: Boolean = false,
        isSystemVideoPlayer: Boolean = false,
    ) = VideoPlaylistUiEntity(
        id = NodeId(handle),
        title = name,
        cover = null,
        creationTime = 1L,
        modificationTime = 1L,
        thumbnailList = emptyList(),
        numberOfVideos = 0,
        totalDuration = "",
        isSelected = isSelected,
        isSystemVideoPlayer = isSystemVideoPlayer
    )

    private fun createVideoPlaylist(
        playlistUiEntity: VideoPlaylistUiEntity
    ) =
        UserVideoPlaylist(
            id = playlistUiEntity.id,
            title = playlistUiEntity.title,
            cover = null,
            creationTime = playlistUiEntity.creationTime,
            modificationTime = playlistUiEntity.modificationTime,
            thumbnailList = playlistUiEntity.thumbnailList,
            numberOfVideos = playlistUiEntity.numberOfVideos,
            totalDuration = 0.minutes,
            videos = emptyList()
        )

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()
    }
}
