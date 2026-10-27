package mega.privacy.android.feature.sync.ui.views

import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause

/** What the panel under the status line of a sync card draws. */
internal sealed interface SyncCardPanelUi {

    /**
     * A bar and an optional text row; [fraction] null draws no bar.
     *
     * @property itemsLeft null draws no text row
     */
    data class Progress(
        val fraction: Float?,
        val tone: SyncCardBarTone,
        val itemsLeft: Int?,
        val speedBytesPerSecond: Long?,
    ) : SyncCardPanelUi

    /** The sync looks for changes. */
    data object Checking : SyncCardPanelUi

    /** The sync has issues to review. */
    data object ReviewIssues : SyncCardPanelUi

    /** The account storage is full. */
    data object Upgrade : SyncCardPanelUi
}

/** The fill colour of the panel bar. */
internal enum class SyncCardBarTone {
    Success,
    Neutral,
}

/** What the status line of a sync card says. */
internal sealed interface SyncCardStatusText {
    data object UpToDate : SyncCardStatusText
    data object Scanning : SyncCardStatusText
    data object Updating : SyncCardStatusText
    data class UpdatingPercent(val percent: Int) : SyncCardStatusText
    data object Paused : SyncCardStatusText
    data class PausedPercent(val percent: Int) : SyncCardStatusText
    data object PausedNoWifi : SyncCardStatusText
    data object PausedLowBattery : SyncCardStatusText
    data object PausedBatterySaver : SyncCardStatusText
    data object PausedStorageFull : SyncCardStatusText
    data class CantSync(val count: Int) : SyncCardStatusText
    data object Error : SyncCardStatusText
    data object Disabled : SyncCardStatusText
}

/** The colour of the status line of a sync card. */
internal enum class SyncCardStatusTone {
    Success,
    Error,
    Warning,
    Primary,
    Secondary,
}

/** The icon of the status line of a sync card. */
internal enum class SyncCardStatusIcon {
    CheckCircle,
    Sync,
    Pause,
    AlertTriangle,
    AlertCircle,
}

/** The text, icon and tone of the status line of a sync card. */
internal data class SyncCardStatusLine(
    val text: SyncCardStatusText,
    val icon: SyncCardStatusIcon,
    val tone: SyncCardStatusTone,
)

/** The panel of this sync card, or null when the card has no panel. */
internal fun SyncCardProgress.toPanelUi(): SyncCardPanelUi? {
    val items = itemsLeft.takeIf { it > 0 }
    return when (val status = status) {
        SyncCardStatus.UpToDate,
        SyncCardStatus.Error,
        SyncCardStatus.Disabled,
            -> null

        SyncCardStatus.Scanning -> SyncCardPanelUi.Checking
        SyncCardStatus.Updating -> SyncCardPanelUi.Progress(
            fraction = (percent ?: 0) / 100f,
            tone = SyncCardBarTone.Success,
            itemsLeft = items,
            speedBytesPerSecond = listOfNotNull(uploadSpeed, downloadSpeed)
                .takeIf { it.isNotEmpty() }
                ?.sum()
                ?.takeIf { it > 0 },
        )

        is SyncCardStatus.Paused -> when (status.cause) {
            SyncPauseCause.StorageOverQuota -> SyncCardPanelUi.Upgrade
            SyncPauseCause.User,
            is SyncPauseCause.Condition,
                -> heldPanel(items)
        }

        is SyncCardStatus.CantSync -> SyncCardPanelUi.ReviewIssues
    }
}

private fun SyncCardProgress.heldPanel(items: Int?): SyncCardPanelUi? =
    if (percent == null && items == null) {
        null
    } else {
        // A paused sync moves no data, so a speed left over from its last run is not shown.
        SyncCardPanelUi.Progress(
            fraction = percent?.div(100f),
            tone = SyncCardBarTone.Neutral,
            itemsLeft = items,
            speedBytesPerSecond = null,
        )
    }

/** The status line of this sync card. */
internal fun SyncCardProgress.toStatusLine(): SyncCardStatusLine = when (val status = status) {
    SyncCardStatus.UpToDate -> SyncCardStatusLine(
        text = SyncCardStatusText.UpToDate,
        icon = SyncCardStatusIcon.CheckCircle,
        tone = SyncCardStatusTone.Success,
    )

    SyncCardStatus.Scanning -> SyncCardStatusLine(
        text = SyncCardStatusText.Scanning,
        icon = SyncCardStatusIcon.Sync,
        tone = SyncCardStatusTone.Primary,
    )

    SyncCardStatus.Updating -> SyncCardStatusLine(
        text = percent?.let { SyncCardStatusText.UpdatingPercent(it) } ?: SyncCardStatusText.Updating,
        icon = SyncCardStatusIcon.Sync,
        tone = SyncCardStatusTone.Primary,
    )

    is SyncCardStatus.Paused -> status.cause.toStatusLine(percent)
    is SyncCardStatus.CantSync -> SyncCardStatusLine(
        text = SyncCardStatusText.CantSync(status.issueCount),
        icon = SyncCardStatusIcon.AlertTriangle,
        tone = SyncCardStatusTone.Error,
    )

    SyncCardStatus.Error -> SyncCardStatusLine(
        text = SyncCardStatusText.Error,
        icon = SyncCardStatusIcon.AlertCircle,
        tone = SyncCardStatusTone.Error,
    )

    SyncCardStatus.Disabled -> SyncCardStatusLine(
        text = SyncCardStatusText.Disabled,
        icon = SyncCardStatusIcon.AlertTriangle,
        tone = SyncCardStatusTone.Warning,
    )
}

private fun SyncPauseCause.toStatusLine(percent: Int?): SyncCardStatusLine = when (this) {
    SyncPauseCause.StorageOverQuota -> SyncCardStatusLine(
        text = SyncCardStatusText.PausedStorageFull,
        icon = SyncCardStatusIcon.AlertTriangle,
        tone = SyncCardStatusTone.Error,
    )

    SyncPauseCause.User -> pausedLine(
        percent?.let { SyncCardStatusText.PausedPercent(it) } ?: SyncCardStatusText.Paused
    )

    // A condition pause names the condition instead of the percent, as the design does.
    is SyncPauseCause.Condition -> pausedLine(
        when (reason) {
            SyncPauseReason.NoWifi -> SyncCardStatusText.PausedNoWifi
            SyncPauseReason.LowBattery -> SyncCardStatusText.PausedLowBattery
            SyncPauseReason.BatterySaver -> SyncCardStatusText.PausedBatterySaver
            SyncPauseReason.NotCharging -> SyncCardStatusText.Paused
        }
    )
}

private fun pausedLine(text: SyncCardStatusText) = SyncCardStatusLine(
    text = text,
    icon = SyncCardStatusIcon.Pause,
    tone = SyncCardStatusTone.Secondary,
)
