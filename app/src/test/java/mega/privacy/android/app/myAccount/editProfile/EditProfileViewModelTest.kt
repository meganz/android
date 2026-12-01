package mega.privacy.android.app.myAccount.editProfile

import android.graphics.Color
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.extensions.withCoroutineExceptions
import mega.privacy.android.app.presentation.editProfile.EditProfileViewModel
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.UserAccount
import mega.privacy.android.domain.entity.contacts.OnlineStatus
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.usecase.GetAccountDetailsUseCase
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.MonitorMyAvatarFile
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.domain.usecase.chat.GetCurrentUserStatusUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserFirstName
import mega.privacy.android.domain.usecase.contact.GetCurrentUserLastName
import mega.privacy.android.domain.usecase.contact.MonitorMyChatOnlineStatusUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.offline.HasOfflineFilesUseCase
import mega.privacy.android.domain.usecase.transfers.OngoingTransfersExistUseCase
import mega.privacy.android.feature.myaccount.presentation.editprofile.model.EditProfileDialog
import mega.privacy.android.feature_flags.AppFeatures
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.test.assertEquals

@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class EditProfileViewModelTest {

    private val getMyAvatarColorUseCase = mock<GetMyAvatarColorUseCase>()
    private val getMyAvatarFileUseCase = mock<GetMyAvatarFileUseCase>()
    private val hasOfflineFilesUseCase = mock<HasOfflineFilesUseCase>()
    private val ongoingTransfersExistUseCase = mock<OngoingTransfersExistUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorMyAvatarFile = mock<MonitorMyAvatarFile>()
    private val colorMyAvatar = Color.RED
    private val monitorMyAvatarFileFlow = MutableSharedFlow<File?>()
    private val firstName = "FirstName"
    private val getCurrentUserFirstName: GetCurrentUserFirstName = mock()
    private val lastName = "LastName"
    private val getCurrentUserLastName: GetCurrentUserLastName = mock()
    private lateinit var userUpdates: Channel<UserChanges>
    private val monitorUserUpdates: MonitorUserUpdates = mock()
    private val getAccountDetailsUseCase = mock<GetAccountDetailsUseCase>()
    private val getCurrentUserStatusUseCase = mock<GetCurrentUserStatusUseCase>()
    private val monitorMyChatOnlineStatusUseCase = mock<MonitorMyChatOnlineStatusUseCase>()
    private lateinit var myChatOnlineStatus: MutableSharedFlow<OnlineStatus>

    @BeforeEach
    fun setUp() {
        whenever(monitorMyAvatarFile()).thenReturn(monitorMyAvatarFileFlow)
        getMyAvatarColorUseCase.stub {
            on { invoke() }.doReturn(colorMyAvatar)
        }
        getMyAvatarFileUseCase.stub {
            on { invoke(any()) }.doReturn(null)
        }
        // Set up mocks for the use cases called in init
        hasOfflineFilesUseCase.stub {
            on { invoke() }.doReturn(false)
        }
        ongoingTransfersExistUseCase.stub {
            on { invoke() }.doReturn(false)
        }
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(AppFeatures.CloudExplorer) }.doReturn(false)
        }
        // Set up monitorUserUpdates mock
        userUpdates = Channel()
        whenever(monitorUserUpdates()).thenReturn(userUpdates.consumeAsFlow())
        reset(getAccountDetailsUseCase, getCurrentUserStatusUseCase, monitorMyChatOnlineStatusUseCase)
        stubAccount()
        getCurrentUserStatusUseCase.stub {
            onBlocking { invoke() }.doReturn(UserChatStatus.Invalid)
        }
        myChatOnlineStatus = MutableSharedFlow()
        whenever(monitorMyChatOnlineStatusUseCase()).thenReturn(myChatOnlineStatus)
    }

    private fun stubAccount(
        isBusinessAccount: Boolean = false,
        isMasterBusinessAccount: Boolean = false,
        accountType: AccountType = AccountType.FREE,
    ) {
        getAccountDetailsUseCase.stub {
            onBlocking { invoke(false) }.doReturn(
                UserAccount(
                    userId = null,
                    email = "email@example.com",
                    fullName = null,
                    isBusinessAccount = isBusinessAccount,
                    isMasterBusinessAccount = isMasterBusinessAccount,
                    accountTypeIdentifier = accountType,
                )
            )
        }
    }

    private fun createViewModel(
        firstNameValue: String? = firstName,
        lastNameValue: String? = lastName,
    ): EditProfileViewModel {
        // Create fresh mocks for each test to avoid conflicts
        val testGetCurrentUserFirstName = mock<GetCurrentUserFirstName>()
        val testGetCurrentUserLastName = mock<GetCurrentUserLastName>()

        // Set up the test mocks
        testGetCurrentUserFirstName.stub {
            on { invoke(false) }.doReturn(firstNameValue ?: "")
        }
        testGetCurrentUserLastName.stub {
            on { invoke(false) }.doReturn(lastNameValue ?: "")
        }

        return EditProfileViewModel(
            ioDispatcher = UnconfinedTestDispatcher(),
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getCurrentUserFirstName = testGetCurrentUserFirstName,
            getCurrentUserLastName = testGetCurrentUserLastName,
            monitorUserUpdates = monitorUserUpdates,
            hasOfflineFilesUseCase = hasOfflineFilesUseCase,
            ongoingTransfersExistUseCase = ongoingTransfersExistUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            getCurrentUserStatusUseCase = getCurrentUserStatusUseCase,
            monitorMyChatOnlineStatusUseCase = monitorMyChatOnlineStatusUseCase,
        )
    }

    @Test
    fun `when monitorMyAvatarFile emit new file then avatarFile is null`() =
        runTest {
            val testViewModel = createViewModel()
            monitorMyAvatarFileFlow.emit(null)
            testViewModel.state.test {
                val state = awaitItem()
                assertEquals(state.avatarColor, colorMyAvatar)
                assertEquals(state.avatarFile, null)
            }
        }

    @Test
    fun `when monitorMyAvatarFile emit new file then avatarFile is not null`() =
        runTest {
            val testViewModel = createViewModel()
            val file = mock<File>()
            monitorMyAvatarFileFlow.emit(file)
            testViewModel.state.test {
                val state = awaitItem()
                assertEquals(state.avatarColor, colorMyAvatar)
                assertEquals(state.avatarFile, file)
            }
        }

    @Test
    fun `test that avatarFileExists is true when the emitted avatar file exists`() = runTest {
        val testViewModel = createViewModel()
        monitorMyAvatarFileFlow.emit(mock<File> { on { exists() } doReturn true })
        testViewModel.state.test {
            assertThat(awaitItem().avatarFileExists).isTrue()
        }
    }

    @Test
    fun `test that avatarFileExists becomes false when the emitted avatar file does not exist`() =
        runTest {
            val testViewModel = createViewModel()
            monitorMyAvatarFileFlow.emit(mock<File> { on { exists() } doReturn true })
            testViewModel.state.test {
                assertThat(awaitItem().avatarFileExists).isTrue()
                monitorMyAvatarFileFlow.emit(mock<File> { on { exists() } doReturn false })
                assertThat(awaitItem().avatarFileExists).isFalse()
            }
        }

    @Test
    fun `test that avatarFileExists becomes false when the emitted avatar file is null`() =
        runTest {
            val testViewModel = createViewModel()
            monitorMyAvatarFileFlow.emit(mock<File> { on { exists() } doReturn true })
            testViewModel.state.test {
                assertThat(awaitItem().avatarFileExists).isTrue()
                monitorMyAvatarFileFlow.emit(null)
                assertThat(awaitItem().avatarFileExists).isFalse()
            }
        }

    @Test
    internal fun `test that an exception on get last name is not propagated`() =
        withCoroutineExceptions {
            runTest {
                val testViewModel = createViewModel()
                // Wait for initial state to be set
                testViewModel.state.test {
                    val initialState = awaitItem()
                    // Now set up the exception scenario
                    getCurrentUserLastName.stub {
                        on { invoke(any()) }.thenAnswer {
                            throw MegaException(
                                1,
                                "Get last name threw an exception"
                            )
                        }
                    }
                    userUpdates.send(UserChanges.Lastname)
                    // Wait for the next state update or timeout
                    awaitItem()
                }
            }
        }

    @Test
    internal fun `test that an exception on get first name is not propagated`() =
        withCoroutineExceptions {
            runTest {
                val testViewModel = createViewModel()
                // Wait for initial state to be set
                testViewModel.state.test {
                    val initialState = awaitItem()
                    // Now set up the exception scenario
                    getCurrentUserFirstName.stub {
                        on { invoke(true) }.thenAnswer {
                            throw MegaException(
                                1,
                                "Get first name threw an exception"
                            )
                        }
                    }
                    userUpdates.send(UserChanges.Firstname)
                    // Wait for the next state update or timeout
                    awaitItem()
                }
            }
        }

    @Test
    internal fun `test that offlineFilesExist is set correctly`() = runTest {
        val testViewModel = createViewModel()
        whenever(hasOfflineFilesUseCase()).thenReturn(true)

        testViewModel.checkOfflineFiles()

        testViewModel.state.test {
            assertThat(awaitItem().offlineFilesExist).isTrue()
        }
    }

    @Test
    internal fun `test that transfersExist is set correctly`() = runTest {
        val testViewModel = createViewModel()
        whenever(ongoingTransfersExistUseCase()).thenReturn(true)

        testViewModel.checkOngoingTransfers()

        testViewModel.state.test {
            assertThat(awaitItem().transfersExist).isTrue()
        }
    }

    @ParameterizedTest(name = "flag enabled: {0}")
    @ValueSource(booleans = [true, false])
    internal fun `test that isCloudExplorerEnabled matches the cloud explorer feature flag`(
        isEnabled: Boolean,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(AppFeatures.CloudExplorer)).thenReturn(isEnabled)

        val testViewModel = createViewModel()

        testViewModel.state.test {
            assertThat(awaitItem().isCloudExplorerEnabled).isEqualTo(isEnabled)
        }
    }

    @Test
    internal fun `test that first name returns correctly from use case`() = runTest {
        val expectedFirstName = "John"
        // Set up the mock before creating the ViewModel
        whenever(getCurrentUserFirstName(false)).thenReturn(expectedFirstName)

        // Create a new ViewModel instance with the updated mock
        val testViewModel = EditProfileViewModel(
            ioDispatcher = UnconfinedTestDispatcher(),
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getCurrentUserFirstName = getCurrentUserFirstName,
            getCurrentUserLastName = getCurrentUserLastName,
            monitorUserUpdates = monitorUserUpdates,
            hasOfflineFilesUseCase = hasOfflineFilesUseCase,
            ongoingTransfersExistUseCase = ongoingTransfersExistUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            getCurrentUserStatusUseCase = getCurrentUserStatusUseCase,
            monitorMyChatOnlineStatusUseCase = monitorMyChatOnlineStatusUseCase,
        )

        val result = testViewModel.getFirstName()

        assertThat(result).isEqualTo(expectedFirstName)
    }

    @Test
    internal fun `test that last name returns correctly from use case`() = runTest {
        val expectedLastName = "Doe"

        // Create a new ViewModel instance with the updated mock
        val testViewModel = createViewModel(lastNameValue = expectedLastName)

        val result = testViewModel.getLastName()

        assertThat(result).isEqualTo(expectedLastName)
    }

    @Test
    internal fun `test that first name handles empty string correctly`() = runTest {
        // Set up the mock before creating the ViewModel
        whenever(getCurrentUserFirstName(false)).thenReturn("")

        // Create a new ViewModel instance with the updated mock
        val testViewModel = EditProfileViewModel(
            ioDispatcher = UnconfinedTestDispatcher(),
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getCurrentUserFirstName = getCurrentUserFirstName,
            getCurrentUserLastName = getCurrentUserLastName,
            monitorUserUpdates = monitorUserUpdates,
            hasOfflineFilesUseCase = hasOfflineFilesUseCase,
            ongoingTransfersExistUseCase = ongoingTransfersExistUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            getCurrentUserStatusUseCase = getCurrentUserStatusUseCase,
            monitorMyChatOnlineStatusUseCase = monitorMyChatOnlineStatusUseCase,
        )

        val result = testViewModel.getFirstName()

        assertThat(result).isEmpty()
    }

    @Test
    internal fun `test that last name handles empty string correctly`() = runTest {
        // Create a new ViewModel instance with the updated mock
        val testViewModel = createViewModel(lastNameValue = "")

        val result = testViewModel.getLastName()

        assertThat(result).isEmpty()
    }

    @Test
    internal fun `test that first name handles null correctly`() = runTest {
        // Set up the mock before creating the ViewModel
        whenever(getCurrentUserFirstName(false)).thenReturn(null)

        // Create a new ViewModel instance with the updated mock
        val testViewModel = EditProfileViewModel(
            ioDispatcher = UnconfinedTestDispatcher(),
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getCurrentUserFirstName = getCurrentUserFirstName,
            getCurrentUserLastName = getCurrentUserLastName,
            monitorUserUpdates = monitorUserUpdates,
            hasOfflineFilesUseCase = hasOfflineFilesUseCase,
            ongoingTransfersExistUseCase = ongoingTransfersExistUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            getCurrentUserStatusUseCase = getCurrentUserStatusUseCase,
            monitorMyChatOnlineStatusUseCase = monitorMyChatOnlineStatusUseCase,
        )

        val result = testViewModel.getFirstName()

        assertThat(result).isEmpty()
    }

    @Test
    internal fun `test that last name handles null correctly`() = runTest {
        // Create a new ViewModel instance with null value
        val testViewModel = createViewModel(lastNameValue = null)

        val result = testViewModel.getLastName()

        assertThat(result).isEmpty()
    }

    @Test
    internal fun `test that first name with 40 characters is handled correctly`() = runTest {
        val firstName40Chars = "a".repeat(40)
        // Set up the mock before creating the ViewModel
        whenever(getCurrentUserFirstName(false)).thenReturn(firstName40Chars)

        // Create a new ViewModel instance with the updated mock
        val testViewModel = EditProfileViewModel(
            ioDispatcher = UnconfinedTestDispatcher(),
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getCurrentUserFirstName = getCurrentUserFirstName,
            getCurrentUserLastName = getCurrentUserLastName,
            monitorUserUpdates = monitorUserUpdates,
            hasOfflineFilesUseCase = hasOfflineFilesUseCase,
            ongoingTransfersExistUseCase = ongoingTransfersExistUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            getCurrentUserStatusUseCase = getCurrentUserStatusUseCase,
            monitorMyChatOnlineStatusUseCase = monitorMyChatOnlineStatusUseCase,
        )

        val result = testViewModel.getFirstName()

        assertThat(result).isEqualTo(firstName40Chars)
        assertThat(result.length).isEqualTo(40)
    }

    @Test
    internal fun `test that last name with 40 characters is handled correctly`() = runTest {
        val lastName40Chars = "b".repeat(40)

        // Create a new ViewModel instance with the updated mock
        val testViewModel = createViewModel(lastNameValue = lastName40Chars)

        val result = testViewModel.getLastName()

        assertThat(result).isEqualTo(lastName40Chars)
        assertThat(result.length).isEqualTo(40)
    }

    @Test
    internal fun `test that first name with unicode characters is handled correctly`() = runTest {
        val unicodeFirstName = "José-María"
        // Set up the mock before creating the ViewModel
        whenever(getCurrentUserFirstName(false)).thenReturn(unicodeFirstName)

        // Create a new ViewModel instance with the updated mock
        val testViewModel = EditProfileViewModel(
            ioDispatcher = UnconfinedTestDispatcher(),
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getCurrentUserFirstName = getCurrentUserFirstName,
            getCurrentUserLastName = getCurrentUserLastName,
            monitorUserUpdates = monitorUserUpdates,
            hasOfflineFilesUseCase = hasOfflineFilesUseCase,
            ongoingTransfersExistUseCase = ongoingTransfersExistUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            getCurrentUserStatusUseCase = getCurrentUserStatusUseCase,
            monitorMyChatOnlineStatusUseCase = monitorMyChatOnlineStatusUseCase,
        )

        val result = testViewModel.getFirstName()

        assertThat(result).isEqualTo(unicodeFirstName)
    }

    @Test
    internal fun `test that canEditNameAndEmail is false when the account is a business sub-user`() =
        runTest {
            stubAccount(isBusinessAccount = true, accountType = AccountType.BUSINESS)

            createViewModel().state.test {
                assertThat(awaitItem().canEditNameAndEmail).isFalse()
            }
        }

    @Test
    internal fun `test that canEditNameAndEmail is true when the account is a business administrator`() =
        runTest {
            stubAccount(
                isBusinessAccount = true,
                isMasterBusinessAccount = true,
                accountType = AccountType.BUSINESS,
            )

            createViewModel().state.test {
                assertThat(awaitItem().canEditNameAndEmail).isTrue()
            }
        }

    @Test
    internal fun `test that canEditNameAndEmail is true when the account is a pro flexi account`() =
        runTest {
            stubAccount(isBusinessAccount = true, accountType = AccountType.PRO_FLEXI)

            createViewModel().state.test {
                assertThat(awaitItem().canEditNameAndEmail).isTrue()
            }
        }

    @Test
    internal fun `test that canEditNameAndEmail is true when getAccountDetailsUseCase fails`() =
        runTest {
            getAccountDetailsUseCase.stub {
                onBlocking { invoke(false) }.thenAnswer { throw MegaException(1, "error") }
            }

            createViewModel().state.test {
                assertThat(awaitItem().canEditNameAndEmail).isTrue()
            }
        }

    @Test
    internal fun `test that userChatStatus is set from getCurrentUserStatusUseCase`() = runTest {
        getCurrentUserStatusUseCase.stub {
            onBlocking { invoke() }.doReturn(UserChatStatus.Busy)
        }

        createViewModel().state.test {
            assertThat(awaitItem().userChatStatus).isEqualTo(UserChatStatus.Busy)
        }
    }

    @Test
    internal fun `test that userChatStatus is updated when monitorMyChatOnlineStatusUseCase emits`() =
        runTest {
            val testViewModel = createViewModel()

            myChatOnlineStatus.emit(
                OnlineStatus(userHandle = 1L, status = UserChatStatus.Away, inProgress = false)
            )

            testViewModel.state.test {
                assertThat(awaitItem().userChatStatus).isEqualTo(UserChatStatus.Away)
            }
        }

    @Test
    internal fun `test that showDialog sets the dialog and dismissDialog clears it`() = runTest {
        val testViewModel = createViewModel()

        testViewModel.showDialog(EditProfileDialog.RemovePhoneNumber(isModify = true))
        assertThat(testViewModel.state.value.dialog)
            .isEqualTo(EditProfileDialog.RemovePhoneNumber(isModify = true))

        testViewModel.dismissDialog()
        assertThat(testViewModel.state.value.dialog).isNull()
    }

    @Test
    internal fun `test that last name with unicode characters is handled correctly`() = runTest {
        val unicodeLastName = "Müller-Schmidt"

        // Create a new ViewModel instance with the updated mock
        val testViewModel = createViewModel(lastNameValue = unicodeLastName)

        val result = testViewModel.getLastName()

        assertThat(result).isEqualTo(unicodeLastName)
    }
}

