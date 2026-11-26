package mega.privacy.android.app.appstate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.serialization.Serializable
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.app.appstate.content.model.NavigationGraphState
import mega.privacy.android.app.appstate.content.navigation.PendingBackStack
import mega.privacy.android.app.appstate.content.navigation.PendingBackStackNavigationHandler
import mega.privacy.android.app.appstate.global.event.NavigationEventQueueReceiver
import mega.privacy.android.app.appstate.global.event.QueueEventViewModel
import mega.privacy.android.app.presentation.login.LoginViewModel
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.bottomsheet.withBottomSheet
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.contract.metadata.withMiniAudioPlayer
import mega.privacy.android.navigation.contract.navkey.Suppressable
import mega.privacy.android.navigation.contract.queue.NavigationQueueEvent
import mega.privacy.android.navigation.contract.queue.QueueEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import mega.privacy.android.navigation.contract.state.ReportSelectionMode
import mega.privacy.android.navigation.contract.suppression.OverlaySuppressionMetadata
import mega.privacy.android.navigation.contract.suppression.SuppressionType
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.contract.transparent.withOverContent
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.timeout
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class MegaNavDisplayTest {

    private val composeRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeRule)

    @Serializable
    private data object PlainNavKey : NavKey

    @Serializable
    private data object SuppressingNavKey : NavKey

    @Serializable
    private data object SuppressableTarget : NavKey, Suppressable

    @Serializable
    private data object FirstDialogKey : NavKey

    @Serializable
    private data object SecondDialogKey : NavKey

    @Serializable
    private data object MiniPlayerNavKey : NavKey

    @Serializable
    private data object TransparentNavKey : NavKey

    @Serializable
    private data object OverContentNavKey : NavKey

    @Serializable
    private data object BottomSheetNavKey : NavKey

    @Serializable
    private data object SecondMiniPlayerNavKey : NavKey

    @Serializable
    private data object NotSelectingNavKey : NavKey

    private var isInSelectionMode by mutableStateOf(false)

    private var miniPlayerCompositions = 0

    private var miniPlayerDestinationDisposals = 0

    private val emittedEvents = mutableListOf<QueueEvent>()
    private lateinit var eventChannel: Channel<suspend () -> QueueEvent?>
    private lateinit var receiver: NavigationEventQueueReceiver
    private lateinit var queueEventViewModel: QueueEventViewModel
    private lateinit var navigationHandler: PendingBackStackNavigationHandler
    private lateinit var loginViewModel: LoginViewModel
    private lateinit var transferHandler: TransferHandler
    private lateinit var viewModelStoreOwner: ViewModelStoreOwner

    private val testFeatureDestination = object : FeatureDestination {
        override val navigationGraph:
                EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
            { _, _ ->
                entry<PlainNavKey> { Box {} }
                entry<SuppressingNavKey>(
                    metadata = mapOf(OverlaySuppressionMetadata.KEY to SuppressionType.Complete),
                ) { Box {} }
                entry<FirstDialogKey>(metadata = DialogSceneStrategy.dialog()) { Box {} }
                entry<SecondDialogKey>(metadata = DialogSceneStrategy.dialog()) { Box {} }
                entry<TransparentNavKey>(metadata = transparentMetadata()) { Box {} }
                entry<BottomSheetNavKey>(
                    metadata = buildMetadata { withBottomSheet() },
                ) { Box {} }
                entry<OverContentNavKey>(
                    metadata = buildMetadata { withOverContent() },
                ) { Box {} }
                entry<MiniPlayerNavKey>(
                    metadata = buildMetadata { withMiniAudioPlayer() },
                ) {
                    ReportSelectionMode(isInSelectionMode = isInSelectionMode)
                    DisposableEffect(Unit) {
                        onDispose { miniPlayerDestinationDisposals++ }
                    }
                    Box {}
                }
                entry<NotSelectingNavKey> {
                    ReportSelectionMode(isInSelectionMode = false)
                    Box {}
                }
                entry<SecondMiniPlayerNavKey>(
                    metadata = buildMetadata { withMiniAudioPlayer() },
                ) { Box {} }
            }
    }

    @Before
    fun setUp() {
        emittedEvents.clear()
        eventChannel = Channel(Channel.UNLIMITED)
        receiver = object : NavigationEventQueueReceiver {
            override val events: ReceiveChannel<suspend () -> QueueEvent?> = eventChannel
        }
        queueEventViewModel = spy(QueueEventViewModel(receiver))
        navigationHandler = mock()
        loginViewModel = mock()
        transferHandler = mock()

        installViewModel(queueEventViewModel)
    }

    private fun installViewModel(viewModel: QueueEventViewModel) {
        val store = ViewModelStore().apply {
            put(viewModelKeyFor(QueueEventViewModel::class.java), viewModel)
        }
        viewModelStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = store
        }
    }

    @After
    fun tearDown() {
        eventChannel.close()
    }

    @Test
    fun `test that NavigationQueueEvent triggers navigationHandler navigate when not suppressed`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey))
        val event = NavigationQueueEvent(keys = listOf(PlainNavKey))
        eventChannel.trySend { event }

        setContent(backStack)

        verify(navigationHandler, timeout(2_000)).navigate(event.keys, event.navOptions)
    }

    @Test
    fun `test that NavigationQueueEvent removes the dialog on top when it opens a screen`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey, FirstDialogKey))
        val event = NavigationQueueEvent(keys = listOf(PlainNavKey))
        eventChannel.trySend { event }

        setContent(backStack)

        verify(navigationHandler, timeout(2_000)).navigate(event.keys, event.navOptions)
        verify(navigationHandler).remove(FirstDialogKey)
    }

    @Test
    fun `test that NavigationQueueEvent keeps the dialog on top when it opens another dialog`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey, FirstDialogKey))
        val event = NavigationQueueEvent(keys = listOf(SecondDialogKey))
        eventChannel.trySend { event }

        setContent(backStack)

        verify(navigationHandler, timeout(2_000)).navigate(event.keys, event.navOptions)
        verify(navigationHandler, never()).remove(any())
    }

    @Test
    fun `test that NavigationQueueEvent removes the dialog on top when it opens a screen and then a dialog`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey, FirstDialogKey))
        val event = NavigationQueueEvent(keys = listOf(PlainNavKey, SecondDialogKey))
        eventChannel.trySend { event }

        setContent(backStack)

        verify(navigationHandler, timeout(2_000)).navigate(event.keys, event.navOptions)
        verify(navigationHandler).remove(FirstDialogKey)
    }

    @Test
    fun `test that NavigationQueueEvent does not remove screens when no dialog is on top`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey))
        val event = NavigationQueueEvent(keys = listOf(PlainNavKey))
        eventChannel.trySend { event }

        setContent(backStack)

        verify(navigationHandler, timeout(2_000)).navigate(event.keys, event.navOptions)
        verify(navigationHandler, never()).remove(any())
    }

    @Test
    fun `test that AppDialogEvent triggers navigationHandler displayDialog when not suppressed`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey))
        val event = AppDialogEvent(dialogDestination = PlainNavKey)
        eventChannel.trySend { event }

        setContent(backStack)

        verify(navigationHandler, timeout(2_000)).displayDialog(PlainNavKey)
    }

    @Test
    fun `test that suppressable NavigationQueueEvent does not call navigate when screen suppresses overlays`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(SuppressingNavKey))
        val event = NavigationQueueEvent(keys = listOf(SuppressableTarget))
        eventChannel.trySend { event }

        setContent(backStack)
        composeRule.waitForIdle()

        verify(navigationHandler, never()).navigate(event.keys, event.navOptions)
    }

    @Test
    fun `test that suppressed AppDialogEvent calls eventHandled and does not display the dialog`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(SuppressingNavKey))
        val event = AppDialogEvent(dialogDestination = SuppressableTarget)
        eventChannel.trySend { event }

        setContent(backStack)

        verify(queueEventViewModel, timeout(2_000)).eventHandled()
        verify(navigationHandler, never()).displayDialog(any())
    }

    @Test
    fun `test that deferred events are re-emitted via emitNavigationEvent when suppression clears`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(SuppressingNavKey))
        val event = NavigationQueueEvent(keys = listOf(SuppressableTarget))
        eventChannel.trySend { event }

        setContent(backStack)
        composeRule.waitForIdle()

        verify(navigationHandler, never()).navigate(event.keys, event.navOptions)

        composeRule.runOnUiThread {
            backStack.add(PlainNavKey)
        }
        composeRule.waitForIdle()

        assertThat(emittedEvents).contains(event)
    }

    @Test
    fun `test that equal suppressed dialog events are deferred and re-emitted only once`() {
        // the spy copies the view model's signal fields, breaking the internal
        // handled/displayed handshake, so forward those calls to the real instance
        // to let the queue advance past the first event
        val realViewModel = QueueEventViewModel(receiver)
        queueEventViewModel = spy(realViewModel)
        doAnswer { realViewModel.eventDisplayed() }.whenever(queueEventViewModel).eventDisplayed()
        doAnswer { realViewModel.eventHandled() }.whenever(queueEventViewModel).eventHandled()
        installViewModel(queueEventViewModel)

        val backStack = PendingBackStack<NavKey>(NavBackStack(SuppressingNavKey))
        val event = AppDialogEvent(dialogDestination = SuppressableTarget)
        eventChannel.trySend { event }

        setContent(backStack)
        composeRule.waitUntil(timeoutMillis = 2_000) { eventHandledCount() == 1 }

        eventChannel.trySend { AppDialogEvent(dialogDestination = SuppressableTarget) }
        composeRule.waitUntil(timeoutMillis = 2_000) { eventHandledCount() == 2 }
        verify(navigationHandler, never()).displayDialog(any())

        composeRule.runOnUiThread {
            backStack.add(PlainNavKey)
        }
        composeRule.waitForIdle()

        assertThat(emittedEvents.filter { it == event }).hasSize(1)
    }

    @Test
    fun `test that the mini audio player is displayed when the destination has the mini player metadata`() {
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey)))

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is not displayed when the feature flag is disabled`() {
        setContent(
            backStack = PendingBackStack(NavBackStack(MiniPlayerNavKey)),
            isMiniPlayerFlagEnabled = false,
        )

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player is not displayed when the destination has no mini player metadata`() {
        setContent(PendingBackStack(NavBackStack(PlainNavKey)))

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player stays displayed when a dialog opens over the destination`() {
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey, FirstDialogKey)))

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertExists()
    }

    @Test
    fun `test that the mini audio player stays displayed when a bottom sheet opens over the destination`() {
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey, BottomSheetNavKey)))

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertExists()
    }

    @Test
    fun `test that the mini audio player stays displayed when a transparent destination opens over the destination`() {
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey, TransparentNavKey)))

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is not displayed when the destination is in selection mode`() {
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey)))
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()

        isInSelectionMode = true

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player is displayed again when the destination leaves selection mode`() {
        isInSelectionMode = true
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey)))
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()

        isInSelectionMode = false

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is removed when a destination without the metadata is pushed`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(MiniPlayerNavKey))
        setContent(backStack)
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()

        composeRule.runOnUiThread { backStack.add(PlainNavKey) }

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player is displayed again when the back stack returns to the destination`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(MiniPlayerNavKey, PlainNavKey))
        setContent(backStack)
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()

        composeRule.runOnUiThread { backStack.removeAt(backStack.lastIndex) }

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player stays displayed when a dialog opens over a transparent destination`() {
        setContent(
            PendingBackStack(NavBackStack(MiniPlayerNavKey, TransparentNavKey, FirstDialogKey))
        )

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertExists()
    }

    @Test
    fun `test that the mini audio player is displayed when another mini player destination covers a destination in selection mode`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(MiniPlayerNavKey))
        setContent(backStack)
        isInSelectionMode = true
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()

        composeRule.runOnUiThread { backStack.add(SecondMiniPlayerNavKey) }
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()

        composeRule.runOnUiThread { backStack.removeAt(backStack.lastIndex) }
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player is displayed when a destination leaves selection mode while another destination covers it`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(MiniPlayerNavKey))
        setContent(backStack)
        isInSelectionMode = true
        composeRule.waitForIdle()
        composeRule.runOnUiThread { backStack.add(NotSelectingNavKey) }
        composeRule.waitForIdle()

        isInSelectionMode = false
        composeRule.runOnUiThread { backStack.removeAt(backStack.lastIndex) }

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is displayed when a destination is removed in selection mode and added again`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(PlainNavKey, MiniPlayerNavKey))
        setContent(backStack)
        isInSelectionMode = true
        composeRule.waitForIdle()
        composeRule.runOnUiThread { backStack.removeAt(backStack.lastIndex) }
        composeRule.waitForIdle()

        isInSelectionMode = false
        composeRule.runOnUiThread { backStack.add(MiniPlayerNavKey) }

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player stays hidden when another destination covers a destination in selection mode and is then removed`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(MiniPlayerNavKey))
        setContent(backStack)
        isInSelectionMode = true
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()

        composeRule.runOnUiThread { backStack.add(NotSelectingNavKey) }
        composeRule.waitForIdle()
        assertThat(miniPlayerDestinationDisposals).isEqualTo(1)
        miniPlayerCompositions = 0
        composeRule.runOnUiThread { backStack.removeAt(backStack.lastIndex) }
        composeRule.waitForIdle()

        assertThat(miniPlayerCompositions).isEqualTo(0)
        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player is displayed when a destination leaves selection mode after another destination covered it`() {
        val backStack = PendingBackStack<NavKey>(NavBackStack(MiniPlayerNavKey))
        setContent(backStack)
        isInSelectionMode = true
        composeRule.waitForIdle()
        composeRule.runOnUiThread { backStack.add(NotSelectingNavKey) }
        composeRule.waitForIdle()
        composeRule.runOnUiThread { backStack.removeAt(backStack.lastIndex) }
        composeRule.waitForIdle()

        isInSelectionMode = false

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is not displayed when a destination drawn over content is on top`() {
        setContent(PendingBackStack(NavBackStack(MiniPlayerNavKey, OverContentNavKey)))

        composeRule.onNodeWithTag(MINI_PLAYER_TAG).assertDoesNotExist()
    }

    private fun eventHandledCount() = mockingDetails(queueEventViewModel).invocations
        .count { it.method.name == "eventHandled" }

    private fun setContent(
        backStack: PendingBackStack<NavKey>,
        isMiniPlayerFlagEnabled: Boolean = true,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides viewModelStoreOwner,
                LocalFeatureFlagResolver provides FeatureFlagResolver { isMiniPlayerFlagEnabled },
            ) {
                MegaNavDisplay(
                    backStack = backStack,
                    navigationHandler = navigationHandler,
                    graphstate = NavigationGraphState.Data(
                        featureDestinations = persistentSetOf(testFeatureDestination),
                        appDialogDestinations = persistentSetOf(),
                    ),
                    transferHandler = transferHandler,
                    loginViewModel = loginViewModel,
                    emitNavigationEvent = { emittedEvents.add(it) },
                    onFinish = {},
                    entryDecorators = emptyList(),
                    miniAudioPlayer = { modifier, onVisibilityChanged ->
                        LaunchedEffect(Unit) { onVisibilityChanged(true) }
                        SideEffect { miniPlayerCompositions++ }
                        Box(modifier.height(48.dp).testTag(MINI_PLAYER_TAG))
                    },
                )
            }
        }
    }

    private fun <T> viewModelKeyFor(clazz: Class<T>): String =
        "androidx.lifecycle.ViewModelProvider.DefaultKey:${clazz.canonicalName}"

    private companion object {
        const val MINI_PLAYER_TAG = "mega_nav_display_test:mini_player"
    }
}