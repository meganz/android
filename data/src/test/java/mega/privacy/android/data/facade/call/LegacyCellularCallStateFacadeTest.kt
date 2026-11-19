package mega.privacy.android.data.facade.call

import android.content.Context
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@Suppress("DEPRECATION")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LegacyCellularCallStateFacadeTest {

    private lateinit var underTest: LegacyCellularCallStateFacade

    private val context = mock<Context>()
    private val telephonyManager = mock<TelephonyManager>()

    @BeforeEach
    fun setUp() {
        reset(context, telephonyManager)
        whenever(context.getSystemService(TelephonyManager::class.java))
            .thenReturn(telephonyManager)
        underTest = LegacyCellularCallStateFacade(
            context = context,
            mainDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that monitorIsCellularCallInProgress emits the call states`() = runTest {
        underTest.monitorIsCellularCallInProgress().test {
            val listener = captureListener()

            listener.onCallStateChanged(TelephonyManager.CALL_STATE_IDLE, null)
            assertThat(awaitItem()).isFalse()

            listener.onCallStateChanged(TelephonyManager.CALL_STATE_RINGING, null)
            listener.onCallStateChanged(TelephonyManager.CALL_STATE_OFFHOOK, null)
            assertThat(awaitItem()).isTrue()

            listener.onCallStateChanged(TelephonyManager.CALL_STATE_IDLE, null)
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that monitorIsCellularCallInProgress stops listening when the collection stops`() =
        runTest {
            lateinit var listener: PhoneStateListener
            underTest.monitorIsCellularCallInProgress().test {
                listener = captureListener()
                cancelAndIgnoreRemainingEvents()
            }

            verify(telephonyManager).listen(listener, PhoneStateListener.LISTEN_NONE)
        }

    @Test
    fun `test that monitorIsCellularCallInProgress emits false when the device has no telephony`() =
        runTest {
            whenever(context.getSystemService(TelephonyManager::class.java)).thenReturn(null)

            underTest.monitorIsCellularCallInProgress().test {
                assertThat(awaitItem()).isFalse()
                awaitComplete()
            }
        }

    private fun captureListener(): PhoneStateListener {
        val captor = argumentCaptor<PhoneStateListener>()
        verify(telephonyManager).listen(captor.capture(), eq(PhoneStateListener.LISTEN_CALL_STATE))
        return captor.firstValue
    }
}
