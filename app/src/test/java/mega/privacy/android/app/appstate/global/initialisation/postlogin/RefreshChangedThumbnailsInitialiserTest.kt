package mega.privacy.android.app.appstate.global.initialisation.postlogin

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.memory.MemoryCache
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.DeletePreviewUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.DeleteThumbnailUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class, DelicateCoilApi::class)
class RefreshChangedThumbnailsInitialiserTest {

    private lateinit var underTest: RefreshChangedThumbnailsInitialiser

    private val deleteThumbnailUseCase = mock<DeleteThumbnailUseCase>()
    private val deletePreviewUseCase = mock<DeletePreviewUseCase>()
    private val memoryCache = mock<MemoryCache>()
    private val monitorNodeUpdatesFakeFlow = MutableSharedFlow<NodeUpdate>()

    private val node = mock<Node> {
        on { id } doReturn NodeId(7L)
        on { base64Id } doReturn "AbCdEfGh"
    }
    private val otherNodeKeys = listOf(
        MemoryCache.Key("8-Size(100, 100)"),
        MemoryCache.Key("77-Size(100, 100)"),
        MemoryCache.Key("preview-77-Size(1000, 1000)"),
    )
    private val nodeKeys = listOf(
        MemoryCache.Key("7-Size(100, 100)"),
        MemoryCache.Key("preview-7-Size(1000, 1000)"),
        MemoryCache.Key("7-false-Size(100, 100)"),
        MemoryCache.Key("/data/user/0/mega.privacy.android.app/cache/previewsMEGA/AbCdEfGh.jpg"),
    )

    @BeforeEach
    fun setUp() {
        SingletonImageLoader.reset()
        val context = mock<Context>()
        whenever(context.applicationContext).thenReturn(context)
        whenever(memoryCache.keys).thenReturn((nodeKeys + otherNodeKeys).toSet())
        val imageLoader = mock<ImageLoader> {
            on { memoryCache } doReturn memoryCache
        }
        SingletonImageLoader.setUnsafe(imageLoader)
        val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase> {
            on { invoke() } doReturn monitorNodeUpdatesFakeFlow
        }
        underTest = RefreshChangedThumbnailsInitialiser(
            context = context,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            deleteThumbnailUseCase = deleteThumbnailUseCase,
            deletePreviewUseCase = deletePreviewUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        SingletonImageLoader.reset()
    }

    @Test
    fun `test that invoke deletes the cached thumbnail and preview when a node has a file attributes change`() =
        runTest {
            val job = launch { underTest("session", false) }
            advanceUntilIdle()

            monitorNodeUpdatesFakeFlow.emit(fileAttributesUpdate())
            advanceUntilIdle()

            verify(deleteThumbnailUseCase).invoke(7L)
            verify(deletePreviewUseCase).invoke(7L)
            job.cancel()
        }

    @Test
    fun `test that invoke removes the memory cache entries of the node when a node has a file attributes change`() =
        runTest {
            val job = launch { underTest("session", false) }
            advanceUntilIdle()

            monitorNodeUpdatesFakeFlow.emit(fileAttributesUpdate())
            advanceUntilIdle()

            nodeKeys.forEach { verify(memoryCache).remove(it) }
            otherNodeKeys.forEach { verify(memoryCache, never()).remove(it) }
            job.cancel()
        }

    @Test
    fun `test that invoke keeps the caches when the update has no file attributes change`() =
        runTest {
            val job = launch { underTest("session", false) }
            advanceUntilIdle()

            monitorNodeUpdatesFakeFlow.emit(NodeUpdate(mapOf(node to listOf(NodeChanges.Name))))
            advanceUntilIdle()

            verifyNoInteractions(deleteThumbnailUseCase, deletePreviewUseCase)
            verify(memoryCache, never()).remove(any())
            job.cancel()
        }

    @Test
    fun `test that invoke keeps collecting node updates when a delete use case throws`() =
        runTest {
            whenever(deleteThumbnailUseCase.invoke(7L))
                .thenThrow(IllegalStateException("cache folder missing"))
                .thenReturn(true)
            val job = launch { underTest("session", false) }
            advanceUntilIdle()

            monitorNodeUpdatesFakeFlow.emit(fileAttributesUpdate())
            advanceUntilIdle()
            monitorNodeUpdatesFakeFlow.emit(fileAttributesUpdate())
            advanceUntilIdle()

            verify(deleteThumbnailUseCase, times(2)).invoke(7L)
            verify(deletePreviewUseCase).invoke(7L)
            job.cancel()
        }

    private fun fileAttributesUpdate() =
        NodeUpdate(mapOf(node to listOf(NodeChanges.Name, NodeChanges.File_attributes)))
}
