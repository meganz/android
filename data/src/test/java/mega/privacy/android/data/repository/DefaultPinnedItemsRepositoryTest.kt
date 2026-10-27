package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.handles.MegaHandleListMapper
import mega.privacy.android.data.mapper.home.PinnedHomeItemMapper
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.exception.MegaException
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaHandleList
import nz.mega.sdk.MegaPinnedItem
import nz.mega.sdk.MegaPinnedItemList
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaRequestListenerInterface
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DefaultPinnedItemsRepositoryTest {
    private lateinit var underTest: DefaultPinnedItemsRepository

    private val megaApiGateway = mock<MegaApiGateway>()
    private val pinnedHomeItemMapper = mock<PinnedHomeItemMapper>()
    private val megaHandleListMapper = mock<MegaHandleListMapper>()

    @BeforeAll
    fun setUp() {
        underTest = DefaultPinnedItemsRepository(
            megaApiGateway = megaApiGateway,
            pinnedHomeItemMapper = pinnedHomeItemMapper,
            megaHandleListMapper = megaHandleListMapper,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(megaApiGateway, pinnedHomeItemMapper, megaHandleListMapper)
    }

    @Test
    fun `test that getPinnedItems maps the copied items in order`() = runTest {
        val sdkList = mock<MegaPinnedItemList>()
        val first = mock<MegaPinnedItem>()
        val second = mock<MegaPinnedItem>()
        val firstItem = pinnedItem(1L, 0)
        val secondItem = pinnedItem(2L, 1)
        whenever(megaApiGateway.getPinnedItems(any())).thenAnswer {
            finish(it.arguments[0], request = mock { on { megaPinnedItemList } doReturn sdkList })
        }
        whenever(megaApiGateway.pinnedItemListToArray(sdkList)).thenReturn(listOf(first, second))
        whenever(pinnedHomeItemMapper(first)).thenReturn(firstItem)
        whenever(pinnedHomeItemMapper(second)).thenReturn(secondItem)

        assertThat(underTest.getPinnedItems()).containsExactly(firstItem, secondItem).inOrder()
    }

    @Test
    fun `test that getPinnedItems copies the list before the callback returns`() = runTest {
        val sdkList = mock<MegaPinnedItemList>()
        whenever(megaApiGateway.getPinnedItems(any())).thenAnswer {
            finish(it.arguments[0], request = mock { on { megaPinnedItemList } doReturn sdkList })
            verify(megaApiGateway).pinnedItemListToArray(sdkList)
        }
        whenever(megaApiGateway.pinnedItemListToArray(sdkList)).thenReturn(emptyList())

        underTest.getPinnedItems()
    }

    @Test
    fun `test that getPinnedItems returns an empty list when the request has no list`() = runTest {
        whenever(megaApiGateway.getPinnedItems(any())).thenAnswer {
            finish(it.arguments[0], request = mock { on { megaPinnedItemList } doReturn null })
        }

        assertThat(underTest.getPinnedItems()).isEmpty()
        verify(megaApiGateway, never()).pinnedItemListToArray(any())
    }

    @Test
    fun `test that getPinnedItems throws when the request fails`() = runTest {
        whenever(megaApiGateway.getPinnedItems(any())).thenAnswer {
            finish(it.arguments[0], errorCode = MegaError.API_EACCESS)
        }

        assertThrows<MegaException> { underTest.getPinnedItems() }
    }

    @Test
    fun `test that pinNode pins the node handle`() = runTest {
        whenever(megaApiGateway.pinNode(eq(123L), any())).thenAnswer { finish(it.arguments[1]) }

        underTest.pinNode(NodeId(123L))

        verify(megaApiGateway).pinNode(eq(123L), any())
    }

    @Test
    fun `test that pinNode throws when the request fails`() = runTest {
        whenever(megaApiGateway.pinNode(eq(123L), any())).thenAnswer {
            finish(it.arguments[1], errorCode = MegaError.API_ETOOMANY)
        }

        assertThrows<MegaException> { underTest.pinNode(NodeId(123L)) }
    }

    @Test
    fun `test that unpinNode unpins the node handle`() = runTest {
        whenever(megaApiGateway.unpinNode(eq(123L), any())).thenAnswer { finish(it.arguments[1]) }

        underTest.unpinNode(NodeId(123L))

        verify(megaApiGateway).unpinNode(eq(123L), any())
    }

    @Test
    fun `test that unpinNode throws when the request fails`() = runTest {
        whenever(megaApiGateway.unpinNode(eq(123L), any())).thenAnswer {
            finish(it.arguments[1], errorCode = MegaError.API_EEXPIRED)
        }

        assertThrows<MegaException> { underTest.unpinNode(NodeId(123L)) }
    }

    @Test
    fun `test that setPinnedItems resets the pinned items with the handles in order`() = runTest {
        val handleList = mock<MegaHandleList>()
        whenever(megaHandleListMapper(listOf(2L, 1L))).thenReturn(handleList)
        whenever(megaApiGateway.resetPinnedItems(eq(handleList), any())).thenAnswer {
            finish(it.arguments[1])
        }

        underTest.setPinnedItems(listOf(NodeId(2L), NodeId(1L)))

        verify(megaApiGateway).resetPinnedItems(eq(handleList), any())
    }

    @Test
    fun `test that setPinnedItems throws when the request fails`() = runTest {
        val handleList = mock<MegaHandleList>()
        whenever(megaHandleListMapper(listOf(1L))).thenReturn(handleList)
        whenever(megaApiGateway.resetPinnedItems(eq(handleList), any())).thenAnswer {
            finish(it.arguments[1], errorCode = MegaError.API_EEXPIRED)
        }

        assertThrows<MegaException> { underTest.setPinnedItems(listOf(NodeId(1L))) }
    }

    @Test
    fun `test that setPinnedItems throws when the handle list cannot be created`() = runTest {
        whenever(megaHandleListMapper(any())).thenReturn(null)

        assertThrows<IllegalArgumentException> { underTest.setPinnedItems(listOf(NodeId(1L))) }
        verify(megaApiGateway, never()).resetPinnedItems(any(), any())
    }

    private fun finish(
        listener: Any?,
        request: MegaRequest = mock(),
        errorCode: Int = MegaError.API_OK,
    ) {
        val error = mock<MegaError> { on { this.errorCode } doReturn errorCode }
        (listener as MegaRequestListenerInterface).onRequestFinish(mock(), request, error)
    }

    private fun pinnedItem(handle: Long, position: Int) = PinnedHomeItem(
        nodeId = NodeId(handle),
        position = position,
        pinnedAt = 1_700_000_000L,
        isAccessible = true,
        node = null,
    )
}
