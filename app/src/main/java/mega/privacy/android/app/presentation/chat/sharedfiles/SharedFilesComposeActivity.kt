package mega.privacy.android.app.presentation.chat.sharedfiles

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
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.dialog.AppDialogDestinations
import mega.privacy.android.navigation.destination.NodeAttachmentHistoryNavKey
import nz.mega.sdk.MegaChatApiJava
import javax.inject.Inject

/**
 * A thin Compose host that lets a legacy Activity (e.g. a chat info screen) open the Compose chat
 * shared files screen in an activity of its own, so Back returns to the caller. The single
 * activity is not used, because its intent clears the legacy activities above it and Back would
 * then return to a main tab instead of the info screen. It renders the
 * [NodeAttachmentHistoryNavKey] destination via [LegacyActivityScaffold].
 *
 * Launch it only when
 * [mega.privacy.android.domain.featuretoggle.ApiFeatures.ChatSharedFilesCompose] is enabled; the
 * caller keeps launching the legacy shared files activity when the flag is off.
 */
@AndroidEntryPoint
class SharedFilesComposeActivity : AppCompatActivity() {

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

        val chatId = intent.getLongExtra(EXTRA_CHAT_ID, MegaChatApiJava.MEGACHAT_INVALID_HANDLE)
        if (chatId == MegaChatApiJava.MEGACHAT_INVALID_HANDLE) {
            finish()
            return
        }
        val initialKey = NodeAttachmentHistoryNavKey(chatId = chatId)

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
        private const val EXTRA_CHAT_ID = "chatId"

        /**
         * Builds an [Intent] to open the Compose shared files screen of the chat [chatId].
         */
        fun getIntent(context: Context, chatId: Long): Intent =
            Intent(context, SharedFilesComposeActivity::class.java)
                .putExtra(EXTRA_CHAT_ID, chatId)
    }
}
