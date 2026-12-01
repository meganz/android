package mega.privacy.android.app.appstate

import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.appstate.incoming.IncomingRequest
import mega.privacy.android.app.appstate.incoming.IncomingRequestResult
import mega.privacy.android.app.appstate.incoming.IncomingRequestRouter
import mega.privacy.android.app.appstate.incoming.RejectReason
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.nodecomponents.sheet.home.HomeFabOption
import mega.privacy.android.core.nodecomponents.sheet.home.HomeFabOptionsBottomSheetNavKey
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.domain.entity.ConnectivityState
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeLocation
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.root.RefreshEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.account.GetCurrentStorageStateUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.network.GetCurrentConnectivityStateUseCase
import mega.privacy.android.domain.usecase.node.GetNodeLocationUseCase
import mega.privacy.android.navigation.ACTION_PENDING_DEEP_LINK
import mega.privacy.android.navigation.contract.NavOptions
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.DeepLinksDialogNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.QuotaWarningUpgradeNavKey
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.navigation.destination.ShareTextToMegaNavKey
import mega.privacy.android.navigation.payment.QuotaWarningTrigger
import mega.privacy.android.navigation.payment.QuotaWarningType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import mega.privacy.android.shared.resources.R as sharedR

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MegaActivityIntentActionHandlerTest {

    private lateinit var underTest: MegaActivityIntentActionHandler

    private val activity = mock<Activity>()
    private val navigationEventQueue = mock<NavigationEventQueue>()
    private val navigationResultManager = mock<NavigationResultManager>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val getCurrentConnectivityStateUseCase = mock<GetCurrentConnectivityStateUseCase>()
    private val incomingRequestRouter = mock<IncomingRequestRouter>()
    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getNodeLocationUseCase = mock<GetNodeLocationUseCase>()
    private val folderShortcutManager = mock<FolderShortcutManager>()
    private val getCurrentStorageStateUseCase = mock<GetCurrentStorageStateUseCase>()

    private val pdfNavKey = PdfViewerNavKey(
        localOrExternalUri = "content://x/1",
        isExternalFile = true,
        title = "file.pdf",
    )

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val PACKAGE_NAME = "mega.privacy.android.app"

        private const val FOLDER_HANDLE = 1234L
        private const val FOLDER_NAME = "Documents"
        private const val MY_ACCOUNT = 42L
        private const val OTHER_ACCOUNT = 43L
    }

    @BeforeEach
    fun setUp() {
        reset(
            activity,
            navigationEventQueue,
            navigationResultManager,
            snackbarEventQueue,
            getCurrentConnectivityStateUseCase,
            incomingRequestRouter,
            rootNodeExistsUseCase,
            getNodeByIdUseCase,
            getMyUserHandleUseCase,
            getNodeLocationUseCase,
            folderShortcutManager,
            getCurrentStorageStateUseCase,
        )
        underTest = MegaActivityIntentActionHandler(
            activity = activity,
            navigationEventQueue = navigationEventQueue,
            navigationResultManager = navigationResultManager,
            snackbarEventQueue = snackbarEventQueue,
            getCurrentConnectivityStateUseCase = getCurrentConnectivityStateUseCase,
            incomingRequestRouter = incomingRequestRouter,
            rootNodeExistsUseCase = rootNodeExistsUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getNodeLocationUseCase = getNodeLocationUseCase,
            folderShortcutManager = folderShortcutManager,
            getCurrentStorageStateUseCase = getCurrentStorageStateUseCase,
        )
    }

    @Test
    fun `test that handleAction calls refreshSession with ChangeEnvironment when action is ACTION_REFRESH_API_SERVER`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Constants.ACTION_REFRESH_API_SERVER)
            var refreshedWith: RefreshEvent? = null

            underTest.handleAction(intent, { refreshedWith = it })

            assertThat(refreshedWith).isEqualTo(RefreshEvent.ChangeEnvironment)
        }

    @Test
    fun `test that handleAction emits DeepLinksDialogNavKey when action is ACTION_DEEP_LINKS`() =
        runTest {
            val intent = mockIntent(MegaActivity.ACTION_DEEP_LINKS)
            val deepLink = "https://mega.nz/test"
            val request = IncomingRequest.MegaLink(deepLink)
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
            whenever(incomingRequestRouter.resolve(request))
                .thenReturn(IncomingRequestResult.MegaLink(deepLink))

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(DeepLinksDialogNavKey(deepLink))
            verify(intent).action = null
            verify(intent).data = null
        }

    @Test
    fun `test that handleAction calls refreshSession with SdkReload when action is SdkReload`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(RefreshEvent.SdkReload.name)
            var refreshedWith: RefreshEvent? = null

            underTest.handleAction(intent, { refreshedWith = it })

            assertThat(refreshedWith).isEqualTo(RefreshEvent.SdkReload)
        }

    @Test
    fun `test that handleAction emits ShareFilesToMegaNavKey with single uri when action is ACTION_SEND with non-text type`() =
        runTest {
            val uriString = "content://test"
            val uri = mock<Uri> {
                on { toString() } doReturn uriString
            }
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND)
            whenever(intent.type).thenReturn("image/png")
            whenever(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)).thenReturn(uri)

            underTest.handleAction(intent, {})

            verify(navigationEventQueue)
                .emit(ShareFilesToMegaNavKey(listOf(UriPath(uriString))))
        }

    @Test
    fun `test that handleAction emits ShareFilesToMegaNavKey with multiple uris when action is ACTION_SEND_MULTIPLE`() =
        runTest {
            val firstUri = mock<Uri> { on { toString() } doReturn "content://first" }
            val secondUri = mock<Uri> { on { toString() } doReturn "content://second" }
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND_MULTIPLE)
            whenever(intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
                .thenReturn(arrayListOf(firstUri, secondUri))

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(
                ShareFilesToMegaNavKey(
                    listOf(UriPath("content://first"), UriPath("content://second"))
                )
            )
        }

    @Test
    fun `test that handleAction does not emit when action is ACTION_SEND with no extra stream`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND)
            whenever(intent.type).thenReturn("image/png")

            underTest.handleAction(intent, {})

            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction does not emit when action is ACTION_SEND_MULTIPLE with empty extra stream`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND_MULTIPLE)
            whenever(intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
                .thenReturn(arrayListOf())

            underTest.handleAction(intent, {})

            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction emits ShareTextToMegaNavKey when action is ACTION_SEND with text plain type and EXTRA_TEXT`() =
        runTest {
            val sharedText = "shared text"
            val subject = "subject"
            val email = "user@example.com"
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND)
            whenever(intent.type).thenReturn(Constants.TYPE_TEXT_PLAIN)
            whenever(intent.getStringExtra(Intent.EXTRA_TEXT)).thenReturn(sharedText)
            whenever(intent.getStringExtra(Intent.EXTRA_SUBJECT)).thenReturn(subject)
            whenever(intent.getStringExtra(Intent.EXTRA_EMAIL)).thenReturn(email)

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(
                ShareTextToMegaNavKey(text = sharedText, subject = subject, email = email)
            )
        }

    @Test
    fun `test that handleAction emits ShareTextToMegaNavKey from clipData when EXTRA_TEXT is missing`() =
        runTest {
            val sharedText = "clipboard text"
            val item = mock<ClipData.Item> {
                on { text } doReturn sharedText
            }
            val clipData = mock<ClipData> {
                on { itemCount } doReturn 1
                on { getItemAt(0) } doReturn item
            }
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND)
            whenever(intent.type).thenReturn(Constants.TYPE_TEXT_PLAIN)
            whenever(intent.getStringExtra(Intent.EXTRA_TEXT)).thenReturn(null)
            whenever(intent.clipData).thenReturn(clipData)

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(
                ShareTextToMegaNavKey(text = sharedText, subject = null, email = null)
            )
        }

    @Test
    fun `test that handleAction does not emit when action is ACTION_SEND with text plain type but no text payload`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND)
            whenever(intent.type).thenReturn(Constants.TYPE_TEXT_PLAIN)
            whenever(intent.getStringExtra(Intent.EXTRA_TEXT)).thenReturn(null)
            whenever(intent.clipData).thenReturn(null)

            underTest.handleAction(intent, {})

            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction emits ShareFilesToMegaNavKey when action is ACTION_SEND with text plain type but EXTRA_STREAM is present`() =
        runTest {
            val uriString = "content://test.txt"
            val uri = mock<Uri> {
                on { toString() } doReturn uriString
            }
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND)
            whenever(intent.type).thenReturn(Constants.TYPE_TEXT_PLAIN)
            whenever(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)).thenReturn(uri)

            underTest.handleAction(intent, {})

            verify(navigationEventQueue)
                .emit(ShareFilesToMegaNavKey(listOf(UriPath(uriString))))
        }

    @Test
    fun `test that handleAction emits ShareFilesToMegaNavKey when action is ACTION_SEND_MULTIPLE with text plain type and EXTRA_STREAM is present`() =
        runTest {
            val firstUri = mock<Uri> { on { toString() } doReturn "content://first.txt" }
            val secondUri = mock<Uri> { on { toString() } doReturn "content://second.txt" }
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Intent.ACTION_SEND_MULTIPLE)
            whenever(intent.type).thenReturn(Constants.TYPE_TEXT_PLAIN)
            whenever(intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
                .thenReturn(arrayListOf(firstUri, secondUri))

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(
                ShareFilesToMegaNavKey(
                    listOf(UriPath("content://first.txt"), UriPath("content://second.txt"))
                )
            )
        }

    @ParameterizedTest(name = "storage state {0}")
    @EnumSource(value = StorageState::class, names = ["Red"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that handleAction navigates to upload when shortcut upload and storage is not full`(
        storageState: StorageState,
    ) = runTest {
        val intent = shortcutUploadIntent()
        whenever(rootNodeExistsUseCase()).thenReturn(true)
        whenever(getCurrentStorageStateUseCase()).thenReturn(storageState)

        underTest.handleAction(intent, {})

        verify(navigationResultManager).returnResult(
            HomeFabOptionsBottomSheetNavKey.KEY,
            HomeFabOption.UploadFiles
        )
        verify(navigationEventQueue, never()).emit(any<NavKey>(), any(), anyOrNull())
    }

    @Test
    fun `test that handleAction opens the storage quota warning instead of upload when shortcut upload and storage is full`() =
        runTest {
            val intent = shortcutUploadIntent()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getCurrentStorageStateUseCase()).thenReturn(StorageState.Red)

            underTest.handleAction(intent, {})

            verifyStorageQuotaWarningOpened()
            verify(navigationResultManager, never()).returnResult(any(), any<HomeFabOption>())
        }

    @Test
    fun `test that handleAction navigates to upload when shortcut upload and getting the storage state fails`() =
        runTest {
            val intent = shortcutUploadIntent()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getCurrentStorageStateUseCase()).thenAnswer { throw RuntimeException() }

            underTest.handleAction(intent, {})

            verify(navigationResultManager).returnResult(
                HomeFabOptionsBottomSheetNavKey.KEY,
                HomeFabOption.UploadFiles
            )
        }

    @Test
    fun `test that handleAction does not open upload when shortcut upload and root node does not exist`() =
        runTest {
            val intent = shortcutUploadIntent()
            whenever(rootNodeExistsUseCase()).thenReturn(false)

            underTest.handleAction(intent, {})

            verifyNoInteractions(getCurrentStorageStateUseCase)
            verify(navigationResultManager, never()).returnResult(any(), any<HomeFabOption>())
        }

    @Test
    fun `test that handlePendingDeepLinks opens the storage quota warning for a pending upload shortcut when storage is full`() =
        runTest {
            whenever(rootNodeExistsUseCase()).thenReturn(false)
            underTest.handleAction(shortcutUploadIntent(), {})
            whenever(getCurrentStorageStateUseCase()).thenReturn(StorageState.Red)

            underTest.handlePendingDeepLinks(intent = mock(), rootNodeExists = true)

            verifyStorageQuotaWarningOpened()
            verify(navigationResultManager, never()).returnResult(any(), any<HomeFabOption>())
        }

    @Test
    fun `test that handlePendingDeepLinks navigates to upload for a pending upload shortcut when storage is not full`() =
        runTest {
            whenever(rootNodeExistsUseCase()).thenReturn(false)
            underTest.handleAction(shortcutUploadIntent(), {})
            whenever(getCurrentStorageStateUseCase()).thenReturn(StorageState.Green)

            underTest.handlePendingDeepLinks(intent = mock(), rootNodeExists = true)
            underTest.handlePendingDeepLinks(intent = mock(), rootNodeExists = true)

            verify(navigationResultManager).returnResult(
                HomeFabOptionsBottomSheetNavKey.KEY,
                HomeFabOption.UploadFiles
            )
        }

    @Test
    fun `test that handlePendingDeepLinks navigates to upload for an upload shortcut restored from the bundle`() =
        runTest {
            val bundle = mock<Bundle> {
                on { getBoolean(any(), any()) } doReturn true
            }
            whenever(getCurrentStorageStateUseCase()).thenReturn(StorageState.Green)
            underTest.restorePendingDeepLinkFromBundle(bundle)

            underTest.handlePendingDeepLinks(intent = mock(), rootNodeExists = true)

            verify(navigationResultManager).returnResult(
                HomeFabOptionsBottomSheetNavKey.KEY,
                HomeFabOption.UploadFiles
            )
        }

    @Test
    fun `test that savePendingDeepLinkToBundle saves a pending upload shortcut`() = runTest {
        whenever(rootNodeExistsUseCase()).thenReturn(false)
        underTest.handleAction(shortcutUploadIntent(), {})
        val bundle = mock<Bundle>()

        underTest.savePendingDeepLinkToBundle(bundle)

        verify(bundle).putBoolean(any(), eq(true))
    }

    private suspend fun shortcutUploadIntent(): Intent {
        whenever(getCurrentConnectivityStateUseCase())
            .thenReturn(ConnectivityState.Connected(isOnWifi = true))
        return mock<Intent> { on { action } doReturn Constants.ACTION_SHORTCUT_UPLOAD }
    }

    private suspend fun verifyStorageQuotaWarningOpened() {
        val navOptionsCaptor = argumentCaptor<NavOptions>()
        verify(navigationEventQueue).emit(
            navKey = eq(
                QuotaWarningUpgradeNavKey(
                    type = QuotaWarningType.Storage,
                    trigger = QuotaWarningTrigger.Upload,
                )
            ),
            priority = any(),
            navOptions = navOptionsCaptor.capture(),
        )
        assertThat(navOptionsCaptor.firstValue.dropIfAlreadyShown).isTrue()
    }

    @Test
    fun `test that handleAction shows snackbar when shortcut upload and not connected`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Constants.ACTION_SHORTCUT_UPLOAD)
            whenever(getCurrentConnectivityStateUseCase()).thenReturn(ConnectivityState.Disconnected)

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(R.string.error_server_connection_problem)
            verify(navigationResultManager, never()).returnResult(any(), any<HomeFabOption>())
        }

    @Test
    fun `test that handleAction navigates to scan document when shortcut scan document and connected`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Constants.ACTION_SHORTCUT_SCAN_DOCUMENT)
            whenever(getCurrentConnectivityStateUseCase()).thenReturn(ConnectivityState.Connected(isOnWifi = true))

            underTest.handleAction(intent, {})

            verify(navigationResultManager).returnResult(
                HomeFabOptionsBottomSheetNavKey.KEY,
                HomeFabOption.ScanDocument
            )
        }

    @Test
    fun `test that handleAction shows snackbar when shortcut scan document and not connected`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Constants.ACTION_SHORTCUT_SCAN_DOCUMENT)
            whenever(getCurrentConnectivityStateUseCase()).thenReturn(ConnectivityState.Disconnected)

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(R.string.error_server_connection_problem)
            verify(navigationResultManager, never()).returnResult(any(), any<HomeFabOption>())
        }

    @Test
    fun `test that handleAction navigates to chat when shortcut chat and connected`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Constants.ACTION_SHORTCUT_CHAT)
            whenever(getCurrentConnectivityStateUseCase()).thenReturn(ConnectivityState.Connected(isOnWifi = true))

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction shows snackbar when shortcut chat and not connected`() =
        runTest {
            val intent = mock<Intent>()
            whenever(intent.action).thenReturn(Constants.ACTION_SHORTCUT_CHAT)
            whenever(getCurrentConnectivityStateUseCase()).thenReturn(ConnectivityState.Disconnected)

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(R.string.error_server_connection_problem)
            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction emits the external content nav keys and clears the intent when action is ACTION_VIEW`() =
        runTest {
            val intent = mockIntent(Intent.ACTION_VIEW)
            val request = IncomingRequest.ExternalContent("content://x/1", "application/pdf")
            val navKeys = listOf(pdfNavKey)
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
            whenever(incomingRequestRouter.resolve(request))
                .thenReturn(IncomingRequestResult.ExternalContent(navKeys))

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(navKeys)
            verify(intent).action = null
            verify(intent).data = null
        }

    @Test
    fun `test that handleAction emits the external content with the nav options of the result`() =
        runTest {
            val intent = mockIntent(Intent.ACTION_VIEW)
            val request = IncomingRequest.ExternalContent("content://x/1", "application/pdf")
            val navKeys = listOf(pdfNavKey)
            val navOptions = navOptions { launchSingleTop = true }
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
            whenever(incomingRequestRouter.resolve(request))
                .thenReturn(IncomingRequestResult.ExternalContent(navKeys, navOptions))

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(navKeys = navKeys, navOptions = navOptions)
        }

    @Test
    fun `test that handleAction shows a general error and clears the intent when content is in app private storage`() =
        runTest {
            val intent = mockIntent(Intent.ACTION_VIEW)
            val request = IncomingRequest.ExternalContent("file:///data/data/x/secret.pdf", null)
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
            whenever(incomingRequestRouter.resolve(request))
                .thenReturn(IncomingRequestResult.Rejected(RejectReason.PrivateStorage))

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(sharedR.string.general_request_failed_message)
            verify(intent).action = null
            verify(intent).data = null
            verify(navigationEventQueue, never()).emit(any<List<NavKey>>(), any(), anyOrNull())
        }

    @Test
    fun `test that handleAction shows cannot open file when content type is unsupported`() =
        runTest {
            val intent = mockIntent(Intent.ACTION_VIEW)
            val request = IncomingRequest.ExternalContent("content://x/1", "image/png")
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
            whenever(incomingRequestRouter.resolve(request))
                .thenReturn(IncomingRequestResult.Rejected(RejectReason.UnsupportedType))

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(R.string.dialog_cannot_open_file_title)
        }

    @Test
    fun `test that handleAction does not consume the intent when action is ACTION_VIEW without a request`() =
        runTest {
            val intent = mockIntent(Intent.ACTION_VIEW)
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(null)

            underTest.handleAction(intent, {})

            verify(intent, never()).action = null
            verify(incomingRequestRouter, never()).resolve(any())
            verifyNoInteractions(snackbarEventQueue)
        }

    @Test
    fun `test that handlePendingDeepLinks does nothing when root node does not exist`() =
        runTest {
            val intent = mockIntent(ACTION_PENDING_DEEP_LINK)

            underTest.handlePendingDeepLinks(intent = intent, rootNodeExists = false)

            verify(incomingRequestRouter, never()).fromIntent(any())
            verify(intent, never()).action = null
        }

    @Test
    fun `test that handlePendingDeepLinks opens the pending external content of the intent`() =
        runTest {
            val intent = mockIntent(ACTION_PENDING_DEEP_LINK)
            val request = IncomingRequest.ExternalContent("content://x/1", "application/pdf")
            val navKeys = listOf(pdfNavKey)
            whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
            whenever(incomingRequestRouter.resolve(request))
                .thenReturn(IncomingRequestResult.ExternalContent(navKeys))

            underTest.handlePendingDeepLinks(intent = intent, rootNodeExists = true)

            verify(navigationEventQueue).emit(navKeys)
            verify(intent).action = null
            verify(intent).data = null
        }

    @Test
    fun `test that handlePendingDeepLinks emits the saved MEGA link when the current intent is a pending PDF`() =
        runTest {
            val oldIntent = mockIntent(ACTION_PENDING_DEEP_LINK)
            val savedLink = IncomingRequest.MegaLink("https://mega.nz/file/abc#key")
            whenever(incomingRequestRouter.fromIntent(oldIntent)).thenReturn(savedLink)
            whenever(incomingRequestRouter.resolve(savedLink))
                .thenReturn(IncomingRequestResult.MegaLink(savedLink.url))
            underTest.savePendingDeepLink(oldIntent)

            val currentIntent = mockIntent(ACTION_PENDING_DEEP_LINK)
            val pdf = IncomingRequest.ExternalContent("content://x/1", "application/pdf")
            val navKeys = listOf(pdfNavKey)
            whenever(incomingRequestRouter.fromIntent(currentIntent)).thenReturn(pdf)
            whenever(incomingRequestRouter.resolve(pdf))
                .thenReturn(IncomingRequestResult.ExternalContent(navKeys))

            underTest.handlePendingDeepLinks(intent = currentIntent, rootNodeExists = true)

            verify(navigationEventQueue).emit(DeepLinksDialogNavKey(savedLink.url))
            verify(navigationEventQueue).emit(navKeys)
        }

    @Test
    fun `test that handlePendingDeepLinks opens a pending PDF restored from the bundle in the PDF viewer`() =
        runTest {
            val restored = IncomingRequest.ExternalContent(
                uri = "content://com.android.providers.downloads.documents/document/1234",
                mimeType = "application/pdf",
            )
            val bundle = mock<Bundle> {
                on { getParcelable<IncomingRequest>("pendingRequest") } doReturn restored
            }
            val navKeys = listOf(pdfNavKey)
            whenever(incomingRequestRouter.resolve(restored))
                .thenReturn(IncomingRequestResult.ExternalContent(navKeys))
            underTest.restorePendingDeepLinkFromBundle(bundle)

            underTest.handlePendingDeepLinks(intent = mockIntent(null), rootNodeExists = true)

            verify(navigationEventQueue).emit(navKeys)
            verify(navigationEventQueue, never()).emit(any<DeepLinksDialogNavKey>(), any(), anyOrNull())
        }

    @Test
    fun `test that savePendingDeepLinkToBundle stores the pending request`() = runTest {
        val intent = mockIntent(ACTION_PENDING_DEEP_LINK)
        val request = IncomingRequest.ExternalContent("content://x/1", "application/pdf")
        whenever(incomingRequestRouter.fromIntent(intent)).thenReturn(request)
        underTest.savePendingDeepLink(intent)
        val outState = mock<Bundle>()

        underTest.savePendingDeepLinkToBundle(outState)

        verify(outState).putParcelable("pendingRequest", request)
    }

    @Test
    fun `test that handlePendingDeepLinks does not clear an intent that is not a pending deep link`() =
        runTest {
            val intent = mockIntent(Intent.ACTION_VIEW)

            underTest.handlePendingDeepLinks(intent = intent, rootNodeExists = true)

            verify(intent, never()).action = null
            verify(intent, never()).data = null
            verify(incomingRequestRouter, never()).fromIntent(any())
        }

    private fun mockIntent(action: String?) = mock<Intent> {
        on { this.action } doReturn action
    }

    private fun stubLaunchIntent(stored: Intent?): Intent {
        val extras = mock<Bundle>()
        val component = mock<ComponentName>()
        val intent = mock<Intent>()
        whenever(extras.containsKey(MegaActivityInternalLauncher.LAUNCH_INTENT)).thenReturn(true)
        whenever(component.className)
            .thenReturn(MegaActivityInternalLauncher.INTERNAL_ENTRY_COMPONENT)
        whenever(intent.extras).thenReturn(extras)
        whenever(intent.component).thenReturn(component)
        whenever(intent.getParcelableExtra<Intent>(MegaActivityInternalLauncher.LAUNCH_INTENT))
            .thenReturn(stored)
        whenever(activity.intent).thenReturn(intent)
        whenever(activity.packageName).thenReturn(PACKAGE_NAME)
        return intent
    }

    private fun storedIntentTargeting(packageName: String): Intent {
        val component = mock<ComponentName>()
        val intent = mock<Intent>()
        whenever(component.packageName).thenReturn(packageName)
        whenever(intent.component).thenReturn(component)
        return intent
    }

    @Test
    fun `test that launchLastActivityIfNeeded does not start anything when root node does not exist`() =
        runTest {
            stubLaunchIntent(storedIntentTargeting(PACKAGE_NAME))

            underTest.launchLastActivityIfNeeded(rootNodeExists = false)

            verify(activity, never()).startActivity(any())
            verify(activity, never()).finish()
        }

    @Test
    fun `test that launchLastActivityIfNeeded replays the stored intent when root node exists`() =
        runTest {
            val stored = storedIntentTargeting(PACKAGE_NAME)
            stubLaunchIntent(stored)

            underTest.launchLastActivityIfNeeded(rootNodeExists = true)

            verify(activity).startActivity(stored)
            verify(activity).finish()
        }

    @Test
    fun `test that launchLastActivityIfNeeded does not replay an intent targeting another package`() =
        runTest {
            stubLaunchIntent(storedIntentTargeting("com.example.other"))

            underTest.launchLastActivityIfNeeded(rootNodeExists = true)

            verify(activity, never()).startActivity(any())
            verify(activity).finish()
        }

    @Test
    fun `test that launchLastActivityIfNeeded does not crash when the stored intent no longer has uri permission`() =
        runTest {
            val stored = storedIntentTargeting(PACKAGE_NAME)
            stubLaunchIntent(stored)
            whenever(activity.startActivity(stored))
                .thenThrow(SecurityException("UID 10318 does not have permission to content://media/external/images/media/25"))

            underTest.launchLastActivityIfNeeded(rootNodeExists = true)

            verify(snackbarEventQueue)
                .queueMessage(sharedR.string.general_request_failed_message)
        }

    @Test
    fun `test that launchLastActivityIfNeeded keeps the activity open when the replay fails`() =
        runTest {
            val stored = storedIntentTargeting(PACKAGE_NAME)
            stubLaunchIntent(stored)
            whenever(activity.startActivity(stored))
                .thenThrow(SecurityException("no permission"))

            underTest.launchLastActivityIfNeeded(rootNodeExists = true)

            verify(activity, never()).finish()
        }

    @Test
    fun `test that handleAction navigates to folder when open folder shortcut and root node exists`() =
        runTest {
            val intent = openFolderShortcutIntent()
            val folder = folderNode()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getMyUserHandleUseCase()).thenReturn(MY_ACCOUNT)
            whenever(getNodeByIdUseCase(NodeId(FOLDER_HANDLE))).thenReturn(folder)
            whenever(getNodeLocationUseCase(folder)).thenReturn(
                NodeLocation(
                    node = folder,
                    nodeSourceType = NodeSourceType.INCOMING_SHARES,
                    ancestorIds = emptyList(),
                )
            )

            underTest.handleAction(intent, {})

            verify(folderShortcutManager).syncLabel(folder)
            verify(navigationEventQueue).emit(
                navKey = eq(
                    CloudDriveNavKey(
                        nodeHandle = FOLDER_HANDLE,
                        nodeName = FOLDER_NAME,
                        nodeSourceType = NodeSourceType.INCOMING_SHARES,
                    )
                ),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction opens folder shortcut in rubbish bin when folder is in rubbish bin`() =
        runTest {
            val intent = openFolderShortcutIntent()
            val folder = folderNode()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getMyUserHandleUseCase()).thenReturn(MY_ACCOUNT)
            whenever(getNodeByIdUseCase(NodeId(FOLDER_HANDLE))).thenReturn(folder)
            whenever(getNodeLocationUseCase(folder)).thenReturn(
                NodeLocation(
                    node = folder,
                    nodeSourceType = NodeSourceType.RUBBISH_BIN,
                    ancestorIds = emptyList(),
                )
            )

            underTest.handleAction(intent, {})

            verify(folderShortcutManager, never()).disable(any())
            verify(snackbarEventQueue, never()).queueMessage(sharedR.string.folder_shortcut_unavailable)
            verify(snackbarEventQueue, never()).queueMessage(sharedR.string.folder_shortcut_other_account)
            verify(navigationEventQueue).emit(
                navKey = eq(
                    CloudDriveNavKey(
                        nodeHandle = FOLDER_HANDLE,
                        nodeName = FOLDER_NAME,
                        nodeSourceType = NodeSourceType.RUBBISH_BIN,
                    )
                ),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction disables shortcut and shows snackbar when folder does not exist`() =
        runTest {
            val intent = openFolderShortcutIntent()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getMyUserHandleUseCase()).thenReturn(MY_ACCOUNT)
            whenever(getNodeByIdUseCase(NodeId(FOLDER_HANDLE))).thenReturn(null)

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(sharedR.string.folder_shortcut_unavailable)
            verify(folderShortcutManager).disable(NodeId(FOLDER_HANDLE))
            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction shows snackbar and keeps shortcut when folder belongs to another account`() =
        runTest {
            val intent = openFolderShortcutIntent()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getMyUserHandleUseCase()).thenReturn(OTHER_ACCOUNT)

            underTest.handleAction(intent, {})

            verify(snackbarEventQueue).queueMessage(sharedR.string.folder_shortcut_other_account)
            verify(folderShortcutManager, never()).disable(any())
            verifyNoInteractions(getNodeByIdUseCase)
            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction opens folder shortcut pinned before accounts were recorded`() =
        runTest {
            val intent = openFolderShortcutIntent(
                accountHandle = FolderShortcutManager.UNKNOWN_ACCOUNT_HANDLE,
            )
            val folder = folderNode()
            whenever(rootNodeExistsUseCase()).thenReturn(true)
            whenever(getMyUserHandleUseCase()).thenReturn(OTHER_ACCOUNT)
            whenever(getNodeByIdUseCase(NodeId(FOLDER_HANDLE))).thenReturn(folder)
            whenever(getNodeLocationUseCase(folder)).thenReturn(
                NodeLocation(
                    node = folder,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    ancestorIds = emptyList(),
                )
            )

            underTest.handleAction(intent, {})

            verify(navigationEventQueue).emit(
                navKey = eq(
                    CloudDriveNavKey(
                        nodeHandle = FOLDER_HANDLE,
                        nodeName = FOLDER_NAME,
                        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    )
                ),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction defers opening folder shortcut until root node exists`() =
        runTest {
            val intent = openFolderShortcutIntent()
            val folder = folderNode()
            whenever(rootNodeExistsUseCase()).thenReturn(false)
            whenever(getMyUserHandleUseCase()).thenReturn(MY_ACCOUNT)
            whenever(getNodeByIdUseCase(NodeId(FOLDER_HANDLE))).thenReturn(folder)
            whenever(getNodeLocationUseCase(folder)).thenReturn(
                NodeLocation(
                    node = folder,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    ancestorIds = emptyList(),
                )
            )

            underTest.handleAction(intent, {})

            verify(navigationEventQueue, never()).emit(
                navKey = any(),
                priority = any(),
                navOptions = anyOrNull(),
            )

            underTest.handlePendingDeepLinks(intent, rootNodeExists = true)

            verify(navigationEventQueue).emit(
                navKey = eq(
                    CloudDriveNavKey(
                        nodeHandle = FOLDER_HANDLE,
                        nodeName = FOLDER_NAME,
                        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    )
                ),
                priority = any(),
                navOptions = anyOrNull(),
            )
        }

    @Test
    fun `test that handleAction shows other account snackbar after login when deferred shortcut belongs to another account`() =
        runTest {
            val intent = openFolderShortcutIntent()
            whenever(rootNodeExistsUseCase()).thenReturn(false)
            whenever(getMyUserHandleUseCase()).thenReturn(OTHER_ACCOUNT)

            underTest.handleAction(intent, {})
            underTest.handlePendingDeepLinks(intent, rootNodeExists = true)

            verify(snackbarEventQueue).queueMessage(sharedR.string.folder_shortcut_other_account)
            verify(folderShortcutManager, never()).disable(any())
        }

    private fun openFolderShortcutIntent(accountHandle: Long = MY_ACCOUNT) = mock<Intent> {
        on { action } doReturn FolderShortcutManager.ACTION_OPEN_FOLDER
        on { getLongExtra(FolderShortcutManager.EXTRA_FOLDER_HANDLE, -1L) } doReturn FOLDER_HANDLE
        on {
            getLongExtra(
                FolderShortcutManager.EXTRA_ACCOUNT_HANDLE,
                FolderShortcutManager.UNKNOWN_ACCOUNT_HANDLE,
            )
        } doReturn accountHandle
    }

    private fun folderNode() = mock<TypedFolderNode> {
        on { id } doReturn NodeId(FOLDER_HANDLE)
        on { name } doReturn FOLDER_NAME
    }

}
