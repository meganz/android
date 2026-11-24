package mega.privacy.android.app.monitoring

import com.google.firebase.crashlytics.FirebaseCrashlytics
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FirebaseCrashReporterTest {

    private val crashlytics = mock<FirebaseCrashlytics>()

    private val underTest = FirebaseCrashReporter(crashlytics, isDebugBuildType = false)

    @BeforeEach
    fun resetMocks() {
        reset(crashlytics)
    }

    @Test
    fun `test that report records the exception when collection is disabled`() {
        val exception = RuntimeException()
        whenever(crashlytics.isCrashlyticsCollectionEnabled).thenReturn(false)

        underTest.report(exception)

        verify(crashlytics).recordException(exception)
    }

    @Test
    fun `test that report does not send unsent reports when collection is disabled`() {
        whenever(crashlytics.isCrashlyticsCollectionEnabled).thenReturn(false)

        underTest.report(RuntimeException())

        verify(crashlytics, never()).sendUnsentReports()
    }

    @Test
    fun `test that report sends unsent reports when collection is enabled`() {
        whenever(crashlytics.isCrashlyticsCollectionEnabled).thenReturn(true)

        underTest.report(RuntimeException())

        verify(crashlytics).sendUnsentReports()
    }

    @Test
    fun `test that setEnabled deletes unsent reports when collection is disabled`() {
        underTest.setEnabled(false)

        verify(crashlytics).setCrashlyticsCollectionEnabled(false)
        verify(crashlytics).deleteUnsentReports()
    }

    @Test
    fun `test that setEnabled does not delete unsent reports when collection is enabled`() {
        underTest.setEnabled(true)

        verify(crashlytics).setCrashlyticsCollectionEnabled(true)
        verify(crashlytics, never()).deleteUnsentReports()
    }

    @Test
    fun `test that setEnabled deletes unsent reports when the build type is debug`() {
        FirebaseCrashReporter(crashlytics, isDebugBuildType = true).setEnabled(true)

        verify(crashlytics).setCrashlyticsCollectionEnabled(false)
        verify(crashlytics).deleteUnsentReports()
    }
}
