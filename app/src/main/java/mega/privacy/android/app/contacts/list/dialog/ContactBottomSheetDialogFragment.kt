package mega.privacy.android.app.contacts.list.dialog

import android.Manifest
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import coil3.asImage
import coil3.load
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import mega.privacy.android.app.R
import mega.privacy.android.app.activities.contract.SelectChatsToAttachActivityContract
import mega.privacy.android.app.activities.contract.SelectFileToShareActivityContract
import mega.privacy.android.app.arch.extensions.collectFlow
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.contacts.list.ContactListViewModel
import mega.privacy.android.app.contacts.list.data.ContactItem
import mega.privacy.android.app.databinding.BottomSheetContactDetailBinding
import mega.privacy.android.app.modalbottomsheet.BaseBottomSheetDialogFragment
import mega.privacy.android.app.presentation.transfers.attach.NodeAttachmentViewModel
import mega.privacy.android.app.utils.CallUtil
import mega.privacy.android.app.utils.Constants.NODE_HANDLES
import mega.privacy.android.app.utils.Constants.SELECTED_CHATS
import mega.privacy.android.app.utils.Constants.SELECTED_USERS
import mega.privacy.android.app.utils.permission.PermissionUtils
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.user.ContactAvatar
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import javax.inject.Inject

/**
 * Bottom Sheet Dialog that represents the UI for a dialog containing contact information.
 */
@AndroidEntryPoint
class ContactBottomSheetDialogFragment : BaseBottomSheetDialogFragment() {

    companion object {
        private const val TAG = "ContactBottomSheetDialogFragment"
        private const val USER_HANDLE = "USER_HANDLE"
        private const val STATE_SHOW_REMOVE_DIALOG = "STATE_SHOW_REMOVE_DIALOG"

        /**
         * Main method to create a ContactBottomSheetDialogFragment.
         *
         * @param userHandle    User to show information about
         * @return              ContactBottomSheetDialogFragment to be shown
         */
        fun newInstance(userHandle: Long): ContactBottomSheetDialogFragment =
            ContactBottomSheetDialogFragment().apply {
                arguments = Bundle().apply {
                    putLong(USER_HANDLE, userHandle)
                }
            }
    }

    @Inject
    lateinit var navigator: MegaNavigator

    @Inject
    lateinit var chatManagement: ChatManagement

    /**
     * Send message button click listener
     *
     * @param handle mega user's handle from
     */
    var optionSendMessageClick: ((handle: Long) -> Unit)? = null

    private val viewModel by viewModels<ContactListViewModel>({ requireParentFragment() })
    private val userHandle by lazy {
        arguments?.getLong(USER_HANDLE, INVALID_HANDLE) ?: INVALID_HANDLE
    }

    private val nodeAttachmentViewModel by viewModels<NodeAttachmentViewModel>(ownerProducer = { requireParentFragment() })
    private var removeContactDialog: AlertDialog? = null

    private lateinit var binding: BottomSheetContactDetailBinding
    private lateinit var selectFileLauncher: ActivityResultLauncher<String>
    private lateinit var selectChatLauncher: ActivityResultLauncher<Long>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectFileLauncher =
            registerForActivityResult(SelectFileToShareActivityContract()) { result ->
                if (result != null) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        val email = viewModel.getContactEmail(userHandle).first()
                        val nodes = result.getLongArrayExtra(NODE_HANDLES)
                        if (nodes != null && nodes.isNotEmpty() && !email.isNullOrEmpty()) {
                            nodeAttachmentViewModel.attachNodesToChatByEmail(
                                nodeIds = nodes.map { handle -> NodeId(handle) },
                                email = email
                            )
                        }
                        dismiss()
                    }
                }
            }

        selectChatLauncher =
            registerForActivityResult(SelectChatsToAttachActivityContract()) { result ->
                if (result != null) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        val email = viewModel.getContactEmail(userHandle).first()
                        if (!email.isNullOrEmpty()) {
                            val chatIds = result.getLongArrayExtra(SELECTED_CHATS) ?: longArrayOf()
                            val userHandles =
                                result.getLongArrayExtra(SELECTED_USERS) ?: longArrayOf()
                            nodeAttachmentViewModel.attachContactToChat(
                                email = email,
                                chatIds = chatIds,
                                userHandles = userHandles
                            )
                        }
                        dismiss()
                    }
                }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        binding = BottomSheetContactDetailBinding.inflate(inflater, container, false)
        contentView = binding.root
        itemsLayout = binding.layoutItems

        binding.header.btnMore.isVisible = false
        binding.header.divider.isVisible = false
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        var restoreRemoveContactDialog =
            savedInstanceState?.getBoolean(STATE_SHOW_REMOVE_DIALOG) == true
        viewLifecycleOwner.collectFlow(
            viewModel.getContact(userHandle),
            collectBlock = ::showContactInfo
        )
        viewLifecycleOwner.collectFlow(viewModel.getContactEmail(userHandle)) { contactEmail ->
            setupButtons(contactEmail, userHandle)

            // The collector runs again each time the view returns to STARTED, so the dialog
            // must be restored only one time.
            if (restoreRemoveContactDialog) {
                restoreRemoveContactDialog = false
                showRemoveContactDialog(contactEmail)
            }
        }

        super.onViewCreated(view, savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_SHOW_REMOVE_DIALOG, removeContactDialog?.isShowing ?: false)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        removeContactDialog?.dismiss()
        super.onDestroyView()
    }

    /**
     * Show contact information on the UI.
     *
     * @param contact   Contact to be shown
     */
    private fun showContactInfo(contact: ContactItem.Data?) {
        requireNotNull(contact) { "Contact not found" }

        binding.header.txtName.text = contact.getTitle()
        binding.header.txtLastSeen.text = contact.lastSeen
        binding.header.txtLastSeen.isVisible = !contact.lastSeen.isNullOrBlank()
        binding.header.imgThumbnail.load(
            data = ContactAvatar(id = UserId(contact.handle))
        ) {
            transformations(CircleCropTransformation())
            placeholder(contact.placeholder.asImage())
        }

        contact.statusColor?.let { color ->
            binding.header.imgState.setColorFilter(ContextCompat.getColor(requireContext(), color))
        }
        binding.header.verifiedIcon.isVisible = contact.isVerified
    }

    /**
     * Setup option buttons according to the current MegaUser.
     *
     * @param megaUser  MegaUser to be shown
     */
    private fun setupButtons(contactEmail: String, contactHandle: Long) {
        binding.optionInfo.setOnClickListener {
            navigator.openContactInfoActivity(requireContext(), contactEmail)
            dismiss()
        }

        binding.optionCall.setOnClickListener {
            chatManagement.userWaitingForCall = contactHandle
            if (CallUtil.canCallBeStartedFromContactOption(requireActivity())) {
                val audio = PermissionUtils.hasPermissions(
                    requireContext(),
                    Manifest.permission.RECORD_AUDIO
                )
                viewModel.onCallTap(video = false, audio = audio)
            }
            dismiss()
        }

        binding.optionSendMessage.setOnClickListener {
            optionSendMessageClick?.invoke(contactHandle)
        }

        binding.optionSendFile.setOnClickListener {
            selectFileLauncher.launch(contactEmail)
        }

        binding.optionShareContact.setOnClickListener {
            selectChatLauncher.launch(contactHandle)
        }

        binding.optionRemove.setOnClickListener { showRemoveContactDialog(contactEmail) }
    }

    /**
     * Show remove contact dialog to allow contact removal.
     *
     * @param megaUser  MegaUser to be removed
     */
    private fun showRemoveContactDialog(contactEmail: String) {
        if (removeContactDialog?.isShowing == true) removeContactDialog?.dismiss()

        removeContactDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(resources.getQuantityString(R.plurals.title_confirmation_remove_contact, 1))
            .setMessage(resources.getQuantityString(R.plurals.confirmation_remove_contact, 1))
            .setNegativeButton(sharedR.string.general_dialog_cancel_button, null)
            .setPositiveButton(R.string.general_remove) { _, _ ->
                viewModel.removeContact(contactEmail)
                dismiss()
            }
            .show()
    }

    /**
     * Custom show method to avoid showing the same dialog multiple times
     */
    fun show(manager: FragmentManager) {
        if (manager.findFragmentByTag(TAG) == null) {
            super.show(manager, TAG)
        }
    }
}
