package mega.privacy.android.feature.auth.presentation.accountswitch.view

import androidx.activity.ComponentActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.feature.auth.presentation.accountswitch.model.RegisteredAccountItem
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(AndroidJUnit4::class)
class SwitchAccountBottomSheetTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val currentAccount = RegisteredAccountItem(
        handle = CURRENT_HANDLE,
        displayName = "Current",
        email = "current@example.com",
        avatar = TextAvatarContent(avatarText = "C", backgroundColor = 0),
    )

    private val otherAccount = RegisteredAccountItem(
        handle = OTHER_HANDLE,
        displayName = "Other",
        email = "other@example.com",
        avatar = TextAvatarContent(avatarText = "O", backgroundColor = 0),
    )

    private val onAccountSelected = mock<(String) -> Unit>()
    private val onRemoveAccountClicked = mock<(String) -> Unit>()
    private val onAddNewAccountClicked = mock<() -> Unit>()

    private fun setContent(
        accounts: State<ImmutableList<RegisteredAccountItem>> = mutableStateOf(
            persistentListOf(currentAccount, otherAccount)
        ),
        currentAccountHandle: String? = CURRENT_HANDLE,
        isLoading: Boolean = false,
        switchingAccountHandle: String? = null,
        isRemoveAccountEnabled: Boolean = true,
    ) {
        composeRule.setContent {
            SwitchAccountBottomSheet(
                accounts = accounts.value,
                currentAccountHandle = currentAccountHandle,
                isLoading = isLoading,
                switchingAccountHandle = switchingAccountHandle,
                isRemoveAccountEnabled = isRemoveAccountEnabled,
                onAccountSelected = onAccountSelected,
                onRemoveAccountClicked = onRemoveAccountClicked,
                onAddNewAccountClicked = onAddNewAccountClicked,
                onDismissSheet = {},
            )
        }
    }

    private fun enterEditMode() {
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).performClick()
    }

    @Test
    fun `test that the sheet does not show remove buttons when it is not in edit mode`() {
        setContent()

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertIsDisplayed()
        composeRule.onNodeWithTag(removeTag(OTHER_HANDLE)).assertDoesNotExist()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT)
            .assertIsEnabled()
    }

    @Test
    fun `test that the edit button is not shown when remove account is disabled`() {
        setContent(isRemoveAccountEnabled = false)

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertDoesNotExist()
    }

    @Test
    fun `test that the edit button is not shown when only the current account is registered`() {
        setContent(accounts = mutableStateOf(persistentListOf(currentAccount)))

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertDoesNotExist()
    }

    @Test
    fun `test that the edit button is not shown when the current account handle is null`() {
        setContent(currentAccountHandle = null)

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertDoesNotExist()
    }

    @Test
    fun `test that edit mode shows the remove button for the other accounts only`() {
        setContent()

        enterEditMode()

        composeRule.onNodeWithTag(removeTag(OTHER_HANDLE)).assertIsDisplayed()
        composeRule.onNodeWithTag(removeTag(CURRENT_HANDLE)).assertDoesNotExist()
    }

    @Test
    fun `test that edit mode disables the current account and add new account rows`() {
        setContent()

        enterEditMode()

        composeRule.onNodeWithTag(accountTag(CURRENT_HANDLE)).assertIsNotEnabled()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT)
            .assertIsNotEnabled()
    }

    @Test
    fun `test that edit mode does not mark the other account rows as disabled`() {
        setContent()

        enterEditMode()

        composeRule.onNodeWithTag(accountTag(OTHER_HANDLE))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun `test that a click on an account row does not switch account when in edit mode`() {
        setContent()

        enterEditMode()
        composeRule.onNodeWithTag(accountTag(OTHER_HANDLE)).performClick()

        verify(onAccountSelected, never()).invoke(any())
    }

    @Test
    fun `test that a click on the remove button calls onRemoveAccountClicked with the handle`() {
        setContent()

        enterEditMode()
        composeRule.onNodeWithTag(removeTag(OTHER_HANDLE)).performClick()

        verify(onRemoveAccountClicked).invoke(OTHER_HANDLE)
    }

    @Test
    fun `test that the close button exits edit mode`() {
        setContent()

        enterEditMode()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.CLOSE_EDIT).performClick()

        composeRule.onNodeWithTag(removeTag(OTHER_HANDLE)).assertDoesNotExist()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertIsDisplayed()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT)
            .assertIsEnabled()
    }

    @Test
    fun `test that edit mode ends when no account can be removed`() {
        val accounts = mutableStateOf<ImmutableList<RegisteredAccountItem>>(
            persistentListOf(currentAccount, otherAccount)
        )
        setContent(accounts = accounts)

        enterEditMode()
        accounts.value = persistentListOf(currentAccount)
        composeRule.waitForIdle()
        accounts.value = persistentListOf(currentAccount, otherAccount)

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertIsDisplayed()
        composeRule.onNodeWithTag(removeTag(OTHER_HANDLE)).assertDoesNotExist()
    }

    @Test
    fun `test that a click on an account row calls onAccountSelected when not in edit mode`() {
        setContent()

        composeRule.onNodeWithTag(accountTag(OTHER_HANDLE)).performClick()

        verify(onAccountSelected).invoke(OTHER_HANDLE)
    }

    @Test
    fun `test that a click on the add new account row calls onAddNewAccountClicked`() {
        setContent()

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT).performClick()

        verify(onAddNewAccountClicked).invoke()
    }

    @Test
    fun `test that the rows and the edit button do not respond when a switch is in progress`() {
        setContent(switchingAccountHandle = OTHER_HANDLE)

        composeRule.onNodeWithTag(accountTag(CURRENT_HANDLE)).performClick()
        composeRule.onNodeWithTag(accountTag(OTHER_HANDLE)).performClick()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT).performClick()

        verify(onAccountSelected, never()).invoke(any())
        verify(onAddNewAccountClicked, never()).invoke()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertIsNotEnabled()
    }

    @Test
    fun `test that the progress indicator is shown only on the row of the account being switched to`() {
        setContent(switchingAccountHandle = OTHER_HANDLE)

        composeRule.onNodeWithTag(progressTag(OTHER_HANDLE), useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(progressTag(CURRENT_HANDLE), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that no progress indicator is shown when no switch is in progress`() {
        setContent()

        composeRule.onNodeWithTag(progressTag(OTHER_HANDLE), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the placeholder rows are shown instead of the accounts while loading`() {
        setContent(isLoading = true)

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.LOADING).assertIsDisplayed()
        composeRule.onNodeWithTag(accountTag(CURRENT_HANDLE)).assertDoesNotExist()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.ADD_NEW_ACCOUNT)
            .assertDoesNotExist()
        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.EDIT).assertDoesNotExist()
    }

    @Test
    fun `test that the accounts are shown and the placeholder rows are not shown when loaded`() {
        setContent()

        composeRule.onNodeWithTag(SwitchAccountBottomSheetTestTags.LOADING).assertDoesNotExist()
        composeRule.onNodeWithTag(accountTag(CURRENT_HANDLE)).assertIsDisplayed()
    }

    @Test
    fun `test that the email is shown once when the account has no name`() {
        val accountWithoutName = otherAccount.copy(displayName = "other@example.com")
        setContent(accounts = mutableStateOf(persistentListOf(currentAccount, accountWithoutName)))

        // The test searches the unmerged tree, because in the merged tree the row is one node
        // that contains both texts.
        composeRule.onAllNodesWithText("other@example.com", useUnmergedTree = true)
            .assertCountEquals(1)
    }

    private fun accountTag(handle: String) = SwitchAccountBottomSheetTestTags.accountItem(handle)

    private fun removeTag(handle: String) = SwitchAccountBottomSheetTestTags.removeAccount(handle)

    private fun progressTag(handle: String) =
        SwitchAccountBottomSheetTestTags.switchingProgress(handle)

    companion object {
        private const val CURRENT_HANDLE = "1"
        private const val OTHER_HANDLE = "2"
    }
}
