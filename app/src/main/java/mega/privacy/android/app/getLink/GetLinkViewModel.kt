package mega.privacy.android.app.getLink

import android.content.Context
import android.content.Intent
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.getLink.GetLinkActivity.Companion.HIDDEN_NODE_NONE_SENSITIVE
import mega.privacy.android.app.getLink.GetLinkActivity.Companion.HIDDEN_NODE_WARNING_TYPE_FOLDER
import mega.privacy.android.app.getLink.GetLinkActivity.Companion.HIDDEN_NODE_WARNING_TYPE_LINKS
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.LinksUtil
import mega.privacy.android.app.utils.Util
import mega.privacy.android.data.qualifier.MegaApi
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.SendToChatResult
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.HasSensitiveDescendantUseCase
import mega.privacy.android.domain.usecase.HasSensitiveInheritedUseCase
import mega.privacy.android.domain.usecase.SetShowCopyrightUseCase
import mega.privacy.android.domain.usecase.ShouldShowCopyrightUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.chat.message.SendTextMessageUseCase
import mega.privacy.android.domain.usecase.filelink.EncryptLinkWithPasswordUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.LinkConfirmPasswordFileButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkConfirmPasswordFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkProFeatureSeeNotNowPlanFileButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkProFeatureSeeNotNowPlanFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkProFeatureSeePlanFileButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkProFeatureSeePlanFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkRemovePasswordFileButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkRemovePasswordFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkSendDecryptionKeyFileButtonDisabledEvent
import mega.privacy.mobile.analytics.event.LinkSendDecryptionKeyFileButtonEnabledEvent
import mega.privacy.mobile.analytics.event.LinkSendDecryptionKeyFolderButtonDisabledEvent
import mega.privacy.mobile.analytics.event.LinkSendDecryptionKeyFolderButtonEnabledEvent
import mega.privacy.mobile.analytics.event.LinkSetExpiryDateFileButtonPressedDisabledEvent
import mega.privacy.mobile.analytics.event.LinkSetExpiryDateFileButtonPressedEnabledEvent
import mega.privacy.mobile.analytics.event.LinkSetExpiryDateFolderButtonPressedDisabledEvent
import mega.privacy.mobile.analytics.event.LinkSetExpiryDateFolderButtonPressedEnabledEvent
import mega.privacy.mobile.analytics.event.LinkSetPasswordFileButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkSetPasswordFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.LinkUpgradeToProFeatureFileDialogEvent
import mega.privacy.mobile.analytics.event.LinkUpgradeToProFeatureFolderDialogEvent
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaNode
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

/**
 * View Model used for manage data related to get or manage a link.
 * It is shared by the fragments [GetLinkFragment], [DecryptionKeyFragment],
 * [LinkPasswordFragment] and their activity [GetLinkActivity].
 *
 * @property megaApi                        MegaApiAndroid instance to use.
 * @property encryptLinkWithPasswordUseCase Use case to encrypt a link with a password.
 * @property exportNodeUseCase              Use case to export a node.
 */
@HiltViewModel
class GetLinkViewModel @Inject constructor(
    @MegaApi private val megaApi: MegaApiAndroid,
    private val encryptLinkWithPasswordUseCase: EncryptLinkWithPasswordUseCase,
    private val exportNodeUseCase: ExportNodeUseCase,
    @ApplicationContext private val context: Context,
    private val hasSensitiveDescendantUseCase: HasSensitiveDescendantUseCase,
    private val hasSensitiveInheritedUseCase: HasSensitiveInheritedUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val shouldShowCopyrightUseCase: ShouldShowCopyrightUseCase,
    private val setShowCopyrightUseCase: SetShowCopyrightUseCase,
    get1On1ChatIdUseCase: Get1On1ChatIdUseCase,
    sendTextMessageUseCase: SendTextMessageUseCase,
) : BaseLinkViewModel(get1On1ChatIdUseCase, sendTextMessageUseCase) {

    private val linkText: MutableStateFlow<String?> = MutableStateFlow(null)
    private val expiryDate: MutableStateFlow<String?> = MutableStateFlow(null)
    private val withElevation: MutableStateFlow<Boolean?> = MutableStateFlow(null)
    private val _linkCopied: MutableStateFlow<Pair<String, String>?> = MutableStateFlow(null)
    private val _copyrightAgreed: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val _hasSensitiveItems: MutableStateFlow<Int?> = MutableStateFlow(null)
    val linkCopied = _linkCopied.asStateFlow()
    val copyrightAgreed = _copyrightAgreed.asStateFlow()
    val hasSensitiveItemsFlow = _hasSensitiveItems.asStateFlow()

    private val _state = MutableStateFlow(GetLinkUiState())

    /**
     * Get Link Ui State
     */
    val state = _state.asStateFlow()

    private lateinit var linkFragmentTitle: String
    private var node: MegaNode? = null
    private var isSendDecryptedKeySeparatelyEnabled = false
    private var isInitialized = false

    /**
     * Returns the text to show as the link value, or null until the node is exported.
     */
    fun getLink(): StateFlow<String?> = linkText.asStateFlow()

    fun getPasswordText(): String? = state.value.password

    /**
     * Returns the formatted expiry date, an empty string if the link has no expiry date, or null
     * until [initNode] runs.
     */
    fun getExpiryDate(): StateFlow<String?> = expiryDate.asStateFlow()

    /**
     * True if the toolbar must show elevation, or null until a fragment calls [setElevation].
     */
    fun checkElevation(): StateFlow<Boolean?> = withElevation.asStateFlow()

    fun setElevation(withElevation: Boolean) {
        this.withElevation.value = withElevation
    }

    fun getNode(): MegaNode? = node

    fun getLinkWithPassword(): String? = state.value.linkWithPassword

    fun isInitialized(): Boolean = isInitialized

    init {
        monitorAccountDetail()
    }

    /**
     * Initializes the node and all the available info.
     *
     * @param handle MegaNode identifier.
     */
    fun initNode(handle: Long) {
        updateLink(handle = handle)
        isInitialized = true
    }

    /**
     * Gets the title to show as [GetLinkFragment] title.
     *
     * @return The title to show.
     */
    fun getLinkFragmentTitle(): String {
        if (!this::linkFragmentTitle.isInitialized) {
            linkFragmentTitle =
                if (node?.isExported == true) {
                    context.getString(R.string.edit_link_option)
                } else {
                    context.resources.getQuantityString(sharedR.plurals.label_share_links, 1)
                }
        }

        return linkFragmentTitle
    }

    /**
     * Checks if is a password set.
     *
     * @return True if a password is set, false otherwise.
     */
    fun isPasswordSet(): Boolean = !getLinkWithPassword().isNullOrEmpty()

    /**
     * Exports the node.
     */
    fun export(isFirstTime: Boolean = false) {
        viewModelScope.launch {
            awaitCopyrightConsent()
            node?.let {
                runCatching {
                    exportNodeUseCase(
                        nodeToExport = NodeId(it.handle),
                        callerName = "GetLinkViewModel"
                    )
                }.onSuccess {
                    updateLink(node?.handle)
                    if (isFirstTime) {
                        copyLink(true)
                    }
                }.onFailure { error ->
                    Timber.e(error)
                }
            }
        }
    }

    /**
     * Exports the node with an expiry date.
     *
     * @param expiryDate Expiry date to export.
     */
    fun exportWithTimestamp(expiryDate: Long) {
        viewModelScope.launch {
            node?.let {
                runCatching {
                    exportNodeUseCase(
                        nodeToExport = NodeId(it.handle),
                        expireTime = expiryDate,
                        callerName = "GetLinkViewModel"
                    )
                }.onSuccess {
                    onExpiryDateTrackEvent(isChecked = true)
                    updateLink(node?.handle)
                }.onFailure { error ->
                    Timber.e(error)
                }
            }
        }
    }

    /**
     * Copies the key of the link.
     *
     * @param action Copy action to perform.
     */
    fun copyLinkKey(action: (Pair<String, String>) -> Unit) {
        action.invoke(Pair(state.value.key, context.getString(R.string.key_copied_clipboard)))
    }

    /**
     * Copies the link encrypted with a password.
     *
     * @param action Copy action to perform.
     */
    fun copyLinkPassword(action: (Pair<String, String>) -> Unit) {
        if (getLinkWithPassword().isNullOrEmpty()) {
            return
        }

        action.invoke(
            Pair(
                getPasswordText().orEmpty(),
                context.getString(R.string.password_copied_clipboard)
            )
        )
    }

    /**
     * Reset the password values when password has been removed.
     */
    private fun resetLinkWithPassword() {
        _state.update { it.copy(password = null, linkWithPassword = null) }
    }

    /**
     * Removes the password of the link.
     */
    fun removeLinkWithPassword() {
        resetLinkWithPassword()
        this.node?.isFolder?.apply {
            val event = when {
                this -> LinkRemovePasswordFolderButtonPressedEvent
                else -> LinkRemovePasswordFileButtonPressedEvent
            }

            Analytics.tracker.trackEvent(event)
        }

        updateLink()
    }

    /**
     * Checks if should show [mega.privacy.android.feature.photos.presentation.albums.copyright.CopyRightScreen].
     *
     * @return True if should show it, false otherwise.
     */
    suspend fun shouldShowCopyright(): Boolean = runCatching {
        shouldShowCopyrightUseCase()
    }.onFailure {
        Timber.e(it)
    }.getOrDefault(false)

    /**
     * Updates the flag to show or not [mega.privacy.android.feature.photos.presentation.albums.copyright.CopyRightScreen] in DB.
     */
    fun updateShowCopyRight(show: Boolean) {
        viewModelScope.launch {
            runCatching { setShowCopyrightUseCase(show) }
                .onFailure { Timber.e(it) }
        }
    }

    /**
     * Updates the link info depending on if send decrypted key separately
     * has been enabled or disabled.
     *
     * @param enabled True if has been enabled, false otherwise.
     */
    fun updateSendDecryptedKeySeparatelyEnabled(enabled: Boolean) {
        isSendDecryptedKeySeparatelyEnabled = enabled
        updateLink()
    }

    /**
     * Checks if the current account is Pro.
     *
     * @return True if the account is Pro, false otherwise.
     */
    fun isPro(): Boolean = _state.value.accountType?.isPaid == true

    /**
     * Updates the node from which the link is getting or managing.
     * Gets the link without its decryption key and the key separately if the node
     * it's already exported.
     *
     * @param handle The identifier of the MegaNode from which the link has to be managed.
     */
    private fun updateLink(handle: Long?) {
        node = handle?.let { megaApi.getNodeByHandle(it) }
        if (node?.isExported == true) {
            val link = node?.publicLink.orEmpty()
            _state.update {
                it.copy(
                    key = LinksUtil.getKeyLink(link),
                    linkWithoutKey = LinksUtil.getLinkWithoutKey(link)
                )
            }
            updateLink()
        }
        expiryDate.value = if ((node?.expirationTime ?: 0) > 0) getExpiredDateText() else ""
    }

    /**
     * Updates the text to show as link value.
     */
    private fun updateLink() {
        linkText.value = when {
            node?.isExported == false -> context.getString(R.string.link_request_status)
            isSendDecryptedKeySeparatelyEnabled -> state.value.linkWithoutKey
            !getLinkWithPassword().isNullOrEmpty() -> getLinkWithPassword().orEmpty()
            else -> node?.publicLink.orEmpty()
        }
    }

    fun shareLinkAndKeyOrPassword(action: (Intent) -> Unit) {
        shareLink(getLinkAndKeyOrPasswordToShare(), action)
    }

    fun shareCompleteLink(action: (Intent) -> Unit) {
        shareLink(getLinkToShare(), action)
    }

    /**
     * Launches an intent to share the link outside the app.
     *
     * @param link The link to share.
     */
    fun shareLink(link: String? = null, action: (Intent) -> Unit) {
        val intent = Intent(Intent.ACTION_SEND)
        intent.type = Constants.TYPE_TEXT_PLAIN
        intent.putExtra(Intent.EXTRA_TEXT, link ?: node?.publicLink)
        intent.putExtra(Intent.EXTRA_SUBJECT, node?.name)
        action.invoke(Intent.createChooser(intent, context.getString(R.string.context_get_link)))
    }

    fun sendLinkToChat(
        data: SendToChatResult,
        shouldAttachKeyOrPassword: Boolean,
    ) {
        val key = _state.value.key.takeIf { shouldAttachKeyOrPassword }
        val password = getPasswordText()?.takeIf { shouldAttachKeyOrPassword }
        sendToChat(data = data, link = getLinkToShare(), key = key, password = password)
    }

    /**
     * Gets the string containing the link without its key and its key separately or the link
     * protected with password and the password depending on the current enabled option.
     *
     * @return The string with the info described.
     */
    private fun getLinkAndKeyOrPasswordToShare(): String =
        if (!getLinkWithPassword().isNullOrEmpty()) context.getString(
            R.string.share_link_with_password, getLinkWithPassword(), getPasswordText()
        )
        else context.getString(
            R.string.share_link_with_key,
            state.value.linkWithoutKey,
            state.value.key
        )

    /**
     * Gets the link to share depending on the current enabled option. It can be:
     * - The link along with its decryption key
     * - The link without the decryption key
     * - The link along with its decryption key and with password protection
     *
     * @return The string with the info described.
     */
    fun getLinkToShare(): String = when {
        !getLinkWithPassword().isNullOrEmpty() -> getLinkWithPassword().orEmpty()
        isSendDecryptedKeySeparatelyEnabled -> state.value.linkWithoutKey
        else -> node?.publicLink.orEmpty()
    }

    /**
     * Checks if should show the warning to share the decryption key or password protection.
     *
     * @return True if password protection or send decryption key separately option is enabled.
     *         False otherwise.
     */
    fun shouldShowShareKeyOrPasswordDialog(): Boolean =
        !getLinkWithPassword().isNullOrEmpty() || isSendDecryptedKeySeparatelyEnabled

    /**
     * Encrypts the link with a password.
     *
     * @param password Password to encrypt the link.
     */
    fun encryptLink(password: String) {
        this.node?.isFolder?.apply {
            val event = when {
                this -> LinkConfirmPasswordFolderButtonPressedEvent
                else -> LinkConfirmPasswordFileButtonPressedEvent
            }
            Analytics.tracker.trackEvent(event)
        }

        viewModelScope.launch {
            runCatching {
                encryptLinkWithPasswordUseCase(node?.publicLink.orEmpty(), password)
            }.onSuccess { link ->
                _state.update { it.copy(password = password, linkWithPassword = link) }
                updateLink()
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Gets the expired date formatted.
     *
     * @return The formatted date.
     */
    private fun getExpiredDateText(): String {
        val df = SimpleDateFormat.getDateInstance(SimpleDateFormat.MEDIUM, Locale.getDefault())
        val cal = Util.calculateDateFromTimestamp(node?.expirationTime ?: -1)
        val tz = cal.timeZone
        df.timeZone = tz
        val date = cal.time
        return df.format(date)
    }

    /**
     * Copies the link depending on the current configuration.
     *
     * @param isFirstTime if link created for first time
     */
    fun copyLink(isFirstTime: Boolean = false) {
        _linkCopied.value = Pair(
            when {
                isSendDecryptedKeySeparatelyEnabled -> state.value.linkWithoutKey
                !getLinkWithPassword().isNullOrEmpty() -> getLinkWithPassword().orEmpty()
                else -> node?.publicLink.orEmpty()
            },
            if (isFirstTime) context.resources.getQuantityString(
                R.plurals.general_snackbar_link_created_and_copied,
                1
            ) else context.getString(sharedR.string.general_link_copied_clipboard)
        )
    }

    /**
     * Reset link copied flow once value is consumed
     */
    fun resetLink() {
        _linkCopied.value = null
    }

    fun agreeCopyrightTerms() {
        _copyrightAgreed.value = true
    }

    /**
     * Suspends until the copyright terms have been accepted, so that nothing exports a link the
     * user has not agreed to publish yet.
     *
     * The warning is shown on top of the screen that starts the export, and declining it finishes
     * the activity: the caller's scope is cancelled while this is still suspended, so the export
     * never runs and there is nothing to undo. Accounts that accepted the terms earlier are not
     * asked again and continue without waiting.
     */
    suspend fun awaitCopyrightConsent() {
        if (!shouldShowCopyright()) return
        Timber.d("Holding the link creation until the copyright terms are answered")
        copyrightAgreed.first { agreed -> agreed }
    }

    fun checkSensitiveItem(handle: Long) = viewModelScope.launch {
        val nodeId = NodeId(handle)
        val typedNode = getNodeByIdUseCase(nodeId) ?: return@launch

        if (typedNode.exportedData != null) {
            _hasSensitiveItems.value = HIDDEN_NODE_NONE_SENSITIVE
            return@launch
        }

        _hasSensitiveItems.value = when {
            typedNode.isMarkedSensitive || hasSensitiveInheritedUseCase(typedNode.id) ->
                HIDDEN_NODE_WARNING_TYPE_LINKS

            (typedNode is FolderNode) && hasSensitiveDescendantUseCase(typedNode.id) ->
                HIDDEN_NODE_WARNING_TYPE_FOLDER

            else -> HIDDEN_NODE_NONE_SENSITIVE
        }
    }

    fun clearSensitiveItemCheck() {
        _hasSensitiveItems.value = null
    }

    private fun monitorAccountDetail() {
        monitorAccountDetailUseCase()
            .onEach { accountDetail ->
                val accountType = accountDetail.levelDetail?.accountType
                val businessStatus =
                    if (accountType?.isBusinessAccount == true) {
                        getBusinessStatusUseCase()
                    } else null

                val isBusinessAccountExpired = businessStatus == BusinessAccountStatus.Expired
                _state.update {
                    it.copy(
                        accountType = accountDetail.levelDetail?.accountType,
                        isBusinessAccountExpired = isBusinessAccountExpired,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    /**
     * On expiry date track event
     *
     * @param isChecked True, if switch is enabled. False, if it is disabled
     */
    fun onExpiryDateTrackEvent(isChecked: Boolean) {
        this.node?.isFolder?.let { isFolder ->
            Analytics.tracker.trackEvent(
                when {
                    isFolder && isChecked -> LinkSetExpiryDateFolderButtonPressedEnabledEvent
                    isFolder && !isChecked -> LinkSetExpiryDateFolderButtonPressedDisabledEvent
                    !isFolder && isChecked -> LinkSetExpiryDateFileButtonPressedEnabledEvent
                    else -> LinkSetExpiryDateFileButtonPressedDisabledEvent
                }
            )
        }
    }

    /**
     * On send decrypted key separately track event
     *
     * @param isChecked True, if switch is enabled. False, if it is disabled
     */
    fun onSendDecryptedKeySeparatelyTrackEvent(isChecked: Boolean) {
        this.node?.isFolder?.let { isFolder ->
            Analytics.tracker.trackEvent(
                when {
                    isFolder && isChecked -> LinkSendDecryptionKeyFolderButtonEnabledEvent
                    isFolder && !isChecked -> LinkSendDecryptionKeyFolderButtonDisabledEvent
                    !isFolder && isChecked -> LinkSendDecryptionKeyFileButtonEnabledEvent
                    else -> LinkSendDecryptionKeyFileButtonDisabledEvent
                }
            )
        }
    }

    /**
     * On set password track event
     */
    fun onSetPasswordTrackEvent() {
        this.node?.isFolder?.apply {
            Analytics.tracker.trackEvent(
                when {
                    this -> LinkSetPasswordFolderButtonPressedEvent
                    else -> LinkSetPasswordFileButtonPressedEvent
                }
            )
        }
    }

    /**
     * On upgrade to Pro alert displayed track event
     */
    fun onUpgradeToProAlertDisplayedTrackEvent() {
        this.node?.isFolder?.apply {
            Analytics.tracker.trackEvent(
                when {
                    this -> LinkUpgradeToProFeatureFolderDialogEvent
                    else -> LinkUpgradeToProFeatureFileDialogEvent
                }
            )
        }
    }

    /**
     * On upgrade to Pro plan options track event
     *
     * @param isPositiveButton True, if "See plan" is clicked. False if "Not now" is clicked.
     */
    fun onUpgradeToProPlanOptionsTrackEvent(isPositiveButton: Boolean) {
        this.node?.isFolder?.apply {
            Analytics.tracker.trackEvent(
                when {
                    this && isPositiveButton -> LinkProFeatureSeePlanFolderButtonPressedEvent
                    this && !isPositiveButton -> LinkProFeatureSeeNotNowPlanFolderButtonPressedEvent
                    !this && isPositiveButton -> LinkProFeatureSeePlanFileButtonPressedEvent
                    else -> LinkProFeatureSeeNotNowPlanFileButtonPressedEvent
                }
            )
        }
    }
}