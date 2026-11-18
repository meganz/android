package mega.privacy.android.core.passcode

import android.app.Activity
import android.app.AliasActivity
import android.app.ListActivity
import android.content.res.Configuration
import android.content.res.Resources
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PasscodeProcessLifecycleOwnerTest {

    private val resources = mock<Resources> {
        on { configuration } doReturn mock<Configuration>()
    }
    private val appActivity = mock<ListActivity> {
        on { resources } doReturn resources
    }
    private val scannerActivity = mock<Activity> {
        on { resources } doReturn resources
    }
    private val otherActivity = mock<AliasActivity> {
        on { resources } doReturn resources
    }
    private val observer = mock<PasscodeProcessLifeCycleObserver>()
    private var now = 0L

    private lateinit var underTest: PasscodeProcessLifecycleOwner

    @BeforeEach
    fun setUp() {
        now = 0L
        underTest = PasscodeProcessLifecycleOwner(elapsedRealtime = { now })
        underTest.observer = observer
        underTest.activityStarted(appActivity)
    }

    private fun openScanner() {
        underTest.skipPasscodeCheckOnReturnToNextActivity(2.minutes)
        underTest.activityStarted(scannerActivity)
        underTest.activityStopped(appActivity)
        underTest.activityStopped(scannerActivity)
    }

    private fun returnThrough(activity: Activity) {
        underTest.activityStarted(activity)
    }

    private fun leaveFrom(activity: Activity) {
        underTest.activityStopped(activity)
    }

    @Test
    fun `test that activityStarted notifies the observer when no skip is requested`() {
        leaveFrom(appActivity)
        returnThrough(appActivity)

        verify(observer, times(2)).onStart(any())
    }

    @Test
    fun `test that activityStarted skips the check when the app returns through the recorded activity in time`() {
        openScanner()
        now += 30.seconds.inWholeMilliseconds
        returnThrough(scannerActivity)

        verify(observer, times(1)).onStart(any())
        verify(observer).onSkippedStart()
    }

    @Test
    fun `test that activityStopped notifies the observer when a return skip is requested`() {
        openScanner()

        verify(observer).onStop(any())
    }

    @Test
    fun `test that activityStarted notifies the observer when the app returns through another activity`() {
        openScanner()
        returnThrough(appActivity)

        verify(observer, times(2)).onStart(any())
        verify(observer, never()).onSkippedStart()
    }

    @Test
    fun `test that activityStarted notifies the observer when the app returns after the maximum duration`() {
        openScanner()
        now += 2.minutes.inWholeMilliseconds + 1
        returnThrough(scannerActivity)

        verify(observer, times(2)).onStart(any())
    }

    @Test
    fun `test that activityStarted notifies the observer on the return after a skipped return`() {
        openScanner()
        returnThrough(scannerActivity)
        leaveFrom(scannerActivity)
        returnThrough(scannerActivity)

        verify(observer, times(2)).onStart(any())
    }

    @Test
    fun `test that activityStarted notifies the observer when no activity started before the app left`() {
        underTest.skipPasscodeCheckOnReturnToNextActivity(2.minutes)
        leaveFrom(appActivity)
        returnThrough(appActivity)

        verify(observer, times(2)).onStart(any())
        verify(observer, never()).onSkippedStart()
    }

    @Test
    fun `test that activityStarted records only the first activity after skipPasscodeCheckOnReturnToNextActivity`() {
        underTest.skipPasscodeCheckOnReturnToNextActivity(2.minutes)
        underTest.activityStarted(scannerActivity)
        underTest.activityStarted(otherActivity)
        leaveFrom(otherActivity)
        leaveFrom(appActivity)
        leaveFrom(scannerActivity)
        returnThrough(otherActivity)

        verify(observer, times(2)).onStart(any())
        verify(observer, never()).onSkippedStart()
    }

    @Test
    fun `test that activityStarted removes the return skip when skipNextPasscodeCheck is also requested`() {
        underTest.skipPasscodeCheckOnReturnToNextActivity(2.minutes)
        underTest.activityStarted(scannerActivity)
        underTest.skipNextPasscodeCheck()
        leaveFrom(appActivity)
        leaveFrom(scannerActivity)
        returnThrough(appActivity)
        leaveFrom(appActivity)
        returnThrough(scannerActivity)

        verify(observer, times(2)).onStart(any())
        verify(observer, never()).onSkippedStart()
    }

    @Test
    fun `test that activityStarted calls onSkippedStart when skipNextPasscodeCheck also applies to the recorded activity`() {
        underTest.skipPasscodeCheckOnReturnToNextActivity(2.minutes)
        underTest.activityStarted(scannerActivity)
        leaveFrom(appActivity)
        leaveFrom(scannerActivity)
        underTest.skipNextPasscodeCheck()
        returnThrough(scannerActivity)

        verify(observer, times(1)).onStart(any())
        verify(observer).onSkippedStart()
    }

    @Test
    fun `test that cancelReturnSkip stops a later activity from being recorded`() {
        underTest.skipPasscodeCheckOnReturnToNextActivity(2.minutes)
        underTest.cancelReturnSkip()
        underTest.activityStarted(otherActivity)
        leaveFrom(appActivity)
        leaveFrom(otherActivity)
        returnThrough(otherActivity)

        verify(observer, times(2)).onStart(any())
        verify(observer, never()).onSkippedStart()
    }

    @Test
    fun `test that skipPasscodeCheckOnReturnToNextActivity throws when maxDuration is infinite`() {
        assertThrows<IllegalArgumentException> {
            underTest.skipPasscodeCheckOnReturnToNextActivity(Duration.INFINITE)
        }
    }

    @Test
    fun `test that skipPasscodeCheckOnReturnToNextActivity throws when maxDuration is zero`() {
        assertThrows<IllegalArgumentException> {
            underTest.skipPasscodeCheckOnReturnToNextActivity(Duration.ZERO)
        }
    }
}
