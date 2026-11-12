package mega.privacy.android.app.presentation.notification.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.feature.notifications.snowflakes.NotificationItemViewM3
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Baselines for the link activity and file request notification rows, one per wording the
 * two alert types can produce. They are also the translator-facing screenshots for the
 * strings these rows use.
 */
class NotificationItemAlertScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LinkActivityNotification() {
        AndroidThemeForPreviews {
            NotificationItemViewM3(
                titleColor = TextColor.Warning,
                typeTitle = stringResource(sharedR.string.notifications_link_activity_section),
                title = LINK_NAME,
                description = stringResource(
                    sharedR.string.notifications_link_activity_message,
                    pluralStringResource(
                        sharedR.plurals.notifications_link_activity_views,
                        VIEW_COUNT,
                        VIEW_COUNT
                    ),
                    pluralStringResource(
                        sharedR.plurals.notifications_link_activity_downloads,
                        DOWNLOAD_COUNT,
                        DOWNLOAD_COUNT
                    ),
                ),
                subText = null,
                date = DATE,
                isUnread = true,
                onClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileRequestNotificationWithFilesOnly() {
        AndroidThemeForPreviews {
            FileRequestNotification(
                description = pluralStringResource(
                    sharedR.plurals.notifications_file_request_added_files,
                    FILE_COUNT,
                    FILE_COUNT
                )
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileRequestNotificationWithFoldersOnly() {
        AndroidThemeForPreviews {
            FileRequestNotification(
                description = pluralStringResource(
                    sharedR.plurals.notifications_file_request_added_folders,
                    FOLDER_COUNT,
                    FOLDER_COUNT
                )
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileRequestNotificationWithFilesAndFolders() {
        AndroidThemeForPreviews {
            FileRequestNotification(
                description = stringResource(
                    sharedR.string.notifications_file_request_added_files_and_folders,
                    pluralStringResource(
                        sharedR.plurals.num_of_files_with_parameter,
                        FILE_COUNT,
                        FILE_COUNT
                    ),
                    pluralStringResource(
                        sharedR.plurals.num_of_folders_with_parameter,
                        FOLDER_COUNT,
                        FOLDER_COUNT
                    ),
                )
            )
        }
    }

    @Composable
    private fun FileRequestNotification(description: String) {
        NotificationItemViewM3(
            titleColor = TextColor.Warning,
            typeTitle = stringResource(sharedR.string.notifications_file_request_section),
            title = FILE_REQUEST_FOLDER_NAME,
            description = description,
            subText = null,
            date = DATE,
            isUnread = true,
            onClick = {},
        )
    }
}

private const val LINK_NAME = "Brand guidelines.pdf"
private const val FILE_REQUEST_FOLDER_NAME = "Client uploads"
private const val DATE = "29 October 2026 07:17"
private const val VIEW_COUNT = 12
private const val DOWNLOAD_COUNT = 3
private const val FILE_COUNT = 2
private const val FOLDER_COUNT = 1
