package mega.privacy.android.app.presentation.imagepreview.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.BlurMegaTopAppBar
import mega.android.core.ui.model.menu.MenuAction
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.app.R
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import java.text.NumberFormat
import java.util.Locale

/**
 * Top app bar of the media preview when [mega.privacy.android.domain.featuretoggle.ApiFeatures.MediaPreviewFloatingToolbar]
 * is enabled. It shows the file name, the position of the file as the subtitle, and the
 * Favourite, Info and More actions.
 *
 * @param fileName Name of the current file.
 * @param currentPage Position of the current file, starting at 1.
 * @param pageCount Number of files in the preview. The subtitle shows only when [pageCount] is
 *   more than 1.
 * @param isFavourite True when the current file is a favourite, so that the heart is filled.
 * @param showFavourite True to show the Favourite action.
 * @param showInfo True to show the Info action.
 * @param showMore True to show the More action.
 */
@Composable
internal fun ImagePreviewTopAppBar(
    fileName: String,
    currentPage: Int,
    pageCount: Int,
    isFavourite: Boolean,
    showFavourite: Boolean,
    showInfo: Boolean,
    showMore: Boolean,
    onClickBack: () -> Unit,
    onClickFavourite: () -> Unit,
    onClickInfo: () -> Unit,
    onClickMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = if (pageCount > 1) {
        formatPageCounter(
            pattern = stringResource(R.string.wizard_steps_indicator),
            currentPage = currentPage,
            pageCount = pageCount,
            locale = LocalConfiguration.current.locales[0],
        )
    } else {
        null
    }
    val actions = buildList {
        if (showFavourite) {
            add(
                if (isFavourite) {
                    ImagePreviewTopAppBarAction.RemoveFavourite
                } else {
                    ImagePreviewTopAppBarAction.AddFavourite
                }
            )
        }
        if (showInfo) add(ImagePreviewTopAppBarAction.Info)
        if (showMore) add(CommonMenuAction.More)
    }
    TranslucentTopAppBar(
        modifier = modifier,
        title = fileName,
        subtitle = subtitle,
        navigationType = AppBarNavigationType.Back(onClickBack),
        actions = actions,
        onActionPressed = { action: MenuAction ->
            when (action) {
                ImagePreviewTopAppBarAction.AddFavourite,
                ImagePreviewTopAppBarAction.RemoveFavourite,
                    -> onClickFavourite()

                ImagePreviewTopAppBarAction.Info -> onClickInfo()
                CommonMenuAction.More -> onClickMore()
            }
        },
    )
}

/**
 * Top app bar with a 70 % page background, for a bar that is drawn over a photo.
 *
 * The blur token of [BlurMegaTopAppBar] is almost transparent because it expects a blur effect
 * behind the bar. Without the page background, the title is hard to read on some photos.
 */
@Composable
private fun TranslucentTopAppBar(
    title: String,
    subtitle: String?,
    navigationType: AppBarNavigationType,
    actions: List<MenuAction>,
    onActionPressed: (MenuAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    BlurMegaTopAppBar(
        modifier = modifier
            .fillMaxWidth()
            .background(DSTokens.colors.background.pageBackground.copy(alpha = 0.7f)),
        title = title,
        subtitle = subtitle,
        navigationType = navigationType,
        actions = actions,
        onActionPressed = onActionPressed,
    )
}

/**
 * Formats [pattern], for example "%1$d of %2$d", with the numbers in the format of [locale], so
 * that a large count shows with grouping separators ("25 of 10,003"). A "%d" placeholder does not
 * add grouping separators, so the placeholders are changed to "%s".
 */
internal fun formatPageCounter(
    pattern: String,
    currentPage: Int,
    pageCount: Int,
    locale: Locale,
): String {
    val numberFormat = NumberFormat.getIntegerInstance(locale)
    return String.format(
        locale,
        pattern.replace("\$d", "\$s"),
        numberFormat.format(currentPage),
        numberFormat.format(pageCount),
    )
}

internal sealed interface ImagePreviewTopAppBarAction : MenuActionWithIcon {

    data object AddFavourite : ImagePreviewTopAppBarAction {
        override val testTag = IMAGE_PREVIEW_TOP_APP_BAR_ADD_FAVOURITE

        @Composable
        override fun getDescription() = stringResource(R.string.file_properties_favourite)

        @Composable
        override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Outline.Heart)

        override val orderInCategory = 10
    }

    data object RemoveFavourite : ImagePreviewTopAppBarAction {
        override val testTag = IMAGE_PREVIEW_TOP_APP_BAR_REMOVE_FAVOURITE

        @Composable
        override fun getDescription() = stringResource(R.string.file_properties_unfavourite)

        @Composable
        override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Solid.Heart)

        override val orderInCategory = 10
    }

    data object Info : ImagePreviewTopAppBarAction {
        override val testTag = IMAGE_PREVIEW_TOP_APP_BAR_INFO

        @Composable
        override fun getDescription() = stringResource(R.string.general_info)

        @Composable
        override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Outline.Info)

        override val orderInCategory = 20
    }
}

@CombinedThemePreviews
@Composable
private fun ImagePreviewTopAppBarPreview() {
    AndroidThemeForPreviews {
        ImagePreviewTopAppBar(
            fileName = "IMG_20261130_101530.jpg",
            currentPage = 25,
            pageCount = 10_003,
            isFavourite = true,
            showFavourite = true,
            showInfo = true,
            showMore = true,
            onClickBack = {},
            onClickFavourite = {},
            onClickInfo = {},
            onClickMore = {},
        )
    }
}
