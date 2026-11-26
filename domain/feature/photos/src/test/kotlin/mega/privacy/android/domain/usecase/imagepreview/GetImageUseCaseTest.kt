package mega.privacy.android.domain.usecase.imagepreview

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.imageviewer.ImageProgress
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.entity.transfer.TransferOverQuotaStatus
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.repository.PhotosRepository
import mega.privacy.android.domain.usecase.imagepreview.GetImageUseCase.Companion.FILE
import mega.privacy.android.domain.usecase.transfers.overquota.BroadcastTransferOverQuotaEventUseCase
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import kotlin.coroutines.cancellation.CancellationException

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetImageUseCaseTest {

    private lateinit var underTest: GetImageUseCase

    private val thumbnailFilePath = "/thumbMEGA/abc.jpg"
    private val previewFilePath = "/previewMEGA/xyz.jpg"
    private val fullSizeFilePath = "/tempMEGA/test.jpg"

    private val isFullSizeRequiredUseCase: IsFullSizeRequiredUseCase = mock()
    private val photosRepository: PhotosRepository = mock()
    private val broadcastTransferOverQuotaEventUseCase: BroadcastTransferOverQuotaEventUseCase =
        mock()
    private val imageNode: TypedImageNode = mock()

    private var fetchThumbnailInvocations = 0
    private var fetchPreviewInvocations = 0

    // Suspend function types cannot be mocked: their continuation is erased to Object on
    // FunctionN.invoke, so Mockito treats it as an ordinary argument and neither stubbing nor
    // verification ever matches. These lambdas record their own invocations instead.
    private val fetchThumbnailLambda: suspend () -> String = {
        fetchThumbnailInvocations++
        thumbnailFilePath
    }
    private val fetchPreviewLambda: suspend () -> String = {
        fetchPreviewInvocations++
        previewFilePath
    }

    @BeforeAll
    fun setUp() {
        underTest = GetImageUseCase(
            isFullSizeRequiredUseCase,
            photosRepository,
            broadcastTransferOverQuotaEventUseCase,
        )
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @BeforeEach
    fun recreateMocks() {
        reset(
            isFullSizeRequiredUseCase,
            photosRepository,
            broadcastTransferOverQuotaEventUseCase,
            imageNode,
        )
        fetchThumbnailInvocations = 0
        fetchPreviewInvocations = 0
        imageNode.stub {
            on { fetchFullImage }.thenReturn { _, _ ->
                emptyFlow()
            }
        }
    }


    @AfterAll
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    internal fun `test that imageResult isVideo is true when node type is video`() = runTest {
        whenever(imageNode.type).thenReturn(mock<VideoFileTypeInfo>())
        whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(false)
        underTest.invoke(imageNode, false, highPriority = false, resetDownloads = {}).test {
            assertThat(awaitItem().isVideo).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    internal fun `test that imageResult isVideo is false when node type is image`() = runTest {
        whenever(imageNode.type).thenReturn(mock<StaticImageFileTypeInfo>())
        whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(false)
        underTest.invoke(imageNode, false, highPriority = false, resetDownloads = {}).test {
            assertThat(awaitItem().isVideo).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    internal fun `test that fetchThumbnail is invoked`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }

            assertThat(fetchThumbnailInvocations).isEqualTo(1)
        }

    @Test
    internal fun `test that imageResult thumbnailUri matches value returned by fetchThumbnail`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                assertThat(awaitItem().thumbnailUri).isEqualTo("$FILE$thumbnailFilePath")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    internal fun `test that fetchPreview is invoked`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }

            assertThat(fetchPreviewInvocations).isEqualTo(1)
        }

    @Test
    internal fun `test that imageResult previewUri matches value returned by fetchPreview`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                assertThat(awaitItem().previewUri).isEqualTo("$FILE$previewFilePath")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    internal fun `test that imageResult isFullyLoaded is true after fetching preview when isFullSizeRequired is false`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(false)
            underTest.invoke(imageNode, false, highPriority = false, resetDownloads = {}).test {
                assertThat(awaitItem().previewUri).isEqualTo("$FILE$previewFilePath")
                assertThat(awaitItem().isFullyLoaded).isEqualTo(true)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    internal fun `test that imageResult isFullyLoaded is false after fetching preview when isFullSizeRequired is true`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                assertThat(awaitItem().previewUri).isEqualTo("$FILE$previewFilePath")
                assertThat(awaitItem().isFullyLoaded).isEqualTo(false)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    internal fun `test that fetchFullImage is invoked when isFullSizeRequired is true`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)

            val fetchFullImageLambda: (Boolean, () -> Unit) -> Flow<ImageProgress> = mock {
                on { invoke(any(), any()) }.thenReturn(flow {
                    ImageProgress.Completed(
                        fullSizeFilePath
                    )
                })
            }
            whenever(imageNode.fetchFullImage).thenReturn(fetchFullImageLambda)
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                awaitItem()
                verify(fetchFullImageLambda).invoke(any(), any())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    internal fun `test that clearImageResult is invoked for the node when the download flow completes`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { id } doReturn NodeId(7L)
                // A preview is already available and full size is not required, so the flow
                // emits a fully loaded result once and then completes.
                on { previewPath } doReturn previewFilePath
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(false)

            underTest.invoke(imageNode, false, highPriority = false, resetDownloads = {}).test {
                awaitItem()
                awaitComplete()
            }

            verify(photosRepository).clearImageResult(NodeId(7L))
        }

    @Test
    internal fun `test that invoke starts the download when the download it followed stops before the image loads`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { id } doReturn NodeId(7L)
                on { previewPath } doReturn previewFilePath
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(false)
            whenever(photosRepository.monitorImageResult(NodeId(7L)))
                .thenReturn(flowOf(ImageResult(isFullyLoaded = false)), null)

            underTest.invoke(imageNode, false, highPriority = false, resetDownloads = {}).test {
                assertThat(awaitItem().isFullyLoaded).isFalse()
                assertThat(awaitItem().isFullyLoaded).isTrue()
                awaitComplete()
            }
        }

    @Test
    internal fun `test that invoke completes without a download when the download it followed loads the image`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { id } doReturn NodeId(7L)
            }
            whenever(photosRepository.monitorImageResult(NodeId(7L))).thenReturn(
                flow {
                    emit(ImageResult(isFullyLoaded = false))
                    emit(ImageResult(isFullyLoaded = true))
                    awaitCancellation()
                }
            )

            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).test {
                assertThat(awaitItem().isFullyLoaded).isFalse()
                assertThat(awaitItem().isFullyLoaded).isTrue()
                awaitComplete()
            }
            verifyNoInteractions(isFullSizeRequiredUseCase)
        }

    @Test
    internal fun `test that fetchFullImage is not invoked when isFullSizeRequired is false`() =
        runTest {
            imageNode.stub {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchThumbnail } doReturn fetchThumbnailLambda
                on { fetchPreview } doReturn fetchPreviewLambda
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(false)

            val fetchFullImageLambda: (Boolean, () -> Unit) -> Flow<ImageProgress> = mock {
                on { invoke(any(), any()) }.thenReturn(flow {
                    ImageProgress.Completed(
                        fullSizeFilePath
                    )
                })
            }
            whenever(imageNode.fetchFullImage).thenReturn(fetchFullImageLambda)
            underTest.invoke(imageNode, false, highPriority = false, resetDownloads = {}).test {
                awaitItem()
                verify(fetchFullImageLambda, never()).invoke(any(), any())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    internal fun `test that transfer over quota is broadcast when the full image download is cancelled by over quota`() =
        runTest {
            stubFullImageFailure(
                CancellationException("Over quota", QuotaExceededMegaException(-17, "Over quota"))
            )

            collectIgnoringFailure()

            verify(broadcastTransferOverQuotaEventUseCase).invoke(TransferOverQuotaStatus.OverQuota)
        }

    @Test
    internal fun `test that transfer over quota is broadcast when the full image download fails with over quota`() =
        runTest {
            stubFullImageFailure(QuotaExceededMegaException(-17, "Over quota"))

            collectIgnoringFailure()

            verify(broadcastTransferOverQuotaEventUseCase).invoke(TransferOverQuotaStatus.OverQuota)
        }

    @Test
    internal fun `test that the image result is kept cached when the full image download is cancelled by over quota`() =
        runTest {
            stubFullImageFailure(
                CancellationException("Over quota", QuotaExceededMegaException(-17, "Over quota"))
            )
            whenever(imageNode.id).thenReturn(NodeId(7L))

            collectIgnoringFailure()

            verify(photosRepository, never()).clearImageResult(NodeId(7L))
        }

    @Test
    internal fun `test that the image result cache is cleared when the full image download fails with another error`() =
        runTest {
            stubFullImageFailure(MegaException(-3, "Try again"))
            whenever(imageNode.id).thenReturn(NodeId(7L))

            collectIgnoringFailure()

            verify(photosRepository).clearImageResult(NodeId(7L))
        }

    @Test
    internal fun `test that transfer over quota is not broadcast when the full image download fails with another error`() =
        runTest {
            stubFullImageFailure(MegaException(-3, "Try again"))

            collectIgnoringFailure()

            verifyNoInteractions(broadcastTransferOverQuotaEventUseCase)
        }

    private suspend fun stubFullImageFailure(error: Throwable) {
        imageNode.stub {
            on { type } doReturn mock<StaticImageFileTypeInfo>()
            on { fetchThumbnail } doReturn fetchThumbnailLambda
            on { fetchPreview } doReturn fetchPreviewLambda
            on { fetchFullImage } doReturn { _, _ -> flow { throw error } }
        }
        whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)
    }

    /**
     * The download failure is rethrown to the caller, which is the collector's business; this only
     * asserts on what the use case reports on the way out.
     */
    private suspend fun collectIgnoringFailure() {
        runCatching {
            underTest.invoke(imageNode, true, highPriority = false, resetDownloads = {}).collect { }
        }
    }

    @Test
    internal fun `test that fetchThumbnail is skipped when skipThumbnail is true and a preview is cached`() =
        runTest {
            // A dedicated node keeps this independent of the shared imageNode mock's state, and a
            // ready previewPath lets the flow finish without touching the (un-mockable) fetchPreview.
            val node = mock<TypedImageNode> {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { previewPath } doReturn previewFilePath
                on { fetchFullImage } doReturn { _, _ -> emptyFlow() }
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)

            underTest.invoke(
                node,
                fullSize = true,
                highPriority = false,
                skipThumbnail = true,
                resetDownloads = {},
            ).collect { }

            verify(node, never()).fetchThumbnail
        }

    @Test
    internal fun `test that fetchThumbnail is fetched when skipThumbnail is true but no preview is cached`() =
        runTest {
            // No cached preview, so skipThumbnail must not leave the viewer blank: the thumbnail is
            // still fetched. A dedicated node keeps this independent of the shared imageNode mock.
            val node = mock<TypedImageNode> {
                on { type } doReturn mock<StaticImageFileTypeInfo>()
                on { fetchFullImage } doReturn { _, _ -> emptyFlow() }
            }
            whenever(isFullSizeRequiredUseCase(any(), any())).thenReturn(true)

            underTest.invoke(
                node,
                fullSize = true,
                highPriority = false,
                skipThumbnail = true,
                resetDownloads = {},
            ).collect { }

            verify(node).fetchThumbnail
        }
}
