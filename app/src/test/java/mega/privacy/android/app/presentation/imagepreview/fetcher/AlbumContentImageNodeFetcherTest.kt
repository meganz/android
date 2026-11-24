package mega.privacy.android.app.presentation.imagepreview.fetcher

import android.os.Bundle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.photos.albums.model.AlbumType
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.Sort
import mega.privacy.android.domain.usecase.MonitorCustomAlbumNodesUseCase
import mega.privacy.android.domain.usecase.MonitorFavouriteAlbumNodesUseCase
import mega.privacy.android.domain.usecase.MonitorGifAlbumNodesUseCase
import mega.privacy.android.domain.usecase.MonitorRawAlbumNodesUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AlbumContentImageNodeFetcherTest {

    private val monitorFavouriteAlbumNodesUseCase = mock<MonitorFavouriteAlbumNodesUseCase>()
    private val monitorGifAlbumNodesUseCase = mock<MonitorGifAlbumNodesUseCase>()
    private val monitorRawAlbumNodesUseCase = mock<MonitorRawAlbumNodesUseCase>()
    private val monitorCustomAlbumNodesUseCase = mock<MonitorCustomAlbumNodesUseCase>()

    private lateinit var underTest: AlbumContentImageNodeFetcher

    private val oldest = imageNode(id = 1L, modificationTime = 100L)
    private val middle = imageNode(id = 2L, modificationTime = 200L)
    private val newest = imageNode(id = 3L, modificationTime = 300L)

    @BeforeEach
    fun setUp() {
        reset(
            monitorFavouriteAlbumNodesUseCase,
            monitorGifAlbumNodesUseCase,
            monitorRawAlbumNodesUseCase,
            monitorCustomAlbumNodesUseCase,
        )
        whenever(monitorCustomAlbumNodesUseCase(AlbumId(ALBUM_ID)))
            .thenReturn(flowOf(listOf(middle, newest, oldest)))
        underTest = AlbumContentImageNodeFetcher(
            monitorFavouriteAlbumNodesUseCase = monitorFavouriteAlbumNodesUseCase,
            monitorGifAlbumNodesUseCase = monitorGifAlbumNodesUseCase,
            monitorRawAlbumNodesUseCase = monitorRawAlbumNodesUseCase,
            monitorCustomAlbumNodesUseCase = monitorCustomAlbumNodesUseCase,
            defaultDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that monitorImageNodes sorts newest first when the sort type is a NEWEST string`() =
        runTest {
            val result = underTest.monitorImageNodes(customAlbumBundle(Sort.NEWEST.name)).first()

            assertThat(result).containsExactly(newest, middle, oldest).inOrder()
        }

    @Test
    fun `test that monitorImageNodes sorts oldest first when the sort type is an OLDEST string`() =
        runTest {
            val result = underTest.monitorImageNodes(customAlbumBundle(Sort.OLDEST.name)).first()

            assertThat(result).containsExactly(oldest, middle, newest).inOrder()
        }

    @Test
    fun `test that monitorImageNodes keeps the album order when the sort type is missing`() =
        runTest {
            val result = underTest.monitorImageNodes(customAlbumBundle(sortType = null)).first()

            assertThat(result).containsExactly(middle, newest, oldest).inOrder()
        }

    private fun customAlbumBundle(sortType: String?) = mock<Bundle> {
        on { getSerializable(AlbumContentImageNodeFetcher.ALBUM_TYPE) } doReturn AlbumType.Custom
        on { getLong(AlbumContentImageNodeFetcher.CUSTOM_ALBUM_ID) } doReturn ALBUM_ID
        on { getString(AlbumContentImageNodeFetcher.ALBUM_SORT_TYPE) } doReturn sortType
    }

    private fun imageNode(id: Long, modificationTime: Long) = mock<ImageNode> {
        on { this.id } doReturn NodeId(id)
        on { this.modificationTime } doReturn modificationTime
    }

    private companion object {
        const val ALBUM_ID = 42L
    }
}
