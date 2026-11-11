package mega.privacy.android.app.presentation.sessiontransfer

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import mega.privacy.android.app.BaseActivity
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.browser.launchInBrowser
import mega.privacy.android.core.sharedcomponents.extension.isDarkMode
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.shared.original.core.ui.controls.appbar.AppBarType
import mega.privacy.android.shared.original.core.ui.controls.appbar.MegaAppBar
import mega.privacy.android.shared.original.core.ui.controls.layouts.MegaScaffold
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import javax.inject.Inject

/**
 * QA screen that creates a session transfer link for any web host, so that QA can sign in to a
 * web test environment with the session of the app
 */
@OptIn(ExperimentalComposeUiApi::class)
@AndroidEntryPoint
class SessionTransferTestActivity : BaseActivity() {

    private val viewModel by viewModels<SessionTransferTestViewModel>()

    /**
     * Monitor theme mode use case
     */
    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            ComposeView(this).apply {
                setContent {
                    val mode by monitorThemeModeUseCase()
                        .collectAsStateWithLifecycle(initialValue = ThemeMode.System)
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    OriginalTheme(isDark = mode.isDarkMode()) {
                        MegaScaffold(
                            modifier = Modifier.semantics { testTagsAsResourceId = true },
                            topBar = {
                                MegaAppBar(
                                    appBarType = AppBarType.BACK_NAVIGATION,
                                    title = stringResource(R.string.settings_qa_session_transfer_title),
                                    onNavigationPressed = ::finish,
                                )
                            },
                        ) { paddingValues ->
                            SessionTransferTestBody(
                                state = state,
                                onCreateLink = viewModel::createLink,
                                onCopyLink = ::copyLink,
                                onOpenLink = ::openLink,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(paddingValues),
                            )
                        }
                    }
                }
            }
        )
    }

    private fun copyLink(link: String) {
        val clip = ClipData.newPlainText(CLIP_LABEL, link).apply {
            // The link contains the session, so the system clipboard preview must hide it.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        // Android 13 and higher show their own confirmation when an app copies to the clipboard.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, R.string.settings_qa_session_transfer_copied, Toast.LENGTH_SHORT)
                .show()
        }
    }

    private fun openLink(link: String) {
        if (!launchInBrowser(this, link, isEphemeral = true)) {
            Toast.makeText(this, R.string.settings_qa_session_transfer_no_browser, Toast.LENGTH_SHORT)
                .show()
        }
    }

    private companion object {
        const val CLIP_LABEL = "Session transfer link"
    }
}
