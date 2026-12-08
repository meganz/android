package mega.privacy.android.feature.contact.list.view

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.feature.contact.list.model.ContactListUiState
import mega.privacy.android.navigation.contract.state.LocalTopLevelNavKeyClass
import mega.privacy.android.navigation.destination.ContactsNavKey
import mega.privacy.android.shared.contact.model.AvatarData
import mega.privacy.android.shared.contact.model.ContactItemUiState
import mega.privacy.mobile.analytics.event.AddContactFABEvent
import mega.privacy.mobile.analytics.event.ContactItemAvatarSelectedEvent
import mega.privacy.mobile.analytics.event.ContactItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import kotlin.reflect.KClass

@RunWith(AndroidJUnit4::class)
class ContactListScreenTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    @Test
    fun `test that loading indicator is displayed when state is Loading`() {
        setScreen(ContactListUiState.Loading)
        composeTestRule.onNodeWithTag(CONTACT_LIST_LOADING_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONTACT_LIST_LAZY_COLUMN_TAG).assertIsNotDisplayed()
    }

    @Test
    fun `test that fab is displayed and triggers onAddContactClick when state is Data`() {
        var addClicked = false
        setScreen(dataState(), onAddContactClick = { addClicked = true })

        composeTestRule.onNodeWithTag(CONTACT_LIST_FAB_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONTACT_LIST_FAB_TAG).performClick()
        assert(addClicked)
    }

    @Test
    fun `test that tapping fab tracks AddContactFABEvent`() {
        setScreen(dataState())

        composeTestRule.onNodeWithTag(CONTACT_LIST_FAB_TAG).performClick()

        assertThat(analyticsRule.events).contains(AddContactFABEvent)
    }

    @Test
    fun `test that group headers render for each contact initial`() {
        val contacts = mapOf(
            "A" to listOf(contact(1L, "Alice")),
            "B" to listOf(contact(2L, "Bob")),
        )
        setScreen(dataState(contacts = contacts))

        composeTestRule.onNodeWithTag(contactGroupHeaderTag("A")).assertIsDisplayed()
        composeTestRule.onNodeWithTag(contactGroupHeaderTag("B")).assertIsDisplayed()
    }

    @Test
    fun `test that requests action shows badge when there are incoming requests`() {
        setScreen(dataState(incomingRequestCount = 4))
        composeTestRule
            .onNodeWithTag("$CONTACT_LIST_REQUESTS_ACTION_TAG:badge", useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that requests action has no badge when there are no incoming requests`() {
        setScreen(dataState(incomingRequestCount = 0))
        composeTestRule
            .onAllNodesWithTag("$CONTACT_LIST_REQUESTS_ACTION_TAG:badge", useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `test that requests action click invokes onRequestsClick`() {
        var clicked = false
        setScreen(dataState(), onRequestsClick = { clicked = true })

        composeTestRule.onNodeWithTag(CONTACT_LIST_REQUESTS_ACTION_TAG).performClick()
        assert(clicked)
    }

    @Test
    fun `test that groups action click invokes onGroupsClick`() {
        var clicked = false
        setScreen(dataState(), onGroupsClick = { clicked = true })

        composeTestRule.onNodeWithTag(CONTACT_LIST_GROUPS_ACTION_TAG).performClick()
        assert(clicked)
    }

    @Test
    fun `test that contact row click invokes onContactClick with handle`() {
        var receivedHandle: Long? = null
        val contacts = mapOf("A" to listOf(contact(42L, "Alice")))
        setScreen(
            state = dataState(contacts = contacts),
            onContactClick = { receivedHandle = it },
        )

        composeTestRule.onAllNodesWithTag("contact_item_view:row")[0].performClick()
        assert(receivedHandle == 42L)
    }

    @Test
    fun `test that contact row click tracks ContactItemSelectedEvent`() {
        val contacts = mapOf("A" to listOf(contact(42L, "Alice")))
        setScreen(state = dataState(contacts = contacts))

        composeTestRule.onAllNodesWithTag("contact_item_view:row")[0].performClick()

        assertThat(analyticsRule.events).contains(ContactItemSelectedEvent)
    }

    @Test
    fun `test that contact avatar click tracks ContactItemAvatarSelectedEvent`() {
        val contacts = mapOf("A" to listOf(contact(42L, "Alice")))
        setScreen(state = dataState(contacts = contacts))

        composeTestRule.onAllNodesWithTag("contact_item_view:avatar_click")[0].performClick()

        assertThat(analyticsRule.events).contains(ContactItemAvatarSelectedEvent)
    }

    @Test
    fun `test that recently added row is shown when there are recently added contacts`() {
        setScreen(
            dataState(
                recentlyAddedContacts = listOf(contact(7L, "New")).toImmutableList()
            )
        )
        composeTestRule.onNodeWithTag(CONTACT_LIST_RECENT_HEADER_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONTACT_LIST_RECENT_ROW_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that empty state is displayed when there are no contacts`() {
        setScreen(dataState(contacts = emptyMap()))
        composeTestRule.onNodeWithTag(CONTACT_LIST_EMPTY_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that requests and groups actions are displayed when there are no contacts`() {
        setScreen(dataState(contacts = emptyMap(), incomingRequestCount = 1))

        composeTestRule.onNodeWithTag(CONTACT_LIST_REQUESTS_ACTION_TAG).assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("$CONTACT_LIST_REQUESTS_ACTION_TAG:badge", useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithTag(CONTACT_LIST_GROUPS_ACTION_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that requests action click invokes onRequestsClick when there are no contacts`() {
        var clicked = false
        setScreen(dataState(contacts = emptyMap()), onRequestsClick = { clicked = true })

        composeTestRule.onNodeWithTag(CONTACT_LIST_REQUESTS_ACTION_TAG).performClick()
        assert(clicked)
    }

    @Test
    fun `test that groups action click invokes onGroupsClick when there are no contacts`() {
        var clicked = false
        setScreen(dataState(contacts = emptyMap()), onGroupsClick = { clicked = true })

        composeTestRule.onNodeWithTag(CONTACT_LIST_GROUPS_ACTION_TAG).performClick()
        assert(clicked)
    }

    @Test
    fun `test that bottom sheet appears when more is tapped on a contact`() {
        val contacts = mapOf("A" to listOf(contact(1L, "Alice", email = "a@test.com")))
        setScreen(dataState(contacts = contacts))

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTIONS_SHEET_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that bottom sheet send message invokes onContactClick`() {
        var receivedHandle: Long? = null
        val contacts = mapOf("A" to listOf(contact(11L, "Alice", email = "a@test.com")))
        setScreen(
            dataState(contacts = contacts),
            onContactClick = { receivedHandle = it },
        )

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_SEND_MESSAGE_TAG).performClick()
        composeTestRule.waitForIdle()
        assert(receivedHandle == 11L)
    }

    @Test
    fun `test that bottom sheet send file invokes onSendFileToContact with email`() {
        var receivedEmail: String? = null
        val contacts = mapOf("A" to listOf(contact(11L, "Alice", email = "a@test.com")))
        setScreen(
            dataState(contacts = contacts),
            onSendFileToContact = { receivedEmail = it },
        )

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_SEND_FILE_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_SEND_FILE_TAG).performClick()
        composeTestRule.waitForIdle()
        assert(receivedEmail == "a@test.com")
    }

    @Test
    fun `test that bottom sheet share contact invokes onShareContact with email and handle`() {
        var received: Pair<String, Long>? = null
        val contacts = mapOf("A" to listOf(contact(11L, "Alice", email = "a@test.com")))
        setScreen(
            dataState(contacts = contacts),
            onShareContact = { email, handle -> received = email to handle },
        )

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_SHARE_CONTACT_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_SHARE_CONTACT_TAG).performClick()
        composeTestRule.waitForIdle()
        assert(received == "a@test.com" to 11L)
    }

    @Test
    fun `test that bottom sheet stays open after state restoration`() {
        val contacts = mapOf("A" to listOf(contact(11L, "Alice", email = "a@test.com")))
        val restorationTester = setRestorableScreen(dataState(contacts = contacts))

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTIONS_SHEET_TAG).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(CONTACT_ACTIONS_SHEET_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that remove contact dialog stays open after state restoration`() {
        var removedEmail: String? = null
        val contacts = mapOf("A" to listOf(contact(11L, "Alice", email = "a@test.com")))
        val restorationTester = setRestorableScreen(
            dataState(contacts = contacts),
            onRemoveContact = { removedEmail = it },
        )

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_REMOVE_TAG).performClick()
        composeTestRule.onNodeWithTag(REMOVE_CONTACT_DIALOG_TAG).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(REMOVE_CONTACT_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove").performClick()
        composeTestRule.waitForIdle()
        assertThat(removedEmail).isEqualTo("a@test.com")
    }

    @Test
    fun `test that remove contact dialog is not shown when the contact is removed from state`() {
        var state by mutableStateOf<ContactListUiState>(
            dataState(contacts = mapOf("A" to listOf(contact(11L, "Alice"))))
        )
        composeTestRule.setContent { ContactListScreenUnderTest(state = state) }

        composeTestRule.onAllNodesWithTag("contact_item_view:more")[0].performClick()
        composeTestRule.onNodeWithTag(CONTACT_ACTION_REMOVE_TAG).performClick()
        composeTestRule.onNodeWithTag(REMOVE_CONTACT_DIALOG_TAG).assertIsDisplayed()

        state = dataState(contacts = emptyMap())

        composeTestRule.onNodeWithTag(REMOVE_CONTACT_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that search action toggles into search mode`() {
        setScreenInNavigationBar(topLevelNavKeyClass = ContactsNavKey::class)
        composeTestRule.onNode(searchActionMatcher).performClick()
        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun `test that no back button is shown when contacts is the navigation bar destination`() {
        setScreenInNavigationBar(topLevelNavKeyClass = ContactsNavKey::class)

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_DESCRIPTION)
            .assertDoesNotExist()
    }

    @Test
    fun `test that back button invokes onBackClick when another section is the navigation bar destination`() {
        var backClicked = false
        setScreenInNavigationBar(
            topLevelNavKeyClass = OtherSectionNavKey::class,
            onBackClick = { backClicked = true },
        )

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_DESCRIPTION).performClick()

        assertThat(backClicked).isTrue()
    }

    @Test
    fun `test that a back button is shown when hosted outside the main navigation display`() {
        setScreenInNavigationBar(topLevelNavKeyClass = null)

        composeTestRule.onNodeWithContentDescription(NAVIGATION_ICON_DESCRIPTION)
            .assertIsDisplayed()
    }

    @Test
    fun `test that typing in search input fires onSearchQueryChange with text`() {
        var lastQuery: String? = null
        setScreen(dataState(), onSearchQueryChange = { lastQuery = it })

        composeTestRule.onNode(searchActionMatcher).performClick()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("ali")
        composeTestRule.waitForIdle()

        assert(lastQuery == "ali")
    }

    /**
     * Matches the search action icon button in [mega.android.core.ui.components.toolbar.MegaSearchTopAppBar].
     * Both the action button and the search field's leading icon carry the "Search" content
     * description, so the [Role.Button] is used to single out the clickable action.
     */
    private val searchActionMatcher =
        hasContentDescription("Search") and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun setScreen(
        state: ContactListUiState,
        onSearchQueryChange: (String?) -> Unit = {},
        onContactClick: (Long) -> Unit = {},
        onContactInfoClick: (String) -> Unit = {},
        onAddContactClick: () -> Unit = {},
        onRequestsClick: () -> Unit = {},
        onGroupsClick: () -> Unit = {},
        onStartCall: (Long, Boolean) -> Unit = { _, _ -> },
        onSendFileToContact: (String) -> Unit = {},
        onShareContact: (String, Long) -> Unit = { _, _ -> },
        onRemoveContact: (String) -> Unit = {},
    ) {
        composeTestRule.setContent {
            ContactListScreenUnderTest(
                state = state,
                onSearchQueryChange = onSearchQueryChange,
                onContactClick = onContactClick,
                onContactInfoClick = onContactInfoClick,
                onAddContactClick = onAddContactClick,
                onRequestsClick = onRequestsClick,
                onGroupsClick = onGroupsClick,
                onStartCall = onStartCall,
                onSendFileToContact = onSendFileToContact,
                onShareContact = onShareContact,
                onRemoveContact = onRemoveContact,
            )
        }
    }

    private object OtherSectionNavKey : NavKey

    private fun setScreenInNavigationBar(
        topLevelNavKeyClass: KClass<out NavKey>?,
        onBackClick: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalTopLevelNavKeyClass provides topLevelNavKeyClass) {
                ContactListScreenUnderTest(state = dataState(), onBackClick = onBackClick)
            }
        }
    }

    private fun setRestorableScreen(
        state: ContactListUiState,
        onRemoveContact: (String) -> Unit = {},
    ): StateRestorationTester = StateRestorationTester(composeTestRule).apply {
        setContent {
            ContactListScreenUnderTest(state = state, onRemoveContact = onRemoveContact)
        }
    }

    @Composable
    private fun ContactListScreenUnderTest(
        state: ContactListUiState,
        onSearchQueryChange: (String?) -> Unit = {},
        onContactClick: (Long) -> Unit = {},
        onContactInfoClick: (String) -> Unit = {},
        onAddContactClick: () -> Unit = {},
        onRequestsClick: () -> Unit = {},
        onGroupsClick: () -> Unit = {},
        onStartCall: (Long, Boolean) -> Unit = { _, _ -> },
        onSendFileToContact: (String) -> Unit = {},
        onShareContact: (String, Long) -> Unit = { _, _ -> },
        onRemoveContact: (String) -> Unit = {},
        onBackClick: () -> Unit = {},
    ) {
        ContactListScreen(
            state = state,
            onSearchQueryChange = onSearchQueryChange,
            onContactClick = onContactClick,
            onContactInfoClick = onContactInfoClick,
            onAddContactClick = onAddContactClick,
            onRequestsClick = onRequestsClick,
            onGroupsClick = onGroupsClick,
            onStartCall = onStartCall,
            onSendFileToContact = onSendFileToContact,
            onShareContact = onShareContact,
            onRemoveContact = onRemoveContact,
            onChatEventConsumed = {},
            onCallEventConsumed = {},
            onMessageEventConsumed = {},
            onNavigateToChat = {},
            onStartCallTriggered = {},
            onBackClick = onBackClick,
        )
    }

    private fun dataState(
        contacts: Map<String, List<ContactItemUiState>> = mapOf("A" to listOf(contact(1L))),
        recentlyAddedContacts: ImmutableList<ContactItemUiState> = emptyList<ContactItemUiState>().toImmutableList(),
        incomingRequestCount: Int = 0,
    ) = ContactListUiState.Data(
        contacts = contacts,
        recentlyAddedContacts = recentlyAddedContacts,
        incomingRequestCount = incomingRequestCount,
        openChatEvent = consumed(),
        startCallEvent = consumed(),
        messageEvent = consumed(),
        storageOverQuotaEvent = consumed,
    )

    private fun contact(
        handle: Long,
        displayName: String = "Contact $handle",
        email: String = "$handle@test.com",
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
        email = email,
    )
}

private const val NAVIGATION_ICON_DESCRIPTION = "Navigation Icon"
