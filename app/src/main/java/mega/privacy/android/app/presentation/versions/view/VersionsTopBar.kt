package mega.privacy.android.app.presentation.versions.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuAction
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.model.menu.MenuActionWithoutIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Top app bar of the file versions screen when it is not in selection mode
 *
 * @param showDeleteHistory True to show the "Delete version history" action
 * @param showSelect True to show the "Select all" action in the overflow menu
 * @param onBackPressed Called when the back button is pressed
 * @param onDeleteHistoryClicked Called when the "Delete version history" action is clicked
 * @param onSelectClicked Called when the "Select all" action is clicked
 * @param modifier [Modifier]
 */
@Composable
fun VersionsTopBar(
    showDeleteHistory: Boolean,
    showSelect: Boolean,
    onBackPressed: () -> Unit,
    onDeleteHistoryClicked: () -> Unit,
    onSelectClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MegaTopAppBar(
        modifier = modifier,
        title = stringResource(sharedR.string.title_section_versions),
        navigationType = AppBarNavigationType.Back(onBackPressed),
        actions = buildList {
            if (showDeleteHistory) add(VersionsTopBarMenuAction.DeleteHistory)
            if (showSelect) add(VersionsTopBarMenuAction.Select)
        },
        onActionPressed = { action ->
            when (action) {
                VersionsTopBarMenuAction.DeleteHistory -> onDeleteHistoryClicked()
                VersionsTopBarMenuAction.Select -> onSelectClicked()
                else -> Unit
            }
        },
    )
}

/**
 * Actions of [VersionsTopBar]
 */
internal sealed interface VersionsTopBarMenuAction : MenuAction {

    /**
     * Deletes every previous version of the file
     */
    data object DeleteHistory : VersionsTopBarMenuAction, MenuActionWithIcon {
        @Composable
        override fun getDescription() = stringResource(R.string.delete_versions)

        @Composable
        override fun getIconPainter() = painterResource(R.drawable.ic_remove_versions)

        override val orderInCategory = 100

        override val testTag = VERSIONS_TOP_BAR_DELETE_HISTORY_TAG
    }

    /**
     * Selects every previous version of the file
     */
    data object Select : MenuActionWithoutIcon(
        descriptionRes = sharedR.string.action_select_all,
        testTag = VERSIONS_TOP_BAR_SELECT_TAG,
    ), VersionsTopBarMenuAction {
        override val orderInCategory = 110
    }
}

@CombinedThemePreviews
@Composable
private fun VersionsTopBarPreview() {
    AndroidThemeForPreviews {
        VersionsTopBar(
            showDeleteHistory = true,
            showSelect = true,
            onBackPressed = {},
            onDeleteHistoryClicked = {},
            onSelectClicked = {},
        )
    }
}

internal const val VERSIONS_TOP_BAR_DELETE_HISTORY_TAG = "versions_top_bar:delete_history"
internal const val VERSIONS_TOP_BAR_SELECT_TAG = "versions_top_bar:select"
