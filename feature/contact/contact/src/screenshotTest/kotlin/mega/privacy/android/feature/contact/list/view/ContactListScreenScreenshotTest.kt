package mega.privacy.android.feature.contact.list.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.contact.list.model.ContactListUiState

class ContactListScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactListScreenNoContactsWithIncomingRequest() {
        AndroidThemeForPreviews {
            ContactListScreen(
                state = ContactListUiState.Data(
                    contacts = emptyMap(),
                    recentlyAddedContacts = persistentListOf(),
                    incomingRequestCount = 1,
                    openChatEvent = consumed(),
                    startCallEvent = consumed(),
                    messageEvent = consumed(),
                    storageOverQuotaEvent = consumed,
                ),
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
}
