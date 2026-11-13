package mega.privacy.android.app.meeting.activity

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.MenuItem
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.NavGraph
import androidx.navigation.fragment.NavHostFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.privacy.android.app.R
import mega.privacy.android.app.activities.PasscodeActivity
import mega.privacy.android.app.arch.extensions.collectFlow
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.databinding.ActivityMeetingBinding
import mega.privacy.android.app.extensions.consumeInsetsWithToolbar
import mega.privacy.android.app.extensions.launchUrl
import mega.privacy.android.app.meeting.CallNotificationIntentService
import mega.privacy.android.app.meeting.CallServiceStarter
import mega.privacy.android.app.meeting.fragments.CreateMeetingFragment
import mega.privacy.android.app.meeting.fragments.InMeetingFragment
import mega.privacy.android.app.meeting.fragments.InMeetingFragmentArgs
import mega.privacy.android.app.meeting.fragments.JoinMeetingAsGuestFragment
import mega.privacy.android.app.meeting.fragments.JoinMeetingFragment
import mega.privacy.android.app.meeting.fragments.MakeModeratorFragment
import mega.privacy.android.app.meeting.fragments.MeetingBaseFragment
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.app.myAccount.MyAccountActivity
import mega.privacy.android.app.presentation.meeting.WaitingRoomManagementViewModel
import mega.privacy.android.app.presentation.meeting.model.MeetingState
import mega.privacy.android.app.presentation.meeting.model.WaitingRoomManagementState
import mega.privacy.android.app.presentation.meeting.view.ParticipantsFullListView
import mega.privacy.android.app.presentation.meeting.view.dialog.CallRecordingConsentDialog
import mega.privacy.android.app.presentation.meeting.view.dialog.DenyEntryToCallDialog
import mega.privacy.android.app.presentation.meeting.view.dialog.UsersInWaitingRoomDialog
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.ScheduledMeetingDateUtil.getAppropriateStringForScheduledMeetingDate
import mega.privacy.android.domain.entity.chat.ChatScheduledMeeting
import mega.privacy.android.domain.entity.meeting.ParticipantsSection
import mega.privacy.android.feature.chat.meeting.recording.CallRecordingViewModel
import mega.privacy.android.feature.chat.meeting.recording.model.CallRecordingUIState
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.destination.LeftMeetingNavKey
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import nz.mega.sdk.MegaChatApiJava.MEGACHAT_INVALID_HANDLE
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class MeetingActivity : PasscodeActivity() {

    companion object {
        /** The name of actions denoting set
        JOIN/CREATE/JOIN AS GUEST/In-meeting screen as the initial screen */
        const val MEETING_ACTION_JOIN = "join_meeting"
        const val MEETING_ACTION_REJOIN = "rejoin_meeting"
        const val MEETING_ACTION_CREATE = "create_meeting"
        const val MEETING_ACTION_GUEST = "join_meeting_as_guest"
        const val MEETING_ACTION_IN = "in_meeting"
        const val MEETING_ACTION_MAKE_MODERATOR = "make_moderator"
        const val MEETING_ACTION_RINGING = "ringing_meeting"
        const val MEETING_ACTION_RINGING_VIDEO_ON = "ringing_meeting_video_on"
        const val MEETING_ACTION_RINGING_VIDEO_OFF = "ringing_meeting_video_off"
        const val MEETING_ACTION_START = "start_meeting"

        /** The names of the Extra data being passed to the initial fragment */
        const val MEETING_NAME = "meeting_name"
        const val MEETING_LINK = "meeting_link"
        const val MEETING_CHAT_ID = "chat_id"
        const val MEETING_PUBLIC_CHAT_HANDLE = "public_chat_handle"
        const val MEETING_AUDIO_ENABLE = "audio_enable"
        const val MEETING_VIDEO_ENABLE = "video_enable"
        const val MEETING_SPEAKER_ENABLE = "speaker_enable"
        const val MEETING_IS_GUEST = "is_guest"
        const val MEETING_GUEST_FIRST_NAME = "guest_first_name"
        const val MEETING_GUEST_LAST_NAME = "guest_last_name"
        const val CALL_ACTION = "call_action"
        const val MEETING_BOTTOM_PANEL_EXPANDED = "meeting_bottom_panel_expanded"
        const val MEETING_IS_RINGIN_ALL = "meeting_is_ringing_all"
        const val MEETING_FREE_PLAN_USERS_LIMIT = "meeting_free_plan_users_limit"
        const val MEETING_PARTICIPANTS_LIMIT = "meeting_participants_limit"

        /**
         * True if the system call integration opens this activity, so that the ringing and
         * answer screens can show on the lock screen.
         */
        const val MEETING_SHOW_ON_LOCK_SCREEN = "meeting_show_on_lock_screen"

        fun getIntentOngoingCall(context: Context, chatId: Long): Intent {
            return Intent(context, MeetingActivity::class.java).apply {
                putExtra(MEETING_CHAT_ID, chatId)
                action = MEETING_ACTION_IN
            }
        }
    }

    @Inject
    lateinit var notificationManager: NotificationManagerCompat

    @Inject
    lateinit var navigator: MegaNavigator

    /**
     * Rtc audio manager gateway
     */
    @Inject
    lateinit var rtcAudioManagerGateway: RTCAudioManagerGateway

    @Inject
    lateinit var navigationEventQueue: NavigationEventQueue

    @Inject
    lateinit var chatManagement: ChatManagement

    @Inject
    lateinit var callServiceStarter: CallServiceStarter

    lateinit var binding: ActivityMeetingBinding
    private lateinit var pipBuilderParams: PictureInPictureParams.Builder
    private val meetingViewModel: MeetingActivityViewModel by viewModels()
    private val waitingRoomManagementViewModel: WaitingRoomManagementViewModel by viewModels()
    private val callRecordingViewModel: CallRecordingViewModel by viewModels()

    private var meetingAction: String? = null

    private var isGuest = false

    private var navController: NavController? = null
    private var navGraph: NavGraph? = null

    private val destinationChangedListener: NavController.OnDestinationChangedListener by lazy {
        NavController.OnDestinationChangedListener { _, destination, _ ->
            updateAutoPiPModeParams(isAutoEnterEnabled = destination.id == R.id.inMeetingFragment)
            binding.bannerMute.elevation = when (destination.id) {
                R.id.makeModeratorFragment -> 0f
                else -> 1f
            }
        }
    }

    /**
     * Handle events when a Back Press is detected
     */
    private val onBackPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            getCurrentFragment()?.let { currentFragment ->
                when (currentFragment) {
                    is CreateMeetingFragment -> {
                        currentFragment.releaseVideoAndHideKeyboard()
                        removeRTCAudioManager()
                    }

                    is JoinMeetingFragment -> {
                        currentFragment.releaseVideoDeviceAndRemoveChatVideoListener()
                        removeRTCAudioManager()
                    }

                    is JoinMeetingAsGuestFragment -> {
                        currentFragment.releaseVideoAndHideKeyboard()
                        removeRTCAudioManager()
                    }

                    is InMeetingFragment -> {
                        // Prevent guest from quitting the call by pressing back
                        if (!isGuest) {
                            if (enterPipModeIfPossible()) return
                            currentFragment.removeUI()
                        }
                    }

                    is MakeModeratorFragment -> {
                        currentFragment.cancel()
                    }
                }

                if (currentFragment !is MakeModeratorFragment && (currentFragment !is InMeetingFragment || !isGuest)) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }
    }

    private fun initializePictureInPictureParams() {
        if (isSystemPipEnabledAndAvailable()) {
            pipBuilderParams = PictureInPictureParams.Builder()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pipBuilderParams.setSeamlessResizeEnabled(false)
            }
        }
    }

    private fun updateAutoPiPModeParams(isAutoEnterEnabled: Boolean) {
        if (meetingViewModel.state.value.isPictureInPictureFeatureFlagEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pipBuilderParams.setAutoEnterEnabled(isAutoEnterEnabled)
                setPictureInPictureParams(pipBuilderParams.build())
            }
        }
    }

    /**
     * This method is triggered when the Picture-in-Picture mode is changed.
     */
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        if (meetingViewModel.state.value.isPictureInPictureFeatureFlagEnabled) {
            meetingViewModel.updateIsInPipMode(isInPipMode = isInPictureInPictureMode)
        }
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    }

    /**
     * This method is triggered when Home button is pressed.
     * Handle the case when the user leaves the app
     */
    override fun onUserLeaveHint() {
        getCurrentFragment()?.let {
            if (it is InMeetingFragment) {
                enterPipModeIfPossible()
            }
        }
        super.onUserLeaveHint()
    }

    private fun enterPipModeIfPossible(): Boolean {
        if (isSystemPipEnabledAndAvailable() && meetingViewModel.state.value.isPictureInPictureFeatureFlagEnabled) {
            return try {
                val rationale =
                    if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
                        Rational(PIP_WIDTH_RATIO, PIP_HEIGHT_RATIO)
                    } else {
                        Rational(PIP_HEIGHT_RATIO, PIP_WIDTH_RATIO)
                    }
                pipBuilderParams.setAspectRatio(rationale)
                enterPictureInPictureMode(pipBuilderParams.build())
                true
            } catch (e: Exception) {
                Timber.w("Device lied to us about supporting PiP. $e")
                false
            }
        }
        return false
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        intent = newIntent

        initIntent()
        if (isFinishing) return
        initActionBar()
        initNavigation()
    }

    override fun attachBaseContext(newBase: Context?) {
        delegate.localNightMode = AppCompatDelegate.MODE_NIGHT_YES
        super.attachBaseContext(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initializePictureInPictureParams()

        // Setup the Back Press dispatcher to receive Back Press events
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)

        initIntent()
        if (isFinishing) return

        binding = ActivityMeetingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initActionBar()
        initNavigation()
        binding.waitingRoomDialogComposeView.apply {
            isVisible = true
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                OriginalTheme(isDark = true) {
                    UsersInWaitingRoomDialog()
                    DenyEntryToCallDialog()
                }
            }
        }

        binding.waitingRoomListComposeView.apply {
            isVisible = true
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                OriginalTheme(isDark = true) {
                    ParticipantsFullListView(
                        onScrollChange = { scrolled ->
                            binding.toolbar.elevation = if (scrolled) 4f else 0f
                        }
                    )
                }
            }
        }

        binding.callRecordingConsentDialogComposeView.apply {
            isVisible = true
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                OriginalTheme(isDark = true) {
                    CallRecordingConsentDialog(openWebView = ::launchUrl)
                }
            }
        }

        collectFlows()

        collectFlow(meetingViewModel.finishMeetingActivity) { shouldFinish ->
            if (shouldFinish) {
                if (meetingViewModel.amIAGuest()) {
                    meetingViewModel.logout()
                } else {
                    finish()
                }
            }
        }

        collectFlow(meetingViewModel.switchCall) { chatId ->
            if (chatId != MEGACHAT_INVALID_HANDLE && meetingViewModel.state.value.chatId != chatId) {
                Timber.d("Switch call")
                passcodeFacade.enablePassCode()
                callServiceStarter(chatId)
                startActivity(getIntentOngoingCall(this@MeetingActivity, chatId))
            }
        }

        collectFlow(meetingViewModel.state.map { it.editProfileEvent }
            .distinctUntilChanged()) {
            if (it) {
                meetingViewModel.onEditProfileClicked(shouldTriggered = false)
                editProfile()
            }
        }

        collectFlow(meetingViewModel.state.map { it.emailContactToShowInfo }
            .distinctUntilChanged()) {
            it?.let { email ->
                meetingViewModel.onContactInfoClicked(email = null)
                openContactInfo(email)
            }
        }
    }

    private fun collectFlows() {
        collectFlow(meetingViewModel.state) { state: MeetingState ->

            if (state.shouldLaunchLeftMeetingActivity) {
                lifecycleScope.launch {
                    navigationEventQueue.emit(
                        LeftMeetingNavKey(
                            callEndedDueToFreePlanLimits = state.callEndedDueToFreePlanLimits,
                            callEndedDueToTooManyParticipants = state.callEndedDueToTooManyParticipants,
                        )
                    )
                    finish()
                }
            }

            if (state.callEndedDueToFreePlanLimits) {
                finish()
            }

            if (state.chatId != -1L) {
                waitingRoomManagementViewModel.setChatIdCallOpened(state.chatId)
            }
            waitingRoomManagementViewModel.setWaitingRoomSectionOpened(state.isWaitingRoomOpened())

            if (state.shouldShareMeetingLink && state.meetingLink.isNotEmpty()) {
                meetingViewModel.onConsumeShouldShareMeetingLinkEvent()
                shareLink(
                    state.meetingLink,
                    state.title,
                    state.chatScheduledMeeting,
                    state.myFullName
                )
            }

            if (state.chatIdToOpen != -1L) {
                navigator.openChat(
                    context = this,
                    chatId = state.chatIdToOpen,
                    action = Constants.ACTION_CHAT_SHOW_MESSAGES
                )
                meetingViewModel.onConsumeNavigateToChatEvent()
            }

            if (state.isNecessaryToUpdateCall) {
                meetingViewModel.getChatCall(false)
            }
        }

        collectFlow(callRecordingViewModel.state) { state: CallRecordingUIState ->
            binding.recIndicator.visibility =
                if (state.isSessionOnRecording) View.VISIBLE else View.GONE
        }

        collectFlow(waitingRoomManagementViewModel.state) { state: WaitingRoomManagementState ->
            state.snackbarString?.let {
                showSnackbar(it)
                waitingRoomManagementViewModel.onConsumeSnackBarMessageEvent()
            }
        }
    }

    override fun onDestroy() {
        Timber.d("onDestroy")
        navController?.removeOnDestinationChangedListener(destinationChangedListener)
        super.onDestroy()
    }

    private fun initIntent() {
        intent?.let {
            Timber.d("Intent action: $it")

            isGuest = it.getBooleanExtra(MEETING_IS_GUEST, false)
            meetingAction = it.action
            updateShowOnLockScreen(
                action = meetingAction,
                isSystemCallIntegration = it.getBooleanExtra(MEETING_SHOW_ON_LOCK_SCREEN, false),
            )
            val chatId = it.getLongExtra(MEETING_CHAT_ID, MEGACHAT_INVALID_HANDLE)

            if (meetingAction != MEETING_ACTION_RINGING &&
                ((!isGuest && shouldRefreshSessionDueToSDK()) || shouldRefreshSessionDueToKarere())
            ) {
                if (chatId != MEGACHAT_INVALID_HANDLE) {
                    chatManagement.removeNotificationShown(chatId)
                }
                finish()
                return
            }

            meetingViewModel.updateChatRoomId(chatId)

            if (it.action == CallNotificationIntentService.ANSWER) {
                it.extras?.let { extra ->
                    val chatIdIncomingCall = extra.getLong(
                        Constants.CHAT_ID_OF_INCOMING_CALL,
                        MEGACHAT_INVALID_HANDLE
                    )

                    val answerIntent = Intent(this, CallNotificationIntentService::class.java)
                    answerIntent.putExtra(
                        Constants.CHAT_ID_OF_CURRENT_CALL,
                        MEGACHAT_INVALID_HANDLE
                    )
                    answerIntent.putExtra(Constants.CHAT_ID_OF_INCOMING_CALL, chatIdIncomingCall)
                    answerIntent.action = it.action
                    startService(answerIntent)
                    finish()
                    return
                }
            }

            if (it.action == CallNotificationIntentService.START_SCHED_MEET) {
                it.extras?.let { extra ->
                    val chatIdIncomingCall = extra.getLong(
                        Constants.CHAT_ID_OF_INCOMING_CALL,
                        MEGACHAT_INVALID_HANDLE
                    )

                    val schedIdIncomingCall = extra.getLong(
                        Constants.SCHEDULED_MEETING_ID,
                        MEGACHAT_INVALID_HANDLE
                    )

                    val intent = Intent(this, CallNotificationIntentService::class.java).apply {
                        action = it.action
                        putExtra(Constants.CHAT_ID_OF_CURRENT_CALL, MEGACHAT_INVALID_HANDLE)
                        putExtra(Constants.CHAT_ID_OF_INCOMING_CALL, chatIdIncomingCall)
                        putExtra(Constants.SCHEDULED_MEETING_ID, schedIdIncomingCall)
                    }
                    startService(intent)
                    finish()
                    return
                }
            }

            if (it.getBooleanExtra(MEETING_IS_RINGIN_ALL, false)) {
                meetingViewModel.meetingStartedRingingAll()
            }

            // Cancel current notification if needed
            notificationManager.cancel(chatId.toInt())

            meetingViewModel.setAction(meetingAction, it.toInCallInputs())
        }
    }

    /**
     * Shows this activity on the lock screen for an incoming call from the system call
     * integration, because the full-screen intent of its incoming call notification opens the
     * ringing screen and the answer action of the notification opens this activity on a locked
     * device. Only the system call integration sets [MEETING_SHOW_ON_LOCK_SCREEN], so that the
     * call screens do not show on the lock screen when the integration is disabled. The in-call
     * screen keeps the current state, so that a call answered on the lock screen stays visible
     * there. Other screens do not show on the lock screen, because they can show private content.
     */
    private fun updateShowOnLockScreen(action: String?, isSystemCallIntegration: Boolean) {
        val showOnLockScreen = when (action) {
            MEETING_ACTION_RINGING, CallNotificationIntentService.ANSWER -> isSystemCallIntegration
            MEETING_ACTION_IN -> return
            else -> false
        }
        setShowWhenLocked(showOnLockScreen)
        setTurnScreenOn(showOnLockScreen)
    }

    // Read from the intent rather than the SavedStateHandle: this activity is singleTask, so
    // onNewIntent brings inputs the view model's SavedStateHandle never sees.
    private fun Intent.toInCallInputs() = InCallInputs(
        isMicEnabled = booleanExtraOrNull(MEETING_AUDIO_ENABLE),
        isCameraEnabled = booleanExtraOrNull(MEETING_VIDEO_ENABLE),
        isSpeakerEnabled = booleanExtraOrNull(MEETING_SPEAKER_ENABLE),
        meetingName = getStringExtra(MEETING_NAME),
        meetingLink = getStringExtra(MEETING_LINK),
        guestFirstName = getStringExtra(MEETING_GUEST_FIRST_NAME),
        guestLastName = getStringExtra(MEETING_GUEST_LAST_NAME),
    )

    private fun Intent.booleanExtraOrNull(key: String): Boolean? =
        if (hasExtra(key)) getBooleanExtra(key, false) else null

    /**
     * Initialize Action Bar and set icon according to param
     */
    private fun initActionBar() {
        setSupportActionBar(binding.toolbar)
        val actionBar = supportActionBar ?: return
        actionBar.setHomeButtonEnabled(true)
        actionBar.setDisplayHomeAsUpEnabled(true)
        actionBar.title = ""

        when (meetingAction) {
            MEETING_ACTION_CREATE, MEETING_ACTION_JOIN, MEETING_ACTION_GUEST -> {
                actionBar.setHomeAsUpIndicator(R.drawable.ic_close_white)
            }

            MEETING_ACTION_IN -> actionBar.setHomeAsUpIndicator(R.drawable.ic_arrow_back_white)
        }
    }

    /**
     * Initialize Navigation and set startDestination(initial screen)
     * according to the meeting action
     */
    private fun initNavigation() {
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController
        navGraph?.clear()
        navGraph = navHostFragment.navController.navInflater.inflate(R.navigation.meeting)

        // The args to be passed to startDestination
        val bundle = Bundle()
        meetingViewModel.state.value.chatId.let { chatId ->
            if (chatId != -1L) {
                bundle.putLong(
                    MEETING_CHAT_ID,
                    meetingViewModel.state.value.chatId
                )
            }
        }

        bundle.putLong(
            MEETING_PUBLIC_CHAT_HANDLE,
            intent.getLongExtra(MEETING_PUBLIC_CHAT_HANDLE, MEGACHAT_INVALID_HANDLE)
        )

        val shouldExpandPanel = intent.getBooleanExtra(MEETING_BOTTOM_PANEL_EXPANDED, false)
        if (shouldExpandPanel) {
            waitingRoomManagementViewModel.setDialogClosed()
            meetingViewModel.updateParticipantsSection(ParticipantsSection.WaitingRoomSection)
        }

        bundle.putBoolean(
            MEETING_BOTTOM_PANEL_EXPANDED, shouldExpandPanel
        )

        // Pass the meeting data to Join Meeting screen
        if (meetingAction == MEETING_ACTION_GUEST || meetingAction == MEETING_ACTION_JOIN) {
            bundle.putString(MEETING_LINK, intent.dataString)
            bundle.putString(MEETING_NAME, intent.getStringExtra(MEETING_NAME))
            bundle.putString(
                MEETING_GUEST_FIRST_NAME,
                intent.getStringExtra(MEETING_GUEST_FIRST_NAME)
            )
            bundle.putString(
                MEETING_GUEST_LAST_NAME,
                intent.getStringExtra(MEETING_GUEST_LAST_NAME)
            )
        }

        if (meetingAction == MEETING_ACTION_IN) {
            bundle.putBoolean(
                MEETING_AUDIO_ENABLE, intent.getBooleanExtra(
                    MEETING_AUDIO_ENABLE,
                    false
                )
            )
            bundle.putBoolean(
                MEETING_VIDEO_ENABLE, intent.getBooleanExtra(
                    MEETING_VIDEO_ENABLE,
                    false
                )
            )
            bundle.putBoolean(
                MEETING_SPEAKER_ENABLE, intent.getBooleanExtra(
                    MEETING_SPEAKER_ENABLE,
                    false
                )
            )
            bundle.putBoolean(
                MEETING_IS_GUEST,
                isGuest
            )
        }

        // A create launch that brings the call settings comes from the Compose create meeting
        // screen, which already ran the onboarding. The in-call screen creates the meeting.
        val startsCreatedMeeting =
            meetingAction == MEETING_ACTION_CREATE && intent.hasExtra(MEETING_AUDIO_ENABLE)
        if (startsCreatedMeeting) {
            bundle.putAll(InMeetingFragmentArgs(action = MEETING_ACTION_CREATE).toBundle())
        }

        // A guest launch that brings the call settings comes from the Compose join as guest
        // screen, which already ran the onboarding and checked the link. The in-call screen
        // creates the guest account and joins the call.
        val joinsAsGuest =
            meetingAction == MEETING_ACTION_GUEST && intent.hasExtra(MEETING_AUDIO_ENABLE)
        if (joinsAsGuest) {
            bundle.putAll(
                InMeetingFragmentArgs(
                    action = MEETING_ACTION_GUEST,
                    chatId = meetingViewModel.state.value.chatId,
                    publicChatHandle = MEGACHAT_INVALID_HANDLE,
                ).toBundle()
            )
        }

        // A join launch that brings the call settings comes from the Compose join meeting screen,
        // which already ran the onboarding and joined the chat. The in-call screen answers the call.
        val startsJoinedMeeting =
            (meetingAction == MEETING_ACTION_JOIN || meetingAction == MEETING_ACTION_REJOIN)
                    && intent.hasExtra(MEETING_AUDIO_ENABLE)
        if (startsJoinedMeeting) {
            bundle.putAll(
                InMeetingFragmentArgs(
                    action = MEETING_ACTION_START,
                    chatId = meetingViewModel.state.value.chatId,
                ).toBundle()
            )
        }

        navGraph?.apply {
            val startDestination = when (meetingAction) {
                MEETING_ACTION_CREATE -> if (startsCreatedMeeting) {
                    R.id.inMeetingFragment
                } else {
                    R.id.createMeetingFragment
                }

                MEETING_ACTION_JOIN, MEETING_ACTION_REJOIN -> if (startsJoinedMeeting) {
                    R.id.inMeetingFragment
                } else {
                    R.id.joinMeetingFragment
                }

                MEETING_ACTION_GUEST -> if (joinsAsGuest) {
                    R.id.inMeetingFragment
                } else {
                    R.id.joinMeetingAsGuestFragment
                }

                MEETING_ACTION_START, MEETING_ACTION_IN -> R.id.inMeetingFragment
                MEETING_ACTION_RINGING -> R.id.ringingMeetingFragment
                MEETING_ACTION_MAKE_MODERATOR -> R.id.makeModeratorFragment
                else -> R.id.createMeetingFragment
            }

            setStartDestination(startDestination)
            navController?.setGraph(this, bundle)
        }

        navController?.addOnDestinationChangedListener(destinationChangedListener)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                onBackPressedDispatcher.onBackPressed()
            }
        }
        return super.onOptionsItemSelected(item)
    }

    /**
     * Get current fragment from navHostFragment
     */
    fun getCurrentFragment(): MeetingBaseFragment? {
        supportFragmentManager.findFragmentById(R.id.nav_host_fragment)?.apply {
            childFragmentManager.fragments.apply {
                get(0)?.let { fragment ->
                    if (fragment is MeetingBaseFragment) {
                        return fragment
                    }
                }
            }
        }

        return null
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        meetingViewModel.inviteToChat(this, requestCode, resultCode, intent)
        super.onActivityResult(requestCode, resultCode, intent)
    }

    fun showSnackbar(content: String) {
        showSnackbar(binding.navHostFragment, content)
    }

    override fun onStop() {
        super.onStop()
        getCurrentFragment()?.let { currentFragment ->
            if (currentFragment is InMeetingFragment) {
                meetingViewModel.sendEnterCallEvent(false)
            }
        }
    }


    override fun onResume() {
        super.onResume()
        passcodeFacade.disablePasscode()

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or 0x00000010

        getCurrentFragment()?.let { currentFragment ->
            if (currentFragment is InMeetingFragment) {
                meetingViewModel.sendEnterCallEvent(true)
            }
        }
    }

    /**
     * Method for sharing the link
     *
     * @param meetingLink               meeting link
     * @param meetingTitle              meeting title
     * @param chatScheduledMeeting      [ChatScheduledMeeting]
     * @param participantFullName       participant full name
     */
    fun shareLink(
        meetingLink: String,
        meetingTitle: String,
        chatScheduledMeeting: ChatScheduledMeeting?,
        participantFullName: String,
    ) {
        val subject = getString(R.string.meetings_sharing_meeting_link_meeting_invite_subject)
        val title = getString(R.string.meetings_sharing_meeting_link_title, participantFullName)
        val meetingName =
            getString(R.string.meetings_sharing_meeting_link_meeting_name, meetingTitle)
        val meetingLink =
            getString(R.string.meetings_sharing_meeting_link_meeting_link, meetingLink)

        val body = StringBuilder()
        body.append("\n")
            .append(title)
            .append("\n\n")
            .append(meetingName)

        chatScheduledMeeting?.let {
            val meetingDateAndTime = getString(
                R.string.meetings_sharing_meeting_link_meeting_date_and_time,
                getAppropriateStringForScheduledMeetingDate(
                    this@MeetingActivity,
                    meetingViewModel.is24HourFormat,
                    chatScheduledMeeting
                )
            )
            body.append(meetingDateAndTime)
        }

        body.append("\n")
            .append(meetingLink)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = Constants.TYPE_TEXT_PLAIN
            putExtra(Intent.EXTRA_SUBJECT, "\n${subject}")
            putExtra(Intent.EXTRA_TEXT, body.toString())
        }

        startActivity(Intent.createChooser(intent, " "))
    }

    /**
     * Method to remove the RTC Audio Manager when the call has not been finally established
     */
    private fun removeRTCAudioManager() {
        meetingViewModel.onMeetingOnboardingClosed()
        if (!meetingViewModel.isChatCreatedAndIParticipating()) {
            rtcAudioManagerGateway.removeRTCAudioManager()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return when (event.keyCode) {
            // The ring volume setting does not change at the maximum or minimum volume, so the
            // settings observer of the alert cannot see these key presses.
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                rtcAudioManagerGateway.silenceIncomingCallAlert()
                false
            }

            else -> super.dispatchKeyEvent(event)
        }
    }

    /**
     * Open edit profile page
     */
    private fun editProfile() {
        startActivity(Intent(this, MyAccountActivity::class.java))
    }

    /**
     * Open Contact info
     *
     * @param email        User email
     */
    private fun openContactInfo(email: String?) {
        email?.let { navigator.openContactInfoActivity(this, it) }
    }

    /**
     * Consume insets with toolbar
     */
    fun consumeInsetsWithToolbar() {
        consumeInsetsWithToolbar(customToolbar = binding.toolbar)
    }

    private fun isSystemPipEnabledAndAvailable(): Boolean {
        return packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
}

private const val PIP_WIDTH_RATIO = 9
private const val PIP_HEIGHT_RATIO = 16
