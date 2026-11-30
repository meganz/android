package mega.privacy.android.app.appstate

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.AndroidEntryPoint
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.NavigationEventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.snackbar.SnackbarLifetimeController
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.app.appstate.MegaActivityInternalLauncher.INTERNAL_ENTRY_COMPONENT
import mega.privacy.android.app.appstate.MegaActivityInternalLauncher.isInternalEntry
import mega.privacy.android.app.appstate.content.NavigationGraphViewModel
import mega.privacy.android.app.appstate.content.model.NavigationGraphState
import mega.privacy.android.app.appstate.content.navigation.FetchNodeProvider
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.appstate.content.navigation.PendingBackStack
import mega.privacy.android.app.appstate.content.navigation.PendingBackStackNavigationHandler
import mega.privacy.android.app.appstate.content.navigation.rememberPendingBackStack
import mega.privacy.android.app.appstate.content.navigation.view.StorageQuotaWarningEffect
import mega.privacy.android.app.appstate.content.transfer.AppTransferViewModel
import mega.privacy.android.app.appstate.content.transfer.TransferHandlerImpl
import mega.privacy.android.app.appstate.global.GlobalStateViewModel
import mega.privacy.android.app.appstate.global.call.ProvideAppShellLocals
import mega.privacy.android.app.appstate.global.event.QueueEventViewModel
import mega.privacy.android.app.appstate.global.model.GlobalState
import mega.privacy.android.app.appstate.global.model.RootNodeState
import mega.privacy.android.app.appstate.global.quota.TransferOverQuotaWarningEffect
import mega.privacy.android.app.appstate.global.snackbar.SnackbarEventsViewModel
import mega.privacy.android.app.appstate.global.util.show
import mega.privacy.android.app.middlelayer.inappupdate.InAppUpdateHandler
import mega.privacy.android.app.presence.SignalPresenceViewModel
import mega.privacy.android.app.presentation.locale.SupportedLanguageContextWrapper
import mega.privacy.android.app.presentation.login.LoginViewModel
import mega.privacy.android.app.presentation.login.confirmemail.ConfirmationEmailNavKey
import mega.privacy.android.app.presentation.login.savePasswordCredential
import mega.privacy.android.app.presentation.login.model.LoginScreen
import mega.privacy.android.app.presentation.login.onboarding.TourNavKey
import mega.privacy.android.app.presentation.transfers.starttransfer.view.StartTransferComponent
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.coroutine.logTypeName
import mega.privacy.android.feature.passcode.check.PasscodeCheckViewModel
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState
import mega.privacy.android.feature.passcode.presentation.navigation.PasscodeNavKey
import mega.privacy.android.core.sharedcomponents.extension.isDarkMode
import mega.privacy.android.core.sharedcomponents.requeststatus.RequestStatusProgressContainer
import mega.privacy.android.core.sharedcomponents.requeststatus.RequestStatusProgressViewModel
import mega.privacy.android.navigation.contract.NavOptions
import mega.privacy.android.navigation.contract.navOptions
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.NavigationQueueEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogsEventQueue
import mega.privacy.android.navigation.destination.CreateAccountNavKey
import mega.privacy.android.navigation.destination.HomeScreensNavKey
import mega.privacy.android.navigation.destination.LoginNavKey
import timber.log.Timber
import javax.inject.Inject

/**
 * Single Activity for Mega App
 */
@AndroidEntryPoint
class MegaActivity : FragmentActivity() {

    /**
     * Navigation event queue
     */
    @Inject
    lateinit var navigationEventQueue: NavigationEventQueue

    /**
     * App dialogs event queue
     */
    @Inject
    lateinit var appDialogsEventQueue: AppDialogsEventQueue


    /**
     * Navigation result manager
     */
    @Inject
    lateinit var navigationResultManager: NavigationResultManager

    /**
     * In app update handler
     */
    @Inject
    lateinit var inAppUpdateHandler: InAppUpdateHandler

    /**
     * Fetch node provider
     */
    @Inject
    lateinit var fetchNodeProvider: FetchNodeProvider

    /**
     * Intent action handler
     */
    @Inject
    lateinit var intentActionHandler: MegaActivityIntentActionHandler

    private val passcodeViewModel: PasscodeCheckViewModel by viewModels()

    private val globalStateViewModel: GlobalStateViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intentActionHandler.savePendingDeepLink(this.intent)
        this.intent = intent
        Timber.d("New intent received. Action: ${intent.action}")
        lifecycleScope.launch {
            consumeIntentExtras()
        }
    }

    private suspend fun consumeIntentExtras() {
        consumeActions()
        consumeWarningMessage()
        consumeIntentDestinations()
    }

    private suspend fun consumeActions() {
        intentActionHandler.handleAction(
            intent = intent,
            refreshSession = globalStateViewModel::refreshSession,
        )
    }

    private fun consumeWarningMessage() {
        intent.getStringExtra(Constants.INTENT_EXTRA_WARNING_MESSAGE)?.let { warningMessage ->
            globalStateViewModel.queueMessage(warningMessage)
            intent.removeExtra(Constants.INTENT_EXTRA_WARNING_MESSAGE)
        }
    }

    private suspend fun consumeIntentDestinations() {
        intent.getDestinations()?.let { navKeys ->
            if (!intent.isInternalEntry()) {
                Timber.w("Rejected navKeys from non-internal entry point")
                intent.removeExtra(EXTRA_NAV_KEYS)
                intent.removeExtra(EXTRA_NAV_DROP_IF_SHOWN)
                intent.removeExtra(EXTRA_NAV_BRING_TO_FRONT)
                return
            }
            //Add nav keys to navigation queue
            navKeys.forEach {
                Timber.d("NavKey from intent: ${it.logTypeName()}")
            }
            val navOptions = when {
                intent.getBooleanExtra(EXTRA_NAV_BRING_TO_FRONT, false) ->
                    navOptions { bringToFront = true }

                intent.getBooleanExtra(EXTRA_NAV_DROP_IF_SHOWN, false) ->
                    navOptions { dropIfAlreadyShown = true }

                else -> null
            }
            navigationEventQueue.emit(navKeys, navOptions = navOptions)
            intent.removeExtra(EXTRA_NAV_KEYS)
            intent.removeExtra(EXTRA_NAV_DROP_IF_SHOWN)
            intent.removeExtra(EXTRA_NAV_BRING_TO_FRONT)
        }
    }

    private suspend fun handlePendingDeepLinks(rootNodeState: RootNodeState) {
        intentActionHandler.handlePendingDeepLinks(intent, rootNodeState.exists)
    }

    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(SupportedLanguageContextWrapper.wrap(newBase))
    }

    override fun onResume() {
        super.onResume()
        checkForInAppUpdateInstallStatus()
    }

    private fun checkForAppUpdates() {
        lifecycleScope.launch {
            runCatching {
                inAppUpdateHandler.checkForAppUpdates()
            }.onFailure { exception ->
                Timber.e(exception, "InAppUpdate: Failed to check for app updates")
            }
        }
    }

    private fun checkForInAppUpdateInstallStatus() {
        lifecycleScope.launch {
            runCatching {
                inAppUpdateHandler.checkForInAppUpdateInstallStatus()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        intentActionHandler.savePendingDeepLinkToBundle(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Timber.d("MegaActivity created ${this.hashCode()}")
        val splashScreen = installSplashScreen()
        var isAppStateLoading by mutableStateOf(true)
        super.onCreate(savedInstanceState)
        intentActionHandler.restorePendingDeepLinkFromBundle(savedInstanceState)
        // The default exit animation fades the splash screen out over AppLoadingScreen, and the
        // two partly transparent logos show as a dimmed logo. The screens are identical, so the
        // splash screen is removed without an animation.
        splashScreen.setOnExitAnimationListener { it.remove() }
        enableEdgeToEdge()
        lifecycleScope.launch {
            consumeIntentExtras()
        }
        setContent {
            val navGraphViewModel = hiltViewModel<NavigationGraphViewModel>() // nav graph content
            val presenceViewModel = hiltViewModel<SignalPresenceViewModel>()
            val snackbarEventsViewModel = hiltViewModel<SnackbarEventsViewModel>()
            val appTransferViewModel = hiltViewModel<AppTransferViewModel>()
            val requestStatusProgressViewModel = hiltViewModel<RequestStatusProgressViewModel>()
            val loginViewModel = hiltViewModel<LoginViewModel>()
            val queueEventViewModel = hiltViewModel<QueueEventViewModel>()

            val navGraphState by navGraphViewModel.state.collectAsStateWithLifecycle()
            val globalState by globalStateViewModel.state.collectAsStateWithLifecycle()
            val rootNodeState by globalStateViewModel.rootNodeExistsFlow.collectAsStateWithLifecycle()
            val loginState by loginViewModel.state.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(globalState, navGraphState) {
                if (globalState !is GlobalState.Loading && navGraphState !is NavigationGraphState.Loading) {
                    isAppStateLoading = false
                }
            }
            ReportDrawnWhen { !isAppStateLoading }

            // Consumed here rather than in a login screen because the post-signup auto-login
            // succeeds while the ConfirmEmail screen is showing, and the prompt must survive
            // the navigation to the logged-in content that immediately follows.
            EventEffect(
                event = loginState.savePasswordCredentialEvent,
                onConsumed = loginViewModel::onSavePasswordCredentialEventConsumed,
            ) { credential ->
                savePasswordCredential(credential)
            }

            // The system splash screen is not held while the app state loads, because a held
            // splash screen blocks the first frame and the wait is counted in the start-up time.
            if (isAppStateLoading) {
                AppLoadingScreen()
            } else {
                val backStack: PendingBackStack<NavKey> =
                    rememberPendingBackStack(HomeScreensNavKey())

                val passcodeState by passcodeViewModel.state.collectAsStateWithLifecycle()

                val navigationHandler = remember {
                    val authStatus = (globalState as? GlobalState.LoggedIn)?.session?.let {
                        PendingBackStackNavigationHandler.AuthStatus.LoggedIn(it)
                    } ?: PendingBackStackNavigationHandler.AuthStatus.NotLoggedIn
                    PendingBackStackNavigationHandler(
                        backstack = backStack,
                        currentAuthStatus = authStatus,
                        defaultLandingScreen = HomeScreensNavKey(),
                        defaultLoginDestination = LoginNavKey(),
                        initialLoginDestination = TourNavKey,
                        hasRootNode = rootNodeState.exists,
                        initialRefreshEvent = rootNodeState.refreshEvent,
                        isConnected = globalState.isConnected,
                        isPasscodeLocked = passcodeState is PasscodeCheckState.Locked,
                        passcodeDestination = PasscodeNavKey,
                        fetchNodeProvider = fetchNodeProvider,
                        navigationResultManager = navigationResultManager,
                        onDialogsRemoved = queueEventViewModel::dialogsRemoved,
                    )
                }

                SessionConnectivityObserver(
                    globalState = globalState,
                    rootNodeState = rootNodeState,
                    reconnect = globalStateViewModel::backgroundFastLogin
                )

                var wasLoggedIn by remember { mutableStateOf(false) }
                LaunchedEffect(globalState) {
                    val authStatus =
                        (globalState as? GlobalState.LoggedIn)?.session?.let {
                            PendingBackStackNavigationHandler.AuthStatus.LoggedIn(it)
                        } ?: PendingBackStackNavigationHandler.AuthStatus.NotLoggedIn
                    val isLoggedIn = authStatus.isLoggedIn
                    if (wasLoggedIn && !isLoggedIn && !loginState.viewState.is2FARequired) {
                        loginViewModel.stopLogin(isPerformLocalLogOut = false)
                    }
                    wasLoggedIn = isLoggedIn
                    navigationHandler.onNetworkChange(globalState.isConnected)
                    navigationHandler.onLoginChange(authStatus)
                }

                InAppUpdateCheckEffect(
                    session = (globalState as? GlobalState.LoggedIn)?.session,
                    passcodeState = passcodeState,
                    onCheckForAppUpdates = ::checkForAppUpdates,
                )

                LaunchedEffect(rootNodeState) {
                    navigationHandler.onRootNodeChange(rootNodeState)
                    intentActionHandler.launchLastActivityIfNeeded(rootNodeState.exists)
                    handlePendingDeepLinks(rootNodeState)
                }

                LaunchedEffect(passcodeState) {
                    navigationHandler.onPasscodeStateChanged(passcodeState is PasscodeCheckState.Locked)
                }


                val transferHandler = remember { TransferHandlerImpl(appTransferViewModel) }

                AndroidTheme(isDark = globalState.themeMode.isDarkMode()) {
                    Box(
                        modifier = Modifier
                            .semantics { testTagsAsResourceId = true }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    do {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Press) {
                                            presenceViewModel.signalPresence()
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }) {
                        when (val graphstate = navGraphState) {
                            is NavigationGraphState.Loading -> {}
                            is NavigationGraphState.Data -> {
                                val snackbarEventsState by snackbarEventsViewModel.snackbarEventState.collectAsStateWithLifecycle()
                                val transferState by appTransferViewModel.state.collectAsStateWithLifecycle()
                                val loginState by loginViewModel.state.collectAsStateWithLifecycle()
                                val currentNavKey = backStack.lastOrNull()
                                EventEffect(
                                    event = snackbarEventsState,
                                    onConsumed = snackbarEventsViewModel::consumeEvent,
                                    action = { snackbarHostState.show(it.attributes) }
                                )

                                TransferOverQuotaWarningEffect(navigationHandler)

                                // The storage state is only readable once the nodes are fetched,
                                // and re-entering per session restarts the monitoring.
                                if (rootNodeState.exists) {
                                    StorageQuotaWarningEffect(navigationHandler = navigationHandler)
                                }

                                CompositionLocalProvider(
                                    LocalSnackBarHostState provides snackbarHostState,
                                ) {
                                    ProvideAppShellLocals {
                                        if (currentNavKey == null || !navigationHandler.isFetchNodeDestination(
                                                currentNavKey
                                            )
                                        ) {
                                            SnackbarLifetimeController()
                                        }
                                        val showRequestStatusProgress =
                                            currentNavKey !is HomeScreensNavKey &&
                                                    (currentNavKey == null ||
                                                            !navigationHandler.isFetchNodeDestination(
                                                                currentNavKey
                                                            ))
                                        MegaNavDisplay(
                                            backStack = backStack,
                                            navigationHandler = navigationHandler,
                                            graphstate = graphstate,
                                            transferHandler = transferHandler,
                                            loginViewModel = loginViewModel,
                                            emitNavigationEvent = { event ->
                                                when (event) {
                                                    is NavigationQueueEvent -> navigationEventQueue.emit(
                                                        navKeys = event.keys,
                                                        navOptions = event.navOptions,
                                                    )

                                                    is AppDialogEvent -> appDialogsEventQueue.emit(
                                                        event
                                                    )
                                                }
                                            },
                                            onFinish = ::finish,
                                            requestStatusProgress = { modifier ->
                                                if (showRequestStatusProgress) {
                                                    RequestStatusProgressContainer(
                                                        viewModel = requestStatusProgressViewModel,
                                                        modifier = modifier,
                                                    )
                                                }
                                            },
                                        )

                                        StartTransferComponent(
                                            event = transferState.transferEvent,
                                            onConsumeEvent = appTransferViewModel::consumedTransferEvent,
                                            isPasscodeLocked = passcodeState is PasscodeCheckState.Locked,
                                        )
                                    }
                                }

                                val focusManager = LocalFocusManager.current
                                NavigationEventEffect(
                                    loginState.isPendingToShowFragment,
                                    loginViewModel::isPendingToShowFragmentConsumed
                                ) {
                                    when (it) {
                                        LoginScreen.LoginScreen -> navigationHandler.navigate(
                                            LoginNavKey(),
                                            navOptions {
                                                popUpTo<CreateAccountNavKey> { inclusive = true }
                                            },
                                        )

                                        LoginScreen.CreateAccount -> navigationHandler.navigate(
                                            CreateAccountNavKey(),
                                            navOptions {
                                                popUpTo<LoginNavKey> { inclusive = true }
                                            },
                                        )

                                        LoginScreen.Tour -> {
                                            focusManager.clearFocus()
                                            navigationHandler.navigate(TourNavKey)
                                        }

                                        LoginScreen.ConfirmEmail -> navigationHandler.navigate(
                                            ConfirmationEmailNavKey
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        /**
         * Get Intent to open this activity with Single top and clear top flags with optionals action and message
         */
        fun getIntent(context: Context, action: String? = null, warningMessage: String? = null) =
            Intent(
                context,
                MegaActivity::class.java
            ).apply {
                this.action = action
                putExtra(Constants.INTENT_EXTRA_WARNING_MESSAGE, warningMessage)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

        /**
         * Get a pending intent to open this activity with the specified warning message
         */
        fun getPendingIntentForWarningMessage(
            context: Context,
            warningMessage: String,
            requestCode: Int = warningMessage.hashCode(), //unique request code per warning message
        ): PendingIntent {
            val intent = getIntent(context, warningMessage)
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /**
         * Get a pending intent to open this activity with the specified nav key
         * @param context
         * @param navKey
         * @param requestCode
         * @param dropIfAlreadyShown see [getIntentWithExtraDestinations]
         */
        fun <T> getPendingIntentWithExtraDestination(
            context: Context,
            navKey: T,
            requestCode: Int = navKey.hashCode(), //unique request code per nav key
            dropIfAlreadyShown: Boolean = false,
            bringToFront: Boolean = false,
        ) where T : NavKey, T : Parcelable = getPendingIntentWithExtraDestinations(
            context, listOf(navKey), requestCode, dropIfAlreadyShown, bringToFront
        )

        /**
         * Get a pending intent to open this activity with the specified nav keys
         * @param context
         * @param navKeys
         * @param requestCode
         * @param dropIfAlreadyShown see [getIntentWithExtraDestinations]
         */
        fun <T> getPendingIntentWithExtraDestinations(
            context: Context,
            navKeys: List<T>,
            requestCode: Int = navKeys.hashCode(), //unique request code per nav keys
            dropIfAlreadyShown: Boolean = false,
            bringToFront: Boolean = false,
        ): PendingIntent where T : NavKey, T : Parcelable = PendingIntent.getActivity(
            context,
            requestCode,
            getIntentWithExtraDestinations(context, navKeys, dropIfAlreadyShown, bringToFront),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        /**
         * Get intent with extra destinations
         *
         * @param T
         * @param context
         * @param navKeys
         * @param dropIfAlreadyShown when true the destinations are navigated to with
         * [NavOptions.dropIfAlreadyShown], so the navigation is skipped while an entry of the
         * same type is already on the back stack. The back stack only deduplicates equal keys,
         * and a key that opens a screen already shown with different arguments (e.g. the audio
         * player's resume key over the key a file tap created) would otherwise stack a second
         * copy of that screen, ViewModel included, on top of the first.
         * @param bringToFront when true the destinations are navigated to with
         * [NavOptions.bringToFront], which keeps that deduplication while still reaching a screen
         * whose entry is buried under the destinations opened after it. It is an alternative to
         * [dropIfAlreadyShown], and takes precedence when both are set.
         */
        fun <T> getIntentWithExtraDestinations(
            context: Context,
            navKeys: List<T>,
            dropIfAlreadyShown: Boolean = false,
            bringToFront: Boolean = false,
        ) where T : NavKey, T : Parcelable = getIntent(context).apply {
            component = ComponentName(context, INTERNAL_ENTRY_COMPONENT)
            putParcelableArrayListExtra(EXTRA_NAV_KEYS, ArrayList(navKeys))
            if (dropIfAlreadyShown) putExtra(EXTRA_NAV_DROP_IF_SHOWN, true)
            if (bringToFront) putExtra(EXTRA_NAV_BRING_TO_FRONT, true)
        }

        private fun Intent.getDestinations(): List<NavKey>? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getParcelableArrayListExtra(EXTRA_NAV_KEYS, NavKey::class.java)
            } else {
                @Suppress("DEPRECATION")
                getParcelableArrayListExtra(EXTRA_NAV_KEYS)
            }

        private const val EXTRA_NAV_KEYS = "navKeys"
        private const val EXTRA_NAV_DROP_IF_SHOWN = "navDropIfShown"
        private const val EXTRA_NAV_BRING_TO_FRONT = "navBringToFront"
        internal const val ACTION_DEEP_LINKS = "deepLinks"
    }
}
