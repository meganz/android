package mega.privacy.android.app.presentation.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentResultListener
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import dagger.hilt.android.AndroidEntryPoint
import mega.privacy.android.app.BaseActivity
import mega.privacy.android.app.R
import mega.privacy.android.app.extensions.enableEdgeToEdgeAndConsumeInsets
import mega.privacy.android.core.passcode.PasscodeCheck
import mega.privacy.android.app.presentation.settings.SettingsFragment.Companion.INITIAL_PREFERENCE
import mega.privacy.android.app.presentation.settings.SettingsFragment.Companion.NAVIGATE_TO_INITIAL_PREFERENCE
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.navigation.settings.arguments.TargetPreference
import javax.inject.Inject

private const val TITLE_TAG = "settingsActivityTitle"

@AndroidEntryPoint
class SettingsActivity : BaseActivity(),
    PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    @Inject
    lateinit var passCodeFacade: PasscodeCheck

    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    @SuppressLint("CommitTransaction")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdgeAndConsumeInsets()
        super.onCreate(savedInstanceState)
        appContainerWrapper.setPasscodeCheck(passCodeFacade)
        val isOfflineMode = intent.getBooleanExtra(EXTRA_OFFLINE_MODE, false)
        if (!isOfflineMode && shouldRefreshSessionDueToSDK(true)) return
        setContentView(R.layout.settings_activity)
        setSupportActionBar(findViewById(R.id.settings_toolbar))
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settings, SettingsFragment().apply {
                    arguments = intent.extras
                }).commit()
        } else {
            title = savedInstanceState.getCharSequence(TITLE_TAG)
        }
        supportFragmentManager.addOnBackStackChangedListener {
            if (supportFragmentManager.backStackEntryCount == 0) {
                setTitle(R.string.action_settings)
            }
        }
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars =
            shouldDisplayLightModeStatusBars()
    }

    private fun shouldDisplayLightModeStatusBars() =
        when (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) {
            Configuration.UI_MODE_NIGHT_YES -> false
            else -> true
        }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Save current activity title so we can set it again after a configuration change
        outState.putCharSequence(TITLE_TAG, title)
    }

    override fun onSupportNavigateUp(): Boolean {
        if (supportFragmentManager.popBackStackImmediate()) {
            return true
        }
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onPreferenceStartFragment(
        caller: PreferenceFragmentCompat,
        pref: Preference
    ): Boolean =
        // Instantiate the new Fragment
        pref.fragment?.let {
            val args = pref.extras
            val fragment = supportFragmentManager.fragmentFactory.instantiate(
                classLoader,
                it
            ).apply {
                arguments = args
            }
            // Replace the existing Fragment with the new Fragment
            supportFragmentManager.beginTransaction()
                .replace(R.id.settings, fragment, pref.key)
                .addToBackStack(null)
                .commit()

            if (caller is FragmentResultListener) {
                supportFragmentManager.setFragmentResultListener(pref.key, this, caller)
//            In the calling fragment, implement FragmentResultListener to handle results for a specific preference key
//            In the Called Fragment, setFragmentResult using the tag to pass back any results, use the fragment name for the bundle key
            }
            title = pref.title
            true
        } ?: false

    companion object {
        /**
         * Extra carrying whether the app is offline with Offline Mode Phase 1 enabled, which
         * keeps the screen from refreshing a session it cannot refresh.
         */
        const val EXTRA_OFFLINE_MODE = "extra_offline_mode"

        fun getIntent(
            context: Context,
            targetPreference: TargetPreference?,
            isOfflineMode: Boolean = false,
        ): Intent {
            return Intent(context, SettingsActivity::class.java).apply {
                putExtra(INITIAL_PREFERENCE, targetPreference?.preferenceId)
                putExtra(NAVIGATE_TO_INITIAL_PREFERENCE, targetPreference?.requiresNavigation)
                putExtra(EXTRA_OFFLINE_MODE, isOfflineMode)
            }
        }
    }

}