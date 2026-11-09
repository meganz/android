package mega.privacy.android.app.presentation.settings.customisenavigation

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.presentation.settings.customisenavigation.model.CustomiseNavigationUiState
import mega.privacy.android.app.presentation.settings.customisenavigation.model.NavigationItemUiModel
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Baselines for [CustomiseNavigationScreen]: the default arrangement, the full
 * selection, the too many items warning in place of the preview bar with the counter in its
 * warning state, and the default arrangement in landscape.
 */
class CustomiseNavigationScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CustomiseNavigationScreenDefaultArrangement() {
        AndroidThemeForPreviews {
            CustomiseNavigationScreen(
                state = data(
                    selected = listOf(drive, media),
                    available = listOf(chat, shares),
                ),
                onBackPressed = {},
                onSave = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CustomiseNavigationScreenFullSelection() {
        AndroidThemeForPreviews {
            CustomiseNavigationScreen(
                state = data(
                    selected = listOf(chat, drive, media),
                    available = listOf(shares),
                ),
                onBackPressed = {},
                onSave = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CustomiseNavigationScreenTooManyItems() {
        AndroidThemeForPreviews {
            CustomiseNavigationScreen(
                state = data(
                    selected = listOf(drive, media, chat, shares),
                    available = emptyList(),
                ),
                onBackPressed = {},
                onSave = {},
            )
        }
    }

    /**
     * In landscape, the Save button must have the same horizontal insets as the cards above it.
     */
    @PreviewTest
    @Preview(
        showBackground = true,
        backgroundColor = 0xFF121212,
        name = "1-Dark theme",
        uiMode = Configuration.UI_MODE_NIGHT_YES,
        apiLevel = 33,
        device = LANDSCAPE_DEVICE,
    )
    @Preview(
        showBackground = true,
        name = "2-Light theme",
        uiMode = Configuration.UI_MODE_NIGHT_NO,
        apiLevel = 33,
        device = LANDSCAPE_DEVICE,
    )
    @Composable
    fun CustomiseNavigationScreenLandscape() {
        AndroidThemeForPreviews {
            CustomiseNavigationScreen(
                state = data(
                    selected = listOf(drive, media),
                    available = listOf(chat, shares),
                ),
                onBackPressed = {},
                onSave = {},
            )
        }
    }

    private fun data(
        selected: List<NavigationItemUiModel>,
        available: List<NavigationItemUiModel>,
    ) = CustomiseNavigationUiState.Data(
        baseArrangement = selected,
        availableItems = available,
        firstItem = home,
        menuItem = menu,
        defaultArrangementIds = listOf("drive", "media"),
        savedEvent = consumed,
    )

    private val home = NavigationItemUiModel(
        id = "home",
        label = sharedR.string.general_section_home,
        title = sharedR.string.general_section_home,
        icon = IconPack.Medium.Thin.Outline.Home,
    )
    private val drive = NavigationItemUiModel(
        id = "drive",
        label = sharedR.string.general_drive,
        title = sharedR.string.general_drive,
        icon = IconPack.Medium.Thin.Outline.Folder,
    )
    private val media = NavigationItemUiModel(
        id = "media",
        label = sharedR.string.media_feature_title,
        title = sharedR.string.media_feature_title,
        icon = IconPack.Medium.Thin.Outline.Image01,
    )
    private val chat = NavigationItemUiModel(
        id = "chat",
        label = sharedR.string.general_chat,
        title = sharedR.string.general_chat,
        icon = IconPack.Medium.Thin.Outline.MessageChatCircle,
    )
    private val shares = NavigationItemUiModel(
        id = "shares",
        label = sharedR.string.navigation_label_shared,
        title = sharedR.string.video_section_videos_location_option_shared_items,
        icon = IconPack.Medium.Thin.Outline.FolderUsers,
    )
    private val menu = NavigationItemUiModel(
        id = "menu",
        label = sharedR.string.general_menu,
        title = sharedR.string.general_menu,
        icon = IconPack.Medium.Thin.Outline.Menu01,
    )

    private companion object {
        const val LANDSCAPE_DEVICE =
            "spec:width=411dp,height=891dp,dpi=420,orientation=landscape,cutout=punch_hole"
    }
}
