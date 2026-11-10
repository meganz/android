package mega.privacy.android.feature.zipbrowser.presentation.preview.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.indicators.LargeInfiniteSpinnerIndicator
import mega.android.core.ui.components.indicators.MegaAnimatedLinearProgressIndicator
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipPreviewPageState
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Pages over the same-kind siblings of the tapped entry. Each page resolves its own entry out of
 * the archive, so a page that is still extracting, or that fails, never takes the pager with it.
 */
@Composable
internal fun ZipEntryPreviewPager(
    pagerState: PagerState,
    entryPaths: List<String>,
    pages: Map<String, ZipPreviewPageState>,
    fileTypes: Map<String, FileTypeInfo>,
    onPageSettled: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDecodeFailed: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(pagerState.settledPage, entryPaths) {
        entryPaths.getOrNull(pagerState.settledPage)?.let(onPageSettled)
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier
            .fillMaxSize()
            .testTag(ZIP_PREVIEW_PAGER_TAG),
    ) { page ->
        val entryPath = entryPaths.getOrNull(page) ?: return@HorizontalPager
        ZipPreviewPage(
            entryPath = entryPath,
            state = pages[entryPath] ?: ZipPreviewPageState.Pending,
            fileType = fileTypes[entryPath],
            onRetry = { onRetry(entryPath) },
            onDecodeFailed = { onDecodeFailed(entryPath) },
        )
    }
}

@Composable
private fun ZipPreviewPage(
    entryPath: String,
    state: ZipPreviewPageState,
    fileType: FileTypeInfo?,
    onRetry: () -> Unit,
    onDecodeFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val preparing = stringResource(sharedR.string.zip_browser_preparing_preview)
        when (state) {
            ZipPreviewPageState.Pending -> LargeInfiniteSpinnerIndicator(
                modifier = Modifier
                    .testTag(ZIP_PREVIEW_LOADING_TAG)
                    .semantics {
                        contentDescription = preparing
                        liveRegion = LiveRegionMode.Polite
                    },
            )

            is ZipPreviewPageState.Extracting -> MegaAnimatedLinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .testTag(ZIP_PREVIEW_PROGRESS_TAG)
                    .semantics {
                        contentDescription = preparing
                        liveRegion = LiveRegionMode.Polite
                    },
                indicatorProgress = state.progress,
            )

            is ZipPreviewPageState.Ready -> if (fileType is ImageFileTypeInfo) {
                AsyncImage(
                    model = state.localPath,
                    contentDescription = entryPath.substringAfterLast('/'),
                    contentScale = ContentScale.Fit,
                    // Bytes that extract cleanly can still fail to decode, which would otherwise
                    // leave a blank page with nothing to say why.
                    onError = { onDecodeFailed() },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ZIP_PREVIEW_IMAGE_TAG),
                )
            } else {
                // A type with no viewer of its own falls back to its name and size rather than an
                // error, so the file can still be taken out of the archive.
                ZipPreviewPlaceholder(
                    name = entryPath.substringAfterLast('/'),
                    sizeInBytes = state.sizeInBytes,
                )
            }

            is ZipPreviewPageState.Failed -> ZipPreviewPageError(
                state = state,
                onRetry = onRetry,
            )
        }
    }
}

/**
 * A damaged entry offers no retry, since it would read the same bad bytes again; the screen
 * explains it in a dialog instead. Anything else may work the next time, so it can be retried. On
 * a page that stopped on the password, retry asks for the password again, because the dialog may
 * have been dismissed and the pager may have no other page to bring it back.
 */
@Composable
private fun ZipPreviewPageError(
    state: ZipPreviewPageState.Failed,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cause = state.cause
    val title = when {
        cause == ZipArchiveException.WrongPassword ->
            stringResource(sharedR.string.zip_browser_password_dialog_error_incorrect)

        cause == ZipArchiveException.PasswordRequired ->
            stringResource(sharedR.string.zip_browser_password_dialog_title)

        state.isDamaged -> stringResource(sharedR.string.zip_browser_preview_damaged_dialog_title)

        else -> stringResource(sharedR.string.zip_browser_preview_error_title)
    }
    val isRetryable = !state.isDamaged
    val needsPassword = cause == ZipArchiveException.WrongPassword ||
            cause == ZipArchiveException.PasswordRequired

    EmptyStateView(
        modifier = modifier.testTag(ZIP_PREVIEW_ERROR_TAG),
        imagePainter = painterResource(id = iconPackR.drawable.ic_files_glass),
        title = title,
        description = if (isRetryable && !needsPassword) {
            SpannableText(stringResource(sharedR.string.zip_browser_preview_error_description))
        } else {
            null
        },
        primaryAction = if (isRetryable) {
            @Composable {
                PrimaryFilledButton(
                    modifier = Modifier
                        .wrapContentSize()
                        .testTag(ZIP_PREVIEW_RETRY_TAG),
                    text = stringResource(sharedR.string.general_try_again),
                    onClick = onRetry,
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun ZipPreviewPlaceholder(
    name: String,
    sizeInBytes: Long,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp)
            .testTag(ZIP_PREVIEW_PLACEHOLDER_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MegaText(
            text = name,
            textColor = TextColor.Primary,
            style = AppTheme.typography.titleMedium,
        )
        MegaText(
            text = formatFileSize(sizeInBytes, LocalContext.current),
            textColor = TextColor.Secondary,
            style = AppTheme.typography.bodyMedium,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ZipPreviewPagePlaceholderPreview() {
    AndroidThemeForPreviews {
        ZipPreviewPage(
            entryPath = "Holiday/notes.pdf",
            state = ZipPreviewPageState.Ready(localPath = "", sizeInBytes = 2_400_000L),
            fileType = null,
            onRetry = {},
            onDecodeFailed = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ZipPreviewPageExtractingPreview() {
    AndroidThemeForPreviews {
        ZipPreviewPage(
            entryPath = "Holiday/IMG_0001.jpg",
            state = ZipPreviewPageState.Extracting(progress = 0.4f),
            fileType = null,
            onRetry = {},
            onDecodeFailed = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ZipPreviewPageRetryableErrorPreview() {
    AndroidThemeForPreviews {
        ZipPreviewPage(
            entryPath = "Holiday/IMG_0001.jpg",
            state = ZipPreviewPageState.Failed(ZipArchiveException.RemoteReadFailed()),
            fileType = null,
            onRetry = {},
            onDecodeFailed = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun ZipPreviewPagePasswordRequiredPreview() {
    AndroidThemeForPreviews {
        ZipPreviewPage(
            entryPath = "Holiday/IMG_0001.jpg",
            state = ZipPreviewPageState.Failed(ZipArchiveException.PasswordRequired),
            fileType = null,
            onRetry = {},
            onDecodeFailed = {},
        )
    }
}

internal const val ZIP_PREVIEW_PLACEHOLDER_TAG = "zip_entry_preview:placeholder"
internal const val ZIP_PREVIEW_PAGER_TAG = "zip_entry_preview:pager"
internal const val ZIP_PREVIEW_LOADING_TAG = "zip_entry_preview:loading"
internal const val ZIP_PREVIEW_PROGRESS_TAG = "zip_entry_preview:progress"
internal const val ZIP_PREVIEW_IMAGE_TAG = "zip_entry_preview:image"
internal const val ZIP_PREVIEW_ERROR_TAG = "zip_entry_preview:error"
internal const val ZIP_PREVIEW_RETRY_TAG = "zip_entry_preview:retry"
