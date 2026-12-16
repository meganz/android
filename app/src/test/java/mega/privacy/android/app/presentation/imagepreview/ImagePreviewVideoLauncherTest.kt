package mega.privacy.android.app.presentation.imagepreview

import android.content.Context
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.usecase.file.GetFileTypeInfoUseCase
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import mega.privacy.android.navigation.MegaNavigator
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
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

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImagePreviewVideoLauncherTest {

    private lateinit var underTest: ImagePreviewVideoLauncher

    private val contentUriResolver = mock<ImageNodeContentUriResolver>()
    private val addImageTypeUseCase = mock<AddImageTypeUseCase>()
    private val getFileTypeInfoUseCase = mock<GetFileTypeInfoUseCase>()
    private val megaNavigator = mock<MegaNavigator>()
    private val context = mock<Context>()

    private val imageNode = mock<ImageNode> {
        on { id } doReturn NodeId(NODE_HANDLE)
        on { parentId } doReturn NodeId(PARENT_HANDLE)
    }
    private val typedNode = mock<TypedImageNode>()
    private val remoteUri = NodeContentUri.RemoteContentUri("http://127.0.0.1:4443/video.mp4", true)

    @BeforeEach
    fun setUp() {
        underTest = ImagePreviewVideoLauncher(
            contentUriResolver = contentUriResolver,
            addImageTypeUseCase = addImageTypeUseCase,
            getFileTypeInfoUseCase = getFileTypeInfoUseCase,
            megaNavigator = megaNavigator,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(contentUriResolver, addImageTypeUseCase, getFileTypeInfoUseCase, megaNavigator)
    }

    @Test
    fun `test that launchVideoScreen opens the player with the local file when one is available`() =
        runTest {
            val file = File("video.mp4")
            val fileTypeInfo = mock<VideoFileTypeInfo>()
            val source = ImagePreviewFetcherSource.TIMELINE
            whenever(contentUriResolver.getLocalFile(imageNode, source)).thenReturn(file)
            whenever(getFileTypeInfoUseCase(file)).thenReturn(fileTypeInfo)

            underTest.launchVideoScreen(context = context, imageNode = imageNode, source = source)

            verify(megaNavigator).openMediaPlayerActivityByLocalFile(
                context = eq(context),
                localFile = eq(file),
                handle = eq(NODE_HANDLE),
                viewType = eq(Constants.FROM_IMAGE_VIEWER),
                parentId = eq(PARENT_HANDLE),
                offlineParentId = anyOrNull(),
                fileTypeInfo = eq(fileTypeInfo),
                sortOrder = any(),
                isFolderLink = eq(false),
                isMediaQueueAvailable = eq(true),
                searchedItems = anyOrNull(),
                mediaQueueTitle = anyOrNull(),
                collectionTitle = anyOrNull(),
                collectionId = anyOrNull(),
                publicLinkUrl = anyOrNull(),
                localFilePath = anyOrNull(),
            )
            verify(contentUriResolver, never()).getRemoteContentUri(any(), any(), anyOrNull())
        }

    @Test
    fun `test that launchVideoScreen streams with the typed node when there is no local file`() =
        runTest {
            val source = ImagePreviewFetcherSource.TIMELINE
            whenever(contentUriResolver.getLocalFile(imageNode, source)).thenReturn(null)
            whenever(addImageTypeUseCase(imageNode)).thenReturn(typedNode)
            whenever(contentUriResolver.getRemoteContentUri(imageNode, source, typedNode))
                .thenReturn(remoteUri)

            underTest.launchVideoScreen(context = context, imageNode = imageNode, source = source)

            verify(addImageTypeUseCase).invoke(imageNode)
            verifyOpenedByFileNode(
                viewType = Constants.FROM_IMAGE_VIEWER,
                isMediaQueueAvailable = true,
            )
        }

    @Test
    fun `test that launchVideoScreen disables the media queue when the source is album sharing`() =
        runTest {
            val source = ImagePreviewFetcherSource.ALBUM_SHARING
            whenever(contentUriResolver.getLocalFile(imageNode, source)).thenReturn(null)
            whenever(addImageTypeUseCase(imageNode)).thenReturn(typedNode)
            whenever(contentUriResolver.getRemoteContentUri(imageNode, source, typedNode))
                .thenReturn(remoteUri)

            underTest.launchVideoScreen(context = context, imageNode = imageNode, source = source)

            verifyOpenedByFileNode(
                viewType = Constants.FROM_ALBUM_SHARING,
                isMediaQueueAvailable = false,
            )
        }

    @ParameterizedTest(name = "source: {0}")
    @EnumSource(
        value = ImagePreviewFetcherSource::class,
        names = ["FOLDER_LINK", "FOLDER_LINK_MEDIA_DISCOVERY"],
    )
    fun `test that launchVideoScreen streams with the folder link view type when the source is a folder link`(
        source: ImagePreviewFetcherSource,
    ) = runTest {
        whenever(contentUriResolver.getLocalFile(imageNode, source)).thenReturn(null)
        whenever(addImageTypeUseCase(imageNode)).thenReturn(typedNode)
        whenever(contentUriResolver.getRemoteContentUri(imageNode, source, typedNode))
            .thenReturn(remoteUri)

        underTest.launchVideoScreen(context = context, imageNode = imageNode, source = source)

        verifyOpenedByFileNode(
            viewType = Constants.FOLDER_LINK_ADAPTER,
            isMediaQueueAvailable = true,
            isFolderLink = true,
        )
    }

    @Test
    fun `test that launchVideoScreen does not open the player when resolving the content fails`() =
        runTest {
            val source = ImagePreviewFetcherSource.TIMELINE
            whenever(contentUriResolver.getLocalFile(imageNode, source)).thenReturn(null)
            whenever(addImageTypeUseCase(imageNode)).thenReturn(typedNode)
            whenever(contentUriResolver.getRemoteContentUri(imageNode, source, typedNode))
                .thenThrow(IllegalStateException("Local link is null"))

            underTest.launchVideoScreen(context = context, imageNode = imageNode, source = source)

            verify(megaNavigator, never()).openMediaPlayerActivityByFileNode(
                context = any(),
                contentUri = any(),
                fileNode = any(),
                viewType = anyOrNull(),
                sortOrder = any(),
                isFolderLink = any(),
                isMediaQueueAvailable = any(),
                searchedItems = anyOrNull(),
                mediaQueueTitle = anyOrNull(),
                collectionTitle = anyOrNull(),
                collectionId = anyOrNull(),
                enableAddToAlbum = anyOrNull(),
                serializedData = anyOrNull(),
                publicLinkUrl = anyOrNull(),
            )
        }

    private fun verifyOpenedByFileNode(
        viewType: Int,
        isMediaQueueAvailable: Boolean,
        isFolderLink: Boolean = false,
    ) {
        verify(megaNavigator).openMediaPlayerActivityByFileNode(
            context = eq(context),
            contentUri = eq(remoteUri),
            fileNode = eq(typedNode),
            viewType = eq(viewType),
            sortOrder = any(),
            isFolderLink = eq(isFolderLink),
            isMediaQueueAvailable = eq(isMediaQueueAvailable),
            searchedItems = anyOrNull(),
            mediaQueueTitle = anyOrNull(),
            collectionTitle = anyOrNull(),
            collectionId = anyOrNull(),
            enableAddToAlbum = anyOrNull(),
            serializedData = anyOrNull(),
            publicLinkUrl = anyOrNull(),
        )
    }

    private companion object {
        const val NODE_HANDLE = 123L
        const val PARENT_HANDLE = 456L
    }
}
