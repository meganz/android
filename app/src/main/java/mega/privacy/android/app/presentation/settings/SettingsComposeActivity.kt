package mega.privacy.android.app.presentation.settings

import android.content.Context
import android.content.Intent
import android.os.Build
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
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.SettingsNavKey
import javax.inject.Inject

/**
 * Temporary host of the Compose settings screens for callers that are outside
 * [mega.privacy.android.app.appstate.MegaActivity], for example a legacy activity.
 *
 * Opening the settings in [mega.privacy.android.app.appstate.MegaActivity] from such a caller uses
 * `FLAG_ACTIVITY_CLEAR_TOP`, which finishes every activity above it, the caller included. This
 * activity opens on top of the caller instead, so back from the settings landing screen returns
 * to the caller.
 *
 * Callers that are inside [mega.privacy.android.app.appstate.MegaActivity] must navigate to the
 * settings keys there and must not start this activity.
 */
@AndroidEntryPoint
class SettingsComposeActivity : AppCompatActivity() {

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

        val initialKeys = getNavKeys(intent)

        enableEdgeToEdge()
        setContent {
            val themeMode by monitorThemeModeUseCase()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val startKeys = remember { initialKeys }
            LegacyActivityScaffold(
                container = { content ->
                    MegaAppContainer(
                        themeMode = themeMode,
                        finishOnSessionRefresh = false,
                        content = content,
                    )
                },
                initialKeys = startKeys,
                navigationResultManager = navigationResultManager,
                featureDestinations = featureDestinations,
                appDialogDestinations = appDialogDestinations,
                onEmptyBackStack = { if (!isFinishing) finish() },
            ) { _, _ -> }
        }
    }

    companion object {
        /**
         * Builds an [Intent] that opens the Compose settings with [navKeys] as the back stack.
         *
         * @param navKeys keys of the back stack, from the bottom to the top. The landing screen
         * opens when the list is empty.
         */
        fun getIntent(context: Context, navKeys: List<SettingsNavKey>): Intent =
            Intent(context, SettingsComposeActivity::class.java).apply {
                putParcelableArrayListExtra(EXTRA_NAV_KEYS, ArrayList(navKeys))
            }

        /**
         * Reads the back stack keys that [getIntent] put in [intent].
         *
         * @return the keys, or only the landing screen key when [intent] has no keys
         */
        internal fun getNavKeys(intent: Intent): List<SettingsNavKey> {
            val navKeys = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(EXTRA_NAV_KEYS, SettingsNavKey::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(EXTRA_NAV_KEYS)
            }
            return navKeys?.takeIf { it.isNotEmpty() } ?: listOf(SettingsHomeNavKey)
        }

        private const val EXTRA_NAV_KEYS = "navKeys"
    }
}
