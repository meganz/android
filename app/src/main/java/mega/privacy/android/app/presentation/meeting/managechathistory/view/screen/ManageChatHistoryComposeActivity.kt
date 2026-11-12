package mega.privacy.android.app.presentation.meeting.managechathistory.view.screen

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import mega.privacy.android.app.appstate.content.navigation.LegacyActivityScaffold
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.presentation.container.MegaAppContainer
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.dialog.AppDialogDestinations
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.ManageChatHistoryNavKey
import nz.mega.sdk.MegaChatApiJava
import javax.inject.Inject

/**
 * A thin Compose host that lets a legacy activity (for example, the chat info screen) open the
 * Compose manage chat history screen in a separate activity, so that Back returns to the caller.
 * The single activity is not used because the intent that opens it clears the legacy activities
 * above the single activity in the task, and Back then returns to a main tab instead of the chat
 * info screen. [ManageChatHistoryComposeActivity] renders the [ManageChatHistoryNavKey]
 * destination with [LegacyActivityScaffold].
 *
 * Launch it only when
 * [mega.privacy.android.domain.featuretoggle.ApiFeatures.CustomisableBottomNavigation] is enabled;
 * the caller keeps launching the legacy [ManageChatHistoryActivity] when the flag is off.
 */
@AndroidEntryPoint
class ManageChatHistoryComposeActivity : AppCompatActivity() {

    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    @Inject
    lateinit var featureDestinations: Set<@JvmSuppressWildcards FeatureDestination>

    @Inject
    lateinit var navigationResultManager: NavigationResultManager

    @Inject
    lateinit var appDialogDestinations: Set<@JvmSuppressWildcards AppDialogDestinations>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val chatId = intent.getLongExtra(
            ChatNavKey.LEGACY_CHAT_ID,
            MegaChatApiJava.MEGACHAT_INVALID_HANDLE,
        )
        val email = intent.getStringExtra(Constants.EMAIL)
        if (chatId == MegaChatApiJava.MEGACHAT_INVALID_HANDLE && email.isNullOrBlank()) {
            finish()
            return
        }
        val initialKey = ManageChatHistoryNavKey(chatId = chatId, email = email)

        enableEdgeToEdge()
        setContent {
            val themeMode by monitorThemeModeUseCase()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val startKey = remember { initialKey }
            LegacyActivityScaffold(
                container = { content ->
                    MegaAppContainer(
                        themeMode = themeMode,
                        finishOnSessionRefresh = false,
                        content = content,
                    )
                },
                initialKey = startKey,
                navigationResultManager = navigationResultManager,
                featureDestinations = featureDestinations,
                appDialogDestinations = appDialogDestinations,
                onEmptyBackStack = { if (!isFinishing) finish() },
            ) { _, _ -> }
        }
    }

    companion object {
        /**
         * Builds an [Intent] to open the Compose manage chat history screen of the chat [chatId],
         * or of the 1:1 chat with the contact [email].
         */
        fun getIntent(context: Context, chatId: Long, email: String?): Intent =
            Intent(context, ManageChatHistoryComposeActivity::class.java)
                .putExtra(ChatNavKey.LEGACY_CHAT_ID, chatId)
                .apply { email?.let { putExtra(Constants.EMAIL, it) } }
    }
}
