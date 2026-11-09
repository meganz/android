package mega.privacy.android.domain.usecase.contact

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.contacts.ContactData
import mega.privacy.android.domain.entity.contacts.ContactItem
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.entity.user.UserUpdate
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.domain.repository.ContactsRepository
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ApplyContactUpdatesUseCaseTest {
    private val repository = mock<ContactsRepository>()
    private val userId = UserId(123456L)
    private val ownUserId = UserId(654321L)
    private lateinit var userUpdate: UserUpdate
    private val mockContactData = ContactData(
        alias = "Iron Man",
        avatarUri = "https://avatar.uri.com",
        fullName = "Tony Stark",
        userVisibility = UserVisibility.Unknown,
    )
    private val contactItem = ContactItem(
        handle = 123456,
        email = "test@gmail.com",
        contactData = mockContactData,
        defaultAvatarColor = "red",
        visibility = UserVisibility.Visible,
        timestamp = 123456789,
        areCredentialsVerified = true,
        status = UserChatStatus.Online,
        lastSeen = 0,
        chatroomId = null,
    )
    private val underTest = ApplyContactUpdatesUseCase(repository)


    @Test
    fun `test that avatar is updated when avatar update is received`() = runTest {
        userUpdate = UserUpdate(changes = mapOf(userId to listOf(UserChanges.Avatar)), emailMap = emptyMap())
        whenever(repository.deleteAvatar(any())).thenReturn(null)
        whenever(repository.getAvatarUri(any())).thenReturn("FileUri")
        val contact = underTest(contactItem, userUpdate)
        assertEquals(contact.email, contactItem.email)
        assertEquals("FileUri", contact.contactData.avatarUri)
    }

    @Test
    fun `test that full name is updated when first name update is received`() = runTest {
        userUpdate = UserUpdate(changes = mapOf(userId to listOf(UserChanges.Firstname)), emailMap = emptyMap())
        whenever(repository.getUserFullName(any(), any())).thenReturn("Tony Stark New")
        val contact = underTest(contactItem, userUpdate)
        assertEquals(contact.email, contactItem.email)
        assertEquals("Tony Stark New", contact.contactData.fullName)
    }

    @Test
    fun `test that full name is updated when last name update is received`() = runTest {
        userUpdate = UserUpdate(changes = mapOf(userId to listOf(UserChanges.Lastname)), emailMap = emptyMap())
        whenever(repository.getUserFullName(any(), any())).thenReturn("Tony Stark New")
        val contact = underTest(contactItem, userUpdate)
        assertEquals(contact.email, contactItem.email)
        assertEquals("Tony Stark New", contact.contactData.fullName)
    }

    @Test
    fun `test that nick name is updated when nick name update is received`() = runTest {
        userUpdate = UserUpdate(changes = mapOf(userId to listOf(UserChanges.Alias)), emailMap = emptyMap())
        whenever(repository.getUserAlias(any())).thenReturn("Nick Name")
        val contact = underTest(contactItem, userUpdate)
        assertEquals(contact.email, contactItem.email)
        assertEquals("Nick Name", contact.contactData.alias)
    }

    @Test
    fun `test that nick name is updated when nick name update is received as part of a bigger list`() =
        runTest {
            userUpdate = UserUpdate(
                changes = mapOf(
                    userId to listOf(
                        UserChanges.Alias,
                        UserChanges.Visibility(UserVisibility.Visible)
                    )
                ), emailMap = emptyMap()
            )
            whenever(repository.getUserAlias(any())).thenReturn("Nick Name")
            val contact = underTest(contactItem, userUpdate)
            assertEquals(contact.email, contactItem.email)
            assertEquals("Nick Name", contact.contactData.alias)
        }

    @Test
    fun `test that email is updated when email update is received`() = runTest {
        userUpdate = UserUpdate(changes = mapOf(userId to listOf(UserChanges.Email)), emailMap = emptyMap())
        whenever(repository.getUserEmail(any(), any())).thenReturn("updated@gmail.com")
        val contact = underTest(contactItem, userUpdate)
        assertEquals("updated@gmail.com", contact.email)
    }

    @Test
    fun `test that credentials are not verified when authentication update is received for own user after reset`() =
        runTest {
            userUpdate = UserUpdate(
                changes = mapOf(ownUserId to listOf(UserChanges.AuthenticationInformation)),
                emailMap = emptyMap(),
            )
            whenever(repository.areCredentialsVerified(contactItem.email)).thenReturn(false)
            val contact = underTest(contactItem, userUpdate)
            assertFalse(contact.areCredentialsVerified)
        }

    @Test
    fun `test that credentials are verified when authentication update is received for own user after mark as verified`() =
        runTest {
            userUpdate = UserUpdate(
                changes = mapOf(ownUserId to listOf(UserChanges.AuthenticationInformation)),
                emailMap = emptyMap(),
            )
            whenever(repository.areCredentialsVerified(contactItem.email)).thenReturn(true)
            val contact = underTest(contactItem.copy(areCredentialsVerified = false), userUpdate)
            assertTrue(contact.areCredentialsVerified)
        }

    @Test
    fun `test that credentials are not checked when update has no authentication change`() =
        runTest {
            userUpdate = UserUpdate(
                changes = mapOf(ownUserId to listOf(UserChanges.Alias)),
                emailMap = emptyMap(),
            )
            underTest(contactItem, userUpdate)
            verify(repository, never()).areCredentialsVerified(any())
        }
}
