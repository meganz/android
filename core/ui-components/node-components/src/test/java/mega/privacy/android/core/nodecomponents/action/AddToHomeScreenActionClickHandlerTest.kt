package mega.privacy.android.core.nodecomponents.action

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.clickhandler.AddToHomeScreenActionClickHandler
import mega.privacy.android.core.nodecomponents.dialog.shortcut.HomeScreenShortcutPermissionDialogNavKey
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToHomeScreenMenuAction
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.core.nodecomponents.shortcut.HomeScreenShortcutPermission
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AddToHomeScreenActionClickHandlerTest {

    private val folderShortcutManager = mock<FolderShortcutManager>()
    private val homeScreenShortcutPermission = mock<HomeScreenShortcutPermission>()
    private val viewModel = mock<NodeOptionsActionViewModel>()
    private val context = mock<Context>()
    private val postedMessages = mutableListOf<String>()

    private val underTest = AddToHomeScreenActionClickHandler(
        folderShortcutManager = folderShortcutManager,
        homeScreenShortcutPermission = homeScreenShortcutPermission,
    )

    private val provider = SingleNodeActionProvider(
        viewModel = viewModel,
        context = context,
        coroutineScope = TestScope(UnconfinedTestDispatcher()),
        postMessage = { postedMessages += it },
        megaNavigator = mock<MegaNavigator>(),
        navigationHandler = mock<NavigationHandler>(),
        moveLauncher = mock<ActivityResultLauncher<LongArray>>(),
        copyLauncher = mock<ActivityResultLauncher<LongArray>>(),
        publicCopyLauncher = mock<ActivityResultLauncher<LongArray>>(),
        sendToChatLauncher = mock<ActivityResultLauncher<LongArray>>(),
        hiddenNodesOnboardingLauncher = mock<ActivityResultLauncher<Boolean>>(),
        addToAlbumLauncher = mock<ActivityResultLauncher<Pair<Array<Long>, Int>>>(),
        videoToPlaylistLauncher = mock<ActivityResultLauncher<Long>>(),
        versionsLauncher = mock<ActivityResultLauncher<Long>>(),
        versionsComposeLauncher = mock<ActivityResultLauncher<Long>>(),
    )

    private val folder = mock<TypedFolderNode> {
        on { id } doReturn NodeId(1234L)
        on { name } doReturn "Documents"
    }

    @BeforeEach
    fun resetMocks() {
        reset(folderShortcutManager, homeScreenShortcutPermission, viewModel, context)
        postedMessages.clear()
        whenever(homeScreenShortcutPermission.isGranted()).thenReturn(true)
    }

    @Test
    fun `test that canHandle returns true only for AddToHomeScreenMenuAction`() {
        assertThat(underTest.canHandle(mock<AddToHomeScreenMenuAction>())).isTrue()
        assertThat(underTest.canHandle(mock())).isFalse()
    }

    @Test
    fun `test that handle requests a pin when permission is granted`() = runTest {
        whenever(folderShortcutManager.requestPin(folder)).thenReturn(true)

        underTest.handle(mock<AddToHomeScreenMenuAction>(), folder, provider)

        verify(folderShortcutManager).requestPin(folder)
        verify(viewModel, never()).navigateWithNavKey(any())
        assertThat(postedMessages).isEmpty()
    }

    @Test
    fun `test that handle shows the permission dialog instead of pinning when permission is denied`() =
        runTest {
            whenever(homeScreenShortcutPermission.isGranted()).thenReturn(false)

            underTest.handle(mock<AddToHomeScreenMenuAction>(), folder, provider)

            verify(viewModel).navigateWithNavKey(HomeScreenShortcutPermissionDialogNavKey)
            verify(folderShortcutManager, never()).requestPin(any())
        }

    @Test
    fun `test that handle posts an error when the launcher rejects the pin request`() = runTest {
        whenever(folderShortcutManager.requestPin(folder)).thenReturn(false)
        whenever(context.getString(sharedR.string.add_to_home_screen_error)).thenReturn("error")

        underTest.handle(mock<AddToHomeScreenMenuAction>(), folder, provider)

        assertThat(postedMessages).containsExactly("error")
    }

    @Test
    fun `test that handle ignores files`() = runTest {
        underTest.handle(mock<AddToHomeScreenMenuAction>(), mock<TypedFileNode>(), provider)

        verify(folderShortcutManager, never()).requestPin(any())
        verify(viewModel, never()).navigateWithNavKey(any())
    }
}
