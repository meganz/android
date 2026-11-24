package mega.privacy.android.app.appstate.global.initialisation.appcreate

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkNetworkConstraint
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkRunConditions
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.LastExit
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.LatenessBucket
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.NetworkConstraint
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.StandbyBucket
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLateness.WorkKind
import mega.privacy.mobile.analytics.event.BackgroundWorkRunLatenessEvent
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class BackgroundWorkRunLatenessEventMapperTest {

    private val underTest = BackgroundWorkRunLatenessEventMapper()

    @Test
    fun `test that invoke maps every field of the event`() {
        val event = event(
            kind = BackgroundWorkKind.CameraUploads,
            lateness = 9.hours,
            standbyBucket = AppStandbyBucket.Restricted,
            lastExit = ProcessExitReason.UserForceStop,
            networkConstraint = BackgroundWorkNetworkConstraint.None,
        )

        assertThat(underTest(event).info).isEqualTo(
            BackgroundWorkRunLatenessEvent(
                WorkKind.CameraUploads,
                LatenessBucket.From6To12Hours,
                true,
                4,
                true,
                StandbyBucket.Restricted,
                false,
                true,
                false,
                true,
                false,
                true,
                false,
                LastExit.UserForceStop,
                true,
                false,
                34,
                NetworkConstraint.None,
            ).info
        )
    }

    @ParameterizedTest(name = "{0} is {1}")
    @MethodSource("provideLatenessBuckets")
    fun `test that invoke maps the lateness to its bucket`(
        lateness: Duration?,
        expected: LatenessBucket?,
    ) {
        assertThat(underTest(event(lateness = lateness)).info["latenessBucket"]).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(AppStandbyBucket::class)
    fun `test that invoke maps every standby bucket`(bucket: AppStandbyBucket) {
        assertThat(underTest(event(standbyBucket = bucket)).info["standbyBucket"])
            .isEqualTo(StandbyBucket.valueOf(bucket.name))
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(ProcessExitReason::class)
    fun `test that invoke maps every last exit`(lastExit: ProcessExitReason) {
        assertThat(underTest(event(lastExit = lastExit)).info["lastExit"])
            .isEqualTo(LastExit.valueOf(lastExit.name))
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(BackgroundWorkNetworkConstraint::class)
    fun `test that invoke maps every network constraint`(constraint: BackgroundWorkNetworkConstraint) {
        assertThat(underTest(event(networkConstraint = constraint)).info["networkConstraint"])
            .isEqualTo(NetworkConstraint.valueOf(constraint.name))
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(BackgroundWorkKind::class)
    fun `test that invoke maps every work kind`(kind: BackgroundWorkKind) {
        assertThat(underTest(event(kind = kind)).info["kind"]).isEqualTo(WorkKind.valueOf(kind.name))
    }

    private fun event(
        kind: BackgroundWorkKind = BackgroundWorkKind.Sync,
        lateness: Duration? = 1.hours,
        standbyBucket: AppStandbyBucket = AppStandbyBucket.Active,
        lastExit: ProcessExitReason = ProcessExitReason.Other,
        networkConstraint: BackgroundWorkNetworkConstraint = BackgroundWorkNetworkConstraint.Unmetered,
    ) = BackgroundWorkLatenessEvent(
        kind = kind,
        lateness = lateness,
        isCounted = true,
        longLateCount = 4,
        conditions = BackgroundWorkRunConditions(
            executionState = BackgroundExecutionState(
                isIgnoringBatteryOptimizations = true,
                isBackgroundRestricted = false,
                standbyBucket = standbyBucket,
                isPowerSaveMode = true,
                isDeviceIdleMode = false,
            ),
            isCharging = true,
            lastExit = lastExit,
            isColdStart = false,
            sdk = 34,
            networkConstraint = networkConstraint,
        ),
        isReboot = false,
        isAppUpdate = true,
        isRetry = false,
        isPreviousRunUnfinished = true,
    )

    companion object {
        @JvmStatic
        fun provideLatenessBuckets() = listOf(
            Arguments.of(null, null),
            Arguments.of((-1).milliseconds, LatenessBucket.Negative),
            Arguments.of(Duration.ZERO, LatenessBucket.UpTo15Minutes),
            Arguments.of(15.minutes - 1.milliseconds, LatenessBucket.UpTo15Minutes),
            Arguments.of(15.minutes, LatenessBucket.From15To60Minutes),
            Arguments.of(1.hours, LatenessBucket.From1To3Hours),
            Arguments.of(3.hours, LatenessBucket.From3To6Hours),
            Arguments.of(6.hours, LatenessBucket.From6To12Hours),
            Arguments.of(12.hours, LatenessBucket.From12To24Hours),
            Arguments.of(24.hours, LatenessBucket.Over24Hours),
            Arguments.of(100.hours, LatenessBucket.Over24Hours),
        )
    }
}
