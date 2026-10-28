package mega.privacy.android.feature.myaccount.presentation.settings

import androidx.compose.ui.unit.sp
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.UserAccount
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.usecase.GetAccountDetailsUseCase
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.MonitorMyAvatarFile
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.feature.myaccount.presentation.settings.mapper.MyAccountSettingsItemUiStateMapper
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
class MyAccountSettingsItemViewModelTest {
    private lateinit var underTest: MyAccountSettingsItemViewModel

    private val getAccountDetailsUseCase = mock<GetAccountDetailsUseCase>()
    private val monitorUserUpdates = mock<MonitorUserUpdates>()
    private val monitorMyAvatarFile = mock<MonitorMyAvatarFile>()
    private val getMyAvatarFileUseCase = mock<GetMyAvatarFileUseCase>()
    private val getMyAvatarColorUseCase = mock<GetMyAvatarColorUseCase>()
    private val myAccountSettingsItemUiStateMapper = mock<MyAccountSettingsItemUiStateMapper>()

    private val userAccount = UserAccount(
        userId = UserId(1L),
        email = "john@mega.nz",
        fullName = "John Doe",
        isBusinessAccount = false,
        isMasterBusinessAccount = false,
        accountTypeIdentifier = null,
    )

    private val data = MyAccountSettingsItemUiState.Data(
        name = "John Doe",
        email = "john@mega.nz",
        avatarContent = TextAvatarContent(
            avatarText = "J",
            backgroundColor = 0,
            showBorder = false,
            textSize = 18.sp,
        ),
    )

    @BeforeEach
    fun setUp() {
        getAccountDetailsUseCase.stub {
            onBlocking { invoke(any()) } doReturn userAccount
        }
        monitorUserUpdates.stub {
            on { invoke() } doReturn flow { awaitCancellation() }
        }
        monitorMyAvatarFile.stub {
            on { invoke() } doReturn flow { awaitCancellation() }
        }
        getMyAvatarFileUseCase.stub {
            onBlocking { invoke(any()) } doReturn null
        }
        getMyAvatarColorUseCase.stub {
            onBlocking { invoke() } doReturn 0
        }
        myAccountSettingsItemUiStateMapper.stub {
            onBlocking { invoke(any(), anyOrNull(), any()) } doReturn data
        }
        underTest = MyAccountSettingsItemViewModel(
            getAccountDetailsUseCase = getAccountDetailsUseCase,
            monitorUserUpdates = monitorUserUpdates,
            monitorMyAvatarFile = monitorMyAvatarFile,
            getMyAvatarFileUseCase = getMyAvatarFileUseCase,
            getMyAvatarColorUseCase = getMyAvatarColorUseCase,
            myAccountSettingsItemUiStateMapper = myAccountSettingsItemUiStateMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getAccountDetailsUseCase,
            monitorUserUpdates,
            monitorMyAvatarFile,
            getMyAvatarFileUseCase,
            getMyAvatarColorUseCase,
            myAccountSettingsItemUiStateMapper,
        )
    }

    @Test
    fun `test that initial state is Loading`() = runTest {
        getAccountDetailsUseCase.stub {
            onBlocking { invoke(any()) } doSuspendableAnswer { awaitCancellation() }
        }

        assertThat(underTest.uiState.value).isEqualTo(MyAccountSettingsItemUiState.Loading)
    }

    @Test
    fun `test that uiState emits Data from the mapper when the account details load`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState()).isEqualTo(data)
        }
    }

    @Test
    fun `test that uiState stays Loading when the mapper returns null`() = runTest {
        myAccountSettingsItemUiStateMapper.stub {
            onBlocking { invoke(any(), anyOrNull(), any()) } doReturn null
        }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(MyAccountSettingsItemUiState.Loading)
            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState stays Loading when the account details fail to load`() = runTest {
        getAccountDetailsUseCase.stub {
            onBlocking { invoke(any()) } doSuspendableAnswer { throw RuntimeException() }
        }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(MyAccountSettingsItemUiState.Loading)
            expectNoEvents()
        }
    }

    @Test
    fun `test that the mapper receives the cached and then the refreshed avatar file`() = runTest {
        val cachedFile = File("cached.jpg")
        val refreshedFile = File("refreshed.jpg")
        getMyAvatarFileUseCase.stub {
            onBlocking { invoke(false) } doReturn cachedFile
            onBlocking { invoke(true) } doReturn refreshedFile
        }
        getMyAvatarColorUseCase.stub {
            onBlocking { invoke() } doReturn 42
        }

        underTest.uiState.test {
            awaitDataState()
            cancelAndIgnoreRemainingEvents()
        }

        verify(myAccountSettingsItemUiStateMapper).invoke(userAccount, cachedFile, 42)
        verify(myAccountSettingsItemUiStateMapper).invoke(userAccount, refreshedFile, 42)
    }

    @Test
    fun `test that the account details are reloaded when the user name changes`() = runTest {
        val userUpdates = MutableSharedFlow<UserChanges>()
        monitorUserUpdates.stub {
            on { invoke() } doReturn userUpdates
        }

        underTest.uiState.test {
            awaitDataState()
            userUpdates.emit(UserChanges.Lastname)
            cancelAndIgnoreRemainingEvents()
        }

        verify(getAccountDetailsUseCase, times(2)).invoke(false)
    }

    @Test
    fun `test that the account details are not reloaded when another user attribute changes`() =
        runTest {
            val userUpdates = MutableSharedFlow<UserChanges>()
            monitorUserUpdates.stub {
                on { invoke() } doReturn userUpdates
            }

            underTest.uiState.test {
                awaitDataState()
                userUpdates.emit(UserChanges.Country)
                cancelAndIgnoreRemainingEvents()
            }

            verify(getAccountDetailsUseCase, times(1)).invoke(false)
        }

    private suspend fun ReceiveTurbine<MyAccountSettingsItemUiState>.awaitDataState(): MyAccountSettingsItemUiState.Data {
        var item = awaitItem()
        while (item !is MyAccountSettingsItemUiState.Data) {
            item = awaitItem()
        }
        return item
    }
}
