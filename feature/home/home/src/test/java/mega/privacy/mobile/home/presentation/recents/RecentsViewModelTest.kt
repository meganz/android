package mega.privacy.mobile.home.presentation.recents

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.RecentActionBucket
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.recentactions.ClearRecentActivityUseCase
import mega.privacy.android.domain.usecase.recentactions.GetRecentActionsUseCase
import mega.privacy.android.domain.usecase.recentactions.MonitorRecentActivityClearedUseCase
import mega.privacy.android.domain.usecase.setting.MonitorHideRecentActivityUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.setting.SetHideRecentActivityUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.home.presentation.recents.mapper.RecentActionUiItemMapper
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiItem
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.milliseconds

@ExperimentalCoroutinesApi
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RecentsViewModelTest {

    private lateinit var underTest: RecentsViewModel

    private val getRecentActionsUseCase = mock<GetRecentActionsUseCase>()
    private val recentActionUiItemMapper = mock<RecentActionUiItemMapper>()
    private val setHideRecentActivityUseCase = mock<SetHideRecentActivityUseCase>()
    private val monitorHideRecentActivityUseCase = mock<MonitorHideRecentActivityUseCase>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val monitorFetchNodesFinishUseCase = mock<MonitorFetchNodesFinishUseCase>()
    private val clearRecentActivityUseCase = mock<ClearRecentActivityUseCase>()
    private val monitorRecentActivityClearedUseCase = mock<MonitorRecentActivityClearedUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val monitorOfflineModeUseCase = mock<MonitorOfflineModeUseCase>()
    private val monitorOfflineNodeUpdatesUseCase = mock<MonitorOfflineNodeUpdatesUseCase>()

    private val bucket1 = createMockRecentActionBucket(
        timestamp = 1000L,
        identifier = "bucket1"
    )
    private val bucket2 = createMockRecentActionBucket(
        timestamp = 2000L,
        identifier = "bucket2"
    )
    private val bucket3 = createMockRecentActionBucket(
        timestamp = 1500L,
        identifier = "bucket3"
    )

    private val uiItem1 = createMockRecentsUiItem(
        timestamp = 1000L,
        bucket = bucket1
    )
    private val uiItem2 = createMockRecentsUiItem(
        timestamp = 2000L,
        bucket = bucket2
    )
    private val uiItem3 = createMockRecentsUiItem(
        timestamp = 1500L,
        bucket = bucket3
    )

    @BeforeEach
    fun setUp() {
        reset(
            getRecentActionsUseCase,
            recentActionUiItemMapper,
            setHideRecentActivityUseCase,
            monitorHideRecentActivityUseCase,
            monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase,
            monitorNodeUpdatesUseCase
        )
        whenever(monitorHideRecentActivityUseCase()).thenReturn(flowOf(false))
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(monitorNodeUpdatesUseCase()).thenReturn(emptyFlow())
        whenever(monitorRecentActivityClearedUseCase()).thenReturn(emptyFlow())
        whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(false))
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(emptyFlow())
    }

    private fun initViewModel() {
        underTest = RecentsViewModel(
            getRecentActionsUseCase = getRecentActionsUseCase,
            recentActionUiItemMapper = recentActionUiItemMapper,
            setHideRecentActivityUseCase = setHideRecentActivityUseCase,
            monitorHideRecentActivityUseCase = monitorHideRecentActivityUseCase,
            monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
            clearRecentActivityUseCase = clearRecentActivityUseCase,
            monitorRecentActivityClearedUseCase = monitorRecentActivityClearedUseCase,
            snackbarEventQueue = snackbarEventQueue,
            monitorOfflineModeUseCase = monitorOfflineModeUseCase,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            maxBucketCount = 4
        )
    }

    @Test
    fun `test that empty list results in isLoading false and empty items`() = runTest {
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isNodesLoading).isFalse()
            assertThat(state.recentActionItems).isEmpty()
        }
    }

    @Test
    fun `test that recent actions are loaded and mapped correctly`() = runTest {
        whenever(getRecentActionsUseCase(excludeSensitives = false, maxBucketCount = 4)).thenReturn(
            listOf(bucket1, bucket2, bucket3)
        )
        whenever(recentActionUiItemMapper(bucket1)).thenReturn(uiItem1)
        whenever(recentActionUiItemMapper(bucket2)).thenReturn(uiItem2)
        whenever(recentActionUiItemMapper(bucket3)).thenReturn(uiItem3)

        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isNodesLoading).isFalse()
            assertThat(state.recentActionItems).hasSize(3)
        }
    }

    @Test
    fun `test that isLoading remains true when loading fails`() = runTest {
        whenever(getRecentActionsUseCase(any(), any())).thenThrow(
            RuntimeException("Test error")
        )

        initViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            // When loading fails, isNodesLoading remains true (not updated to false)
            // but isHiddenNodeSettingsLoading should be false after first emission
            assertThat(state.isNodesLoading).isTrue()
            assertThat(state.isHiddenNodeSettingsLoading).isFalse()
            assertThat(state.recentActionItems).isEmpty()
        }
    }

    @Test
    fun `test that isHideRecentsEnabled is updated when monitor emits true`() = runTest {
        whenever(monitorHideRecentActivityUseCase()).thenReturn(flowOf(true))

        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isHideRecentsEnabled).isTrue()
        }
    }

    @Test
    fun `test that isHideRecentsEnabled is updated when monitor emits false`() = runTest {
        whenever(monitorHideRecentActivityUseCase()).thenReturn(flowOf(false))

        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isHideRecentsEnabled).isFalse()
        }
    }

    @Test
    fun `test that hideRecentActivity calls setHideRecentActivityUseCase with true`() = runTest {
        whenever(setHideRecentActivityUseCase(any())).thenReturn(Unit)

        initViewModel()

        underTest.hideRecentActivity()

        verify(setHideRecentActivityUseCase).invoke(true)
    }

    @Test
    fun `test that showRecentActivity calls setHideRecentActivityUseCase with false`() = runTest {
        whenever(setHideRecentActivityUseCase(any())).thenReturn(Unit)

        initViewModel()

        underTest.showRecentActivity()

        verify(setHideRecentActivityUseCase).invoke(false)
    }

    @Test
    fun `test that excludeSensitives is false when hidden nodes disabled`() = runTest {
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

        initViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.excludeSensitives).isFalse()
            assertThat(state.isHiddenNodesEnabled).isFalse()
            assertThat(state.showHiddenNodes).isFalse()
        }
    }

    @Test
    fun `test that excludeSensitives is true when hidden nodes enabled and showHiddenNodes is false`() =
        runTest {
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.excludeSensitives).isTrue()
                assertThat(state.isHiddenNodesEnabled).isTrue()
                assertThat(state.showHiddenNodes).isFalse()
            }
        }

    @Test
    fun `test that excludeSensitives is false when hidden nodes enabled and showHiddenNodes is true`() =
        runTest {
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(true))

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.excludeSensitives).isFalse()
                assertThat(state.isHiddenNodesEnabled).isTrue()
                assertThat(state.showHiddenNodes).isTrue()
            }
        }

    @Test
    fun `test that loadRecents is called with correct excludeSensitives value`() = runTest {
        whenever(getRecentActionsUseCase(excludeSensitives = true, maxBucketCount = 4)).thenReturn(
            emptyList()
        )
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

        initViewModel()
        advanceUntilIdle()

        verify(getRecentActionsUseCase).invoke(excludeSensitives = true, maxBucketCount = 4)
    }

    @Test
    fun `test that maxBucketCount is passed to use case correctly`() = runTest {
        val testMaxBucketCount = 10
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

        underTest = RecentsViewModel(
            getRecentActionsUseCase = getRecentActionsUseCase,
            recentActionUiItemMapper = recentActionUiItemMapper,
            setHideRecentActivityUseCase = setHideRecentActivityUseCase,
            monitorHideRecentActivityUseCase = monitorHideRecentActivityUseCase,
            monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
            clearRecentActivityUseCase = clearRecentActivityUseCase,
            monitorRecentActivityClearedUseCase = monitorRecentActivityClearedUseCase,
            snackbarEventQueue = snackbarEventQueue,
            monitorOfflineModeUseCase = monitorOfflineModeUseCase,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            maxBucketCount = testMaxBucketCount
        )
        advanceUntilIdle()

        verify(getRecentActionsUseCase).invoke(
            excludeSensitives = false,
            maxBucketCount = testMaxBucketCount
        )
    }

    @Test
    fun `test that recents are reloaded when excludeSensitives changes from false to true`() =
        runTest {
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(
                flowOf(false, true) // First false, then true
            )
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

            initViewModel()
            advanceUntilIdle()

            // Should be called twice: once on init, once when excludeSensitives changes
            val inOrder = inOrder(getRecentActionsUseCase)
            inOrder.verify(getRecentActionsUseCase)
                .invoke(excludeSensitives = false, maxBucketCount = 4)
            inOrder.verify(getRecentActionsUseCase)
                .invoke(excludeSensitives = true, maxBucketCount = 4)
        }

    @Test
    fun `test that recents are reloaded when showHiddenNodes changes from false to true`() =
        runTest {
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(monitorShowHiddenItemsUseCase()).thenReturn(
                flowOf(false, true) // First false, then true
            )

            initViewModel()
            advanceUntilIdle()

            // Should be called twice: once on init with excludeSensitives=true, once when it changes to false
            val inOrder = inOrder(getRecentActionsUseCase)
            inOrder.verify(getRecentActionsUseCase)
                .invoke(excludeSensitives = true, maxBucketCount = 4)
            inOrder.verify(getRecentActionsUseCase)
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    @Test
    fun `test that isHiddenNodeSettingsLoading is set to false after first emission`() = runTest {
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))

        initViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isHiddenNodeSettingsLoading).isFalse()
        }
    }

    @Test
    fun `test that isLoading is true when isNodesLoading is true`() = runTest {
        val state = RecentsUiState(
            isNodesLoading = true,
            isHiddenNodeSettingsLoading = false
        )
        assertThat(state.isLoading).isTrue()
    }

    @Test
    fun `test that isLoading is true when isHiddenNodeSettingsLoading is true`() = runTest {
        val state = RecentsUiState(
            isNodesLoading = false,
            isHiddenNodeSettingsLoading = true
        )
        assertThat(state.isLoading).isTrue()
    }

    @Test
    fun `test that isLoading is true when both loading flags are true`() = runTest {
        val state = RecentsUiState(
            isNodesLoading = true,
            isHiddenNodeSettingsLoading = true
        )
        assertThat(state.isLoading).isTrue()
    }

    @Test
    fun `test that isLoading is false when both loading flags are false`() = runTest {
        val state = RecentsUiState(
            isNodesLoading = false,
            isHiddenNodeSettingsLoading = false
        )
        assertThat(state.isLoading).isFalse()
    }

    @Test
    fun `test that monitorNodeUpdatesUseCase starts collecting only after isLoading becomes false`() =
        runTest {
            val nodeUpdatesFlow = MutableSharedFlow<NodeUpdate>()
            whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdatesFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                cancelAndIgnoreRemainingEvents()
            }

            advanceUntilIdle()

            nodeUpdatesFlow.emit(NodeUpdate(emptyMap()))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            verify(getRecentActionsUseCase, times(2))
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    @Test
    fun `test that loadRecents is called when node updates are emitted after loading completes`() =
        runTest {
            val nodeUpdatesFlow = MutableSharedFlow<NodeUpdate>()
            whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdatesFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                cancelAndIgnoreRemainingEvents()
            }

            advanceUntilIdle()
            advanceTimeBy(100.milliseconds)

            nodeUpdatesFlow.emit(NodeUpdate(emptyMap()))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            verify(getRecentActionsUseCase, times(2))
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    @Test
    fun `test that monitorNodeUpdatesUseCase does not trigger loadRecents when isLoading is true`() =
        runTest {
            val nodeUpdatesFlow = MutableSharedFlow<NodeUpdate>()
            whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdatesFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenThrow(
                RuntimeException("Test error")
            )

            initViewModel()
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoading).isTrue()
                cancelAndIgnoreRemainingEvents()
            }

            nodeUpdatesFlow.emit(NodeUpdate(emptyMap()))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            verify(getRecentActionsUseCase, times(1))
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    @Test
    fun `test that multiple node updates trigger loadRecents multiple times after loading completes`() =
        runTest {
            val nodeUpdatesFlow = MutableSharedFlow<NodeUpdate>()
            whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdatesFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                cancelAndIgnoreRemainingEvents()
            }

            advanceUntilIdle()

            nodeUpdatesFlow.emit(NodeUpdate(emptyMap()))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            nodeUpdatesFlow.emit(NodeUpdate(emptyMap()))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            nodeUpdatesFlow.emit(NodeUpdate(emptyMap()))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            verify(getRecentActionsUseCase, times(4))
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    private fun createMockRecentActionBucket(
        timestamp: Long = 1234567890L,
        dateTimestamp: Long = 1234567890L,
        identifier: String = "test_bucket",
        nodes: List<TypedFileNode> = listOf(createMockFileNode()),
    ): RecentActionBucket = mock {
        on { it.timestamp }.thenReturn(timestamp)
        on { it.dateTimestamp }.thenReturn(dateTimestamp)
        on { it.nodes }.thenReturn(nodes)
        on { it.id }.thenReturn(identifier)
    }

    private fun createMockFileNode(
        name: String = "testFile.txt",
    ): TypedFileNode = mock {
        on { it.name }.thenReturn(name)
        val fileTypeInfo = TextFileTypeInfo("text/plain", "txt")
        on { it.type }.thenReturn(fileTypeInfo)
    }

    private fun createMockRecentsUiItem(
        timestamp: Long = 1234567890L,
        bucket: RecentActionBucket = createMockRecentActionBucket(),
    ): RecentsUiItem {
        val bucketIdentifier = bucket.id
        return mock {
            on { it.bucket }.thenReturn(bucket)
        }
    }

    @Test
    fun `test that loadRecents is called when a file is saved for offline after loading completes`() =
        runTest {
            val offlineNodesFlow = MutableStateFlow(emptyList<Offline>())
            whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(offlineNodesFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()
            advanceUntilIdle()

            offlineNodesFlow.value = listOf(createOffline(handle = "10"))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            verify(getRecentActionsUseCase, times(2))
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    @Test
    fun `test that loadRecents is not called when offline updates keep the same saved files`() =
        runTest {
            val offline = createOffline(handle = "10")
            val offlineNodesFlow = MutableStateFlow(listOf(offline))
            whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(offlineNodesFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()
            advanceUntilIdle()

            offlineNodesFlow.value = listOf(offline.copy(lastModifiedTime = 123L))
            advanceUntilIdle()
            advanceTimeBy(600.milliseconds)

            verify(getRecentActionsUseCase, times(1))
                .invoke(excludeSensitives = false, maxBucketCount = 4)
        }

    private fun createOffline(handle: String) = Offline(
        id = 1,
        handle = handle,
        path = "/",
        name = "file.txt",
        parentId = -1,
        type = Offline.FILE,
        origin = Offline.OTHER,
        handleIncoming = "",
    )

    @Test
    fun `test that recents are reloaded when recent activity is cleared`() = runTest {
        val clearedFlow = MutableSharedFlow<Unit>()
        whenever(monitorRecentActivityClearedUseCase()).thenReturn(clearedFlow)
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

        initViewModel()
        advanceUntilIdle()

        clearedFlow.emit(Unit)
        advanceUntilIdle()

        verify(getRecentActionsUseCase, times(2)).invoke(excludeSensitives = false, maxBucketCount = 4)
    }

    @Test
    fun `test that all items are returned from loadRecents`() = runTest {
        val bucket1 = createMockRecentActionBucket(
            timestamp = 1000L,
            identifier = "bucket_1"
        )
        val bucket2 = createMockRecentActionBucket(
            timestamp = 2000L,
            identifier = "bucket_2"
        )
        val bucket3 = createMockRecentActionBucket(
            timestamp = 3000L,
            identifier = "bucket_3"
        )

        val uiItem1 = createMockRecentsUiItem(bucket = bucket1)
        val uiItem2 = createMockRecentsUiItem(bucket = bucket2)
        val uiItem3 = createMockRecentsUiItem(bucket = bucket3)

        whenever(getRecentActionsUseCase(excludeSensitives = false, maxBucketCount = 4)).thenReturn(
            listOf(bucket1, bucket2, bucket3)
        )
        whenever(recentActionUiItemMapper(bucket1)).thenReturn(uiItem1)
        whenever(recentActionUiItemMapper(bucket2)).thenReturn(uiItem2)
        whenever(recentActionUiItemMapper(bucket3)).thenReturn(uiItem3)

        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isNodesLoading).isFalse()
            assertThat(state.recentActionItems).hasSize(3)
            assertThat(state.recentActionItems).contains(uiItem1)
            assertThat(state.recentActionItems).contains(uiItem2)
            assertThat(state.recentActionItems).contains(uiItem3)
        }
    }

    @Test
    fun `test that clearRecentActivity calls use case and triggers event`() = runTest {
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())
        whenever(clearRecentActivityUseCase(any())).thenReturn(1L)

        initViewModel()
        advanceUntilIdle()

        underTest.clearRecentActivity()
        advanceUntilIdle()

        verify(clearRecentActivityUseCase).invoke(any())
        verify(snackbarEventQueue).queueMessage(sharedR.string.home_recents_snackbar_activity_cleared)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.recentsClearedEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that onRecentsClearedEventConsumed sets event to consumed`() = runTest {
        whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

        initViewModel()
        advanceUntilIdle()

        underTest.onRecentsClearedEventConsumed()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.recentsClearedEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that the section is empty when offline and recents have not loaded`() =
        runTest {
            whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(true))
            whenever(getRecentActionsUseCase(any(), any())).doSuspendableAnswer { awaitCancellation() }

            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.isLoading).isFalse()
            assertThat(underTest.uiState.value.isEmpty).isTrue()
        }

    @Test
    fun `test that the section is empty when offline and recents loaded nothing`() =
        runTest {
            whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(true))
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.isLoading).isFalse()
            assertThat(underTest.uiState.value.isEmpty).isTrue()
        }

    @Test
    fun `test that the section is loading when online and recents have not loaded`() =
        runTest {
            whenever(getRecentActionsUseCase(any(), any())).doSuspendableAnswer { awaitCancellation() }

            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.isLoading).isTrue()
            assertThat(underTest.uiState.value.isEmpty).isFalse()
        }

    @Test
    fun `test that the section is not loading when offline and recent activity is hidden`() =
        runTest {
            whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(true))
            whenever(monitorHideRecentActivityUseCase()).thenReturn(flowOf(true))
            whenever(getRecentActionsUseCase(any(), any())).doSuspendableAnswer { awaitCancellation() }

            initViewModel()
            advanceUntilIdle()

            assertThat(underTest.uiState.value.isLoading).isFalse()
        }

    @Test
    fun `test that recents reload when offline mode ends with an empty list`() =
        runTest {
            val offlineModeFlow = MutableStateFlow(true)
            whenever(monitorOfflineModeUseCase()).thenReturn(offlineModeFlow)
            whenever(getRecentActionsUseCase(any(), any())).thenReturn(emptyList())

            initViewModel()
            advanceUntilIdle()
            assertThat(underTest.uiState.value.isEmpty).isTrue()

            whenever(getRecentActionsUseCase(any(), any())).thenReturn(listOf(bucket1))
            whenever(recentActionUiItemMapper(bucket1)).thenReturn(uiItem1)
            offlineModeFlow.value = false
            advanceUntilIdle()

            verify(getRecentActionsUseCase, times(2)).invoke(any(), any())
            assertThat(underTest.uiState.value.recentActionItems).containsExactly(uiItem1)
        }
}
