package mega.privacy.android.app.presentation.versions

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.app.activities.PasscodeActivity
import mega.privacy.android.app.presentation.versions.VersionsFileResultKeys.KEY_DELETE_NODE_HANDLE
import mega.privacy.android.app.presentation.versions.VersionsFileResultKeys.KEY_DELETE_VERSION_HISTORY
import mega.privacy.android.app.presentation.versions.opener.VersionFileOpener
import mega.privacy.android.app.presentation.versions.view.VersionsFileScreen
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.sharedcomponents.extension.isDarkMode
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import javax.inject.Inject

/**
 * Compose implementation of the file versions screen. It takes the same [Constants.HANDLE] extra
 * and returns the same result as the legacy versions screen, so that the callers can open one of
 * the two screens with the same result handling.
 */
@AndroidEntryPoint
class VersionsFileComposeActivity : PasscodeActivity() {

    /**
     * Monitors the application [ThemeMode]
     */
    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    /**
     * Opens a version in its viewer
     */
    @Inject
    lateinit var versionFileOpener: VersionFileOpener

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (shouldRefreshSessionDueToSDK(true) || shouldRefreshSessionDueToKarere()) return

        setContent {
            val themeMode by monitorThemeModeUseCase()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val snackbarHostState = remember { SnackbarHostState() }

            AndroidTheme(isDark = themeMode.isDarkMode()) {
                CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                    VersionsFileScreen(
                        viewModel = hiltViewModel<VersionsFileComposeViewModel>(),
                        versionFileOpener = versionFileOpener,
                        onBackPressed = onBackPressedDispatcher::onBackPressed,
                        onFinish = ::finish,
                        onDeleteHistoryResult = ::finishWithDeleteHistoryResult,
                    )
                }
            }
        }
    }

    private fun finishWithDeleteHistoryResult(nodeId: NodeId) {
        setResult(
            RESULT_OK,
            Intent()
                .putExtra(KEY_DELETE_VERSION_HISTORY, true)
                .putExtra(KEY_DELETE_NODE_HANDLE, nodeId.longValue),
        )
        finish()
    }

    companion object {
        /**
         * Creates the [Intent] that opens the versions of the file with [nodeHandle]
         */
        fun getIntent(context: Context, nodeHandle: Long): Intent =
            Intent(context, VersionsFileComposeActivity::class.java)
                .putExtra(Constants.HANDLE, nodeHandle)
    }
}
