package mega.privacy.android.app.appstate.global.call

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import mega.android.core.ui.components.LocalMegaScaffoldTopBanner
import mega.privacy.android.app.mediaplayer.miniplayer.MiniAudioPlayerHost
import mega.privacy.android.app.presentation.transfers.view.sheet.CompletedTransferActionsSheetHost
import mega.privacy.android.app.sslverification.banner.rememberSecureConnectionBanner
import mega.privacy.android.navigation.contract.state.CompletedTransferActionsSheetSlot
import mega.privacy.android.navigation.contract.state.LocalCompletedTransferActionsSheet
import mega.privacy.android.navigation.contract.state.LocalMiniAudioPlayer
import mega.privacy.android.navigation.contract.state.MiniAudioPlayerSlot

/**
 * The single place the app-shell CompositionLocals are provided: the secure connection banner and
 * the return-to-call banner through [LocalMegaScaffoldTopBanner], the audio mini player through [LocalMiniAudioPlayer] and the
 * completed transfer actions sheet through [LocalCompletedTransferActionsSheet]. Every host that
 * renders app destinations, the activity shell and standalone activities alike, must wrap them in
 * this, or its screens stay on the no-op defaults and silently lose the banner, the mini player
 * and the actions sheet.
 *
 * @param showTopBanner whether the top banners are offered to the content. False for the
 * immersive viewers, which never had a return-to-call affordance and whose chrome is meant to
 * stay out of the way.
 * @param content content that can read the shell locals.
 */
@Composable
fun ProvideAppShellLocals(
    showTopBanner: Boolean = true,
    content: @Composable () -> Unit,
) {
    ProvideAppShellLocals(
        topBanner = if (showTopBanner) rememberAppShellTopBanner() else null,
        miniAudioPlayer = { modifier, applyNavigationBarsPadding ->
            MiniAudioPlayerHost(
                modifier = modifier,
                applyNavigationBarsPadding = applyNavigationBarsPadding,
            )
        },
        content = content,
    )
}

@Composable
internal fun ProvideAppShellLocals(
    topBanner: (@Composable () -> Unit)?,
    miniAudioPlayer: MiniAudioPlayerSlot,
    completedTransferActionsSheet: CompletedTransferActionsSheetSlot =
        { transfer, fileTypeResId, previewUri, navigationHandler, onClear, onDismiss ->
            CompletedTransferActionsSheetHost(
                completedTransfer = transfer,
                fileTypeResId = fileTypeResId,
                previewUri = previewUri,
                navigationHandler = navigationHandler,
                onClear = onClear,
                onDismiss = onDismiss,
            )
        },
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMegaScaffoldTopBanner provides topBanner,
        LocalMiniAudioPlayer provides miniAudioPlayer,
        LocalCompletedTransferActionsSheet provides completedTransferActionsSheet,
        content = content,
    )
}

@Composable
private fun rememberAppShellTopBanner(): @Composable () -> Unit {
    val secureConnectionBanner = rememberSecureConnectionBanner()
    val ongoingCallBanner = rememberOngoingCallBanner()
    return remember<@Composable () -> Unit>(secureConnectionBanner, ongoingCallBanner) {
        {
            AppShellTopBanners(
                secureConnectionBanner = secureConnectionBanner,
                ongoingCallBanner = ongoingCallBanner,
            )
        }
    }
}

/**
 * Stacks the app-shell top banners in one slot, because the scaffold places everything the slot
 * emits at the same position beneath the top bar.
 */
@Composable
internal fun AppShellTopBanners(
    secureConnectionBanner: @Composable () -> Unit,
    ongoingCallBanner: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        secureConnectionBanner()
        ongoingCallBanner()
    }
}
