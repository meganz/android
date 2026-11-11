package mega.privacy.android.app.presentation.myaccount

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.arch.extensions.collectFlow
import mega.privacy.android.app.databinding.FragmentMyAccountBinding
import mega.privacy.android.app.modalbottomsheet.ModalBottomSheetUtil.isBottomSheetDialogShown
import mega.privacy.android.app.modalbottomsheet.PhoneNumberBottomSheetDialogFragment
import mega.privacy.android.app.myAccount.MyAccountViewModel
import mega.privacy.android.app.myAccount.editProfile.EditProfileComposeActivity
import mega.privacy.android.app.presentation.myaccount.view.MyAccountHomeView
import mega.privacy.android.app.utils.CallUtil
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.sharedcomponents.extension.isDarkMode
import mega.privacy.android.domain.entity.MyAccountUpdate
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.payment.UpgradeAccountSource
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.mobile.analytics.event.UpgradeMyAccountEvent
import javax.inject.Inject

/**
 * My Account Fragment
 */
@AndroidEntryPoint
class MyAccountFragment : Fragment(), MyAccountHomeViewActions {
    companion object {
        private const val CHANGE_API_SERVER_SHOWN = "CHANGE_API_SERVER_SHOWN"
    }

    private var _binding: FragmentMyAccountBinding? = null
    private val binding get() = _binding!!

    @Deprecated("Should be removed later after refactor")
    private val activityViewModel: MyAccountViewModel by activityViewModels()
    private val viewModel: MyAccountHomeViewModel by viewModels()
    private var phoneNumberBottomSheet: PhoneNumberBottomSheetDialogFragment? = null

    /**
     * Get system's default theme mode
     */
    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    @Inject
    lateinit var megaNavigator: MegaNavigator

    @Inject
    lateinit var getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase

    /**
     * onCreateView
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentMyAccountBinding.inflate(layoutInflater)
        val view = binding.root

        binding.composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val themeMode by monitorThemeModeUseCase()
                    .collectAsStateWithLifecycle(initialValue = ThemeMode.System)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val storageState by activityViewModel.state.map { it.storageState }
                    .collectAsStateWithLifecycle(StorageState.Unknown)

                OriginalTheme(isDark = themeMode.isDarkMode()) {
                    MyAccountHomeView(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { testTagsAsResourceId = true },
                        storageState = storageState,
                        uiState = uiState,
                        uiActions = this@MyAccountFragment,
                        navController = findNavController()
                    )
                }
            }
        }

        return view
    }

    /**
     * onViewCreated
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupObservers()
    }

    /**
     * onResume
     */
    override fun onResume() {
        super.onResume()
        viewModel.refreshAccountInfo()
    }

    private fun setupObservers() {
        viewLifecycleOwner.collectFlow(activityViewModel.monitorMyAccountUpdate) {
            if (it.action == MyAccountUpdate.Action.UPDATE_ACCOUNT_DETAILS) {
                viewModel.refreshAccountInfo()
            }
        }
    }

    override val isPhoneNumberDialogShown: Boolean
        get() = phoneNumberBottomSheet.isBottomSheetDialogShown()

    override fun onClickUserAvatar() {
        if (CallUtil.isNecessaryDisableLocalCamera() != Constants.INVALID_VALUE.toLong()) {
            CallUtil.showConfirmationOpenCamera(requireActivity(), Constants.ACTION_OPEN_QR, false)
        } else {
            megaNavigator.openMyQrCode(requireContext())
        }
    }

    override fun onEditProfile() {
        lifecycleScope.launch {
            val editProfileComposeUI = runCatching {
                getFeatureFlagValueUseCase(AppFeatures.EditProfileComposeUI)
            }.getOrDefault(false)

            if (editProfileComposeUI) {
                startActivity(EditProfileComposeActivity.getIntent(requireContext()))
            } else {
                findNavController().navigate(R.id.action_my_account_to_edit_profile)
            }
        }
    }

    override fun onClickUsageMeter() {
        lifecycleScope.launch {
            val myAccountUsageFragmentComposeUI = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.MyAccountUsageFragmentComposeUI)
            }.getOrDefault(false)

            if (myAccountUsageFragmentComposeUI) {
                findNavController().navigate(
                    MyAccountFragmentDirections.actionMyAccountToMyAccountUsageCompose()
                )
            } else {
                findNavController().navigate(
                    MyAccountFragmentDirections.actionMyAccountToMyAccountUsage()
                )
            }
        }
    }

    override fun onUpgradeAccount() {
        Analytics.tracker.trackEvent(UpgradeMyAccountEvent)
        megaNavigator.openUpgradeAccount(
            context = requireContext(),
            source = UpgradeAccountSource.MY_ACCOUNT_SCREEN
        )
    }

    override fun onAddPhoneNumber() =
        findNavController().navigate(R.id.action_my_account_to_add_phone_number)

    override fun showPhoneNumberDialog() {
        if (isPhoneNumberDialogShown.not()) {
            phoneNumberBottomSheet = PhoneNumberBottomSheetDialogFragment()
            activity?.supportFragmentManager?.let { fragmentManager ->
                phoneNumberBottomSheet?.let { fragment ->
                    fragment.show(
                        fragmentManager,
                        fragment.tag
                    )
                }
            }
        }
    }

    override fun onBackupRecoveryKey() =
        findNavController().navigate(R.id.action_my_account_to_export_recovery_key)

    override fun onClickContacts() =
        megaNavigator.openContactList(requireContext())

    override fun onClickAchievements() = viewModel.navigateToAchievements()

    override fun onPageScroll(isAtTop: Boolean) {
        activityViewModel.setElevation(isAtTop.not())
    }

    override fun resetAchievementsNavigationEvent() = viewModel.resetNavigationToAchievements()

    override fun resetUserMessage() = viewModel.resetUserMessage()
}
