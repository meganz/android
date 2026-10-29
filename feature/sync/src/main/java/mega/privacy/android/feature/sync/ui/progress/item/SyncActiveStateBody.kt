package mega.privacy.android.feature.sync.ui.progress.item

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Draws every Active-tab body except the transfer list. It is the `activeState` slot of the
 * shell. Every paused, completed and up-to-date body reads "No active transfers", because the
 * banner explains the cause.
 */
@Composable
internal fun SyncActiveStateBody(
    body: SyncProgressBody,
    modifier: Modifier = Modifier,
) {
    when (body) {
        SyncProgressBody.Loading -> SyncItemLoadingSkeleton(modifier)
        // The screen closes itself soon after its sync disappears, so a message would only flash.
        SyncProgressBody.NoSyncs -> SyncItemLoadingSkeleton(modifier)
        is SyncProgressBody.Transfers -> Unit
        is SyncProgressBody.Preparing -> SyncActiveMessage(
            title = pluralStringResource(
                sharedR.plurals.sync_progress_preparing_title,
                body.filesLeft,
                rememberFormattedCount(body.filesLeft),
            ),
            tag = TEST_TAG_SYNC_ACTIVE_PREPARING,
            modifier = modifier,
        )

        is SyncProgressBody.Busy -> SyncActiveMessage(
            title = stringResource(busyTitle(body.work)),
            tag = TEST_TAG_SYNC_ACTIVE_BUSY,
            modifier = modifier,
        )

        is SyncProgressBody.Paused,
        SyncProgressBody.Completed,
        is SyncProgressBody.UpToDate,
            -> SyncActiveMessage(
            title = stringResource(sharedR.string.transfers_no_active_transfers_empty_text),
            tag = TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS,
            modifier = modifier,
        )
    }
}

@StringRes
private fun busyTitle(work: SyncEngineWork): Int = when (work) {
    SyncEngineWork.Scanning -> sharedR.string.sync_card_panel_checking
    SyncEngineWork.Syncing,
    SyncEngineWork.Waiting,
    SyncEngineWork.Transferring,
        -> R.string.sync_list_sync_state_syncing
}

/**
 * [EmptyStateView] fills the height and does not scroll, so it would clip at a large font or in
 * landscape. The scrolling column with a minimum height of the viewport keeps it centred when it
 * fits and scrollable when it does not.
 */
@Composable
private fun SyncActiveMessage(
    title: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyStateView(
                imagePainter = painterResource(iconPackR.drawable.ic_arrow_up_down_glass),
                title = title,
                modifier = Modifier
                    .semantics(mergeDescendants = true) {}
                    .testTag(tag),
            )
        }
    }
}

internal const val TEST_TAG_SYNC_ACTIVE_PREPARING = "sync_active_body:preparing"
internal const val TEST_TAG_SYNC_ACTIVE_BUSY = "sync_active_body:busy"
internal const val TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS = "sync_active_body:no_active_transfers"

@CombinedThemePreviews
@Composable
private fun SyncActiveStateBodyPreview(
    @PreviewParameter(SyncActiveStateBodyPreviewProvider::class) body: SyncProgressBody,
) {
    AndroidThemeForPreviews {
        SyncActiveStateBody(body = body, modifier = Modifier.fillMaxSize())
    }
}

private class SyncActiveStateBodyPreviewProvider : PreviewParameterProvider<SyncProgressBody> {
    override val values = sequenceOf(
        SyncProgressBody.Preparing(1_309),
        SyncProgressBody.Busy(SyncEngineWork.Scanning),
        SyncProgressBody.UpToDate(isAccountFull = false),
    )
}
