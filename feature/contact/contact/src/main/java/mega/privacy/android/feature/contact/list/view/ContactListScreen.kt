package mega.privacy.android.feature.contact.list.view

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.components.fab.MegaFab
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaSearchTopAppBar
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.modifiers.applyScrollToHideFabBehavior
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.feature.contact.list.model.CallEventData
import mega.privacy.android.feature.contact.list.model.ContactListMessage
import mega.privacy.android.feature.contact.list.model.ContactListUiState
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.feature.contact.components.ContactListLoadingView
import mega.privacy.android.navigation.contract.state.isMainNavBarRoot
import mega.privacy.android.navigation.destination.ContactsNavKey
import mega.privacy.android.shared.contact.model.AvatarData
import mega.privacy.android.shared.contact.model.ContactItemUiState
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AddContactFABEvent
import mega.privacy.mobile.analytics.event.ContactItemAvatarSelectedEvent
import mega.privacy.mobile.analytics.event.ContactItemSelectedEvent

/**
 * Contact list screen
 *
 * @param state
 * @param onSearchQueryChange
 * @param onContactClick
 * @param onContactInfoClick
 * @param onAddContactClick
 * @param onRequestsClick
 * @param onGroupsClick
 * @param onStartCall invoked when a call is requested from the contact actions sheet; the host
 * requests the call permissions before starting the call.
 * @param onSendFileToContact invoked with the contact's email when send file is selected; the host
 * launches the file selection and attaches the picked files to the chat.
 * @param onShareContact invoked with the contact's email and handle when share contact is selected;
 * the host launches the chat selection and attaches the contact to the picked chats.
 * @param onRemoveContact
 * @param onChatEventConsumed
 * @param onCallEventConsumed
 * @param onMessageEventConsumed
 * @param onNavigateToChat
 * @param onStartCallTriggered
 * @param onBackClick invoked from the top bar back button, which is shown unless Contacts is the
 * current navigation bar destination.
 * @param modifier
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactListScreen(
    state: ContactListUiState,
    onSearchQueryChange: (String?) -> Unit,
    onContactClick: (handle: Long) -> Unit,
    onContactInfoClick: (email: String) -> Unit,
    onAddContactClick: () -> Unit,
    onRequestsClick: () -> Unit,
    onGroupsClick: () -> Unit,
    onStartCall: (handle: Long, video: Boolean) -> Unit,
    onSendFileToContact: (email: String) -> Unit,
    onShareContact: (email: String, handle: Long) -> Unit,
    onRemoveContact: (email: String) -> Unit,
    onChatEventConsumed: () -> Unit,
    onCallEventConsumed: () -> Unit,
    onMessageEventConsumed: () -> Unit,
    onNavigateToChat: (chatId: Long) -> Unit,
    onStartCallTriggered: (CallEventData) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    // Only the handle is saved because ContactItemUiState is not Parcelable, so the sheet and
    // the remove dialog stay open after a configuration change.
    var selectedContactHandle by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingRemovalHandle by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(searchActive) {
        if (!searchActive && searchText.isNotEmpty()) {
            searchText = ""
            onSearchQueryChange(null)
        }
    }

    if (state is ContactListUiState.Data) {
        EventEffect(
            event = state.openChatEvent,
            onConsumed = onChatEventConsumed,
        ) { chatId -> onNavigateToChat(chatId) }

        EventEffect(
            event = state.startCallEvent,
            onConsumed = onCallEventConsumed,
        ) { data -> onStartCallTriggered(data) }
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = modifier
            .fillMaxSize()
            .testTag(CONTACT_LIST_SCREEN_TAG),
        topBar = {
            MegaSearchTopAppBar(
                title = stringResource(sharedR.string.general_section_contacts),
                navigationType = if (isMainNavBarRoot(ContactsNavKey::class)) {
                    AppBarNavigationType.None
                } else {
                    AppBarNavigationType.Back(onBackClick)
                },
                query = searchText,
                isSearchingMode = searchActive,
                onQueryChanged = {
                    searchText = it
                    onSearchQueryChange(it.ifBlank { null })
                },
                onSearchingModeChanged = { searchActive = it },
                searchPlaceholder = stringResource(sharedR.string.contacts_search_hint),
            )
        },
        floatingActionButton = {
            if (state is ContactListUiState.Data) {
                MegaFab(
                    modifier = Modifier
                        .testTag(CONTACT_LIST_FAB_TAG)
                        .applyScrollToHideFabBehavior(),
                    onClick = {
                        Analytics.tracker.trackEvent(AddContactFABEvent)
                        onAddContactClick()
                    },
                    painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.Plus),
                    contentDescription = stringResource(sharedR.string.general_invite_contact),
                )
            }
        },
    ) { padding ->
        when (state) {
            ContactListUiState.Loading -> ContactListLoading(padding)

            is ContactListUiState.Data -> {
                val snackbarHostState = LocalSnackBarHostState.current
                val microphonePermissionMessage =
                    stringResource(sharedR.string.contact_info_microphone_permission_message)
                val ongoingCallMessage =
                    stringResource(sharedR.string.chat_start_meeting_already_in_call_error)
                EventEffect(
                    event = state.messageEvent,
                    onConsumed = onMessageEventConsumed,
                ) { message ->
                    snackbarHostState?.showAutoDurationSnackbar(
                        when (message) {
                            ContactListMessage.MicrophonePermissionDenied ->
                                microphonePermissionMessage

                            ContactListMessage.OngoingCall -> ongoingCallMessage
                        }
                    )
                }
                val layoutDirection = LocalLayoutDirection.current
                ContactListContent(
                    state = state,
                    searchActive = searchActive,
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(layoutDirection),
                        top = padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(layoutDirection),
                        bottom = padding.calculateBottomPadding(),
                    ),
                    onContactClick = {
                        Analytics.tracker.trackEvent(ContactItemSelectedEvent)
                        onContactClick(it)
                    },
                    onContactMore = { contact -> selectedContactHandle = contact.handle },
                    onRequestsClick = onRequestsClick,
                    onGroupsClick = onGroupsClick,
                    onContactInfoClick = {
                        Analytics.tracker.trackEvent(ContactItemAvatarSelectedEvent)
                        onContactInfoClick(it)
                    },
                )
            }
        }
    }

    val selected = selectedContactHandle?.let { state.findContact(it) }
    if (selected != null) {
        ContactActionsBottomSheet(
            contact = selected,
            onDismiss = { selectedContactHandle = null },
            onSendMessage = {
                selectedContactHandle = null
                onContactClick(selected.handle)
            },
            onAudioCall = {
                selectedContactHandle = null
                onStartCall(selected.handle, false)
            },
            onVideoCall = {
                selectedContactHandle = null
                onStartCall(selected.handle, true)
            },
            onContactInfo = {
                selectedContactHandle = null
                if (selected.email.isNotBlank()) onContactInfoClick(selected.email)
            },
            onSendFile = {
                selectedContactHandle = null
                if (selected.email.isNotBlank()) onSendFileToContact(selected.email)
            },
            onShareContact = {
                selectedContactHandle = null
                if (selected.email.isNotBlank()) onShareContact(selected.email, selected.handle)
            },
            onRemove = {
                selectedContactHandle = null
                pendingRemovalHandle = selected.handle
            },
        )
    }

    val pending = pendingRemovalHandle?.let { state.findContact(it) }
    if (pending != null) {
        RemoveContactDialog(
            displayName = pending.displayName,
            onConfirm = {
                pendingRemovalHandle = null
                if (pending.email.isNotBlank()) onRemoveContact(pending.email)
            },
            onDismiss = { pendingRemovalHandle = null },
        )
    }
}

private fun ContactListUiState.findContact(handle: Long): ContactItemUiState? {
    if (this !is ContactListUiState.Data) return null
    return contacts.values.asSequence().flatten().firstOrNull { it.handle == handle }
        ?: recentlyAddedContacts.firstOrNull { it.handle == handle }
}

/**
 * Contact list loading
 *
 * @param padding
 */
@Composable
private fun ContactListLoading(padding: PaddingValues) {
    ContactListLoadingView(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .testTag(CONTACT_LIST_LOADING_TAG),
    )
}


internal const val CONTACT_LIST_SCREEN_TAG = "contact_list_screen"
internal const val CONTACT_LIST_LOADING_TAG = "contact_list_screen:loading"
internal const val CONTACT_LIST_FAB_TAG = "contact_list_screen:fab"

internal fun contactGroupHeaderTag(initial: String): String =
    "contact_list_screen:group_header_$initial"

@CombinedThemePreviews
@Composable
private fun ContactListScreenPreview(
    @PreviewParameter(ContactListUiStateProvider::class) state: ContactListUiState,
) {
    AndroidThemeForPreviews {
        ContactListScreen(
            state = state,
            onSearchQueryChange = {},
            onContactClick = {},
            onContactInfoClick = {},
            onAddContactClick = {},
            onRequestsClick = {},
            onGroupsClick = {},
            onStartCall = { _, _ -> },
            onSendFileToContact = {},
            onShareContact = { _, _ -> },
            onRemoveContact = {},
            onChatEventConsumed = {},
            onCallEventConsumed = {},
            onMessageEventConsumed = {},
            onNavigateToChat = {},
            onStartCallTriggered = {},
            onBackClick = {},
        )
    }
}

private class ContactListUiStateProvider :
    PreviewParameterProvider<ContactListUiState> {
    override val values = sequenceOf(
        ContactListUiState.Loading,
        ContactListUiState.Data(
            contacts = mapOf(
                "A" to listOf(previewContact(1L, "Alice"), previewContact(2L, "Andrew")),
                "B" to listOf(previewContact(3L, "Bob")),
            ),
            recentlyAddedContacts = persistentListOf(previewContact(4L, "Charlie")),
            incomingRequestCount = 2,
            openChatEvent = consumed(),
            startCallEvent = consumed(),
            messageEvent = consumed(),
            storageOverQuotaEvent = consumed,
        ),
        ContactListUiState.Data(
            contacts = emptyMap(),
            recentlyAddedContacts = persistentListOf(),
            incomingRequestCount = 1,
            openChatEvent = consumed(),
            startCallEvent = consumed(),
            messageEvent = consumed(),
            storageOverQuotaEvent = consumed,
        ),
    )

    private fun previewContact(
        handle: Long,
        displayName: String,
    ) = ContactItemUiState(
        handle = handle,
        displayName = displayName,
        status = ContactItemStatus.Online,
        lastSeen = null,
        avatar = AvatarData.Initials(
            initials = displayName.first().toString(),
            avatarColor = Color(0xFF2E7D32),
        ),
        isVerified = false,
        email = "$displayName@test.com",
    )
}
