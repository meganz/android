package mega.privacy.android.app.presentation.photos.albums.add

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.videosection.mapper.VideoPlaylistUIEntityMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.photos.Album.UserAlbum
import mega.privacy.android.domain.entity.photos.AlbumId
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.usecase.AddPhotosToAlbum
import mega.privacy.android.domain.usecase.GetAlbumPhotosUseCase
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetUserAlbums
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.photos.CreateAlbumUseCase
import mega.privacy.android.domain.usecase.photos.GetNextDefaultAlbumNameUseCase
import mega.privacy.android.domain.usecase.photos.GetProscribedAlbumNamesUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.videosection.AddVideosToPlaylistUseCase
import mega.privacy.android.domain.usecase.videosection.CreateVideoPlaylistUseCase
import mega.privacy.android.domain.usecase.videosection.GetVideoPlaylistsUseCase
import mega.privacy.android.domain.usecase.videosection.MonitorVideoPlaylistSetsUpdateUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class AddToAlbumViewModelTest {
    private lateinit var underTest: AddToAlbumViewModel

    private val getUserAlbums = mock<GetUserAlbums>()
    private val getAlbumPhotos = mock<GetAlbumPhotosUseCase>()
    private val getNextDefaultAlbumNameUseCase = mock<GetNextDefaultAlbumNameUseCase>()
    private val getProscribedAlbumNamesUseCase = mock<GetProscribedAlbumNamesUseCase>()
    private val createAlbumUseCase = mock<CreateAlbumUseCase>()
    private val addPhotosToAlbum = mock<AddPhotosToAlbum>()
    private val getVideoPlaylistsUseCase = mock<GetVideoPlaylistsUseCase>()
    private val createVideoPlaylistUseCase = mock<CreateVideoPlaylistUseCase>()
    private val monitorVideoPlaylistSetsUpdateUseCase =
        mock<MonitorVideoPlaylistSetsUpdateUseCase>()
    private val addVideosToPlaylistUseCase = mock<AddVideosToPlaylistUseCase>()
    private val videoPlaylistUIEntityMapper = mock<VideoPlaylistUIEntityMapper>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val monitorAccountDetailUseCase = mock<MonitorAccountDetailUseCase>()
    private val getBusinessStatusUseCase = mock<GetBusinessStatusUseCase>()
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()

    private val album = UserAlbum(
        id = AlbumId(1L),
        title = "Album",
        cover = mock<Photo.Image>(),
        creationTime = 1L,
        modificationTime = 1L,
        isExported = false,
    )

    @BeforeEach
    fun setUp() {
        getUserAlbums.stub {
            on { invoke() } doReturn flowOf(listOf(album))
        }
        getAlbumPhotos.stub {
            on { invoke(album.id, true) } doReturn
                    flowOf(listOf(mock<Photo.Image>(), mock<Photo.Image>()))
        }
        monitorShowHiddenItemsUseCase.stub {
            on { invoke() } doReturn flowOf(false)
        }
        monitorAccountDetailUseCase.stub {
            on { invoke() } doReturn emptyFlow()
        }

        underTest = createUnderTest()
    }

    private fun createUnderTest() = AddToAlbumViewModel(
            savedStateHandle = SavedStateHandle(),
            getUserAlbums = getUserAlbums,
            getAlbumPhotos = getAlbumPhotos,
            getNextDefaultAlbumNameUseCase = getNextDefaultAlbumNameUseCase,
            getProscribedAlbumNamesUseCase = getProscribedAlbumNamesUseCase,
            createAlbumUseCase = createAlbumUseCase,
            addPhotosToAlbum = addPhotosToAlbum,
            getVideoPlaylistsUseCase = getVideoPlaylistsUseCase,
            createVideoPlaylistUseCase = createVideoPlaylistUseCase,
            monitorVideoPlaylistSetsUpdateUseCase = monitorVideoPlaylistSetsUpdateUseCase,
            addVideosToPlaylistUseCase = addVideosToPlaylistUseCase,
            videoPlaylistUIEntityMapper = videoPlaylistUIEntityMapper,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            context = mock(),
            appScope = TestScope(),
            defaultDispatcher = UnconfinedTestDispatcher(),
    )

    @AfterEach
    fun tearDown() {
        reset(
            getUserAlbums,
            getAlbumPhotos,
            getNextDefaultAlbumNameUseCase,
            getProscribedAlbumNamesUseCase,
            createAlbumUseCase,
            addPhotosToAlbum,
            getVideoPlaylistsUseCase,
            createVideoPlaylistUseCase,
            monitorVideoPlaylistSetsUpdateUseCase,
            addVideosToPlaylistUseCase,
            videoPlaylistUIEntityMapper,
            monitorShowHiddenItemsUseCase,
            monitorAccountDetailUseCase,
            getBusinessStatusUseCase,
            monitorStorageStateEventUseCase,
        )
    }

    @Test
    fun `test that init emits the user albums with their photo counts`() = runTest {
        underTest.stateFlow.test {
            val state = awaitItem()
            assertThat(state.isLoadingAlbums).isFalse()
            assertThat(state.albums).containsExactly(album to 2)
        }
    }

    @Test
    fun `test that init emits every album with its own photo count when the first album waits for the second one`() =
        runTest {
            val slowAlbum = album.copy(id = AlbumId(2L), creationTime = 2L)
            val fastAlbum = album.copy(id = AlbumId(3L), creationTime = 3L)
            getUserAlbums.stub {
                on { invoke() } doReturn flowOf(listOf(slowAlbum, fastAlbum))
            }
            val fastAlbumRequested = CompletableDeferred<Unit>()
            getAlbumPhotos.stub {
                on { invoke(slowAlbum.id, true) } doReturn flow {
                    fastAlbumRequested.await()
                    emit(List(3) { mock<Photo.Image>() })
                }
                on { invoke(fastAlbum.id, true) } doReturn flow {
                    fastAlbumRequested.complete(Unit)
                    emit(listOf(mock<Photo.Image>()))
                }
            }

            createUnderTest().stateFlow.test {
                var state = awaitItem()
                while (state.albums.isEmpty()) state = awaitItem()
                assertThat(state.albums).containsExactly(fastAlbum to 1, slowAlbum to 3).inOrder()
            }
        }
}
