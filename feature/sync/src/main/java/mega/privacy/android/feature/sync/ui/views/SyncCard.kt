package mega.privacy.android.feature.sync.ui.views

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.banner.InlineWarningBanner
import mega.android.core.ui.components.card.RoundCard
import mega.android.core.ui.components.divider.StrongDivider
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.surface.CardSurface
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.R as coreR
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.core.formatter.formatModifiedDate
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.original.core.ui.navigation.launchFolderPicker
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncCardExclusionsButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardIssuesInfoButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardOpenDeviceFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardOpenMegaFolderButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardPauseRunButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardProgressPanelButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardReviewIssuesButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncCardStopButtonPressedEvent
import kotlin.io.path.Path
import kotlin.io.path.name

@Composable
internal fun SyncCard(
    sync: SyncUiItem,
    expandClicked: () -> Unit,
    pauseRunClicked: () -> Unit,
    removeFolderClicked: () -> Unit,
    issuesInfoClicked: () -> Unit,
    onOpenDeviceFolderClicked: (String) -> Unit,
    onOpenMegaFolderClicked: () -> Unit,
    onCameraUploadsSettingsClicked: () -> Unit,
    isLowBatteryLevel: Boolean,
    isStorageOverQuota: Boolean,
    @StringRes errorRes: Int?,
    deviceName: String,
    modifier: Modifier = Modifier,
    syncPauseReason: SyncPauseReason? = null,
    onLocalFolderSelected: (Uri) -> Unit = {},
    isExclusionsEnabled: Boolean = false,
    onExclusionsClicked: () -> Unit = {},
    progress: SyncCardProgress? = null,
    isSyncProgressEnabled: Boolean = false,
    onProgressPanelClicked: () -> Unit = {},
    onReviewIssuesClicked: () -> Unit = {},
) {
    val cardProgress = progress?.takeIf {
        isSyncProgressEnabled && sync.syncType in progressSyncTypes && !sync.isLocalRootChangeNeeded
    }
    val panel = cardProgress?.toPanelUi()
    // Camera Uploads and Media Uploads keep the whole-card tap, so a tap anywhere on the card
    // expands or collapses it.
    val headerOnlyToggle = isSyncProgressEnabled && sync.syncType in progressSyncTypes
    SyncCardSurface(
        isRestyled = isSyncProgressEnabled,
        onClick = expandClicked.takeUnless { headerOnlyToggle },
        modifier = modifier,
    ) {
        SyncCardHeader(
            syncType = sync.syncType,
            folderPairName = when (sync.syncType) {
                SyncType.TYPE_CAMERA_UPLOADS, SyncType.TYPE_MEDIA_UPLOADS -> Path(sync.megaStoragePath).name
                else -> sync.folderPairName
            },
            status = sync.status,
            hasStalledIssues = sync.hasStalledIssues,
            method = stringResource(id = sync.method),
            isLocalRootChangeNeeded = sync.isLocalRootChangeNeeded,
            pausedStatusRes = sync.pausedStatusRes(syncPauseReason),
            statusLine = cardProgress?.toStatusLine(),
            isRestyled = isSyncProgressEnabled,
            expanded = sync.expanded,
            onHeaderClicked = expandClicked.takeIf { headerOnlyToggle },
            onInfoClicked = expandClicked,
        )

        panel?.let {
            SyncCardProgressPanel(
                panel = it,
                onClick = if (it == SyncCardPanelUi.ReviewIssues) {
                    {
                        Analytics.tracker.trackEvent(SyncCardReviewIssuesButtonPressedEvent)
                        onReviewIssuesClicked()
                    }
                } else {
                    {
                        Analytics.tracker.trackEvent(SyncCardProgressPanelButtonPressedEvent)
                        onProgressPanelClicked()
                    }
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }

        if (errorRes != null && errorRes != sharedR.string.general_sync_storage_overquota && sync.isLocalRootChangeNeeded.not()) {
            InlineWarningBanner(
                body = stringResource(errorRes),
                showCancelButton = false,
                modifier = if (isSyncProgressEnabled) {
                    Modifier.padding(bottom = 16.dp)
                } else {
                    Modifier.padding(top = 16.dp)
                },
            )
        }

        AnimatedVisibility(visible = sync.expanded) {
            if (isSyncProgressEnabled) {
                SyncCardDetails(
                    syncType = sync.syncType,
                    deviceStoragePath = sync.deviceStoragePath,
                    megaStoragePath = sync.megaStoragePath,
                    numberOfFiles = sync.numberOfFiles,
                    numberOfFolders = sync.numberOfFolders,
                    totalSizeInBytes = sync.totalSizeInBytes,
                    creationTime = sync.creationTime,
                    deviceName = deviceName,
                    onOpenDeviceFolderClicked = onOpenDeviceFolderClicked,
                    uriPath = sync.uriPath,
                )
            } else {
                SyncCardDetailedInfo(
                    syncType = sync.syncType,
                    deviceStoragePath = sync.deviceStoragePath,
                    megaStoragePath = sync.megaStoragePath,
                    numberOfFiles = sync.numberOfFiles,
                    numberOfFolders = sync.numberOfFolders,
                    totalSizeInBytes = sync.totalSizeInBytes,
                    creationTime = sync.creationTime,
                    deviceName = deviceName,
                    onOpenDeviceFolderClicked = onOpenDeviceFolderClicked,
                    uriPath = sync.uriPath
                )
            }
        }

        SyncCardFooter(
            syncType = sync.syncType,
            isSyncRunning = sync.status in arrayOf(
                SyncStatus.SYNCING, SyncStatus.SYNCED
            ),
            hasStalledIssues = sync.hasStalledIssues,
            pauseRunClicked = pauseRunClicked,
            removeFolderClicked = removeFolderClicked,
            issuesInfoClicked = issuesInfoClicked,
            onOpenMegaFolderClicked = onOpenMegaFolderClicked,
            onCameraUploadsSettingsClicked = onCameraUploadsSettingsClicked,
            isLowBatteryLevel = isLowBatteryLevel,
            isStorageOverQuota = isStorageOverQuota,
            isError = errorRes != null && errorRes != sharedR.string.general_sync_storage_overquota,
            expanded = sync.expanded,
            isLocalRootChangeNeeded = sync.isLocalRootChangeNeeded,
            onLocalFolderSelected = onLocalFolderSelected,
            isExclusionsEnabled = isExclusionsEnabled,
            onExclusionsClicked = onExclusionsClicked,
            pauseAction = cardProgress?.pauseAction,
            showsReviewIssues = panel == SyncCardPanelUi.ReviewIssues,
            isRestyled = isSyncProgressEnabled,
        )
    }
}

/** Camera Uploads and Media Uploads are not SDK syncs, so they never show sync progress. */
private val progressSyncTypes = setOf(SyncType.TYPE_TWOWAY, SyncType.TYPE_BACKUP)

/**
 * The restyled card is [RoundCard] because it is the only core-ui container that draws the
 * design's border token. It has no fill and applies its modifier before its clip, so the fill and
 * the click go on the inner column, which the clip keeps inside the rounded corners.
 */
@Composable
private fun SyncCardSurface(
    isRestyled: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isRestyled) {
        RoundCard(modifier = modifier) {
            ColumnSurface(
                surfaceColor = SurfaceColor.PageBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier),
                content = content,
            )
        }
    } else {
        CardSurface(
            surfaceColor = SurfaceColor.Surface1,
            modifier = modifier.clickable { onClick?.invoke() },
            content = content,
        )
    }
}

/**
 * The paused status names the condition holding the sync back, unless the user paused it
 * themselves, in which case a bare "Paused" is what they expect to see. NotCharging has no
 * named status in the design, so it also falls back to the bare "Paused".
 */
@StringRes
private fun SyncUiItem.pausedStatusRes(syncPauseReason: SyncPauseReason?): Int =
    when (syncPauseReason.takeUnless { isPausedByTheUser }) {
        SyncPauseReason.LowBattery -> sharedR.string.sync_list_sync_state_paused_low_battery
        SyncPauseReason.BatterySaver -> sharedR.string.sync_list_sync_state_paused_battery_saver
        SyncPauseReason.NoWifi -> sharedR.string.sync_list_sync_state_paused_no_wifi
        SyncPauseReason.NotCharging, null -> R.string.sync_list_sync_state_paused
    }

@Composable
private fun SyncCardHeader(
    syncType: SyncType,
    folderPairName: String,
    status: SyncStatus,
    hasStalledIssues: Boolean,
    method: String,
    @StringRes pausedStatusRes: Int,
    isLocalRootChangeNeeded: Boolean = false,
    statusLine: SyncCardStatusLine? = null,
    isRestyled: Boolean = false,
    expanded: Boolean = false,
    onHeaderClicked: (() -> Unit)? = null,
    onInfoClicked: () -> Unit = {},
) {
    val headerText: @Composable (Modifier) -> Unit = { textModifier ->
        SyncCardHeaderText(
            syncType = syncType,
            folderPairName = folderPairName,
            status = status,
            hasStalledIssues = hasStalledIssues,
            method = method,
            pausedStatusRes = pausedStatusRes,
            isLocalRootChangeNeeded = isLocalRootChangeNeeded,
            statusLine = statusLine,
            isRestyled = isRestyled,
            modifier = textModifier,
        )
    }
    if (isRestyled) {
        val detailsActionLabel = stringResource(
            if (expanded) sharedR.string.sync_card_details_hide else sharedR.string.sync_card_details_show
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    onHeaderClicked?.let {
                        Modifier.clickable(onClickLabel = detailsActionLabel, onClick = it)
                    } ?: Modifier
                )
                // The end paddings are 12 dp smaller because the info button's 48 dp touch
                // target adds 12 dp on each side of its 24 dp icon.
                .padding(start = 16.dp, top = 16.dp, end = 4.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SyncFolderIcon(syncType = syncType)
            headerText(
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp, end = 4.dp)
            )
            SyncCardInfoButton(
                expanded = expanded,
                contentDescription = detailsActionLabel,
                onClick = onInfoClicked,
            )
        }
    } else {
        Row(
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp)
                .fillMaxWidth()
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .padding(top = 16.dp)
            ) {
                SyncFolderIcon(syncType = syncType, modifier = Modifier.padding(end = 8.dp))
                headerText(Modifier)
            }
        }
    }
}

@Composable
private fun SyncFolderIcon(syncType: SyncType, modifier: Modifier = Modifier) {
    Image(
        painter = when (syncType) {
            SyncType.TYPE_BACKUP -> painterResource(id = IconPackR.drawable.ic_folder_backup_medium_solid)
            SyncType.TYPE_CAMERA_UPLOADS -> painterResource(id = IconPackR.drawable.ic_folder_camera_uploads_medium_solid)
            SyncType.TYPE_MEDIA_UPLOADS -> painterResource(id = IconPackR.drawable.ic_folder_camera_uploads_medium_solid)
            else -> painterResource(IconPackR.drawable.ic_folder_sync_medium_solid)
        },
        contentDescription = null,
        modifier = modifier,
    )
}

@Composable
private fun SyncCardInfoButton(expanded: Boolean, contentDescription: String, onClick: () -> Unit) {
    MegaIcon(
        imageVector = if (expanded) {
            IconPack.Medium.Thin.Solid.Info
        } else {
            IconPack.Medium.Thin.Outline.Info
        },
        tint = if (expanded) IconColor.Primary else IconColor.Secondary,
        contentDescription = contentDescription,
        modifier = Modifier
            .testTag(TEST_TAG_SYNC_CARD_INFO_BUTTON)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .minimumInteractiveComponentSize()
            .size(24.dp),
    )
}

@Composable
private fun SyncCardHeaderText(
    syncType: SyncType,
    folderPairName: String,
    status: SyncStatus,
    hasStalledIssues: Boolean,
    method: String,
    @StringRes pausedStatusRes: Int,
    isLocalRootChangeNeeded: Boolean,
    statusLine: SyncCardStatusLine?,
    isRestyled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        MegaText(
            text = folderPairName,
            textColor = TextColor.Primary,
            style = AppTheme.typography.titleMedium,
            // One line with the middle cut, as in Cloud drive, so that the end of a long name,
            // which often tells two syncs apart, stays visible.
            maxLines = if (isRestyled) 1 else Int.MAX_VALUE,
            overflow = if (isRestyled) TextOverflow.MiddleEllipsis else TextOverflow.Clip,
        )
        if (statusLine != null) {
            SyncCardStatusLineIndicator(statusLine = statusLine, isRestyled = isRestyled)
        } else {
            SyncCardHeaderStatus(
                isRestyled = isRestyled,
                statusText = when {
                    isLocalRootChangeNeeded -> stringResource(id = sharedR.string.device_center_list_view_item_status_error)
                    hasStalledIssues -> stringResource(id = sharedR.string.device_center_list_view_item_status_error)
                    status == SyncStatus.SYNCING -> when (syncType) {
                        SyncType.TYPE_CAMERA_UPLOADS,
                        SyncType.TYPE_MEDIA_UPLOADS,
                            -> stringResource(id = sharedR.string.device_center_list_view_item_status_uploading)

                        else -> stringResource(id = sharedR.string.sync_list_sync_state_updating)
                    }

                    status == SyncStatus.PAUSED -> stringResource(id = pausedStatusRes)
                    status == SyncStatus.ERROR -> stringResource(id = sharedR.string.device_center_list_view_item_status_error)
                    status == SyncStatus.DISABLED -> stringResource(id = sharedR.string.sync_list_sync_state_disabled)
                    else -> stringResource(id = sharedR.string.sync_list_sync_state_up_to_date)
                },
                statusIcon = when {
                    isLocalRootChangeNeeded -> iconPackR.drawable.ic_x_circle_medium_thin_outline
                    hasStalledIssues -> iconPackR.drawable.ic_alert_circle_medium_thin_outline
                    status == SyncStatus.SYNCING -> coreR.drawable.ic_sync_02
                    status == SyncStatus.PAUSED -> coreR.drawable.ic_pause
                    status == SyncStatus.ERROR -> iconPackR.drawable.ic_alert_circle_medium_thin_outline
                    status == SyncStatus.DISABLED -> coreR.drawable.ic_alert_triangle
                    else -> coreR.drawable.ic_check_circle
                },
                statusColor = when {
                    isLocalRootChangeNeeded -> SupportColor.Error
                    hasStalledIssues -> SupportColor.Error
                    status == SyncStatus.SYNCING -> SupportColor.Info
                    status == SyncStatus.PAUSED -> null
                    status == SyncStatus.ERROR -> SupportColor.Error
                    status == SyncStatus.DISABLED -> SupportColor.Warning
                    else -> SupportColor.Success
                },
            )
        }
        MegaText(
            text = method,
            textColor = TextColor.Secondary,
            style = AppTheme.typography.bodySmall,
            maxLines = if (isRestyled) 1 else Int.MAX_VALUE,
            overflow = if (isRestyled) TextOverflow.Ellipsis else TextOverflow.Clip,
        )
    }
}

@Composable
private fun SyncCardStatusLineIndicator(statusLine: SyncCardStatusLine, isRestyled: Boolean) {
    SyncCardHeaderStatus(
        isRestyled = isRestyled,
        statusText = statusLine.text.toText(),
        statusIcon = when (statusLine.icon) {
            SyncCardStatusIcon.CheckCircle -> iconPackR.drawable.ic_check_circle_medium_thin_outline
            SyncCardStatusIcon.Sync -> iconPackR.drawable.ic_sync_01_medium_thin_outline
            SyncCardStatusIcon.Pause -> iconPackR.drawable.ic_pause_medium_thin_outline
            SyncCardStatusIcon.AlertTriangle -> iconPackR.drawable.ic_alert_triangle_medium_thin_outline
            SyncCardStatusIcon.AlertCircle -> iconPackR.drawable.ic_alert_circle_medium_thin_outline
        },
        statusColor = when (statusLine.tone) {
            SyncCardStatusTone.Success -> SupportColor.Success
            SyncCardStatusTone.Error -> SupportColor.Error
            SyncCardStatusTone.Warning -> SupportColor.Warning
            SyncCardStatusTone.Primary, SyncCardStatusTone.Secondary -> null
        },
        neutralTone = when (statusLine.tone) {
            SyncCardStatusTone.Primary -> SyncStatusNeutralTone.Primary
            else -> SyncStatusNeutralTone.Secondary
        },
    )
}

@Composable
private fun SyncCardHeaderStatus(
    isRestyled: Boolean,
    statusText: String,
    @DrawableRes statusIcon: Int,
    statusColor: SupportColor?,
    neutralTone: SyncStatusNeutralTone = SyncStatusNeutralTone.Secondary,
) {
    val modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
    if (isRestyled) {
        SyncStatusIndicator(
            modifier = modifier,
            statusText = statusText,
            statusIcon = statusIcon,
            statusColor = statusColor,
            neutralTone = neutralTone,
            maxLines = 2,
            textStyle = AppTheme.typography.bodyMedium,
            iconAlignment = Alignment.Top,
        )
    } else {
        SyncStatusIndicator(
            modifier = modifier,
            statusText = statusText,
            statusIcon = statusIcon,
            statusColor = statusColor,
            neutralTone = neutralTone,
        )
    }
}

@Composable
private fun SyncCardStatusText.toText(): String = when (this) {
    SyncCardStatusText.UpToDate -> stringResource(sharedR.string.sync_list_sync_state_up_to_date)
    SyncCardStatusText.Scanning -> stringResource(sharedR.string.sync_card_status_scanning)
    SyncCardStatusText.Updating -> stringResource(sharedR.string.sync_list_sync_state_updating)
    is SyncCardStatusText.UpdatingPercent ->
        stringResource(sharedR.string.sync_card_status_updating_percent, percent)

    SyncCardStatusText.Paused -> stringResource(R.string.sync_list_sync_state_paused)
    is SyncCardStatusText.PausedPercent ->
        stringResource(sharedR.string.sync_card_status_paused_percent, percent)

    SyncCardStatusText.PausedNoWifi -> stringResource(sharedR.string.sync_card_status_paused_no_wifi)
    SyncCardStatusText.PausedLowBattery ->
        stringResource(sharedR.string.sync_card_status_paused_low_battery)

    SyncCardStatusText.PausedBatterySaver ->
        stringResource(sharedR.string.sync_card_status_paused_battery_saver)

    SyncCardStatusText.PausedStorageFull ->
        stringResource(sharedR.string.sync_card_status_paused_storage_full)

    is SyncCardStatusText.CantSync ->
        pluralStringResource(sharedR.plurals.sync_card_status_cant_sync, count, count)

    SyncCardStatusText.Error -> stringResource(sharedR.string.device_center_list_view_item_status_error)
    SyncCardStatusText.Disabled -> stringResource(sharedR.string.sync_list_sync_state_disabled)
}

@Composable
private fun SyncCardDetails(
    syncType: SyncType,
    deviceStoragePath: String,
    megaStoragePath: String,
    numberOfFiles: Int,
    numberOfFolders: Int,
    totalSizeInBytes: Long,
    creationTime: Long,
    deviceName: String,
    onOpenDeviceFolderClicked: (String) -> Unit,
    uriPath: UriPath,
) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        SyncCardDetailRow(
            icon = IconPack.Medium.Thin.Outline.Smartphone,
            label = stringResource(id = R.string.sync_folders_device_storage),
            value = deviceStoragePath,
            onValueClicked = {
                Analytics.tracker.trackEvent(SyncCardOpenDeviceFolderButtonPressedEvent)
                onOpenDeviceFolderClicked(uriPath.value)
            },
        )
        SyncCardDetailRow(
            icon = IconPack.Medium.Thin.Outline.Mega,
            label = stringResource(id = R.string.sync_folders_mega_storage),
            value = megaFolderPath(syncType, deviceName, megaStoragePath),
        )
        SyncCardDetailRow(
            icon = IconPack.Medium.Thin.Outline.Folder,
            label = stringResource(id = sharedR.string.info_content),
            value = stringResource(
                sharedR.string.sync_card_details_contains_with_size,
                syncContentText(numberOfFolders = numberOfFolders, numberOfFiles = numberOfFiles),
                formatFileSize(size = totalSizeInBytes, context = LocalContext.current),
            ),
        )
        SyncCardDetailRow(
            icon = IconPack.Medium.Thin.Outline.Calendar01,
            label = stringResource(id = sharedR.string.info_added),
            value = creationDateText(creationTime),
        )
    }
}

@Composable
private fun SyncCardDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    onValueClicked: (() -> Unit)? = null,
) {
    val openLabel = stringResource(id = sharedR.string.general_open_button)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                onValueClicked?.let {
                    Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = it)
                } ?: Modifier.semantics(mergeDescendants = true) {}
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MegaIcon(
            imageVector = icon,
            tint = IconColor.Secondary,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MegaText(
                text = label,
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodyMedium,
            )
            MegaText(
                text = value,
                textColor = TextColor.Primary,
                style = AppTheme.typography.titleSmall,
            )
        }
    }
}

private fun megaFolderPath(syncType: SyncType, deviceName: String, megaStoragePath: String) =
    when (syncType) {
        SyncType.TYPE_BACKUP -> "Backups/$deviceName/$megaStoragePath"
        else -> megaStoragePath
    }

@Composable
private fun syncContentText(numberOfFolders: Int, numberOfFiles: Int): String = when {
    numberOfFolders != 0 && numberOfFiles != 0 -> pluralStringResource(
        id = sharedR.plurals.info_num_folders_and_files,
        count = numberOfFolders, numberOfFolders,
    ) + pluralStringResource(
        id = sharedR.plurals.info_num_files,
        count = numberOfFiles, numberOfFiles,
    )

    numberOfFiles == 0 -> pluralStringResource(
        id = sharedR.plurals.info_num_folders,
        count = numberOfFolders, numberOfFolders,
    )

    else -> pluralStringResource(
        id = sharedR.plurals.info_num_files,
        count = numberOfFiles, numberOfFiles,
    )
}

@Composable
private fun creationDateText(creationTime: Long): String = formatModifiedDate(
    locale = java.util.Locale(
        Locale.current.language, Locale.current.region
    ),
    modificationTime = creationTime,
)

@Composable
private fun SyncCardDetailedInfo(
    syncType: SyncType,
    deviceStoragePath: String,
    megaStoragePath: String,
    numberOfFiles: Int,
    numberOfFolders: Int,
    totalSizeInBytes: Long,
    creationTime: Long,
    deviceName: String,
    onOpenDeviceFolderClicked: (String) -> Unit,
    uriPath: UriPath
) {
    Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
        InfoRow(
            title = stringResource(id = R.string.sync_folders_device_storage), info = {
                MegaText(
                    text = deviceStoragePath,
                    textColor = TextColor.Accent,
                    modifier = Modifier.clickable {
                        Analytics.tracker.trackEvent(SyncCardOpenDeviceFolderButtonPressedEvent)
                        onOpenDeviceFolderClicked(uriPath.value)
                    },
                    style = AppTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                )
            }, modifier = Modifier.padding(bottom = 8.dp)
        )

        InfoRow(
            title = stringResource(id = R.string.sync_folders_mega_storage),
            info = megaFolderPath(syncType, deviceName, megaStoragePath),
            modifier = Modifier.padding(bottom = 8.dp, top = 8.dp),
        )

        InfoRow(
            title = stringResource(id = sharedR.string.info_added),
            info = creationDateText(creationTime),
            modifier = Modifier.padding(bottom = 8.dp, top = 8.dp)
        )

        InfoRow(
            title = stringResource(id = sharedR.string.info_content),
            info = syncContentText(numberOfFolders = numberOfFolders, numberOfFiles = numberOfFiles),
            modifier = Modifier.padding(bottom = 8.dp, top = 8.dp)
        )

        InfoRow(
            title = stringResource(id = sharedR.string.info_total_size),
            info = formatFileSize(
                size = totalSizeInBytes,
                context = LocalContext.current,
            ),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun InfoRow(
    title: String,
    info: String,
    modifier: Modifier = Modifier,
) {
    InfoRow(
        title = title,
        info = {
            MegaText(
                text = info,
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodySmall,
            )
        },
        modifier = modifier,
    )
}

@Composable
private fun InfoRow(
    title: String,
    info: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        MegaText(
            text = title,
            textColor = TextColor.Primary,
            style = AppTheme.typography.titleSmall,
        )
        info()
    }
}

@Composable
private fun SyncCardFooter(
    syncType: SyncType,
    isSyncRunning: Boolean,
    hasStalledIssues: Boolean,
    pauseRunClicked: () -> Unit,
    removeFolderClicked: () -> Unit,
    issuesInfoClicked: () -> Unit,
    onOpenMegaFolderClicked: () -> Unit,
    onCameraUploadsSettingsClicked: () -> Unit,
    isLowBatteryLevel: Boolean,
    isStorageOverQuota: Boolean,
    isError: Boolean,
    expanded: Boolean,
    isLocalRootChangeNeeded: Boolean,
    onLocalFolderSelected: (Uri) -> Unit = {},
    isExclusionsEnabled: Boolean = false,
    onExclusionsClicked: () -> Unit = {},
    pauseAction: SyncPauseAction? = null,
    showsReviewIssues: Boolean = false,
    isRestyled: Boolean = false,
) {
    val showsPause = pauseAction?.let { it == SyncPauseAction.Pause } ?: isSyncRunning
    val launcher = launchFolderPicker(
        onFolderSelected = { uri ->
            onLocalFolderSelected(uri)
        },
    )
    val actionModifier: (Dp) -> Modifier = { legacyEndPadding ->
        if (isRestyled) {
            Modifier.defaultMinSize(minWidth = 64.dp)
        } else {
            Modifier
                .padding(end = legacyEndPadding)
                .defaultMinSize(minWidth = 56.dp, minHeight = 32.dp)
        }
    }
    val actionTextStyle =
        if (isRestyled) AppTheme.typography.labelSmall else AppTheme.typography.bodySmall
    val actionIconLabelSpacing = if (isRestyled) 4.dp else 8.dp
    when {
        // Inset by the card border width, so that the divider does not darken the border at its ends.
        isRestyled -> StrongDivider(modifier = Modifier.padding(horizontal = 1.dp))
        isError && !expanded -> SubtleDivider(modifier = Modifier.padding(horizontal = 16.dp))
        else -> SubtleDivider(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
        )
    }

    Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = if (isRestyled) {
                // five actions (Issues info on a stalled card) are wider than a 360 dp screen
                Modifier
                    .align(Alignment.CenterEnd)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            } else {
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp, top = 16.dp, bottom = 16.dp)
            },
            horizontalArrangement = if (isRestyled) Arrangement.spacedBy(8.dp) else Arrangement.Start,
        ) {
            if (hasStalledIssues && !showsReviewIssues) {
                SyncCardActionButton(
                    modifier = actionModifier(16.dp),
                    onClick = {
                        Analytics.tracker.trackEvent(SyncCardIssuesInfoButtonPressedEvent)
                        issuesInfoClicked()
                    },
                    icon = coreR.drawable.ic_info,
                    iconColor = SupportColor.Error,
                    textColor = TextColor.Error,
                    text = stringResource(id = R.string.sync_card_sync_issues_info),
                    textStyle = actionTextStyle,
                    iconLabelSpacing = actionIconLabelSpacing,
                )
            }
            SyncCardActionButton(
                modifier = actionModifier(8.dp),
                onClick = {
                    Analytics.tracker.trackEvent(SyncCardOpenMegaFolderButtonPressedEvent)
                    onOpenMegaFolderClicked()
                },
                icon = iconPackR.drawable.ic_folder_open_medium_thin_outline,
                text = stringResource(id = sharedR.string.general_open_button),
                textStyle = actionTextStyle,
                iconLabelSpacing = actionIconLabelSpacing,
            )
            if (syncType == SyncType.TYPE_CAMERA_UPLOADS || syncType == SyncType.TYPE_MEDIA_UPLOADS) {
                SyncCardActionButton(
                    modifier = actionModifier(8.dp),
                    onClick = onCameraUploadsSettingsClicked,
                    icon = coreR.drawable.ic_gear_six_regular_outline,
                    text = stringResource(id = sharedR.string.general_settings),
                    textStyle = actionTextStyle,
                    iconLabelSpacing = actionIconLabelSpacing,
                )
            } else {
                // a root the app holds no SAF grant on, or one the SDK already failed to write an
                // ignore file into, can have its .megaignore read but never written back, so the
                // screen would open and refuse every save; camera and media uploads are excluded
                // for the same reason by sitting outside this branch
                if (isExclusionsEnabled && !isLocalRootChangeNeeded) {
                    SyncCardActionButton(
                        modifier = actionModifier(8.dp)
                            .testTag(TEST_TAG_SYNC_CARD_EXCLUSIONS),
                        onClick = {
                            Analytics.tracker.trackEvent(SyncCardExclusionsButtonPressedEvent)
                            onExclusionsClicked()
                        },
                        icon = iconPackR.drawable.ic_filter_medium_thin_outline,
                        text = stringResource(id = sharedR.string.sync_exclusions_card_action),
                        textStyle = actionTextStyle,
                        iconLabelSpacing = actionIconLabelSpacing,
                    )
                }
                SyncCardActionButton(
                    modifier = actionModifier(16.dp),
                    onClick = {
                        Analytics.tracker.trackEvent(SyncCardPauseRunButtonPressedEvent)
                        if (isLocalRootChangeNeeded) {
                            launcher.launch(null)
                        } else {
                            pauseRunClicked()
                        }
                    },
                    icon = when {
                        showsPause && isRestyled -> iconPackR.drawable.ic_pause_medium_thin_outline
                        showsPause -> coreR.drawable.ic_pause
                        isRestyled -> iconPackR.drawable.ic_play_medium_thin_outline
                        else -> IconPackR.drawable.ic_play_circle_medium_thin_outline
                    },
                    text = if (showsPause && !isLocalRootChangeNeeded) {
                        stringResource(id = R.string.sync_card_pause_sync)
                    } else {
                        stringResource(id = R.string.sync_card_run_sync)
                    },
                    enabled = (!isLowBatteryLevel && !isStorageOverQuota && !isError) || isLocalRootChangeNeeded,
                    iconColor = if (isLocalRootChangeNeeded) SupportColor.Error else null,
                    textColor = if (isLocalRootChangeNeeded) TextColor.Error else TextColor.Primary,
                    textStyle = actionTextStyle,
                    iconLabelSpacing = actionIconLabelSpacing,
                )
                SyncCardActionButton(
                    modifier = actionModifier(8.dp),
                    onClick = {
                        Analytics.tracker.trackEvent(SyncCardStopButtonPressedEvent)
                        removeFolderClicked()
                    },
                    icon = if (isRestyled) {
                        iconPackR.drawable.ic_minus_circle_medium_thin_outline
                    } else {
                        coreR.drawable.ic_minus_circle
                    },
                    text = when (syncType) {
                        SyncType.TYPE_BACKUP -> stringResource(sharedR.string.sync_stop_backup_button)
                        else -> stringResource(sharedR.string.sync_stop_sync_button)
                    },
                    textStyle = actionTextStyle,
                    iconLabelSpacing = actionIconLabelSpacing,
                )
            }
        }
    }
}

@CombinedThemePreviews
@Composable
private fun SyncCardExpandedPreview(
    @PreviewParameter(SyncTypePreviewProvider::class) syncType: SyncType,
) {
    AndroidThemeForPreviews {
        SyncCard(
            SyncUiItem(
                id = 1234L,
                syncType = syncType,
                folderPairName = "Competitors documentation",
                status = SyncStatus.SYNCING,
                hasStalledIssues = false,
                deviceStoragePath = "/storage/emulated/0/Download",
                megaStoragePath = "Competitors documentation",
                megaStorageNodeId = NodeId(1234L),
                expanded = true,
                numberOfFolders = 5,
                totalSizeInBytes = 23552L,
                creationTime = 1699454365L,
                uriPath = UriPath("/storage/emulated/0/Download")
            ),
            pauseRunClicked = {},
            expandClicked = {},
            removeFolderClicked = {},
            issuesInfoClicked = {},
            onOpenDeviceFolderClicked = {},
            onOpenMegaFolderClicked = {},
            onCameraUploadsSettingsClicked = {},
            isLowBatteryLevel = false,
            isStorageOverQuota = false,
            errorRes = null,
            deviceName = "Device Name",
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SyncCardExpandedWithBannerPreview(
    @PreviewParameter(SyncTypePreviewProvider::class) syncType: SyncType,
) {
    AndroidThemeForPreviews {
        SyncCard(
            SyncUiItem(
                id = 1234L,
                syncType = syncType,
                folderPairName = "Competitors documentation",
                status = SyncStatus.SYNCING,
                hasStalledIssues = false,
                deviceStoragePath = "/storage/emulated/0/Download",
                megaStoragePath = "Competitors documentation",
                megaStorageNodeId = NodeId(1234L),
                expanded = true,
                numberOfFolders = 5,
                totalSizeInBytes = 23552L,
                creationTime = 1699454365L,
                uriPath = UriPath("/storage/emulated/0/Download")
            ),
            pauseRunClicked = {},
            expandClicked = {},
            removeFolderClicked = {},
            issuesInfoClicked = {},
            onOpenDeviceFolderClicked = {},
            onOpenMegaFolderClicked = {},
            onCameraUploadsSettingsClicked = {},
            isLowBatteryLevel = false,
            isStorageOverQuota = false,
            errorRes = sharedR.string.general_sync_active_sync_below_path,
            deviceName = "Device Name",
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SyncCardCollapsedPreview(
    @PreviewParameter(SyncTypePreviewProvider::class) syncType: SyncType,
) {
    AndroidThemeForPreviews {
        SyncCard(
            SyncUiItem(
                id = 1234L,
                syncType = syncType,
                folderPairName = "Competitors documentation",
                status = SyncStatus.SYNCING,
                hasStalledIssues = false,
                deviceStoragePath = "/storage/emulated/0/Download",
                megaStoragePath = "Competitors documentation",
                megaStorageNodeId = NodeId(1234L),
                expanded = false,
                numberOfFolders = 5,
                totalSizeInBytes = 23552L,
                creationTime = 1699454365L,
                uriPath = UriPath("/storage/emulated/0/Download")
            ),
            pauseRunClicked = {},
            expandClicked = {},
            removeFolderClicked = {},
            issuesInfoClicked = {},
            onOpenDeviceFolderClicked = {},
            onOpenMegaFolderClicked = {},
            onCameraUploadsSettingsClicked = {},
            isLowBatteryLevel = false,
            isStorageOverQuota = false,
            errorRes = null,
            deviceName = "Device Name",
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SyncCardCollapsedWithBannerPreview(
    @PreviewParameter(SyncTypePreviewProvider::class) syncType: SyncType,
) {
    AndroidThemeForPreviews {
        SyncCard(
            SyncUiItem(
                id = 1234L,
                syncType = syncType,
                folderPairName = "Competitors documentation",
                status = SyncStatus.SYNCING,
                hasStalledIssues = false,
                deviceStoragePath = "/storage/emulated/0/Download",
                megaStoragePath = "Competitors documentation",
                megaStorageNodeId = NodeId(1234L),
                expanded = false,
                numberOfFolders = 5,
                totalSizeInBytes = 23552L,
                creationTime = 1699454365L,
                uriPath = UriPath("/storage/emulated/0/Download")
            ),
            pauseRunClicked = {},
            expandClicked = {},
            removeFolderClicked = {},
            issuesInfoClicked = {},
            onOpenDeviceFolderClicked = {},
            onOpenMegaFolderClicked = {},
            onCameraUploadsSettingsClicked = {},
            isLowBatteryLevel = false,
            isStorageOverQuota = false,
            errorRes = sharedR.string.general_sync_active_sync_below_path,
            deviceName = "Device Name",
        )
    }
}

internal const val TEST_TAG_SYNC_CARD_EXCLUSIONS = "sync_card:exclusions_action"
internal const val TEST_TAG_SYNC_CARD_INFO_BUTTON = "sync_card:info_button"
