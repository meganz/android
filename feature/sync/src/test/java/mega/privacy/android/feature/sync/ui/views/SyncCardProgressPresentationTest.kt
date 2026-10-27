package mega.privacy.android.feature.sync.ui.views

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncCardProgressPresentationTest {

    @Test
    fun `test that toPanelUi returns no panel for an up to date sync`() {
        assertThat(progress(SyncCardStatus.UpToDate, percent = 42, itemsLeft = 3).toPanelUi())
            .isNull()
    }

    @Test
    fun `test that toPanelUi returns no panel for an error sync`() {
        assertThat(progress(SyncCardStatus.Error, percent = 42, itemsLeft = 3).toPanelUi())
            .isNull()
    }

    @Test
    fun `test that toPanelUi returns no panel for a disabled sync`() {
        assertThat(progress(SyncCardStatus.Disabled, percent = 42, itemsLeft = 3).toPanelUi())
            .isNull()
    }

    @Test
    fun `test that toPanelUi returns checking for a scanning sync`() {
        assertThat(progress(SyncCardStatus.Scanning, percent = 42, itemsLeft = 3).toPanelUi())
            .isEqualTo(SyncCardPanelUi.Checking)
    }

    @Test
    fun `test that toPanelUi returns a success bar with items and speed for an updating sync`() {
        val actual = progress(
            status = SyncCardStatus.Updating,
            percent = 42,
            itemsLeft = 172,
            up = 4_404_019L,
        ).toPanelUi()

        assertThat(actual).isEqualTo(
            SyncCardPanelUi.Progress(
                fraction = 0.42f,
                tone = SyncCardBarTone.Success,
                itemsLeft = 172,
                speedBytesPerSecond = 4_404_019L,
            )
        )
    }

    @Test
    fun `test that toPanelUi returns an empty bar for an updating sync without a percent`() {
        val actual = progress(SyncCardStatus.Updating, itemsLeft = 5).toPanelUi()

        assertThat(actual).isInstanceOf(SyncCardPanelUi.Progress::class.java)
        assertThat((actual as SyncCardPanelUi.Progress).fraction).isEqualTo(0f)
    }

    @Test
    fun `test that toPanelUi returns the bar alone for an updating sync with no items left`() {
        val actual = progress(SyncCardStatus.Updating, percent = 42, itemsLeft = 0, down = 700L)
            .toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.itemsLeft).isNull()
        assertThat(actual.fraction).isEqualTo(0.42f)
    }

    @Test
    fun `test that toPanelUi returns no speed when both speeds are null`() {
        val actual = progress(SyncCardStatus.Updating, percent = 42, itemsLeft = 5)
            .toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.speedBytesPerSecond).isNull()
    }

    @Test
    fun `test that toPanelUi returns no speed when the speed is zero`() {
        val actual = progress(SyncCardStatus.Updating, percent = 42, itemsLeft = 5, up = 0L, down = 0L)
            .toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.speedBytesPerSecond).isNull()
    }

    @Test
    fun `test that toPanelUi adds the upload and download speed of an updating sync`() {
        val actual = progress(SyncCardStatus.Updating, percent = 42, itemsLeft = 5, up = 300L, down = 200L)
            .toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.speedBytesPerSecond).isEqualTo(500L)
    }

    @Test
    fun `test that toPanelUi keeps one speed when only one direction is known`() {
        val actual = progress(SyncCardStatus.Updating, percent = 42, itemsLeft = 5, up = 300L)
            .toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.speedBytesPerSecond).isEqualTo(300L)
    }

    @Test
    fun `test that toPanelUi returns a neutral bar with the held percent for a user pause`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.User),
            percent = 42,
            itemsLeft = 172,
            action = SyncPauseAction.Resume,
        ).toPanelUi()

        assertThat(actual).isEqualTo(
            SyncCardPanelUi.Progress(
                fraction = 0.42f,
                tone = SyncCardBarTone.Neutral,
                itemsLeft = 172,
                speedBytesPerSecond = null,
            )
        )
    }

    @Test
    fun `test that toPanelUi returns no speed for a paused sync that still has speeds`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.User),
            percent = 42,
            itemsLeft = 172,
            up = 900L,
            down = 100L,
        ).toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.speedBytesPerSecond).isNull()
    }

    @Test
    fun `test that toPanelUi returns the items only for a paused sync without a percent`() {
        val actual = progress(SyncCardStatus.Paused(SyncPauseCause.User), itemsLeft = 172)
            .toPanelUi() as SyncCardPanelUi.Progress

        assertThat(actual.fraction).isNull()
        assertThat(actual.itemsLeft).isEqualTo(172)
    }

    @Test
    fun `test that toPanelUi returns no panel for a paused sync without a percent and without items`() {
        assertThat(progress(SyncCardStatus.Paused(SyncPauseCause.User)).toPanelUi()).isNull()
    }

    @Test
    fun `test that toPanelUi returns the held bar alone for a paused sync with no items left`() {
        val actual = progress(SyncCardStatus.Paused(SyncPauseCause.User), percent = 42).toPanelUi()

        assertThat(actual).isEqualTo(
            SyncCardPanelUi.Progress(
                fraction = 0.42f,
                tone = SyncCardBarTone.Neutral,
                itemsLeft = null,
                speedBytesPerSecond = null,
            )
        )
    }

    @Test
    fun `test that toPanelUi returns the held bar for a condition pause`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
            percent = 8,
            itemsLeft = 1_204,
        ).toPanelUi()

        assertThat(actual).isEqualTo(
            SyncCardPanelUi.Progress(
                fraction = 0.08f,
                tone = SyncCardBarTone.Neutral,
                itemsLeft = 1_204,
                speedBytesPerSecond = null,
            )
        )
    }

    @Test
    fun `test that toPanelUi returns upgrade for a storage full pause`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota),
            percent = 42,
            itemsLeft = 172,
        ).toPanelUi()

        assertThat(actual).isEqualTo(SyncCardPanelUi.Upgrade)
    }

    @Test
    fun `test that toPanelUi returns review issues for a sync that cannot sync`() {
        val actual = progress(SyncCardStatus.CantSync(issueCount = 3), percent = 42, itemsLeft = 5)
            .toPanelUi()

        assertThat(actual).isEqualTo(SyncCardPanelUi.ReviewIssues)
    }

    @Test
    fun `test that toStatusLine returns a green check for an up to date sync`() {
        assertThat(progress(SyncCardStatus.UpToDate).toStatusLine()).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.UpToDate,
                icon = SyncCardStatusIcon.CheckCircle,
                tone = SyncCardStatusTone.Success,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns scanning in the primary tone`() {
        assertThat(progress(SyncCardStatus.Scanning, percent = 42).toStatusLine()).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.Scanning,
                icon = SyncCardStatusIcon.Sync,
                tone = SyncCardStatusTone.Primary,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns the percent for an updating sync`() {
        assertThat(progress(SyncCardStatus.Updating, percent = 42).toStatusLine()).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.UpdatingPercent(42),
                icon = SyncCardStatusIcon.Sync,
                tone = SyncCardStatusTone.Primary,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns a zero percent for an updating sync at zero`() {
        assertThat(progress(SyncCardStatus.Updating, percent = 0).toStatusLine().text)
            .isEqualTo(SyncCardStatusText.UpdatingPercent(0))
    }

    @Test
    fun `test that toStatusLine returns plain updating for an updating sync without a percent`() {
        assertThat(progress(SyncCardStatus.Updating).toStatusLine()).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.Updating,
                icon = SyncCardStatusIcon.Sync,
                tone = SyncCardStatusTone.Primary,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns the percent for a user pause`() {
        val actual = progress(SyncCardStatus.Paused(SyncPauseCause.User), percent = 42).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.PausedPercent(42),
                icon = SyncCardStatusIcon.Pause,
                tone = SyncCardStatusTone.Secondary,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns plain paused for a user pause without a percent`() {
        val actual = progress(SyncCardStatus.Paused(SyncPauseCause.User)).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.Paused,
                icon = SyncCardStatusIcon.Pause,
                tone = SyncCardStatusTone.Secondary,
            )
        )
    }

    @Test
    fun `test that toStatusLine names the wifi condition and leaves the percent out`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
            percent = 42,
        ).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.PausedNoWifi,
                icon = SyncCardStatusIcon.Pause,
                tone = SyncCardStatusTone.Secondary,
            )
        )
    }

    @Test
    fun `test that toStatusLine names the low battery condition`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.LowBattery)),
            percent = 42,
        ).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.PausedLowBattery,
                icon = SyncCardStatusIcon.Pause,
                tone = SyncCardStatusTone.Secondary,
            )
        )
    }

    @Test
    fun `test that toStatusLine names the battery saver condition`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.BatterySaver)),
        ).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.PausedBatterySaver,
                icon = SyncCardStatusIcon.Pause,
                tone = SyncCardStatusTone.Secondary,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns plain paused for the not charging condition`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NotCharging)),
            percent = 42,
        ).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.Paused,
                icon = SyncCardStatusIcon.Pause,
                tone = SyncCardStatusTone.Secondary,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns storage full in the error tone`() {
        val actual = progress(
            status = SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota),
            percent = 42,
        ).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.PausedStorageFull,
                icon = SyncCardStatusIcon.AlertTriangle,
                tone = SyncCardStatusTone.Error,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns the issue count for a sync that cannot sync`() {
        val actual = progress(SyncCardStatus.CantSync(issueCount = 3), percent = 42).toStatusLine()

        assertThat(actual).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.CantSync(3),
                icon = SyncCardStatusIcon.AlertTriangle,
                tone = SyncCardStatusTone.Error,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns error with an alert circle for an error sync`() {
        assertThat(progress(SyncCardStatus.Error).toStatusLine()).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.Error,
                icon = SyncCardStatusIcon.AlertCircle,
                tone = SyncCardStatusTone.Error,
            )
        )
    }

    @Test
    fun `test that toStatusLine returns disabled in the warning tone`() {
        assertThat(progress(SyncCardStatus.Disabled).toStatusLine()).isEqualTo(
            SyncCardStatusLine(
                text = SyncCardStatusText.Disabled,
                icon = SyncCardStatusIcon.AlertTriangle,
                tone = SyncCardStatusTone.Warning,
            )
        )
    }

    private fun progress(
        status: SyncCardStatus,
        percent: Int? = null,
        itemsLeft: Int = 0,
        up: Long? = null,
        down: Long? = null,
        action: SyncPauseAction = SyncPauseAction.Pause,
    ) = SyncCardProgress(
        status = status,
        percent = percent,
        itemsLeft = itemsLeft,
        uploadSpeed = up,
        downloadSpeed = down,
        pauseAction = action,
    )
}
