package mega.privacy.android.app.appstate.global.call

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import mega.android.core.ui.components.LocalMegaScaffoldTopBanner
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.presentation.transfers.model.completed.CompletedTransferActionsUiState
import mega.privacy.android.app.presentation.transfers.model.completed.CompletedTransferActionsViewModel
import mega.privacy.android.app.presentation.transfers.model.completed.ViewInFolderEvent
import mega.privacy.android.app.sslverification.banner.SECURE_CONNECTION_BANNER_TAG
import mega.privacy.android.app.sslverification.banner.SecureConnectionBannerViewModel
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.domain.usecase.apiserver.ResetConnectionUseCase
import mega.privacy.android.domain.usecase.chat.MonitorOngoingCallUseCase
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import mega.privacy.android.feature.chat.components.RETURN_TO_CALL_BANNER_TAG
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.LocalCompletedTransferActionsSheet
import mega.privacy.android.navigation.contract.state.LocalMiniAudioPlayer
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Guards the app-shell locals every host provides through [ProvideAppShellLocals], so a host that
 * wraps its destinations in it cannot leave them on the no-op defaults.
 */
@RunWith(AndroidJUnit4::class)
class AppShellLocalsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that content sees the provided top banner and mini audio player`() {
        composeRule.setContent {
            ProvideAppShellLocals(
                topBanner = { Box(Modifier.testTag(BANNER_TAG)) },
                miniAudioPlayer = { modifier, _ -> Box(modifier.testTag(MINI_PLAYER_TAG)) },
            ) {
                LocalMegaScaffoldTopBanner.current?.invoke()
                LocalMiniAudioPlayer.current(Modifier, false)
            }
        }

        composeRule.onNodeWithTag(BANNER_TAG).assertExists()
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertExists()
    }

    @Test
    fun `test that content sees no top banner but still sees the mini audio player when the banner is off`() {
        composeRule.setContent {
            ProvideAppShellLocals(
                topBanner = null,
                miniAudioPlayer = { modifier, _ -> Box(modifier.testTag(MINI_PLAYER_TAG)) },
            ) {
                LocalMegaScaffoldTopBanner.current?.invoke()
                LocalMiniAudioPlayer.current(Modifier, false)
            }
        }

        composeRule.onNodeWithTag(BANNER_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertExists()
    }

    @Test
    fun `test that content sees the provided completed transfer actions sheet`() {
        composeRule.setContent {
            ProvideAppShellLocals(
                topBanner = null,
                miniAudioPlayer = { _, _ -> },
                completedTransferActionsSheet = { _, _, _, _, _, _ ->
                    Box(Modifier.testTag(COMPLETED_TRANSFER_ACTIONS_SHEET_TAG))
                },
            ) {
                LocalCompletedTransferActionsSheet.current(
                    completedTransfer(),
                    null,
                    null,
                    null,
                    {},
                    {},
                )
            }
        }

        composeRule.onNodeWithTag(COMPLETED_TRANSFER_ACTIONS_SHEET_TAG).assertExists()
    }

    @Test
    fun `test that the shell provides the transfers actions sheet host with the navigation handler`() {
        val transfer = completedTransfer()
        val viewModel = mock<CompletedTransferActionsViewModel> {
            on { uiState } doReturn MutableStateFlow(
                CompletedTransferActionsUiState(
                    completedTransfer = transfer,
                    viewInFolderEvent = triggered(
                        ViewInFolderEvent.Upload(
                            fileName = transfer.fileName,
                            parentNodeId = NodeId(11L),
                        ),
                    ),
                ),
            )
        }
        val viewModelStore = mock<ViewModelStore> {
            on {
                get(argThat<String> {
                    contains(CompletedTransferActionsViewModel::class.java.canonicalName.orEmpty())
                })
            } doReturn viewModel
        }
        val viewModelStoreOwner = mock<ViewModelStoreOwner> {
            on { this.viewModelStore } doReturn viewModelStore
        }
        val navigationHandler = mock<NavigationHandler>()

        composeRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner) {
                    ProvideAppShellLocals(showTopBanner = false) {
                        LocalCompletedTransferActionsSheet.current(
                            transfer,
                            null,
                            null,
                            navigationHandler,
                            {},
                            {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        verify(viewModel).checkCompletedTransferActions(transfer, openUploadsFromLocalFile = true)
        verify(navigationHandler).navigate(
            CloudDriveNavKey(nodeHandle = 11L, highlightedNodeNames = listOf(transfer.fileName)),
            null,
        )
    }

    @Test
    fun `test that content scaffold does not display the return to call banner when the banner is off`() {
        val monitorOngoingCallUseCase = mock<MonitorOngoingCallUseCase> {
            on { invoke() }.thenReturn(flowOf(ChatCall(chatId = 1L, callId = 2L)))
        }
        val monitorThemeModeUseCase = mock<MonitorThemeModeUseCase>()
        whenever(monitorThemeModeUseCase()).thenReturn(flowOf(ThemeMode.System))
        val viewModel = OngoingCallBannerViewModel(
            monitorOngoingCallUseCase = monitorOngoingCallUseCase,
            monitorThemeModeUseCase = monitorThemeModeUseCase,
        )
        val viewModelStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore().apply {
                put(
                    DEFAULT_VIEW_MODEL_KEY_PREFIX + OngoingCallBannerViewModel::class.java.canonicalName,
                    viewModel,
                )
            }
        }

        composeRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner) {
                    ProvideAppShellLocals(showTopBanner = false) {
                        MegaScaffold(
                            topBar = {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                )
                            },
                            contentWindowInsets = WindowInsets(0.dp),
                        ) {
                            Box(Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag(RETURN_TO_CALL_BANNER_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that content scaffold displays the return to call banner when a call is in progress`() {
        setShellScaffoldContent(
            viewModelStoreOwner = bannerViewModelStoreOwner(
                secureConnectionState = SecureConnectionState.Verified,
            ),
        )

        composeRule.onNodeWithTag(RETURN_TO_CALL_BANNER_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(SECURE_CONNECTION_BANNER_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that content scaffold displays the secure connection banner above the return to call banner when the secure connection failure is acknowledged`() {
        setShellScaffoldContent(
            viewModelStoreOwner = bannerViewModelStoreOwner(
                secureConnectionState = SecureConnectionState.FailedAcknowledged,
            ),
        )

        val secureConnectionBannerBounds = composeRule
            .onNodeWithTag(SECURE_CONNECTION_BANNER_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val returnToCallBannerBounds = composeRule
            .onNodeWithTag(RETURN_TO_CALL_BANNER_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertThat(returnToCallBannerBounds.top)
            .isAtLeast(secureConnectionBannerBounds.bottom)
    }

    private fun setShellScaffoldContent(viewModelStoreOwner: ViewModelStoreOwner) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner) {
                    ProvideAppShellLocals {
                        MegaScaffold(
                            topBar = {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                )
                            },
                            contentWindowInsets = WindowInsets(0.dp),
                        ) {
                            Box(Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }

    private fun bannerViewModelStoreOwner(
        secureConnectionState: SecureConnectionState,
    ): ViewModelStoreOwner {
        val monitorOngoingCallUseCase = mock<MonitorOngoingCallUseCase> {
            on { invoke() }.thenReturn(flowOf(ChatCall(chatId = 1L, callId = 2L)))
        }
        val monitorThemeModeUseCase = mock<MonitorThemeModeUseCase> {
            on { invoke() }.thenReturn(flowOf(ThemeMode.System))
        }
        val monitorSecureConnectionStateUseCase =
            mock<MonitorSecureConnectionStateUseCase> {
                on { invoke() }.thenReturn(MutableStateFlow(secureConnectionState))
            }
        val ongoingCallBannerViewModel = OngoingCallBannerViewModel(
            monitorOngoingCallUseCase = monitorOngoingCallUseCase,
            monitorThemeModeUseCase = monitorThemeModeUseCase,
        )
        val secureConnectionBannerViewModel = SecureConnectionBannerViewModel(
            monitorSecureConnectionStateUseCase = monitorSecureConnectionStateUseCase,
            resetConnectionUseCase = mock<ResetConnectionUseCase>(),
        )
        return object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore().apply {
                put(
                    DEFAULT_VIEW_MODEL_KEY_PREFIX + OngoingCallBannerViewModel::class.java.canonicalName,
                    ongoingCallBannerViewModel,
                )
                put(
                    DEFAULT_VIEW_MODEL_KEY_PREFIX +
                            SecureConnectionBannerViewModel::class.java.canonicalName,
                    secureConnectionBannerViewModel,
                )
            }
        }
    }

    private fun completedTransfer() = CompletedTransfer(
        id = 1,
        fileName = "IMG_1.jpg",
        type = TransferType.DOWNLOAD,
        state = TransferState.STATE_COMPLETED,
        size = "2 KB",
        handle = -1L,
        path = "/storage/emulated/0/Sync",
        displayPath = null,
        isOffline = false,
        timestamp = 0L,
        error = null,
        errorCode = null,
        originalPath = "/storage/emulated/0/Sync/IMG_1.jpg",
        parentHandle = -1L,
        appData = emptyList(),
    )

    private companion object {
        const val BANNER_TAG = "app_shell_locals_test:banner"
        const val MINI_PLAYER_TAG = "app_shell_locals_test:mini_player"
        const val COMPLETED_TRANSFER_ACTIONS_SHEET_TAG =
            "app_shell_locals_test:completed_transfer_actions_sheet"
        const val DEFAULT_VIEW_MODEL_KEY_PREFIX =
            "androidx.lifecycle.ViewModelProvider.DefaultKey:"
    }
}
