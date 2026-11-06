package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import mega.android.core.ui.components.profile.MediumProfilePicture
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.chat.components.message.contact.ContactMessageContentView
import mega.privacy.android.feature.chat.components.message.richlink.RichLinkContentView
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview
import java.io.File
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows the loaded content of a MEGA link of a text message as a card.
 *
 * @param preview The loaded content of the link.
 * @param modifier [Modifier]
 */
@Composable
internal fun ChatLinkPreviewCard(
    preview: ChatLinkPreview,
    modifier: Modifier = Modifier,
) {
    val cardModifier = modifier.testTag(CHAT_LINK_PREVIEW_CARD_TAG)
    when (preview) {
        is ChatLinkPreview.Contact -> ContactMessageContentView(
            userName = preview.fullName,
            email = preview.email,
            status = preview.status,
            avatar = {
                MediumProfilePicture(
                    imageFile = preview.avatar.imageFilePath?.let(::File),
                    name = preview.avatar.name,
                    contentDescription = preview.avatar.name,
                    avatarColor = preview.avatar.color?.let(::Color) ?: Color.Unspecified,
                    modifier = Modifier.matchParentSize(),
                )
            },
            modifier = cardModifier,
        )

        is ChatLinkPreview.Chat -> if (preview.isAvailable) {
            RichLinkContentView(
                contentTitle = preview.title,
                contentDescription = pluralStringResource(
                    sharedR.plurals.general_number_participants,
                    preview.numberOfParticipants.toInt(),
                    preview.numberOfParticipants.toInt(),
                ),
                image = iconPackR.drawable.ic_chat_group_link,
                icon = MEGA_ICON,
                host = preview.link.host(),
                modifier = cardModifier,
            )
        } else {
            RichLinkContentView(
                contentTitle = stringResource(sharedR.string.invalid_chat_link_error_message),
                icon = MEGA_ICON,
                host = preview.link.host(),
                modifier = cardModifier,
            )
        }

        is ChatLinkPreview.Folder -> RichLinkContentView(
            contentTitle = preview.folderName,
            contentDescription = folderContentText(preview.numberOfFolders, preview.numberOfFiles) +
                    "\n" + formatFileSize(preview.size, LocalContext.current),
            image = iconPackR.drawable.ic_folder_medium_solid,
            isFullImage = false,
            icon = MEGA_ICON,
            host = preview.link.host(),
            modifier = cardModifier,
        )

        is ChatLinkPreview.File -> RichLinkContentView(
            contentTitle = preview.fileName,
            contentDescription = formatFileSize(preview.size, LocalContext.current),
            image = preview.iconRes,
            isFullImage = false,
            icon = MEGA_ICON,
            host = preview.link.host(),
            modifier = cardModifier,
        )
    }
}

@Composable
private fun folderContentText(numberOfFolders: Int, numberOfFiles: Int): String = when {
    numberOfFolders == 0 && numberOfFiles == 0 ->
        stringResource(sharedR.string.empty_file_browser_folder)

    numberOfFolders == 0 -> pluralStringResource(
        sharedR.plurals.num_of_files_with_parameter,
        numberOfFiles,
        numberOfFiles,
    )

    numberOfFiles == 0 -> pluralStringResource(
        sharedR.plurals.num_of_folders_with_parameter,
        numberOfFolders,
        numberOfFolders,
    )

    else -> pluralStringResource(
        sharedR.plurals.num_of_folders_and_num_of_files,
        numberOfFolders,
        numberOfFolders,
    ) + pluralStringResource(
        sharedR.plurals.num_of_files_with_parameter,
        numberOfFiles,
        numberOfFiles,
    )
}

private fun String.host() = toUri().authority.orEmpty()

private val MEGA_ICON = iconPackR.drawable.ic_chat_link_mega_logo

/**
 * Test tag for a link preview card in a text message.
 */
const val CHAT_LINK_PREVIEW_CARD_TAG = "chat_link_preview_card"
