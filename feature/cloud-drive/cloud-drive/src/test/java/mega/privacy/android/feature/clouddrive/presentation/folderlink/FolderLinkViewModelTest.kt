package mega.privacy.android.feature.clouddrive.presentation.folderlink

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.test.RecordingTimberTree
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.folderlink.FetchFolderNodesResult
import mega.privacy.android.domain.entity.folderlink.FolderLoginStatus
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.RecentlyViewedLinkType
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.ViewedLink
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFolder
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.exception.FetchFolderNodesException
import mega.privacy.android.domain.usecase.HasCredentialsUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.StopAudioService
import mega.privacy.android.domain.usecase.advertisements.QueryAdsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.filelink.GetNewFormatPublicLinkUseCase
import mega.privacy.android.domain.usecase.folderlink.ContainsMediaItemUseCase
import mega.privacy.android.domain.usecase.folderlink.FetchFolderNodesUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderLinkChildInfoUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderLinkChildrenNodesUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderLinkChildrenPageUseCase
import mega.privacy.android.domain.usecase.folderlink.GetFolderParentNodeUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.folderlink.LoginToFolderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.HandleToBase64UseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.viewedlinks.RemoveViewedLinkByUrlUseCase
import mega.privacy.android.domain.usecase.viewedlinks.SaveViewedLinkUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.folderlink.FolderLinkViewModel.Companion.PAGE_SIZE
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkAction
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkContentState
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import timber.log.Timber

@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class FolderLinkViewModelTest {

    private val loginToFolderUseCase: LoginToFolderUseCase = mock()
    private val hasCredentialsUseCase: HasCredentialsUseCase = mock()
    private val fetchFolderNodesUseCase: FetchFolderNodesUseCase = mock()
    private val getFolderLinkChildrenNodesUseCase: GetFolderLinkChildrenNodesUseCase = mock()
    private val getFolderLinkChildrenPageUseCase: GetFolderLinkChildrenPageUseCase = mock()
    private val getFolderLinkChildInfoUseCase: GetFolderLinkChildInfoUseCase = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()
    private val getFolderParentNodeUseCase: GetFolderParentNodeUseCase = mock()
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase = mock()
    private val containsMediaItemUseCase: ContainsMediaItemUseCase = mock()
    private val nodeViewItemMapper: NodeViewItemMapper = mock()
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase = mock()
    private val setCloudSortOrderUseCase: SetCloudSortOrder = mock()
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper =
        NodeSortConfigurationUiMapper()
    private val monitorViewTypeUseCase: MonitorViewType = mock()
    private val setViewTypeUseCase: SetViewType = mock()
    private val stopAudioService: StopAudioService = mock()
    private val saveViewedLinkUseCase: SaveViewedLinkUseCase = mock()
    private val removeViewedLinkByUrlUseCase: RemoveViewedLinkByUrlUseCase = mock()
    private val queryAdsUseCase: QueryAdsUseCase = mock()
    private val handleToBase64UseCase: HandleToBase64UseCase = mock()
    private val getNewFormatPublicLinkUseCase: GetNewFormatPublicLinkUseCase = mock()
    private val monitorFolderViewTypeUseCase: MonitorFolderViewTypeUseCase = mock()
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase = mock()
    private val setFolderViewTypeUseCase: SetFolderViewTypeUseCase = mock()
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase = mock()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    private val folderKey = "folder_key_base64"

    private lateinit var underTest: FolderLinkViewModel

    private fun initViewModel(
        args: FolderLinkViewModel.Args = FolderLinkViewModel.Args(uriString = null),
    ) {
        underTest = FolderLinkViewModel(
            loginToFolderUseCase = loginToFolderUseCase,
            hasCredentialsUseCase = hasCredentialsUseCase,
            fetchFolderNodesUseCase = fetchFolderNodesUseCase,
            getFolderLinkChildrenNodesUseCase = getFolderLinkChildrenNodesUseCase,
            getFolderLinkChildrenPageUseCase = getFolderLinkChildrenPageUseCase,
            getFolderLinkChildInfoUseCase = getFolderLinkChildInfoUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getFolderParentNodeUseCase = getFolderParentNodeUseCase,
            getPublicChildNodeFromIdUseCase = getPublicChildNodeFromIdUseCase,
            containsMediaItemUseCase = containsMediaItemUseCase,
            nodeViewItemMapper = nodeViewItemMapper,
            monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
            setCloudSortOrderUseCase = setCloudSortOrderUseCase,
            nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
            monitorViewTypeUseCase = monitorViewTypeUseCase,
            setViewTypeUseCase = setViewTypeUseCase,
            stopAudioService = stopAudioService,
            saveViewedLinkUseCase = saveViewedLinkUseCase,
            removeViewedLinkByUrlUseCase = removeViewedLinkByUrlUseCase,
            queryAdsUseCase = queryAdsUseCase,
            handleToBase64UseCase = handleToBase64UseCase,
            getNewFormatPublicLinkUseCase = getNewFormatPublicLinkUseCase,
            monitorFolderViewTypeUseCase = monitorFolderViewTypeUseCase,
            monitorFolderSortOrderUseCase = monitorFolderSortOrderUseCase,
            setFolderViewTypeUseCase = setFolderViewTypeUseCase,
            setFolderSortOrderUseCase = setFolderSortOrderUseCase,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
            nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
            args = args,
        )
    }

    @BeforeEach
    fun resetMocks() {
        Mockito.reset(
            loginToFolderUseCase,
            hasCredentialsUseCase,
            fetchFolderNodesUseCase,
            getFolderLinkChildrenNodesUseCase,
            getFolderLinkChildrenPageUseCase,
            getFolderLinkChildInfoUseCase,
            getFeatureFlagValueUseCase,
            getFolderParentNodeUseCase,
            getPublicChildNodeFromIdUseCase,
            containsMediaItemUseCase,
            nodeViewItemMapper,
            monitorSortCloudOrderUseCase,
            setCloudSortOrderUseCase,
            monitorViewTypeUseCase,
            setViewTypeUseCase,
            stopAudioService,
            saveViewedLinkUseCase,
            removeViewedLinkByUrlUseCase,
            queryAdsUseCase,
            handleToBase64UseCase,
            getNewFormatPublicLinkUseCase,
            monitorFolderViewTypeUseCase,
            monitorFolderSortOrderUseCase,
            setFolderViewTypeUseCase,
            setFolderSortOrderUseCase,
        )
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_DEFAULT_ASC))
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
        handleToBase64UseCase.stub { on { invoke(any()) } doReturn folderKey }
        whenever(monitorFolderViewTypeUseCase(any(), any()))
            .thenAnswer { it.getArgument<Flow<ViewType>>(1) }
        whenever(monitorFolderSortOrderUseCase(any(), any()))
            .thenAnswer { it.getArgument<Flow<SortOrder>>(1) }
        getFeatureFlagValueUseCase.stub { onBlocking { invoke(any()) } doReturn false }
        pageRequests.clear()
        source = emptyList()
        failNextPage = false
    }

    private val pageRequests = mutableListOf<Pair<NodeId, PageRequest>>()
    private var source: List<TypedNode> = emptyList()
    private var failNextPage = false

    /**
     * Logs into [url] with pagination on; the pages come from [source] for every folder
     */
    private suspend fun initPagedViewModel(
        url: String = "https://mega.nz/folder/abc",
        rootFolder: TypedFolderNode = mockFolderNode(id = 5L, name = "Root"),
        nodes: List<TypedNode> = emptyList(),
        childInfo: FolderChildInfo? = null,
    ) {
        source = nodes
        getFeatureFlagValueUseCase.stub { onBlocking { invoke(any()) } doReturn true }
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any()))
            .thenReturn(FetchFolderNodesResult(rootNode = rootFolder, parentNode = rootFolder))
        whenever(getFolderLinkChildInfoUseCase(any(), any())).thenReturn(childInfo)
        whenever(
            nodeViewItemMapper(
                any(),
                any(),
                anyOrNull(),
                any(),
                anyOrNull(),
                any(),
                any(),
            )
        ).thenAnswer { invocation ->
            @Suppress("UNCHECKED_CAST")
            (invocation.arguments[0] as List<TypedNode>).map { NodeViewItem(node = it) }
        }
        whenever(getFolderLinkChildrenPageUseCase(any(), any(), any())).thenAnswer { invocation ->
            val request = invocation.arguments[2] as PageRequest
            if (failNextPage) {
                failNextPage = false
                throw IllegalStateException("page failed")
            }
            // The value class is passed as its Long
            pageRequests += NodeId(invocation.arguments[0] as Long) to request
            val rows = source.drop(request.offset).take(request.limit)
            NodePage(
                nodes = rows,
                nextOffset = request.offset + rows.size,
                hasMore = source.size > request.offset + request.limit,
            )
        }
        initViewModel(FolderLinkViewModel.Args(uriString = url))
    }

    private fun nodes(ids: LongRange): List<TypedNode> = ids.map { mockFileNode(id = it) }

    private fun itemIds() = underTest.uiState.value.items.map { it.id.longValue }

    private fun mockFolderNode(id: Long = 1L, name: String = "folder"): TypedFolderNode = mock {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
    }

    private suspend fun TestScope.stubDeepLinkLogin(
        url: String,
        subHandle: String?,
        result: FetchFolderNodesResult,
        args: FolderLinkViewModel.Args = FolderLinkViewModel.Args(uriString = url),
    ) {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(eq(subHandle), anyOrNull(), any())).thenReturn(result)
        stubNodeViewItemMapper()
        initViewModel(args)
        advanceUntilIdle()
    }

    private fun <T> StateEventWithContent<T>.contentOrNull(): T? =
        (this as? StateEventWithContentTriggered<T>)?.content

    private fun mockFileNode(id: Long = 2L, name: String = "file.txt"): TypedFileNode = mock {
        on { this.id } doReturn NodeId(id)
        on { this.name } doReturn name
    }

    private suspend fun stubNodeViewItemMapper(result: List<NodeViewItem<TypedNode>> = emptyList()) {
        whenever(
            nodeViewItemMapper(
                any(),
                any(),
                anyOrNull(),
                any(),
                anyOrNull(),
                any(),
                any(),
            )
        ).thenReturn(result)
    }

    @Test
    fun `test that the root is paged after login when pagination is enabled`() = runTest {
        initPagedViewModel(nodes = nodes(1L..PAGE_SIZE + 10L))
        advanceUntilIdle()

        verify(fetchFolderNodesUseCase).invoke(anyOrNull(), anyOrNull(), eq(false))
        verify(getFolderLinkChildrenNodesUseCase, never()).invoke(any(), anyOrNull())
        assertThat(pageRequests).containsExactly(NodeId(5L) to PageRequest(offset = 0, limit = PAGE_SIZE))
        val state = underTest.uiState.value
        assertThat(state.isPaged).isTrue()
        assertThat(state.contentState).isEqualTo(FolderLinkContentState.Loaded)
        assertThat(itemIds()).isEqualTo((1L..PAGE_SIZE).toList())
        assertThat(state.paged.hasMore).isTrue()
    }

    @Test
    fun `test that opening a folder starts a new pager under the folder`() = runTest {
        initPagedViewModel(nodes = nodes(1L..3L))
        advanceUntilIdle()
        val folder = mockFolderNode(id = 42L, name = "SubFolder")
        source = nodes(10L..12L)

        underTest.processAction(FolderLinkAction.ItemClicked(folder))
        advanceUntilIdle()

        assertThat(pageRequests.last()).isEqualTo(NodeId(42L) to PageRequest(offset = 0, limit = PAGE_SIZE))
        val state = underTest.uiState.value
        assertThat(state.currentFolderNode).isEqualTo(folder)
        assertThat(state.contentState).isEqualTo(FolderLinkContentState.Loaded)
        assertThat(itemIds()).containsExactly(10L, 11L, 12L).inOrder()
    }

    @Test
    fun `test that a sort order change starts paging again at offset 0 with the new order`() =
        runTest {
            val sortOrders = MutableStateFlow<SortOrder?>(SortOrder.ORDER_DEFAULT_ASC)
            whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrders)
            initPagedViewModel(nodes = nodes(1L..3L))
            advanceUntilIdle()

            sortOrders.value = SortOrder.ORDER_SIZE_DESC
            advanceUntilIdle()

            assertThat(pageRequests.last().second).isEqualTo(PageRequest(offset = 0, limit = PAGE_SIZE))
            verify(getFolderLinkChildrenPageUseCase).invoke(
                eq(NodeId(5L)), eq(SortOrder.ORDER_SIZE_DESC), any()
            )
            verify(getFolderLinkChildrenNodesUseCase, never()).invoke(any(), anyOrNull())
        }

    @Test
    fun `test that a visible range near the end loads the next page`() = runTest {
        initPagedViewModel(nodes = nodes(1L..PAGE_SIZE + 10L))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()

        assertThat(pageRequests.last().second.offset).isEqualTo(PAGE_SIZE)
        assertThat(itemIds()).hasSize(PAGE_SIZE + 10)
        assertThat(underTest.uiState.value.paged.hasMore).isFalse()
    }

    @Test
    fun `test that a failed later page keeps the loaded rows and can be retried`() = runTest {
        initPagedViewModel(nodes = nodes(1L..(PAGE_SIZE * 2L)))
        advanceUntilIdle()
        failNextPage = true

        underTest.processAction(FolderLinkAction.VisibleRangeChanged(PAGE_SIZE - 5..PAGE_SIZE - 1))
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isNextPageFailed).isTrue()
        assertThat(itemIds()).hasSize(PAGE_SIZE)

        underTest.processAction(FolderLinkAction.RetryLoadClicked)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isNextPageFailed).isFalse()
        assertThat(itemIds()).hasSize(PAGE_SIZE * 2)
    }

    @Test
    fun `test that a failed first page shows the folder as unavailable`() = runTest {
        failNextPage = true
        initPagedViewModel(nodes = nodes(1L..3L))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.contentState)
            .isEqualTo(FolderLinkContentState.Unavailable)
        assertThat(itemIds()).isEmpty()
    }

    @Test
    fun `test that hasMediaItems and total follow the child info of the folder when pagination is enabled`() =
        runTest {
            initPagedViewModel(
                nodes = nodes(1L..3L),
                childInfo = FolderChildInfo(total = 3, files = 3, folders = 0, mediaFiles = 1),
            )
            advanceUntilIdle()

            assertThat(underTest.uiState.value.hasMediaItems).isTrue()
            assertThat(underTest.uiState.value.total).isEqualTo(3)
            verify(getFolderLinkChildInfoUseCase).invoke(NodeId(5L), true)
            verify(containsMediaItemUseCase, never()).invoke(any())
        }

    @Test
    fun `test that back press pages the parent folder when pagination is enabled`() = runTest {
        initPagedViewModel(nodes = nodes(1L..3L))
        advanceUntilIdle()
        val folder = mockFolderNode(id = 42L, name = "SubFolder")
        val parent = mockFolderNode(id = 7L, name = "Parent")
        whenever(getFolderParentNodeUseCase(NodeId(42L))).thenReturn(parent)
        underTest.processAction(FolderLinkAction.ItemClicked(folder))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.BackPressed)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.currentFolderNode).isEqualTo(parent)
        assertThat(pageRequests.last().first).isEqualTo(NodeId(7L))
        assertThat(underTest.uiState.value.contentState).isEqualTo(FolderLinkContentState.Loaded)
    }

    @Test
    fun `test that sortOptions is the sortOptions of the folder link policy`() = runTest {
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem().sortOptions).isEqualTo(
                nodeSourceUiPolicyRegistry[NodeSourceType.FOLDER_LINK].sortOptions
            )
        }
    }

    @Test
    fun `test that url is set in uiState when uriString is provided`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().url).isEqualTo(url)
        }
    }

    @Test
    fun `test that shareUrl is set to the new format link when uriString is provided`() = runTest {
        val url = "https://mega.nz/#F!abc!key"
        val newFormatUrl = "https://mega.nz/folder/abc#key"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getNewFormatPublicLinkUseCase(url)).thenReturn(newFormatUrl)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.url).isEqualTo(url)
            assertThat(state.shareUrl).isEqualTo(newFormatUrl)
        }
    }

    @Test
    fun `test that init does not call loginToFolderUseCase when uriString is null`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Loading)
        }
        verifyNoInteractions(loginToFolderUseCase)
    }

    @Test
    fun `test that init opens child folder without folder login when entryFolderHandle is provided`() =
        runTest {
            val entryFolderHandle = 456L
            val childFolder = mock<PublicLinkFolder> {
                on { id } doReturn NodeId(entryFolderHandle)
                on { name } doReturn "child"
            }
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicChildNodeFromIdUseCase(NodeId(entryFolderHandle))).thenReturn(childFolder)
            whenever(getFolderLinkChildrenNodesUseCase(any(), anyOrNull())).thenReturn(emptyList())
            whenever(containsMediaItemUseCase(any())).thenReturn(false)
            stubNodeViewItemMapper()
            initViewModel(
                FolderLinkViewModel.Args(
                    uriString = "https://mega.nz/folder/abc",
                    entryFolderHandle = entryFolderHandle,
                )
            )
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.contentState).isEqualTo(FolderLinkContentState.Loaded)
                assertThat(state.currentFolderNode?.id).isEqualTo(NodeId(entryFolderHandle))
            }
            verifyNoInteractions(loginToFolderUseCase)
        }

    @Test
    fun `test that init falls back to folder login when entryFolderHandle cannot be resolved`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicChildNodeFromIdUseCase(any())).thenReturn(null)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url, entryFolderHandle = 456L))
            advanceUntilIdle()

            verify(loginToFolderUseCase)(url)
        }

    @Test
    fun `test that init emits Loaded with hasCredentials true when login succeeds`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(true)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FolderLinkContentState.Loaded::class.java)
            assertThat(state.hasCredentials).isTrue()
        }
    }

    @Test
    fun `test that shouldShowAdsForLink reflects queryAdsUseCase result when fetchNodes succeeds`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val publicHandle = 55L
            val rootNode = mockFolderNode(id = 99L)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult(currentNodeId = NodeId(publicHandle), rootNode = rootNode)
            )
            whenever(queryAdsUseCase(publicHandle)).thenReturn(true)
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().shouldShowAdsForLink).isTrue()
            }
        }

    @Test
    fun `test that shouldShowAdsForLink is false when queryAdsUseCase returns false`() = runTest {
        val url = "https://mega.nz/folder/abc"
        val publicHandle = 55L
        val rootNode = mockFolderNode(id = 99L)
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult(currentNodeId = NodeId(publicHandle), rootNode = rootNode)
        )
        whenever(queryAdsUseCase(publicHandle)).thenReturn(false)
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().shouldShowAdsForLink).isFalse()
        }
    }

    @Test
    fun `test that queryAdsUseCase is not called when login fails`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.ERROR)
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        verifyNoInteractions(queryAdsUseCase)
    }

    @Test
    fun `test that init emits Loaded with hasCredentials false when login succeeds`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FolderLinkContentState.Loaded::class.java)
            assertThat(state.hasCredentials).isFalse()
        }
    }

    @Test
    fun `test that init emits DecryptionKeyRequired when login returns API_INCOMPLETE`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            val decryptionState =
                awaitItem().contentState as FolderLinkContentState.DecryptionKeyRequired
            assertThat(decryptionState.url).isEqualTo(url)
            assertThat(decryptionState.isKeyIncorrect).isFalse()
        }
    }

    @Test
    fun `test that init emits DecryptionKeyRequired with isKeyIncorrect when login returns INCORRECT_KEY`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.INCORRECT_KEY)
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.uiState.test {
                val decryptionState =
                    awaitItem().contentState as FolderLinkContentState.DecryptionKeyRequired
                assertThat(decryptionState.url).isEqualTo(url)
                assertThat(decryptionState.isKeyIncorrect).isTrue()
            }
        }

    @Test
    fun `test that init emits Unavailable when login returns ERROR`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.ERROR)
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Unavailable)
        }
    }

    @Test
    fun `test that viewed link is removed when login returns ERROR`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.ERROR)
            initViewModel(FolderLinkViewModel.Args(uriString = url))

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that viewed link is removed when login returns API_INCOMPLETE`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
            initViewModel(FolderLinkViewModel.Args(uriString = url))

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that viewed link is removed when login returns INCORRECT_KEY`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.INCORRECT_KEY)
            initViewModel(FolderLinkViewModel.Args(uriString = url))

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that the folder link is not logged when removing the viewed link fails`() =
        runTest {
            val key = "SeCrEtFoLdErKeY"
            val url = "https://mega.nz/folder/abc#$key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.ERROR)
            whenever(removeViewedLinkByUrlUseCase(url)).thenThrow(RuntimeException())
            val tree = RecordingTimberTree()
            Timber.plant(tree)
            try {
                initViewModel(FolderLinkViewModel.Args(uriString = url))
            } finally {
                Timber.uproot(tree)
            }

            assertThat(tree.messages).isNotEmpty()
            assertThat(tree.messages.none { it.contains(key) }).isTrue()
        }

    @Test
    fun `test that viewed link is removed when loginToFolderUseCase throws`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenThrow(RuntimeException())
            initViewModel(FolderLinkViewModel.Args(uriString = url))

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that viewed link is removed when fetchNodes fails after successful login`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenThrow(
                FetchFolderNodesException.GenericError()
            )
            initViewModel(FolderLinkViewModel.Args(uriString = url))

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that init emits Unavailable when loginToFolderUseCase throws`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenThrow(RuntimeException())
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Unavailable)
        }
    }

    @Test
    fun `test that state becomes Expired when login succeeds but fetchNodes throws Expired`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenThrow(
                FetchFolderNodesException.Expired()
            )
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Expired)
            }
        }

    @Test
    fun `test that state becomes Unavailable when login succeeds but fetchNodes fails`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenThrow(RuntimeException())
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Unavailable)
        }
    }

    @Test
    fun `test that new format url with sub-handle passes sub-handle to fetchFolderNodesUseCase`() =
        runTest {
            val subHandle = "subHandle123"
            val url = "https://mega.nz/folder/abc#key!$subHandle"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(eq(subHandle), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            verify(fetchFolderNodesUseCase).invoke(eq(subHandle), anyOrNull(), any())
        }

    @Test
    fun `test that old format url with sub-handle passes sub-handle to fetchFolderNodesUseCase`() =
        runTest {
            val subHandle = "subHandle123"
            val url = "https://mega.nz/#F!handle!key!$subHandle"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(eq(subHandle), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            verify(fetchFolderNodesUseCase).invoke(eq(subHandle), anyOrNull(), any())
        }

    @Test
    fun `test that url without sub-handle passes null to fetchFolderNodesUseCase`() = runTest {
        val url = "https://mega.nz/folder/abc#key"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        verify(fetchFolderNodesUseCase).invoke(eq(null), anyOrNull(), any())
    }

    @Test
    fun `test that openDeepLinkedFileEvent is triggered with the file when the sub-handle is a file`() =
        runTest {
            val file = mockFileNode(id = 42L)
            val parentFolder = mockFolderNode(id = 7L, name = "Parent")
            stubDeepLinkLogin(
                url = "https://mega.nz/folder/abc#key/file/fileHandle",
                subHandle = "fileHandle",
                result = FetchFolderNodesResult(
                    rootNode = mockFolderNode(id = 5L, name = "Root"),
                    parentNode = parentFolder,
                    subHandleFileNode = file,
                ),
            )

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.currentFolderNode).isEqualTo(parentFolder)
                assertThat(state.openDeepLinkedFileEvent.contentOrNull()).isEqualTo(file)
            }
        }

    @Test
    fun `test that openDeepLinkedFileEvent is triggered after shouldShowAdsForLink is known when the sub-handle is a file`() =
        runTest {
            val publicHandle = 55L
            whenever(queryAdsUseCase(publicHandle)).thenReturn(true)
            stubDeepLinkLogin(
                url = "https://mega.nz/#F!abc!key!fileHandle",
                subHandle = "fileHandle",
                result = FetchFolderNodesResult(
                    currentNodeId = NodeId(publicHandle),
                    rootNode = mockFolderNode(id = 5L, name = "Root"),
                    subHandleFileNode = mockFileNode(id = 42L),
                ),
            )

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.openDeepLinkedFileEvent.contentOrNull()).isNotNull()
                assertThat(state.shouldShowAdsForLink).isTrue()
            }
        }

    @Test
    fun `test that openDeepLinkedFileEvent stays consumed after OpenDeepLinkedFileEventConsumed when the sub-handle is a file`() =
        runTest {
            stubDeepLinkLogin(
                url = "https://mega.nz/folder/abc#key/file/fileHandle",
                subHandle = "fileHandle",
                result = FetchFolderNodesResult(
                    rootNode = mockFolderNode(id = 5L, name = "Root"),
                    subHandleFileNode = mockFileNode(id = 42L),
                ),
            )

            underTest.processAction(FolderLinkAction.OpenDeepLinkedFileEventConsumed)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().openDeepLinkedFileEvent.contentOrNull()).isNull()
            }
            verify(fetchFolderNodesUseCase, times(1)).invoke(anyOrNull(), anyOrNull(), any())
        }

    @Test
    fun `test that openDeepLinkedFileEvent is triggered when the sub-handle is a file and the folder loads page by page`() =
        runTest {
            val file = mockFileNode(id = 42L)
            getFeatureFlagValueUseCase.stub { onBlocking { invoke(any()) } doReturn true }
            whenever(getFolderLinkChildrenPageUseCase(any(), any(), any()))
                .thenReturn(NodePage(nodes = emptyList(), nextOffset = 0, hasMore = false))
            stubDeepLinkLogin(
                url = "https://mega.nz/folder/abc#key/file/fileHandle",
                subHandle = "fileHandle",
                result = FetchFolderNodesResult(
                    rootNode = mockFolderNode(id = 5L, name = "Root"),
                    parentNode = mockFolderNode(id = 7L, name = "Parent"),
                    subHandleFileNode = file,
                ),
            )

            underTest.uiState.test {
                assertThat(awaitItem().openDeepLinkedFileEvent.contentOrNull()).isEqualTo(file)
            }
        }

    @Test
    fun `test that openDeepLinkedFileEvent is not triggered and the sub-folder opens when the sub-handle is a folder`() =
        runTest {
            val subFolder = mockFolderNode(id = 7L, name = "Sub")
            stubDeepLinkLogin(
                url = "https://mega.nz/folder/abc#key/folder/folderHandle",
                subHandle = "folderHandle",
                result = FetchFolderNodesResult(
                    rootNode = mockFolderNode(id = 5L, name = "Root"),
                    parentNode = subFolder,
                ),
            )

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.currentFolderNode).isEqualTo(subFolder)
                assertThat(state.openDeepLinkedFileEvent.contentOrNull()).isNull()
            }
        }

    @Test
    fun `test that openDeepLinkedFileEvent is not triggered when the url has no sub-handle`() =
        runTest {
            stubDeepLinkLogin(
                url = "https://mega.nz/folder/abc#key",
                subHandle = null,
                result = FetchFolderNodesResult(rootNode = mockFolderNode(id = 5L, name = "Root")),
            )

            underTest.uiState.test {
                assertThat(awaitItem().openDeepLinkedFileEvent.contentOrNull()).isNull()
            }
        }

    @Test
    fun `test that openDeepLinkedFileEvent is not triggered when the screen is opened at an entry folder`() =
        runTest {
            val url = "https://mega.nz/folder/abc#key/file/fileHandle"
            whenever(getPublicChildNodeFromIdUseCase(any())).thenThrow(RuntimeException())
            stubDeepLinkLogin(
                url = url,
                subHandle = "fileHandle",
                result = FetchFolderNodesResult(
                    rootNode = mockFolderNode(id = 5L, name = "Root"),
                    subHandleFileNode = mockFileNode(id = 42L),
                ),
                args = FolderLinkViewModel.Args(uriString = url, entryFolderHandle = 7L),
            )

            underTest.uiState.test {
                assertThat(awaitItem().openDeepLinkedFileEvent.contentOrNull()).isNull()
            }
        }

    @Test
    fun `test that DecryptionKeyDialogDismissed trigger back navigation event`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.DecryptionKeyDialogDismissed)

        underTest.uiState.test {
            assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that DecryptionKeyEntered appends key with hash and retries login for new format url`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
            whenever(loginToFolderUseCase("$url#key")).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.DecryptionKeyEntered("key"))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().contentState).isInstanceOf(FolderLinkContentState.Loaded::class.java)
            }
            verify(loginToFolderUseCase).invoke("$url#key")
        }

    @Test
    fun `test that DecryptionKeyEntered sets url and shareUrl to the link with the key when login succeeds`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val urlWithKey = "$url#key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getNewFormatPublicLinkUseCase(url)).thenReturn(url)
            whenever(getNewFormatPublicLinkUseCase(urlWithKey)).thenReturn(urlWithKey)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
            whenever(loginToFolderUseCase(urlWithKey)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.DecryptionKeyEntered("key"))
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.url).isEqualTo(urlWithKey)
                assertThat(state.shareUrl).isEqualTo(urlWithKey)
            }
        }

    @Test
    fun `test that DecryptionKeyEntered saves the viewed link with the key when login succeeds`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val urlWithKey = "$url#key"
            val rootNode = mockFolderNode(id = 10L, name = "Shared Folder")
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
            whenever(loginToFolderUseCase(urlWithKey)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult().apply {
                    this.rootNode = rootNode
                    this.parentNode = rootNode
                }
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.DecryptionKeyEntered("key"))
            advanceUntilIdle()

            verify(saveViewedLinkUseCase).invoke(
                ViewedLink(
                    nodeHandle = 10L,
                    name = "Shared Folder",
                    linkUrl = urlWithKey,
                    type = RecentlyViewedLinkType.FolderLink,
                    accessedTimestamp = null,
                )
            )
        }

    @Test
    fun `test that DecryptionKeyEntered appends key with exclamation for old format url`() =
        runTest {
            val url = "https://mega.nz/#F!abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
            whenever(loginToFolderUseCase("$url!key")).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.DecryptionKeyEntered("key"))
            advanceUntilIdle()

            verify(loginToFolderUseCase).invoke("$url!key")
        }

    @Test
    fun `test that DecryptionKeyEntered trims whitespace from key`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.API_INCOMPLETE)
        whenever(loginToFolderUseCase("$url#key")).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.DecryptionKeyEntered("  key  "))
        advanceUntilIdle()

        verify(loginToFolderUseCase).invoke("$url#key")
    }

    @Test
    fun `test that clicking a folder node updates Loaded state with folder content`() = runTest {
        val url = "https://mega.nz/folder/abc"
        val folder = mockFolderNode(id = 42L, name = "SubFolder")
        val children = listOf<TypedNode>(mock())
        val childUiItems = listOf<NodeViewItem<TypedNode>>(mock())
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        whenever(
            nodeViewItemMapper(
                any(),
                any(),
                anyOrNull(),
                any(),
                anyOrNull(),
                any(),
                any(),
            )
        ).thenReturn(emptyList()).thenReturn(childUiItems)
        whenever(getFolderLinkChildrenNodesUseCase(eq(42L), anyOrNull())).thenReturn(children)
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.ItemClicked(folder))
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FolderLinkContentState.Loaded::class.java)
            assertThat(state.currentFolderNode).isEqualTo(folder)
            assertThat(state.title).isEqualTo(LocalizedText.Literal("SubFolder"))
            assertThat(state.items).isEqualTo(childUiItems)
        }
    }

    @Test
    fun `test that clicking a folder node emits Unavailable when getFolderLinkChildrenNodesUseCase fails`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val folder = mockFolderNode(id = 42L)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            whenever(getFolderLinkChildrenNodesUseCase(eq(42L), anyOrNull())).thenThrow(
                RuntimeException()
            )
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.ItemClicked(folder))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Unavailable)
            }
        }

    @Test
    fun `test that back press triggers navigateBackEvent when not in Loaded state`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.BackPressed)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that back press triggers navigateBackEvent when at root folder`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        ) // parentNode = null
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.BackPressed)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that back press navigates up to parent folder when in sub-folder`() = runTest {
        val url = "https://mega.nz/folder/abc"
        val subFolder = mockFolderNode(id = 10L, name = "SubFolder")
        val parentFolder = mockFolderNode(id = 1L, name = "Root")
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult(rootNode = parentFolder)
        )
        stubNodeViewItemMapper()
        whenever(getFolderLinkChildrenNodesUseCase(eq(10L), anyOrNull())).thenReturn(emptyList())
        whenever(getFolderParentNodeUseCase(NodeId(10L))).thenReturn(parentFolder)
        whenever(getFolderLinkChildrenNodesUseCase(eq(1L), anyOrNull())).thenReturn(emptyList())
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.ItemClicked(subFolder))
        advanceUntilIdle()
        underTest.processAction(FolderLinkAction.BackPressed)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FolderLinkContentState.Loaded::class.java)
            assertThat(state.currentFolderNode).isEqualTo(parentFolder)
            assertThat(state.title).isEqualTo(LocalizedText.Literal("Root"))
        }
    }

    @Test
    fun `test that back press triggers navigateBackEvent when on the folder the screen was opened with`() =
        runTest {
            val entryFolderHandle = 456L
            val childFolder = mock<PublicLinkFolder> {
                on { id } doReturn NodeId(entryFolderHandle)
                on { name } doReturn "child"
            }
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicChildNodeFromIdUseCase(NodeId(entryFolderHandle))).thenReturn(childFolder)
            whenever(getFolderLinkChildrenNodesUseCase(any(), anyOrNull())).thenReturn(emptyList())
            whenever(containsMediaItemUseCase(any())).thenReturn(false)
            stubNodeViewItemMapper()
            initViewModel(
                FolderLinkViewModel.Args(
                    uriString = "https://mega.nz/folder/abc",
                    entryFolderHandle = entryFolderHandle,
                )
            )
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.BackPressed)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)
            }
            verifyNoInteractions(getFolderParentNodeUseCase)
        }

    @Test
    fun `test that back press navigates up to the entry folder when deeper in a child folder screen`() =
        runTest {
            val entryFolderHandle = 456L
            val childFolder = mock<PublicLinkFolder> {
                on { id } doReturn NodeId(entryFolderHandle)
                on { name } doReturn "child"
            }
            val subFolder = mockFolderNode(id = 10L, name = "SubFolder")
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicChildNodeFromIdUseCase(NodeId(entryFolderHandle))).thenReturn(childFolder)
            whenever(getFolderLinkChildrenNodesUseCase(any(), anyOrNull())).thenReturn(emptyList())
            whenever(containsMediaItemUseCase(any())).thenReturn(false)
            whenever(getFolderParentNodeUseCase(NodeId(10L))).thenReturn(childFolder)
            stubNodeViewItemMapper()
            initViewModel(
                FolderLinkViewModel.Args(
                    uriString = "https://mega.nz/folder/abc",
                    entryFolderHandle = entryFolderHandle,
                )
            )
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.ItemClicked(subFolder))
            advanceUntilIdle()
            underTest.processAction(FolderLinkAction.BackPressed)
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.currentFolderNode?.id).isEqualTo(NodeId(entryFolderHandle))
                assertThat(state.navigateBackEvent).isEqualTo(consumed)
            }

            underTest.processAction(FolderLinkAction.BackPressed)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that back press triggers navigateBackEvent when getFolderParentNodeUseCase fails`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val subFolder = mockFolderNode(id = 10L)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            whenever(
                getFolderLinkChildrenNodesUseCase(
                    eq(10L),
                    anyOrNull()
                )
            ).thenReturn(emptyList())
            whenever(getFolderParentNodeUseCase(NodeId(10L))).thenThrow(FetchFolderNodesException.GenericError())
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.ItemClicked(subFolder))
            advanceUntilIdle()
            underTest.processAction(FolderLinkAction.BackPressed)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that contentState is set to unavailable when children fails`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val subFolder = mockFolderNode(id = 10L)
            val parentFolder = mockFolderNode(id = 1L)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            whenever(
                getFolderLinkChildrenNodesUseCase(
                    eq(10L),
                    anyOrNull()
                )
            ).thenReturn(emptyList())
            whenever(getFolderParentNodeUseCase(NodeId(10L))).thenReturn(parentFolder)
            whenever(getFolderLinkChildrenNodesUseCase(eq(1L), anyOrNull())).thenThrow(
                RuntimeException()
            )
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.ItemClicked(subFolder))
            advanceUntilIdle()
            underTest.processAction(FolderLinkAction.BackPressed)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().contentState).isEqualTo(FolderLinkContentState.Unavailable)
            }
        }

    @Test
    fun `test that NavigateBackEventConsumed resets navigateBackEvent`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.uiState.test {
            awaitItem() // consume initial state

            underTest.processAction(FolderLinkAction.BackPressed)
            advanceUntilIdle()
            assertThat(awaitItem().navigateBackEvent).isEqualTo(triggered)

            underTest.processAction(FolderLinkAction.NavigateBackEventConsumed)
            assertThat(awaitItem().navigateBackEvent).isNotEqualTo(triggered)
        }
    }

    @Test
    fun `test that ItemClicked with a file node sets openedFileNode in state`() = runTest {
        val file = mockFileNode(id = 99L, name = "document.pdf")
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.ItemClicked(file))

        underTest.uiState.test {
            assertThat(awaitItem().openedFileNode).isEqualTo(file)
        }
    }

    @Test
    fun `test that OpenedFileNodeHandled clears openedFileNode from state`() = runTest {
        val file = mockFileNode(id = 99L, name = "document.pdf")
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.uiState.test {
            awaitItem() // consume initial state

            underTest.processAction(FolderLinkAction.ItemClicked(file))
            assertThat(awaitItem().openedFileNode).isEqualTo(file)

            underTest.processAction(FolderLinkAction.OpenedFileNodeHandled)
            assertThat(awaitItem().openedFileNode).isNull()
        }
    }

    @Test
    fun `test that ItemClicked with a folder node does not set openedFileNode`() = runTest {
        val url = "https://mega.nz/folder/abc"
        val folder = mockFolderNode(id = 42L)
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        whenever(getFolderLinkChildrenNodesUseCase(eq(42L), anyOrNull())).thenReturn(emptyList())
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.processAction(FolderLinkAction.ItemClicked(folder))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().openedFileNode).isNull()
        }
    }

    @Test
    fun `test that sort order is updated in state when monitor emits a new order`() = runTest {
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_SIZE_ASC))
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.selectedSortOrder).isEqualTo(SortOrder.ORDER_SIZE_ASC)
            assertThat(state.selectedSortConfiguration).isEqualTo(
                NodeSortConfiguration(NodeSortOption.Size, SortDirection.Ascending)
            )
        }
    }

    @Test
    fun `test that fetchNodes is called with the current sort order`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_SIZE_ASC))
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        verify(fetchFolderNodesUseCase).invoke(anyOrNull(), eq(SortOrder.ORDER_SIZE_ASC), any())
    }

    @Test
    fun `test that SortOrderChanged calls setCloudSortOrderUseCase with the correct order`() =
        runTest {
            whenever(hasCredentialsUseCase()).thenReturn(false)
            initViewModel(FolderLinkViewModel.Args(uriString = null))
            advanceUntilIdle()

            underTest.processAction(
                FolderLinkAction.SortOrderChanged(
                    NodeSortConfiguration(NodeSortOption.Size, SortDirection.Descending)
                )
            )
            advanceUntilIdle()

            verify(setCloudSortOrderUseCase).invoke(SortOrder.ORDER_SIZE_DESC)
        }

    @Test
    fun `test that currentViewType is updated in state when monitorViewType emits a new type`() =
        runTest {
            val viewTypeFlow = MutableStateFlow(ViewType.LIST)
            whenever(monitorViewTypeUseCase()).thenReturn(viewTypeFlow)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            initViewModel(FolderLinkViewModel.Args(uriString = null))
            advanceUntilIdle()

            viewTypeFlow.value = ViewType.GRID
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().currentViewType).isEqualTo(ViewType.GRID)
            }
        }

    @Test
    fun `test that ChangeViewTypeClicked calls setViewTypeUseCase with GRID when current view type is LIST`() =
        runTest {
            whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
            whenever(hasCredentialsUseCase()).thenReturn(false)
            initViewModel(FolderLinkViewModel.Args(uriString = null))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.ChangeViewTypeClicked)
            advanceUntilIdle()

            verify(setViewTypeUseCase).invoke(ViewType.GRID)
        }

    @Test
    fun `test that ChangeViewTypeClicked calls setViewTypeUseCase with LIST when current view type is GRID`() =
        runTest {
            whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.GRID))
            whenever(hasCredentialsUseCase()).thenReturn(false)
            initViewModel(FolderLinkViewModel.Args(uriString = null))
            advanceUntilIdle()

            underTest.processAction(FolderLinkAction.ChangeViewTypeClicked)
            advanceUntilIdle()

            verify(setViewTypeUseCase).invoke(ViewType.LIST)
        }

    private suspend fun TestScope.initViewModelInFolder(folderId: Long = 42L): TypedFolderNode {
        val url = "https://mega.nz/folder/abc"
        val folder = mockFolderNode(id = folderId, name = "SubFolder")
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        whenever(getFolderLinkChildrenNodesUseCase(eq(folderId), anyOrNull())).thenReturn(emptyList())
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()
        underTest.processAction(FolderLinkAction.ItemClicked(folder))
        advanceUntilIdle()
        return folder
    }

    @Test
    fun `test that SortOrderChanged stores the sort order for the current folder when a folder is open`() =
        runTest {
            initViewModelInFolder()

            underTest.processAction(
                FolderLinkAction.SortOrderChanged(
                    NodeSortConfiguration(NodeSortOption.Size, SortDirection.Descending)
                )
            )
            advanceUntilIdle()

            verify(setFolderSortOrderUseCase).invoke(
                eq(folderKey),
                eq(SortOrder.ORDER_SIZE_DESC),
                any(),
                any(),
            )
        }

    @Test
    fun `test that ChangeViewTypeClicked stores the view type for the current folder when a folder is open`() =
        runTest {
            initViewModelInFolder()

            underTest.processAction(FolderLinkAction.ChangeViewTypeClicked)
            advanceUntilIdle()

            verify(setFolderViewTypeUseCase).invoke(
                eq(folderKey),
                eq(ViewType.GRID),
                any(),
                any(),
            )
        }

    @Test
    fun `test that currentViewType reflects the per-folder value when a folder is open`() = runTest {
        whenever(monitorFolderViewTypeUseCase(eq(folderKey), any())).thenReturn(flowOf(ViewType.GRID))

        initViewModelInFolder()

        underTest.uiState.test {
            assertThat(awaitItem().currentViewType).isEqualTo(ViewType.GRID)
        }
    }

    @Test
    fun `test that sort order reflects the per-folder value when a folder is open`() = runTest {
        whenever(monitorFolderSortOrderUseCase(eq(folderKey), any()))
            .thenReturn(flowOf(SortOrder.ORDER_SIZE_ASC))

        initViewModelInFolder()

        underTest.uiState.test {
            assertThat(awaitItem().selectedSortOrder).isEqualTo(SortOrder.ORDER_SIZE_ASC)
        }
    }

    private fun createNodeViewItem(node: TypedNode): NodeViewItem<TypedNode> =
        NodeViewItem(node = node)

    private suspend fun initLoadedViewModelWithItems(
        url: String = "https://mega.nz/folder/abc",
        nodes: List<TypedNode>,
    ): List<NodeViewItem<TypedNode>> {
        val items = nodes.map { createNodeViewItem(it) }
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any()))
            .thenReturn(FetchFolderNodesResult())
        whenever(
            nodeViewItemMapper(
                any(),
                any(),
                anyOrNull(),
                any(),
                anyOrNull(),
                any(),
                any(),
            )
        ).thenReturn(items)
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        return items
    }

    @Test
    fun `test that refreshCurrentFolder re-fetches children with new sort order when monitor emits`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val parentFolder = mockFolderNode(id = 5L)
            val sortOrderFlow = MutableStateFlow<SortOrder?>(SortOrder.ORDER_DEFAULT_ASC)
            whenever(monitorSortCloudOrderUseCase()).thenReturn(sortOrderFlow)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any()))
                .thenReturn(FetchFolderNodesResult(parentNode = parentFolder))
            stubNodeViewItemMapper()
            whenever(getFolderLinkChildrenNodesUseCase(eq(5L), anyOrNull())).thenReturn(emptyList())
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            // Simulate the sort-order repository emitting a new value (triggered after setSortOrder persists)
            sortOrderFlow.value = SortOrder.ORDER_DEFAULT_DESC
            advanceUntilIdle()

            verify(getFolderLinkChildrenNodesUseCase).invoke(
                eq(5L),
                eq(SortOrder.ORDER_DEFAULT_DESC)
            )
        }

    @Test
    fun `test that hasMediaItems is true when fetchNodes returns children with media items`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            whenever(containsMediaItemUseCase(any())).thenReturn(true)
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().hasMediaItems).isTrue()
            }
        }

    @Test
    fun `test that hasMediaItems is false when fetchNodes returns children without media items`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            whenever(containsMediaItemUseCase(any())).thenReturn(false)
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().hasMediaItems).isFalse()
            }
        }

    @Test
    fun `test that onCleared stops audio service when the user has no credentials`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.onCleared()
        advanceUntilIdle()

        verify(stopAudioService).invoke()
    }

    @Test
    fun `test that onCleared does not stop audio service when the user has credentials`() =
        runTest {
            whenever(hasCredentialsUseCase()).thenReturn(true)
            initViewModel(FolderLinkViewModel.Args(uriString = null))
            advanceUntilIdle()

            underTest.onCleared()
            advanceUntilIdle()

            verify(stopAudioService, times(0)).invoke()
        }

    @Test
    fun `test that saveViewedLinkUseCase is called when fetchNodes succeeds and feature flag is enabled`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            val rootNode = mockFolderNode(id = 10L, name = "Shared Folder")

            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult().apply {
                    this.rootNode = rootNode
                    this.parentNode = rootNode
                }
            )
            stubNodeViewItemMapper()

            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            verify(saveViewedLinkUseCase).invoke(
                ViewedLink(
                    nodeHandle = 10L,
                    name = "Shared Folder",
                    linkUrl = url,
                    type = RecentlyViewedLinkType.FolderLink,
                    accessedTimestamp = null,
                )
            )
        }

    @Test
    fun `test that saveViewedLinkUseCase is not called when fetchNodes fails`() =
        runTest {
            val url = "https://mega.nz/folder/abc"

            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any()))
                .thenThrow(FetchFolderNodesException.GenericError())

            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            verifyNoInteractions(saveViewedLinkUseCase)
        }

    @Test
    fun `test that showGuestBanner is true when content is Loaded and user has no credentials`() =
        runTest {
            val url = "https://mega.nz/folder/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
            whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
                FetchFolderNodesResult()
            )
            stubNodeViewItemMapper()
            initViewModel(FolderLinkViewModel.Args(uriString = url))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().showGuestBanner).isTrue()
            }
        }

    @Test
    fun `test that showGuestBanner is false when user has credentials`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(true)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().showGuestBanner).isFalse()
        }
    }

    @Test
    fun `test that showGuestBanner is false while content is still loading`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(FolderLinkViewModel.Args(uriString = null))
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().showGuestBanner).isFalse()
        }
    }

    @Test
    fun `test that GuestBannerDismissed hides the banner`() = runTest {
        val url = "https://mega.nz/folder/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(loginToFolderUseCase(url)).thenReturn(FolderLoginStatus.SUCCESS)
        whenever(fetchFolderNodesUseCase(anyOrNull(), anyOrNull(), any())).thenReturn(
            FetchFolderNodesResult()
        )
        stubNodeViewItemMapper()
        initViewModel(FolderLinkViewModel.Args(uriString = url))
        advanceUntilIdle()
        assertThat(underTest.uiState.value.showGuestBanner).isTrue()

        underTest.processAction(FolderLinkAction.GuestBannerDismissed)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.isGuestBannerDismissed).isTrue()
            assertThat(state.showGuestBanner).isFalse()
        }
    }
}
