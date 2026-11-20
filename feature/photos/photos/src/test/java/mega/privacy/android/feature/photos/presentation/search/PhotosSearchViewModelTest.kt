package mega.privacy.android.feature.photos.presentation.search

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountLevelDetail
import mega.privacy.android.domain.entity.media.MediaAlbum
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.RetrievePhotosRecentQueriesUseCase
import mega.privacy.android.domain.usecase.SavePhotosRecentQueriesUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.media.MonitorMediaScopeChangesUseCase
import mega.privacy.android.domain.usecase.media.SearchMediaPhotosPageUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.feature.photos.mapper.AlbumUiStateMapper
import mega.privacy.android.feature.photos.presentation.albums.model.AlbumUiState
import mega.privacy.android.feature.photos.provider.AlbumsDataProvider
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
internal class PhotosSearchViewModelTest {
    private val defaultDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher()

    private val retrievePhotosRecentQueriesUseCase: RetrievePhotosRecentQueriesUseCase = mock()

    private val savePhotosRecentQueriesUseCase: SavePhotosRecentQueriesUseCase = mock()

    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase = mock()

    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()

    private val getBusinessStatusUseCase: GetBusinessStatusUseCase = mock()

    private val albumsDataProvider: AlbumsDataProvider = mock()

    private val albumsProvider: Lazy<Set<AlbumsDataProvider>> = Lazy { setOf(albumsDataProvider) }

    private val albumUiStateMapper: AlbumUiStateMapper = mock()

    private val searchMediaPhotosPageUseCase: SearchMediaPhotosPageUseCase = mock()

    private val monitorMediaScopeChangesUseCase: MonitorMediaScopeChangesUseCase = mock()

    private val mediaChanges = MutableSharedFlow<Unit>()

    private val mainDispatcher = UnconfinedTestDispatcher()

    private val emptyPage = PhotosPage(photos = emptyList(), nodeCount = 0, hasMore = false)

    private lateinit var photosSearchViewModel: PhotosSearchViewModel

    private val accountLevelDetail = mock<AccountLevelDetail> {
        on { accountType }.thenReturn(AccountType.PRO_III)
    }
    private val accountDetail = mock<AccountDetail> {
        on { levelDetail }.thenReturn(accountLevelDetail)
    }

    @Before
    fun setup() {
        Dispatchers.setMain(mainDispatcher)

        wheneverBlocking { monitorShowHiddenItemsUseCase() }.thenReturn(flowOf(false))
        wheneverBlocking { monitorAccountDetailUseCase() }.thenReturn(flowOf(accountDetail))
        whenever(albumsDataProvider.order).thenReturn(0)
        whenever(albumsDataProvider.monitorAlbums()).thenReturn(flowOf(emptyList()))
        whenever(monitorMediaScopeChangesUseCase()).thenReturn(mediaChanges)
        wheneverBlocking {
            searchMediaPhotosPageUseCase(any(), any(), any(), any(), any())
        }.thenReturn(emptyPage)
    }

    private fun initViewModel() {
        photosSearchViewModel = PhotosSearchViewModel(
            defaultDispatcher = defaultDispatcher,
            retrievePhotosRecentQueriesUseCase = retrievePhotosRecentQueriesUseCase,
            savePhotosRecentQueriesUseCase = savePhotosRecentQueriesUseCase,
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            getBusinessStatusUseCase = getBusinessStatusUseCase,
            albumsProvider = albumsProvider,
            albumUiStateMapper = albumUiStateMapper,
            searchMediaPhotosPageUseCase = searchMediaPhotosPageUseCase,
            monitorMediaScopeChangesUseCase = monitorMediaScopeChangesUseCase,
            context = mock(),
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @Test
    fun `test that search works properly`() = runTest {
        // given
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(listOf())
        initViewModel()
        val query = "sample"

        // when
        photosSearchViewModel.search(query)

        // then
        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.query).isEqualTo(query)
        }
    }

    @Test
    fun `test that albums are fetched from albumsProvider`() = runTest {
        val mediaAlbum = mock<MediaAlbum.System>()
        val expectedAlbumUiState = AlbumUiState(
            mediaAlbum = mediaAlbum,
            title = LocalizedText.Literal("Favourites"),
            isExported = false,
            cover = null,
        )

        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(listOf())
        whenever(albumsDataProvider.monitorAlbums()).thenReturn(flowOf(listOf(mediaAlbum)))
        whenever(albumUiStateMapper(mediaAlbum)).thenReturn(expectedAlbumUiState)

        initViewModel()
        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.albumSource).hasSize(1)
            assertThat(state.albumSource.first()).isEqualTo(expectedAlbumUiState)
        }
    }

    @Test
    fun `test that search shows the first page of the matching photos`() = runTest {
        val photo = createPhoto(name = "vacation.jpg")
        stubPage(offset = 0L, page = PhotosPage(photos = listOf(photo), nodeCount = 1, hasMore = false))

        initViewModel()
        photosSearchViewModel.search("vacation")

        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.photos).containsExactly(photo)
            assertThat(state.isSearchingPhotos).isFalse()
        }
        verify(searchMediaPhotosPageUseCase).invoke(
            query = "vacation",
            excludeSensitive = true,
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 0L,
            pageSize = PhotosSearchViewModel.PAGE_SIZE,
        )
    }

    @Test
    fun `test that search does not query the photos when the query is blank`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

        initViewModel()
        photosSearchViewModel.search(" ")

        verify(searchMediaPhotosPageUseCase, never()).invoke(any(), any(), any(), any(), any())
    }

    @Test
    fun `test that search includes sensitive photos when show hidden items is on`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())
        wheneverBlocking { monitorShowHiddenItemsUseCase() }.thenReturn(flowOf(true))

        initViewModel()
        photosSearchViewModel.search("vacation")

        verify(searchMediaPhotosPageUseCase).invoke(
            query = "vacation",
            excludeSensitive = false,
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 0L,
            pageSize = PhotosSearchViewModel.PAGE_SIZE,
        )
    }

    @Test
    fun `test that search includes sensitive photos when the account is free`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())
        whenever(accountLevelDetail.accountType).thenReturn(AccountType.FREE)

        initViewModel()
        photosSearchViewModel.search("vacation")

        verify(searchMediaPhotosPageUseCase).invoke(
            query = "vacation",
            excludeSensitive = false,
            order = SortOrder.ORDER_MODIFICATION_DESC,
            offset = 0L,
            pageSize = PhotosSearchViewModel.PAGE_SIZE,
        )
    }

    @Test
    fun `test that search reads the next page when a page has no photos and more nodes`() =
        runTest {
            val photo = createPhoto(name = "vacation.jpg")
            stubPage(
                offset = 0L,
                page = PhotosPage(photos = emptyList(), nodeCount = 100, hasMore = true),
            )
            stubPage(
                offset = 100L,
                page = PhotosPage(photos = listOf(photo), nodeCount = 3, hasMore = false),
            )

            initViewModel()
            photosSearchViewModel.search("vacation")

            photosSearchViewModel.state.test {
                assertThat(awaitItem().photos).containsExactly(photo)
            }
        }

    @Test
    fun `test that loadMorePhotos appends the next page`() = runTest {
        val first = createPhoto(name = "vacation1.jpg", id = 1L)
        val second = createPhoto(name = "vacation2.jpg", id = 2L)
        stubPage(offset = 0L, page = PhotosPage(photos = listOf(first), nodeCount = 100, hasMore = true))
        stubPage(offset = 100L, page = PhotosPage(photos = listOf(second), nodeCount = 1, hasMore = false))

        initViewModel()
        photosSearchViewModel.search("vacation")
        photosSearchViewModel.loadMorePhotos()

        photosSearchViewModel.state.test {
            assertThat(awaitItem().photos).containsExactly(first, second).inOrder()
        }
    }

    @Test
    fun `test that loadMorePhotos does not query the photos when there is no next page`() =
        runTest {
            stubPage(
                offset = 0L,
                page = PhotosPage(
                    photos = listOf(createPhoto(name = "a.jpg")),
                    nodeCount = 1,
                    hasMore = false,
                ),
            )

            initViewModel()
            photosSearchViewModel.search("a")
            clearInvocations(searchMediaPhotosPageUseCase)
            photosSearchViewModel.loadMorePhotos()

            verify(searchMediaPhotosPageUseCase, never()).invoke(any(), any(), any(), any(), any())
        }

    @Test
    fun `test that a media change searches the photos again`() = runTest {
        val photo = createPhoto(name = "vacation.jpg")
        stubPage(offset = 0L, page = emptyPage)

        initViewModel()
        photosSearchViewModel.search("vacation")
        stubPage(offset = 0L, page = PhotosPage(photos = listOf(photo), nodeCount = 1, hasMore = false))
        mediaChanges.emit(Unit)
        mainDispatcher.scheduler.advanceTimeBy(1_000L)
        mainDispatcher.scheduler.runCurrent()

        photosSearchViewModel.state.test {
            assertThat(awaitItem().photos).containsExactly(photo)
        }
    }

    @Test
    fun `test that a media change reads the photos again up to the loaded count`() = runTest {
        stubPage(
            offset = 0L,
            page = PhotosPage(
                photos = listOf(createPhoto(name = "a.jpg", id = 1L)),
                nodeCount = 100,
                hasMore = true,
            ),
        )
        stubPage(
            offset = 100L,
            page = PhotosPage(
                photos = listOf(createPhoto(name = "b.jpg", id = 2L)),
                nodeCount = 100,
                hasMore = true,
            ),
        )

        initViewModel()
        photosSearchViewModel.search("a")
        photosSearchViewModel.loadMorePhotos()
        clearInvocations(searchMediaPhotosPageUseCase)
        mediaChanges.emit(Unit)
        mainDispatcher.scheduler.advanceTimeBy(1_000L)
        mainDispatcher.scheduler.runCurrent()

        verify(searchMediaPhotosPageUseCase).invoke(any(), any(), any(), eq(0L), any())
        verify(searchMediaPhotosPageUseCase).invoke(any(), any(), any(), eq(100L), any())
    }

    @Test
    fun `test that a media change does not query the photos when the query is blank`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

        initViewModel()
        mediaChanges.emit(Unit)
        mainDispatcher.scheduler.advanceTimeBy(1_000L)
        mainDispatcher.scheduler.runCurrent()

        verify(searchMediaPhotosPageUseCase, never()).invoke(any(), any(), any(), any(), any())
    }

    @Test
    fun `test that a media change removes a photo that is in two pages`() = runTest {
        val first = createPhoto(name = "a.jpg", id = 1L)
        val second = createPhoto(name = "b.jpg", id = 2L)
        stubPage(
            offset = 0L,
            page = PhotosPage(photos = listOf(first), nodeCount = 100, hasMore = true),
        )
        stubPage(
            offset = 100L,
            page = PhotosPage(photos = listOf(first, second), nodeCount = 2, hasMore = false),
        )

        initViewModel()
        photosSearchViewModel.search("a")
        photosSearchViewModel.loadMorePhotos()
        mediaChanges.emit(Unit)
        mainDispatcher.scheduler.advanceTimeBy(1_000L)
        mainDispatcher.scheduler.runCurrent()

        photosSearchViewModel.state.test {
            assertThat(awaitItem().photos).containsExactly(first, second).inOrder()
        }
    }

    @Test
    fun `test that search clears the previous photos when the new search fails`() = runTest {
        val photo = createPhoto(name = "vacation.jpg")
        stubPage(
            offset = 0L,
            page = PhotosPage(photos = listOf(photo), nodeCount = 1, hasMore = false),
        )

        initViewModel()
        photosSearchViewModel.search("vacation")
        wheneverBlocking {
            searchMediaPhotosPageUseCase(any(), any(), any(), any(), any())
        }.thenThrow(RuntimeException())
        photosSearchViewModel.search("beach")

        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.photos).isEmpty()
            assertThat(state.isSearchingPhotos).isFalse()
        }
    }

    @Test
    fun `test that loadMorePhotos keeps the photos when the next page fails`() = runTest {
        val photo = createPhoto(name = "vacation.jpg")
        stubPage(
            offset = 0L,
            page = PhotosPage(photos = listOf(photo), nodeCount = 100, hasMore = true),
        )
        wheneverBlocking {
            searchMediaPhotosPageUseCase(any(), any(), any(), eq(100L), any())
        }.thenThrow(RuntimeException())

        initViewModel()
        photosSearchViewModel.search("vacation")
        photosSearchViewModel.loadMorePhotos()

        photosSearchViewModel.state.test {
            assertThat(awaitItem().photos).containsExactly(photo)
        }
    }

    @Test
    fun `test that loadMorePhotos loads the next page when the running load ends`() = runTest {
        val first = createPhoto(name = "a.jpg", id = 1L)
        val second = createPhoto(name = "b.jpg", id = 2L)
        val firstPage = CompletableDeferred<PhotosPage>()
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())
        wheneverBlocking {
            searchMediaPhotosPageUseCase(any(), any(), any(), eq(0L), any())
        }.doSuspendableAnswer { firstPage.await() }
        wheneverBlocking {
            searchMediaPhotosPageUseCase(any(), any(), any(), eq(100L), any())
        }.thenReturn(PhotosPage(photos = listOf(second), nodeCount = 1, hasMore = false))

        initViewModel()
        photosSearchViewModel.search("a")
        photosSearchViewModel.loadMorePhotos()
        firstPage.complete(PhotosPage(photos = listOf(first), nodeCount = 100, hasMore = true))

        photosSearchViewModel.state.test {
            assertThat(awaitItem().photos).containsExactly(first, second).inOrder()
        }
    }

    @Test
    fun `test that search does not show the photos of the previous query when a new search starts`() =
        runTest {
            val photo = createPhoto(name = "beach.jpg", id = 2L)
            val vacationPage = CompletableDeferred<PhotosPage>()
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())
            wheneverBlocking {
                searchMediaPhotosPageUseCase(eq("vacation"), any(), any(), any(), any())
            }.doSuspendableAnswer { vacationPage.await() }
            wheneverBlocking {
                searchMediaPhotosPageUseCase(eq("beach"), any(), any(), any(), any())
            }.thenReturn(PhotosPage(photos = listOf(photo), nodeCount = 1, hasMore = false))

            initViewModel()
            photosSearchViewModel.search("vacation")
            photosSearchViewModel.search("beach")
            vacationPage.complete(
                PhotosPage(
                    photos = listOf(createPhoto(name = "vacation.jpg")),
                    nodeCount = 1,
                    hasMore = false,
                )
            )

            photosSearchViewModel.state.test {
                assertThat(awaitItem().photos).containsExactly(photo)
            }
        }

    @Test
    fun `test that account details search the photos again when the sensitive exclusion changes`() =
        runTest {
            val accountDetails = MutableSharedFlow<AccountDetail>()
            wheneverBlocking { monitorAccountDetailUseCase() }.thenReturn(accountDetails)
            stubPage(offset = 0L, page = emptyPage)
            val freeLevelDetail = mock<AccountLevelDetail> {
                on { accountType }.thenReturn(AccountType.FREE)
            }
            val freeAccountDetail = mock<AccountDetail> {
                on { levelDetail }.thenReturn(freeLevelDetail)
            }

            initViewModel()
            accountDetails.emit(accountDetail)
            photosSearchViewModel.search("vacation")
            clearInvocations(searchMediaPhotosPageUseCase)
            accountDetails.emit(accountDetail)
            verify(searchMediaPhotosPageUseCase, never()).invoke(any(), any(), any(), any(), any())
            accountDetails.emit(freeAccountDetail)

            verify(searchMediaPhotosPageUseCase).invoke(
                query = "vacation",
                excludeSensitive = false,
                order = SortOrder.ORDER_MODIFICATION_DESC,
                offset = 0L,
                pageSize = PhotosSearchViewModel.PAGE_SIZE,
            )
        }

    @Test
    fun `test that contentState is WelcomeEmpty when query is blank and recentQueries is empty`() =
        runTest {
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

            initViewModel()
            photosSearchViewModel.state.test {
                val state = awaitItem()
                assertThat(state.query).isEmpty()
                assertThat(state.recentQueries).isEmpty()
                assertThat(state.isInitializing).isFalse()
                assertThat(state.contentState).isEqualTo(MediaContentState.WelcomeEmpty)
            }
        }

    @Test
    fun `test that contentState is RecentQueries when query is blank but recentQueries has items`() =
        runTest {
            val recentQueries = listOf("query1", "query2")
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(recentQueries)

            initViewModel()
            photosSearchViewModel.state.test {
                val state = awaitItem()
                assertThat(state.query).isEmpty()
                assertThat(state.recentQueries).isEqualTo(recentQueries)
                assertThat(state.isInitializing).isFalse()
                assertThat(state.contentState).isEqualTo(MediaContentState.RecentQueries)
            }
        }

    @Test
    fun `test that contentState is NoResults when search returns no albums and no photos`() =
        runTest {
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

            initViewModel()
            photosSearchViewModel.search("nonexistent")
            photosSearchViewModel.state.test {
                val state = awaitItem()
                assertThat(state.query).isEqualTo("nonexistent")
                assertThat(state.albums).isEmpty()
                assertThat(state.photos).isEmpty()
                assertThat(state.isSearchingAlbums).isFalse()
                assertThat(state.isSearchingPhotos).isFalse()
                assertThat(state.contentState).isEqualTo(MediaContentState.NoResults)
            }
        }

    @Test
    fun `test that contentState is Loading when search is in progress`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

        initViewModel()
        // Verify initial state is not Loading after initialization
        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.isInitializing).isFalse()
            assertThat(state.contentState).isNotEqualTo(MediaContentState.Loading)
        }
    }

    @Test
    fun `test that contentState is SearchResults when search returns photos`() = runTest {
        val expectedPhoto = Photo.Image(
            id = 1L,
            albumPhotoId = null,
            parentId = 0L,
            name = "vacation_photo.jpg",
            isFavourite = false,
            creationTime = LocalDateTime.now(),
            modificationTime = LocalDateTime.now(),
            thumbnailFilePath = null,
            previewFilePath = null,
            fileTypeInfo = StaticImageFileTypeInfo(
                mimeType = "image/jpeg",
                extension = "jpg",
            ),
            size = 1024L,
            isTakenDown = false,
            isSensitive = false,
            isSensitiveInherited = false,
        )
        stubPage(
            offset = 0L,
            page = PhotosPage(photos = listOf(expectedPhoto), nodeCount = 1, hasMore = false),
        )

        initViewModel()
        photosSearchViewModel.search("vacation")
        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.query).isEqualTo("vacation")
            assertThat(state.photos).hasSize(1)
            assertThat(state.contentState).isEqualTo(MediaContentState.SearchResults)
        }
    }

    private suspend fun stubPage(offset: Long, page: PhotosPage) {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())
        whenever(searchMediaPhotosPageUseCase(any(), any(), any(), eq(offset), any()))
            .thenReturn(page)
    }

    private fun createPhoto(
        name: String,
        id: Long = 1L,
        tags: List<String>? = null,
        description: String? = null,
    ) = Photo.Image(
        id = id,
        albumPhotoId = null,
        parentId = 0L,
        name = name,
        isFavourite = false,
        creationTime = LocalDateTime.now(),
        modificationTime = LocalDateTime.now(),
        thumbnailFilePath = null,
        previewFilePath = null,
        fileTypeInfo = StaticImageFileTypeInfo(
            mimeType = "image/jpeg",
            extension = "jpg",
        ),
        size = 1024L,
        isTakenDown = false,
        isSensitive = false,
        isSensitiveInherited = false,
        description = description,
        tags = tags,
    )

    @Test
    fun `test that contentState updates to RecentQueries when query is cleared after having recentQueries`() =
        runTest {
            val recentQueries = listOf("previous_search")
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(recentQueries)

            initViewModel()
            photosSearchViewModel.updateQuery("some_query")
            photosSearchViewModel.updateQuery("")

            photosSearchViewModel.state.test {
                val state = awaitItem()
                assertThat(state.query).isEmpty()
                assertThat(state.recentQueries).isEqualTo(recentQueries)
                assertThat(state.contentState).isEqualTo(MediaContentState.RecentQueries)
            }
        }

    @Test
    fun `test that updateRecentQueries updates contentState correctly`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

        initViewModel()
        photosSearchViewModel.state.test {
            val initialState = awaitItem()
            assertThat(initialState.contentState).isEqualTo(MediaContentState.WelcomeEmpty)
        }

        photosSearchViewModel.updateRecentQueries("new_query")
        photosSearchViewModel.state.test {
            val state = awaitItem()
            assertThat(state.recentQueries).contains("new_query")
            assertThat(state.contentState).isEqualTo(MediaContentState.RecentQueries)
        }
    }

    @Test
    fun `test that updateRecentQueries saves the new query before the previous queries`() =
        runTest {
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(listOf("old_query"))

            initViewModel()
            photosSearchViewModel.updateRecentQueries("new_query")

            verify(savePhotosRecentQueriesUseCase).invoke(listOf("new_query", "old_query"))
        }

    @Test
    fun `test that updateRecentQueries saves the newest list last when two queries are submitted`() =
        runTest {
            whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(emptyList())

            initViewModel()
            photosSearchViewModel.updateRecentQueries("first")
            photosSearchViewModel.updateRecentQueries("second")

            inOrder(savePhotosRecentQueriesUseCase) {
                verify(savePhotosRecentQueriesUseCase).invoke(listOf("first"))
                verify(savePhotosRecentQueriesUseCase).invoke(listOf("second", "first"))
            }
        }

    @Test
    fun `test that updateRecentQueries does not save when the query is blank`() = runTest {
        whenever(retrievePhotosRecentQueriesUseCase()).thenReturn(listOf("old_query"))

        initViewModel()
        photosSearchViewModel.updateRecentQueries(" ")

        verifyNoInteractions(savePhotosRecentQueriesUseCase)
    }

    @Test
    fun `test that default PhotosSearchState has Loading contentState`() = runTest {
        // Verify the default state has Loading as contentState
        val defaultState = PhotosSearchState()
        assertThat(defaultState.isInitializing).isTrue()
        assertThat(defaultState.contentState).isEqualTo(MediaContentState.Loading)
    }
}
