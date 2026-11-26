package mega.privacy.android.feature.clouddrive.presentation.filelink

import java.util.stream.Stream
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.ParameterizedTest
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.core.test.RecordingTimberTree
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.RecentlyViewedLinkType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.ViewedLink
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.exception.PublicNodeException
import mega.privacy.android.domain.usecase.HasCredentialsUseCase
import mega.privacy.android.domain.usecase.advertisements.QueryAdsUseCase
import mega.privacy.android.domain.usecase.filelink.GetNewFormatPublicLinkUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.viewedlinks.RemoveViewedLinkByUrlUseCase
import mega.privacy.android.domain.usecase.viewedlinks.SaveViewedLinkUseCase
import mega.privacy.android.feature.clouddrive.presentation.filelink.model.FileLinkAction
import mega.privacy.android.feature.clouddrive.presentation.filelink.model.FileLinkContentState
import mega.privacy.android.navigation.PendingFileLinkPreviewAutoOpen
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import timber.log.Timber
import kotlin.time.Duration.Companion.seconds

@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class FileLinkViewModelTest {

    private val getPublicNodeUseCase: GetPublicNodeUseCase = mock()
    private val hasCredentialsUseCase: HasCredentialsUseCase = mock()
    private val saveViewedLinkUseCase: SaveViewedLinkUseCase = mock()
    private val removeViewedLinkByUrlUseCase: RemoveViewedLinkByUrlUseCase = mock()
    private val queryAdsUseCase: QueryAdsUseCase = mock()
    private val fileTypeIconMapper: FileTypeIconMapper = mock()
    private val durationInSecondsTextMapper = DurationInSecondsTextMapper()
    private val pendingFileLinkPreviewAutoOpen = PendingFileLinkPreviewAutoOpen()
    private val getNewFormatPublicLinkUseCase: GetNewFormatPublicLinkUseCase = mock()

    private lateinit var underTest: FileLinkViewModel

    @BeforeEach
    fun resetMocks() {
        Mockito.reset(
            getPublicNodeUseCase,
            hasCredentialsUseCase,
            saveViewedLinkUseCase,
            removeViewedLinkByUrlUseCase,
            getNewFormatPublicLinkUseCase,
            queryAdsUseCase,
            fileTypeIconMapper,
        )
    }

    private fun initViewModel(uriString: String? = null) {
        underTest = FileLinkViewModel(
            getPublicNodeUseCase = getPublicNodeUseCase,
            hasCredentialsUseCase = hasCredentialsUseCase,
            saveViewedLinkUseCase = saveViewedLinkUseCase,
            removeViewedLinkByUrlUseCase = removeViewedLinkByUrlUseCase,
            queryAdsUseCase = queryAdsUseCase,
            fileTypeIconMapper = fileTypeIconMapper,
            durationInSecondsTextMapper = durationInSecondsTextMapper,
            pendingFileLinkPreviewAutoOpen = pendingFileLinkPreviewAutoOpen,
            getNewFormatPublicLinkUseCase = getNewFormatPublicLinkUseCase,
            args = FileLinkViewModel.Args(uriString = uriString),
        )
    }

    private fun mockFileNode(
        id: Long = 1L,
        name: String = "file.txt",
        size: Long = 1024L,
    ): TypedFileNode {
        val info = UnknownFileTypeInfo(
            mimeType = "",
            extension = name.split('.').last()
        )
        return mock {
            on { this.id } doReturn NodeId(id)
            on { this.name } doReturn name
            on { this.size } doReturn size
            on { this.type } doReturn info
        }
    }

    @Test
    fun `test that url is set in uiState when uriString is provided`() = runTest {
        val url = "https://mega.nz/file/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenThrow(PublicNodeException.GenericError())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().url).isEqualTo(url)
        }
    }

    @Test
    fun `test that shareUrl is set to the new format link when the node is fetched`() = runTest {
        val url = "https://mega.nz/#!abc!key"
        val newFormatUrl = "https://mega.nz/file/abc#key"
        val node = mockFileNode()
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        whenever(getNewFormatPublicLinkUseCase(url)).thenReturn(newFormatUrl)
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.url).isEqualTo(url)
            assertThat(state.shareUrl).isEqualTo(newFormatUrl)
        }
    }

    @Test
    fun `test that init does not call getPublicNodeUseCase when uriString is null`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        initViewModel(uriString = null)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FileLinkContentState.Loading)
        }
        verifyNoInteractions(getPublicNodeUseCase)
    }

    @Test
    fun `test that formattedDuration is set when fetched node is a video file`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(7L)
            on { name } doReturn "Hobbiton.mp4"
            on { size } doReturn 647_000_000L
            on { type } doReturn VideoFileTypeInfo(
                mimeType = "video/mp4",
                extension = "mp4",
                duration = 170.seconds,
            )
        }
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FileLinkContentState.Loaded::class.java)
            val loaded = state.contentState as FileLinkContentState.Loaded
            assertThat(loaded.formattedDuration).isEqualTo("2:50")
            assertThat(loaded.isVideo).isTrue()
        }
    }

    @Test
    fun `test that autoOpenPreview is true when the link preview is armed`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mockFileNode()
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        pendingFileLinkPreviewAutoOpen.arm()
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().autoOpenPreview).isTrue()
        }
    }

    @Test
    fun `test that autoOpenPreview is false when the link preview is not armed`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mockFileNode()
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().autoOpenPreview).isFalse()
        }
    }

    @Test
    fun `test that formattedDuration is set when fetched node is an audio file`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mock<TypedFileNode> {
            on { id } doReturn NodeId(8L)
            on { name } doReturn "Song.mp3"
            on { size } doReturn 5_000_000L
            on { type } doReturn AudioFileTypeInfo(
                mimeType = "audio/mpeg",
                extension = "mp3",
                duration = 245.seconds,
            )
        }
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FileLinkContentState.Loaded::class.java)
            val loaded = state.contentState as FileLinkContentState.Loaded
            assertThat(loaded.formattedDuration).isEqualTo("4:05")
            assertThat(loaded.isVideo).isFalse()
        }
    }

    @Test
    fun `test that formattedDuration is null when fetched node is not a media file`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mockFileNode()
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.contentState).isInstanceOf(FileLinkContentState.Loaded::class.java)
            val loaded = state.contentState as FileLinkContentState.Loaded
            assertThat(loaded.formattedDuration).isNull()
        }
    }

    @Test
    fun `test that init emits Loaded with fileNode wrapped in PublicLinkFile and iconRes when getPublicNode succeeds`() =
        runTest {
            val url = "https://mega.nz/file/abc#key"
            val node = mockFileNode()
            whenever(hasCredentialsUseCase()).thenReturn(true)
            whenever(getPublicNodeUseCase(url)).thenReturn(node)
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.contentState).isInstanceOf(FileLinkContentState.Loaded::class.java)
                assertThat(state.fileNode).isInstanceOf(PublicLinkFile::class.java)
                assertThat(state.fileNode?.node).isEqualTo(node)
                assertThat(state.hasCredentials).isTrue()
            }
        }

    @Test
    fun `test that init emits DecryptionKeyRequired when DecryptionKeyRequired exception is thrown`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.contentState).isInstanceOf(
                    FileLinkContentState.DecryptionKeyRequired::class.java
                )
                val keyState = state.contentState as FileLinkContentState.DecryptionKeyRequired
                assertThat(keyState.url).isEqualTo(url)
                assertThat(keyState.isKeyIncorrect).isFalse()
            }
        }

    @ParameterizedTest(name = "link {0} asks for the key of {1}")
    @MethodSource("linksWithWrongKey")
    fun `test that init asks for the key again when the key in the link is wrong`(
        url: String,
        expectedUrl: String,
    ) = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url))
            .thenThrow(PublicNodeException.InvalidDecryptionKey())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(
                FileLinkContentState.DecryptionKeyRequired(url = expectedUrl, isKeyIncorrect = true)
            )
        }
    }

    private fun linksWithWrongKey() = Stream.of(
        Arguments.of("https://mega.nz/file/abc#wrongKey", "https://mega.nz/file/abc"),
        Arguments.of("https://mega.nz/#!abc!wrongKey", "https://mega.nz/#!abc"),
    )

    @Test
    fun `test that a key typed after a wrong key in the link replaces the wrong key`() = runTest {
        val url = "https://mega.nz/file/abc#wrongKey"
        val fixedUrl = "https://mega.nz/file/abc#rightKey"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url))
            .thenThrow(PublicNodeException.InvalidDecryptionKey())
        whenever(getPublicNodeUseCase(fixedUrl))
            .thenThrow(PublicNodeException.InvalidDecryptionKey())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.processAction(FileLinkAction.DecryptionKeyEntered("rightKey"))
        advanceUntilIdle()

        verify(getPublicNodeUseCase).invoke(fixedUrl)
    }

    @Test
    fun `test that init emits Expired when Expired exception is thrown`() = runTest {
        val url = "https://mega.nz/file/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenThrow(PublicNodeException.Expired())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FileLinkContentState.Expired)
        }
    }

    @Test
    fun `test that init emits Unavailable when GenericError exception is thrown`() = runTest {
        val url = "https://mega.nz/file/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenThrow(PublicNodeException.GenericError())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FileLinkContentState.Unavailable)
        }
    }

    @Test
    fun `test that url is updated to the link with the key when DecryptionKeyEntered succeeds`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            val key = "decryptionKey"
            val combined = "$url#$key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            val node = mockFileNode()
            whenever(getPublicNodeUseCase(combined)).thenReturn(node)
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.processAction(FileLinkAction.DecryptionKeyEntered(key))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().url).isEqualTo(combined)
            }
        }

    @Test
    fun `test that url is not updated when DecryptionKeyEntered fails with an incorrect key`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            val wrongKey = "wrongKey"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            whenever(getPublicNodeUseCase("$url#$wrongKey"))
                .thenThrow(PublicNodeException.InvalidDecryptionKey())
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.processAction(FileLinkAction.DecryptionKeyEntered(wrongKey))
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().url).isEqualTo(url)
            }
        }

    @Test
    fun `test that DecryptionKeyEntered combines url and key with hash for new file link format`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            val key = "decryptionKey"
            val combined = "$url#$key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            val node = mockFileNode()
            whenever(getPublicNodeUseCase(combined)).thenReturn(node)
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.processAction(FileLinkAction.DecryptionKeyEntered(key))
            advanceUntilIdle()

            verify(getPublicNodeUseCase).invoke(combined)
            underTest.uiState.test {
                assertThat(awaitItem().contentState)
                    .isInstanceOf(FileLinkContentState.Loaded::class.java)
            }
        }

    @Test
    fun `test that DecryptionKeyEntered combines url and key with bang for old file link format`() =
        runTest {
            val url = "https://mega.nz/#!abc"
            val key = "decryptionKey"
            val combined = "$url!$key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            val node = mockFileNode()
            whenever(getPublicNodeUseCase(combined)).thenReturn(node)
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.processAction(FileLinkAction.DecryptionKeyEntered(key))
            advanceUntilIdle()

            verify(getPublicNodeUseCase).invoke(combined)
        }

    @Test
    fun `test that DecryptionKeyEntered with invalid key emits DecryptionKeyRequired with isKeyIncorrect true`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            val key = "wrongKey"
            val combined = "$url#$key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            whenever(getPublicNodeUseCase(combined))
                .thenThrow(PublicNodeException.InvalidDecryptionKey())
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.processAction(FileLinkAction.DecryptionKeyEntered(key))
            advanceUntilIdle()

            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.contentState).isInstanceOf(
                    FileLinkContentState.DecryptionKeyRequired::class.java
                )
                val keyState = state.contentState as FileLinkContentState.DecryptionKeyRequired
                assertThat(keyState.isKeyIncorrect).isTrue()
                assertThat(keyState.url).isEqualTo(url)
            }
        }

    @Test
    fun `test that DecryptionKeyEntered ignores blank keys`() = runTest {
        val url = "https://mega.nz/file/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url))
            .thenThrow(PublicNodeException.DecryptionKeyRequired())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.processAction(FileLinkAction.DecryptionKeyEntered("   "))
        advanceUntilIdle()

        verify(getPublicNodeUseCase, never()).invoke("$url#")
    }

    @Test
    fun `test that DecryptionKeyDialogDismissed resets contentState to Loading`() = runTest {
        val url = "https://mega.nz/file/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url))
            .thenThrow(PublicNodeException.DecryptionKeyRequired())
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.processAction(FileLinkAction.DecryptionKeyDialogDismissed)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().contentState).isEqualTo(FileLinkContentState.Loading)
        }
    }

    @Test
    fun `test that viewed link is saved when getPublicNode succeeds`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mockFileNode(id = 42L, name = "doc.pdf")
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        initViewModel(uriString = url)
        advanceUntilIdle()

        verify(saveViewedLinkUseCase).invoke(
            ViewedLink(
                nodeHandle = 42L,
                name = "doc.pdf",
                linkUrl = url,
                type = RecentlyViewedLinkType.FileLink,
                accessedTimestamp = null,
            )
        )
    }

    @Test
    fun `test that viewed link is removed when getPublicNode throws`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url)).thenThrow(PublicNodeException.GenericError())
            initViewModel(uriString = url)

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that viewed link is removed when DecryptionKeyRequired exception is thrown`() =
        runTest {
            val url = "https://mega.nz/file/abc"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url))
                .thenThrow(PublicNodeException.DecryptionKeyRequired())
            initViewModel(uriString = url)

            verify(removeViewedLinkByUrlUseCase).invoke(url)
        }

    @Test
    fun `test that the file link is not logged when removing the viewed link fails`() =
        runTest {
            val key = "SeCrEtFiLeKeY"
            val url = "https://mega.nz/file/abc#$key"
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url)).thenThrow(PublicNodeException.GenericError())
            whenever(removeViewedLinkByUrlUseCase(url)).thenThrow(RuntimeException())
            val tree = RecordingTimberTree()
            Timber.plant(tree)
            try {
                initViewModel(uriString = url)
            } finally {
                Timber.uproot(tree)
            }

            assertThat(tree.messages).isNotEmpty()
            assertThat(tree.messages.none { it.contains(key) }).isTrue()
        }

    @Test
    fun `test that viewed link is not removed when getPublicNode succeeds`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mockFileNode()
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        initViewModel(uriString = url)

        verify(removeViewedLinkByUrlUseCase, never()).invoke(any())
    }

    @Test
    fun `test that shouldShowAdsForLink reflects queryAdsUseCase result when getPublicNode succeeds`() =
        runTest {
            val url = "https://mega.nz/file/abc#key"
            val node = mockFileNode(id = 99L)
            whenever(hasCredentialsUseCase()).thenReturn(false)
            whenever(getPublicNodeUseCase(url)).thenReturn(node)
            whenever(queryAdsUseCase(99L)).thenReturn(true)
            initViewModel(uriString = url)
            advanceUntilIdle()

            underTest.uiState.test {
                assertThat(awaitItem().shouldShowAdsForLink).isTrue()
            }
        }

    @Test
    fun `test that shouldShowAdsForLink is false when queryAdsUseCase returns false`() = runTest {
        val url = "https://mega.nz/file/abc#key"
        val node = mockFileNode(id = 99L)
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenReturn(node)
        whenever(queryAdsUseCase(99L)).thenReturn(false)
        initViewModel(uriString = url)
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().shouldShowAdsForLink).isFalse()
        }
    }

    @Test
    fun `test that queryAdsUseCase is not called when getPublicNode fails`() = runTest {
        val url = "https://mega.nz/file/abc"
        whenever(hasCredentialsUseCase()).thenReturn(false)
        whenever(getPublicNodeUseCase(url)).thenThrow(PublicNodeException.GenericError())
        initViewModel(uriString = url)
        advanceUntilIdle()

        verifyNoInteractions(queryAdsUseCase)
    }

    @Test
    fun `test that hasCredentials reflects the use case result on init`() = runTest {
        whenever(hasCredentialsUseCase()).thenReturn(true)
        initViewModel()
        advanceUntilIdle()

        underTest.uiState.test {
            assertThat(awaitItem().hasCredentials).isTrue()
        }
    }

}
