package mega.privacy.android.shared.account.accountswitch

import android.content.Context
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.navigation.MegaNavigator
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AccountSwitchLauncherTest {

    private lateinit var underTest: AccountSwitchLauncher
    private lateinit var pendingAccountSwitch: PendingAccountSwitch

    private val context = mock<Context>()
    private val megaNavigator = mock<MegaNavigator>()
    private val isConnectedToInternetUseCase = mock<IsConnectedToInternetUseCase>()

    @BeforeEach
    fun setUp() {
        reset(megaNavigator, isConnectedToInternetUseCase)
        pendingAccountSwitch = PendingAccountSwitch()
        underTest = AccountSwitchLauncher(
            context = context,
            pendingAccountSwitch = pendingAccountSwitch,
            megaNavigator = megaNavigator,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
        )
    }

    @Test
    fun `test that launch records the target and restarts when the device is online`() {
        whenever(isConnectedToInternetUseCase()).thenReturn(true)

        assertThat(underTest.launch(session = SESSION, userId = USER_ID)).isTrue()

        assertThat(pendingAccountSwitch.consume())
            .isEqualTo(PendingAccountSwitch.Target(session = SESSION, userId = USER_ID))
        verify(megaNavigator).restartMegaActivity(context)
    }

    @Test
    fun `test that launch does not record the target or restart when the device is offline`() {
        whenever(isConnectedToInternetUseCase()).thenReturn(false)

        assertThat(underTest.launch(session = SESSION, userId = USER_ID)).isFalse()

        assertThat(pendingAccountSwitch.peek()).isNull()
        verify(megaNavigator, never()).restartMegaActivity(any())
    }

    private companion object {
        const val SESSION = "session"
        val USER_ID = UserId(1L)
    }
}
