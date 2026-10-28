package mega.privacy.android.feature.myaccount.presentation.settings.mapper

import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.UserAccount
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.feature.myaccount.presentation.settings.model.MyAccountSettingsItemUiState
import mega.privacy.android.shared.account.presentation.mapper.AvatarContentMapper
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

class MyAccountSettingsItemUiStateMapperTest {
    private lateinit var underTest: MyAccountSettingsItemUiStateMapper

    private val avatarContentMapper = mock<AvatarContentMapper>()

    private val avatarContent = TextAvatarContent(
        avatarText = "J",
        backgroundColor = 1,
        showBorder = false,
        textSize = 18.sp,
    )

    @BeforeEach
    fun setUp() = runTest {
        whenever(avatarContentMapper(anyOrNull(), anyOrNull(), any(), any(), any()))
            .thenReturn(avatarContent)
        underTest = MyAccountSettingsItemUiStateMapper(
            avatarContentMapper = avatarContentMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(avatarContentMapper)
    }

    @Test
    fun `test that invoke returns null when the user id is null`() = runTest {
        val result = underTest(
            userAccount = createUserAccount(userId = null),
            avatarFile = null,
            avatarColor = 0,
        )

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke maps the full name and email`() = runTest {
        val result = underTest(
            userAccount = createUserAccount(fullName = "John Doe", email = "john@mega.nz"),
            avatarFile = null,
            avatarColor = 0,
        )

        assertThat(result).isEqualTo(
            MyAccountSettingsItemUiState.Data(
                name = "John Doe",
                email = "john@mega.nz",
                avatarContent = avatarContent,
            )
        )
    }

    @Test
    fun `test that invoke uses the email as name when the full name is null`() = runTest {
        val result = underTest(
            userAccount = createUserAccount(fullName = null, email = "john@mega.nz"),
            avatarFile = null,
            avatarColor = 0,
        )

        assertThat(result?.name).isEqualTo("john@mega.nz")
    }

    @Test
    fun `test that invoke uses the email as name when the full name is blank`() = runTest {
        val result = underTest(
            userAccount = createUserAccount(fullName = " ", email = "john@mega.nz"),
            avatarFile = null,
            avatarColor = 0,
        )

        assertThat(result?.name).isEqualTo("john@mega.nz")
    }

    @Test
    fun `test that invoke maps the avatar from the name, file and color`() = runTest {
        val avatarFile = File("avatar.jpg")

        underTest(
            userAccount = createUserAccount(fullName = "John Doe"),
            avatarFile = avatarFile,
            avatarColor = 42,
        )

        verify(avatarContentMapper).invoke(
            fullName = "John Doe",
            localFile = avatarFile,
            showBorder = false,
            textSize = 18.sp,
            backgroundColor = 42,
        )
    }

    private fun createUserAccount(
        userId: UserId? = UserId(1L),
        email: String = "john@mega.nz",
        fullName: String? = "John Doe",
    ) = UserAccount(
        userId = userId,
        email = email,
        fullName = fullName,
        isBusinessAccount = false,
        isMasterBusinessAccount = false,
        accountTypeIdentifier = null,
    )
}
