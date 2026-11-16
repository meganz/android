package mega.privacy.android.app.nav

import android.content.Context
import android.content.Intent
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.EntryPointAccessors
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.app.mediaplayer.Nav3AudioPlayerRouteLauncher
import mega.privacy.android.app.presentation.zipbrowser.ZipBrowserComposeActivity
import mega.privacy.android.app.presentation.settings.compose.navigation.SettingsNavigatorImpl
import mega.privacy.android.app.presentation.videoplayer.Nav3VideoPlayerRouteLauncher
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileTypeInfoUseCase
import mega.privacy.android.navigation.OpenTextEditorParams
import mega.privacy.android.navigation.contract.queue.NavPriority
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.ChatListNavKey
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.ContactRequestsNavKey
import mega.privacy.android.navigation.destination.ContactsNavKey
import mega.privacy.android.navigation.destination.InviteContactNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.QrCodeNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.time.Duration

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MegaNavigatorImplTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val applicationScope = CoroutineScope(UnconfinedTestDispatcher())
    private val nodeContentUriIntentMapper = mock<NodeContentUriIntentMapper>()
    private val getFileTypeInfoUseCase = mock<GetFileTypeInfoUseCase>()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private val settingsNavigator =
        mock<SettingsNavigatorImpl>()
    private val getDomainNameUseCase = mock<GetDomainNameUseCase>()
    private val mediaPlayerIntentMapper = mock<MediaPlayerIntentMapper>()
    private val nav3VideoPlayerRouteLauncher = mock<Nav3VideoPlayerRouteLauncher>()
    private val nav3AudioPlayerRouteLauncher = mock<Nav3AudioPlayerRouteLauncher>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val navigationQueue = mock<NavigationEventQueue>()
    private val activityLifecycleHandler = mock<ActivityLifecycleHandler>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    private lateinit var underTest: MegaNavigatorImpl

    private val context = mock<Context>()

    @OptIn(ExperimentalCoroutinesApi::class)
    @BeforeAll
    fun setup() {
        underTest = MegaNavigatorImpl(
            applicationScope = applicationScope,
            nodeContentUriIntentMapper = nodeContentUriIntentMapper,
            getFileTypeInfoUseCase = getFileTypeInfoUseCase,
            getFileTypeInfoByNameUseCase = getFileTypeInfoByNameUseCase,
            settingsNavigator = settingsNavigator,
            getDomainNameUseCase = getDomainNameUseCase,
            mediaPlayerIntentMapper = mediaPlayerIntentMapper,
            nav3VideoPlayerRouteLauncher = nav3VideoPlayerRouteLauncher,
            nav3AudioPlayerRouteLauncher = nav3AudioPlayerRouteLauncher,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            navigationQueue = navigationQueue,
            activityLifecycleHandler = activityLifecycleHandler,
            snackbarEventQueue = snackbarEventQueue,
            mainDispatcher = UnconfinedTestDispatcher()
        )
    }

    @BeforeEach
    fun cleanUp() {
        reset(
            context,
            nodeContentUriIntentMapper,
            getFileTypeInfoUseCase,
            getFileTypeInfoByNameUseCase,
            settingsNavigator,
            getDomainNameUseCase,
            mediaPlayerIntentMapper,
            nav3VideoPlayerRouteLauncher,
            nav3AudioPlayerRouteLauncher,
            getFeatureFlagValueUseCase,
            navigationQueue,
            activityLifecycleHandler,
            snackbarEventQueue,
        )
        // A suspend function returning a non-null Boolean has no usable Mockito default: an
        // unstubbed call returns null and throws on unboxing. Every launch goes through this
        // one, so the default belongs here rather than in each test.
        runBlocking {
            whenever(nav3AudioPlayerRouteLauncher.playInVisibleMiniPlayer(any(), any()))
                .thenReturn(false)
        }
    }

    @Test
    fun `test that sendMessageConsideringSingleActivity queues message to snackbarEventQueue`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            val message = "Test warning message"

            underTest.sendMessageConsideringSingleActivity(context, message)

            verify(snackbarEventQueue).queueMessage(message)
            verify(context, never()).startActivity(argThat<Intent> {
                component?.className == MegaActivity::class.java.name
            })
        }

    @Test
    fun `test that sendMessageConsideringSingleActivity launches MegaActivity when current activity is not MegaActivity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            val message = "Test warning message"

            underTest.sendMessageConsideringSingleActivity(context, message)

            verify(context, atLeastOnce()).startActivity(any())
            verify(snackbarEventQueue).queueMessage(message)
        }

    @Test
    fun `test that openZipBrowserActivity opens its own host on top when the caller is elsewhere`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(true)
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)

            underTest.openZipBrowserActivity(
                context = context,
                zipFilePath = "/storage/emulated/0/Download/a.zip",
                nodeHandle = null,
            ) {}

            verify(context).startActivity(any())
            verifyNoInteractions(navigationQueue)
        }

    @Test
    fun `test that openZipBrowserActivity titles the browser with the file name when already in the single activity`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(true)
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openZipBrowserActivity(
                context = context,
                zipFilePath = "/storage/emulated/0/Download/a.zip",
                nodeHandle = null,
            ) {}

            verify(navigationQueue).emit(
                argThat<NavKey> { (this as? ZipBrowserNavKey)?.archiveName == "a.zip" },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openZipBrowserActivity opens the legacy browser when the revamp flag is off`(
        @TempDir tempDir: File,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(false)
        val onError = mock<() -> Unit>()

        withCrashReporterEntryPoint {
            underTest.openZipBrowserActivity(
                context = context,
                zipFilePath = createZipFile(tempDir).absolutePath,
                nodeHandle = null,
                onError = onError,
            )
        }

        verify(context).startActivity(any())
        verify(onError, never()).invoke()
        verifyNoInteractions(navigationQueue)
    }

    @Test
    fun `test that openZipBrowserActivity calls onError when the revamp flag is off and the zip file is not valid`(
        @TempDir tempDir: File,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp)).thenReturn(false)
        val notAZip = File(tempDir, "broken.zip").apply { writeText("not a zip file") }
        val onError = mock<() -> Unit>()

        withCrashReporterEntryPoint {
            underTest.openZipBrowserActivity(
                context = context,
                zipFilePath = notAZip.absolutePath,
                nodeHandle = null,
                onError = onError,
            )
        }

        verify(onError).invoke()
        verify(context, never()).startActivity(any())
        verifyNoInteractions(navigationQueue)
    }

    @Test
    fun `test that openZipBrowserActivity opens the legacy browser when the revamp flag read fails`(
        @TempDir tempDir: File,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp))
            .thenAnswer { throw RuntimeException("flag read failed") }
        val onError = mock<() -> Unit>()

        withCrashReporterEntryPoint {
            underTest.openZipBrowserActivity(
                context = context,
                zipFilePath = createZipFile(tempDir).absolutePath,
                nodeHandle = null,
                onError = onError,
            )
        }

        verify(context).startActivity(any())
        verify(onError, never()).invoke()
        verifyNoInteractions(navigationQueue)
    }

    @Test
    fun `test that openTextEditor LocalFile offline emits nav key`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openTextEditor(
                context = context,
                params = OpenTextEditorParams.LocalFile(
                    localPath = "/data/offline/note.txt",
                    fileName = "note.txt",
                    nodeSourceType = Constants.OFFLINE_ADAPTER,
                ),
            )

            verify(navigationQueue).emit(
                argThat<NavKey> { navKey ->
                    (navKey as? LegacyTextEditorNavKey)?.let {
                        it.localPath == "/data/offline/note.txt" &&
                                it.fileName == "note.txt" &&
                                it.nodeSourceType == Constants.OFFLINE_ADAPTER
                    } == true
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openTextEditor LocalFile starts activity when not in single activity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)

            underTest.openTextEditor(
                context = context,
                params = OpenTextEditorParams.LocalFile(
                    localPath = "/data/zip/readme.txt",
                    fileName = "readme.txt",
                    nodeSourceType = Constants.ZIP_ADAPTER,
                ),
            )

            verify(context).startActivity(any())
            verifyNoInteractions(navigationQueue)
        }

    @Test
    fun `test that openTextEditor LocalFile zip emits nav key`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openTextEditor(
                context = context,
                params = OpenTextEditorParams.LocalFile(
                    localPath = "/data/zip/readme.txt",
                    fileName = "readme.txt",
                    nodeSourceType = Constants.ZIP_ADAPTER,
                ),
            )

            verify(navigationQueue).emit(
                argThat<NavKey> { navKey ->
                    (navKey as? LegacyTextEditorNavKey)?.let {
                        it.localPath == "/data/zip/readme.txt" &&
                                it.fileName == "readme.txt" &&
                                it.nodeSourceType == Constants.ZIP_ADAPTER
                    } == true
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openTextEditor Chat emits nav key when in single activity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openTextEditor(
                context = context,
                params = OpenTextEditorParams.Chat(chatId = 123L, messageId = 456L),
            )

            verify(navigationQueue).emit(
                argThat<NavKey> { navKey ->
                    navKey is LegacyTextEditorNavKey &&
                            navKey.chatId == 123L &&
                            navKey.messageId == 456L
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openTextEditor Chat starts activity when not in single activity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)

            underTest.openTextEditor(
                context = context,
                params = OpenTextEditorParams.Chat(chatId = 123L, messageId = 456L),
            )

            verify(navigationQueue, never()).emit(
                any<NavKey>(),
                any(),
                any(),
            )
            verify(context).startActivity(any())
        }

    @Test
    fun `test that openTextEditor FileLink starts activity directly`() = runTest {
        underTest.openTextEditor(
            context = context,
            params = OpenTextEditorParams.FileLink(
                serializedNode = "serialized_node_data",
                urlFileLink = "https://mega.nz/file/abc123",
            ),
        )

        verify(context).startActivity(any())
    }

    @Test
    fun `test that launchMediaPlayer navigates to audio Nav3 route when audio route launcher returns route key`() =
        runTest {
            val audioFileType = AudioFileTypeInfo(
                mimeType = "audio/mpeg",
                extension = "mp3",
                duration = Duration.ZERO,
            )
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFileTypeInfoByNameUseCase(any(), any())).thenReturn(audioFileType)
            whenever(nav3VideoPlayerRouteLauncher.routeOrNull(any())).thenReturn(null)
            whenever(nav3AudioPlayerRouteLauncher.routeOrNull(any())).thenReturn(mock<NavKey>())

            underTest.openMediaPlayerActivityFromChat(
                context = context,
                contentUri = NodeContentUri.RemoteContentUri(url = "https://mega.nz/file/test", shouldStopHttpSever = false),
                handle = 1L,
                messageId = 2L,
                chatId = 3L,
                name = "song.mp3",
            )

            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that launchMediaPlayer leaves the launch to the mini player when a bar is on screen`() =
        runTest {
            val audioFileType = AudioFileTypeInfo(
                mimeType = "audio/mpeg",
                extension = "mp3",
                duration = Duration.ZERO,
            )
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFileTypeInfoByNameUseCase(any(), any())).thenReturn(audioFileType)
            whenever(nav3VideoPlayerRouteLauncher.routeOrNull(any())).thenReturn(null)
            whenever(nav3AudioPlayerRouteLauncher.playInVisibleMiniPlayer(any(), any()))
                .thenReturn(true)

            underTest.openMediaPlayerActivityFromChat(
                context = context,
                contentUri = NodeContentUri.RemoteContentUri(url = "https://mega.nz/file/test", shouldStopHttpSever = false),
                handle = 1L,
                messageId = 2L,
                chatId = 3L,
                name = "song.mp3",
            )

            // Neither route is taken: the running session answers the launch and the user stays
            // on the screen they tapped from.
            verify(nav3AudioPlayerRouteLauncher, never()).routeOrNull(any())
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that launchMediaPlayer starts activity when both route launchers return null`() =
        runTest {
            val audioFileType = AudioFileTypeInfo(
                mimeType = "audio/mpeg",
                extension = "mp3",
                duration = Duration.ZERO,
            )
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFileTypeInfoByNameUseCase(any(), any())).thenReturn(audioFileType)
            // nav3AudioPlayerRouteLauncher returns null by default after reset
            whenever(nav3VideoPlayerRouteLauncher.routeOrNull(any())).thenReturn(null)

            underTest.openMediaPlayerActivityFromChat(
                context = context,
                contentUri = NodeContentUri.RemoteContentUri(url = "https://mega.nz/file/test", shouldStopHttpSever = false),
                handle = 1L,
                messageId = 2L,
                chatId = 3L,
                name = "song.mp3",
            )

            verify(context).startActivity(any())
        }

    @Test
    fun `test that launchMediaPlayer emits the video route when in single activity`() =
        runTest {
            val videoRouteKey = mock<NavKey>()
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFileTypeInfoByNameUseCase(any(), any())).thenReturn(videoFileType)
            whenever(nav3VideoPlayerRouteLauncher.routeOrNull(any())).thenReturn(videoRouteKey)

            openVideoFromChat()

            verify(navigationQueue).emit(eq(videoRouteKey), eq(NavPriority.Default), isNull())
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that launchMediaPlayer starts activity for the video route when not in single activity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFileTypeInfoByNameUseCase(any(), any())).thenReturn(videoFileType)
            whenever(nav3VideoPlayerRouteLauncher.routeOrNull(any())).thenReturn(mock<NavKey>())

            openVideoFromChat()

            verify(context).startActivity(any())
            verifyNoInteractions(navigationQueue)
        }

    private val videoFileType = VideoFileTypeInfo(
        mimeType = "video/mp4",
        extension = "mp4",
        duration = Duration.ZERO,
    )

    private suspend fun openVideoFromChat() = underTest.openMediaPlayerActivityFromChat(
        context = context,
        contentUri = NodeContentUri.RemoteContentUri(
            url = "https://mega.nz/file/test",
            shouldStopHttpSever = false,
        ),
        handle = 1L,
        messageId = 2L,
        chatId = 3L,
        name = "clip.mp4",
    )

    @Test
    fun `test that openContactList emits the gated ContactsNavKey`() = runTest {
        whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

        underTest.openContactList(context = context)

        verify(navigationQueue).emit(
            argThat<List<NavKey>> { navKeys ->
                navKeys.size == 1 && navKeys[0] == ContactsNavKey
            },
            eq(NavPriority.Default),
            isNull(),
        )
    }

    @Test
    fun `test that openMyQrCode emits the QrCodeNavKey when ContactComposeFeature is enabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(true)

            underTest.openMyQrCode(context = context)

            verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == QrCodeNavKey
                },
                eq(NavPriority.Default),
                isNull(),
            )
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that openMyQrCode starts the legacy activity when ContactComposeFeature is disabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(false)

            underTest.openMyQrCode(context = context)

            verify(context).startActivity(any())
            verify(navigationQueue, never()).emit(any<List<NavKey>>(), any(), anyOrNull())
        }

    @Test
    fun `test that openInviteContactActivity emits the InviteContactNavKey when ContactComposeFeature is enabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(true)

            underTest.openInviteContactActivity(context = context, isFromAchievement = true)

            verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == InviteContactNavKey(isFromAchievement = true)
                },
                eq(NavPriority.Default),
                isNull(),
            )
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that openInviteContactActivity launches MegaActivity before emitting when not in single activity and ContactComposeFeature is enabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(true)

            underTest.openInviteContactActivity(context = context, isFromAchievement = false)

            val inOrder = inOrder(context, navigationQueue)
            inOrder.verify(context).startActivity(any())
            inOrder.verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == InviteContactNavKey(isFromAchievement = false)
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openInviteContactActivity starts the legacy activity when ContactComposeFeature is disabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(false)

            underTest.openInviteContactActivity(context = context, isFromAchievement = false)

            verify(context).startActivity(any())
            verify(navigationQueue, never()).emit(any<List<NavKey>>(), any(), anyOrNull())
        }

    @Test
    fun `test that openInviteContactActivity invokes onNavigated after emitting when ContactComposeFeature is enabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(true)
            var navigated = false

            underTest.openInviteContactActivity(
                context = context,
                isFromAchievement = false,
            ) { navigated = true }

            verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == InviteContactNavKey(isFromAchievement = false)
                },
                eq(NavPriority.Default),
                isNull(),
            )
            assertThat(navigated).isTrue()
        }

    @Test
    fun `test that openInviteContactActivity invokes onNavigated after starting the legacy activity when ContactComposeFeature is disabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(false)
            var navigated = false

            underTest.openInviteContactActivity(
                context = context,
                isFromAchievement = false,
            ) { navigated = true }

            verify(context).startActivity(any())
            assertThat(navigated).isTrue()
        }

    @Test
    fun `test that openSentRequests emits the sent ContactRequestsNavKey when ContactComposeFeature is enabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(true)

            underTest.openSentRequests(context = context)

            verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == ContactRequestsNavKey(
                        ContactRequestsNavKey.NavType.SentRequests
                    )
                },
                eq(NavPriority.Default),
                isNull(),
            )
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that openSentRequests starts the legacy activity when ContactComposeFeature is disabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ContactComposeFeature)).thenReturn(false)

            underTest.openSentRequests(context = context)

            verify(context).startActivity(any())
            verify(navigationQueue, never()).emit(any<List<NavKey>>(), any(), anyOrNull())
        }

    @Test
    fun `test that openChatAfterSharing opens the chat room for a single chat`() = runTest {
        whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

        underTest.openChatAfterSharing(context = context, chatIds = listOf(123L))

        verify(navigationQueue).emit(
            argThat<List<NavKey>> { navKeys ->
                navKeys.size == 1 &&
                        navKeys[0] is ShowChatMessagesNavKey &&
                        (navKeys[0] as ShowChatMessagesNavKey).chatId == 123L
            },
            eq(NavPriority.Default),
            isNull(),
        )
    }

    @Test
    fun `test that openChatAfterSharing opens the chat list for multiple chats`() = runTest {
        whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

        underTest.openChatAfterSharing(context = context, chatIds = listOf(1L, 2L))

        verify(navigationQueue).emit(
            argThat<List<NavKey>> { navKeys ->
                navKeys.size == 1 && navKeys[0] is ChatListNavKey
            },
            eq(NavPriority.Default),
            isNull(),
        )
    }

    @Test
    fun `test that openChatAfterSharing opens the chat list when no chats are provided`() = runTest {
        whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

        underTest.openChatAfterSharing(context = context, chatIds = emptyList())

        verify(navigationQueue).emit(
            argThat<List<NavKey>> { navKeys ->
                navKeys.size == 1 && navKeys[0] is ChatListNavKey
            },
            eq(NavPriority.Default),
            isNull(),
        )
    }

    @Test
    fun `test that openChatAfterSharing launches the main navigation shell as base when not already in MegaActivity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)

            underTest.openChatAfterSharing(context = context, chatIds = listOf(123L))

            verify(context, atLeastOnce()).startActivity(any())
        }

    @Test
    fun `test that openChat emits the ChatNavKey when in single activity`() = runTest {
        whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

        openChatWithAllFields()

        verify(navigationQueue).emit(
            argThat<NavKey> { navKey -> navKey == expectedChatNavKey },
            eq(NavPriority.Default),
            isNull(),
        )
        verify(context, never()).startActivity(any())
    }

    @Test
    fun `test that openChat launches MegaActivity before emitting the ChatNavKey when not in single activity and SingleActivityChatRoom is enabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SingleActivityChatRoom)).thenReturn(true)

            openChatWithAllFields()

            val inOrder = inOrder(context, navigationQueue)
            inOrder.verify(context).startActivity(any())
            inOrder.verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == expectedChatNavKey
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openChat starts the legacy activity when not in single activity and SingleActivityChatRoom is disabled`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SingleActivityChatRoom)).thenReturn(false)

            openChatWithAllFields()

            verify(context).startActivity(any())
            verify(navigationQueue, never()).emit(any<List<NavKey>>(), any(), anyOrNull())
            verify(navigationQueue, never()).emit(any<NavKey>(), any(), anyOrNull())
        }

    @Test
    fun `test that openChat starts the legacy activity when not in single activity and the flag read fails`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(null)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SingleActivityChatRoom))
                .thenThrow(RuntimeException())

            openChatWithAllFields()

            verify(context).startActivity(any())
            verify(navigationQueue, never()).emit(any<List<NavKey>>(), any(), anyOrNull())
        }

    private val expectedChatNavKey = ChatNavKey(
        chatId = 123L,
        action = "action",
        link = "https://mega.nz/chat/link",
        snackbarText = "snackbar",
        messageId = 456L,
        isOverQuota = 1,
    )

    private fun openChatWithAllFields() = underTest.openChat(
        context = context,
        chatId = expectedChatNavKey.chatId,
        action = expectedChatNavKey.action,
        link = expectedChatNavKey.link,
        text = expectedChatNavKey.snackbarText,
        messageId = expectedChatNavKey.messageId,
        isOverQuota = expectedChatNavKey.isOverQuota,
    )

    @Test
    fun `test that openContactInfoActivity by email emits nav key when in single activity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openContactInfoActivity(context, "contact@mega.co.nz")

            verify(navigationQueue).emit(
                argThat<NavKey> { navKey ->
                    navKey is ContactInfoNavKey &&
                            navKey.email == "contact@mega.co.nz" &&
                            navKey.chatId == null
                },
                eq(NavPriority.Default),
                isNull(),
            )
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that openContactInfoActivity by chatId emits nav key when in single activity`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openContactInfoActivity(context, 123L)

            verify(navigationQueue).emit(
                argThat<NavKey> { navKey ->
                    navKey is ContactInfoNavKey &&
                            navKey.chatId == 123L &&
                            navKey.email == null
                },
                eq(NavPriority.Default),
                isNull(),
            )
            verify(context, never()).startActivity(any())
        }

    @Test
    fun `test that openPdfViewer emits a nav key for remote content`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openPdfViewer(
                context = context,
                nodeHandle = 123L,
                fileName = "version.pdf",
                mimeType = "application/pdf",
                content = NodeContentUri.RemoteContentUri("http://127.0.0.1/version.pdf", true),
                nodeSourceType = NodeSourceType.VERSIONS,
            )

            verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == PdfViewerNavKey(
                        nodeHandle = 123L,
                        contentUri = "http://127.0.0.1/version.pdf",
                        isLocalContent = false,
                        shouldStopHttpServer = true,
                        nodeSourceType = NodeSourceType.VERSIONS,
                        mimeType = "application/pdf",
                        title = "version.pdf",
                    )
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    @Test
    fun `test that openPdfViewer emits a local nav key for local content`() =
        runTest {
            whenever(activityLifecycleHandler.getCurrentActivity()).thenReturn(mock<MegaActivity>())

            underTest.openPdfViewer(
                context = context,
                nodeHandle = 123L,
                fileName = "version.pdf",
                mimeType = "application/pdf",
                content = NodeContentUri.LocalContentUri(File("/local/version.pdf")),
                nodeSourceType = NodeSourceType.VERSIONS,
            )

            verify(navigationQueue).emit(
                argThat<List<NavKey>> { navKeys ->
                    navKeys.size == 1 && navKeys[0] == PdfViewerNavKey(
                        nodeHandle = 123L,
                        contentUri = "/local/version.pdf",
                        isLocalContent = true,
                        shouldStopHttpServer = false,
                        nodeSourceType = NodeSourceType.VERSIONS,
                        mimeType = "application/pdf",
                        title = "version.pdf",
                    )
                },
                eq(NavPriority.Default),
                isNull(),
            )
        }

    private fun createZipFile(directory: File): File =
        File(directory, "a.zip").apply {
            ZipOutputStream(outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("readme.txt"))
                zip.write("content".toByteArray())
                zip.closeEntry()
            }
        }

    // The legacy format check reads its crash reporter through a Hilt entry point, and a mocked
    // Context has no application. The application scope is unconfined, so the check runs inside
    // this block on the same thread as the static mock.
    private inline fun withCrashReporterEntryPoint(block: () -> Unit) {
        val entryPoint = mock<ZipBrowserComposeActivity.Companion.CrashReporterEntryPoint> {
            on { crashReporter() } doReturn mock()
        }
        Mockito.mockStatic(EntryPointAccessors::class.java).use { accessors ->
            accessors.`when`<Any> {
                EntryPointAccessors.fromApplication(
                    any(),
                    eq(ZipBrowserComposeActivity.Companion.CrashReporterEntryPoint::class.java),
                )
            }.thenReturn(entryPoint)
            block()
        }
    }
}
