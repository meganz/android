package mega.privacy.android.feature.chat.room.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the message actions and of select mode that the caller supplies.
 *
 * @property selectMessagesTitle Title of the app bar in select mode before the user selects a
 * message.
 * @property sendMessage Label of [MessageAction.SendMessage].
 * @property retry Label of [MessageAction.Retry].
 * @property resumeTransfers Label of [MessageAction.ResumeTransfers].
 */
@Immutable
data class ChatMessageActionTexts(
    val selectMessagesTitle: String,
    val sendMessage: String,
    val retry: String,
    val resumeTransfers: String,
)

/**
 * The app bar of the chat room in select mode. It shows the number of selected messages and the
 * [actions] that apply to all of them. Close stops select mode.
 *
 * @param selectedCount Number of selected messages.
 * @param actions The actions that apply to the selected messages. Only the actions that
 * [MessageAction.isAvailableInToolbar] allows show.
 * @param texts Texts of the message actions that the caller supplies.
 * @param onActionClick Called with the action that the user selected.
 * @param onClose Stops select mode.
 * @param modifier [Modifier]
 */
@Composable
fun ChatRoomSelectionAppBar(
    selectedCount: Int,
    actions: ImmutableList<MessageAction>,
    texts: ChatMessageActionTexts,
    onActionClick: (MessageAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MegaTopAppBar(
        modifier = modifier.testTag(CHAT_ROOM_SELECTION_APP_BAR_TAG),
        title = if (selectedCount == 0) texts.selectMessagesTitle else selectedCount.toString(),
        navigationType = AppBarNavigationType.Close(onClose),
        actions = actions.filter { it.isAvailableInToolbar }
            .map { MessageActionMenuItem(it, texts) },
        onActionPressed = { item -> (item as? MessageActionMenuItem)?.action?.let(onActionClick) },
    )
}

/**
 * The label of the message action.
 */
@Composable
internal fun MessageAction.label(texts: ChatMessageActionTexts): String = when (this) {
    MessageAction.OpenWith -> stringResource(sharedR.string.external_play)
    MessageAction.ContactInfo -> stringResource(sharedR.string.general_info)
    MessageAction.SendMessage -> texts.sendMessage
    MessageAction.Invite -> stringResource(sharedR.string.contact_invite)
    MessageAction.Edit, MessageAction.EditLocation ->
        stringResource(sharedR.string.title_edit_profile_info)

    MessageAction.Copy -> stringResource(sharedR.string.general_copy)
    MessageAction.Forward -> stringResource(sharedR.string.forward_menu_item)
    MessageAction.Share -> stringResource(sharedR.string.general_share)
    MessageAction.Select -> stringResource(sharedR.string.general_select)
    MessageAction.Import -> stringResource(sharedR.string.add_to_cloud)
    MessageAction.SaveToDevice -> stringResource(sharedR.string.general_save_to_device)
    MessageAction.AvailableOffline ->
        stringResource(sharedR.string.file_properties_available_offline)

    MessageAction.Retry -> texts.retry
    MessageAction.ResumeTransfers -> texts.resumeTransfers
    MessageAction.Delete -> stringResource(sharedR.string.general_delete)
}

/**
 * The icon of the message action.
 */
internal val MessageAction.icon: ImageVector
    get() = when (this) {
        MessageAction.OpenWith -> IconPack.Medium.Thin.Outline.ExternalLink
        MessageAction.ContactInfo -> IconPack.Medium.Thin.Outline.Info
        MessageAction.SendMessage -> IconPack.Medium.Thin.Outline.MessageChatCircle
        MessageAction.Invite -> IconPack.Medium.Thin.Outline.PlusCircle
        MessageAction.Edit, MessageAction.EditLocation -> IconPack.Medium.Thin.Outline.Pen2
        MessageAction.Copy -> IconPack.Medium.Thin.Outline.Copy01
        MessageAction.Forward -> IconPack.Medium.Thin.Outline.CornerUpRight
        MessageAction.Share -> IconPack.Medium.Thin.Outline.ShareNetwork
        MessageAction.Select -> IconPack.Medium.Thin.Outline.CheckCircle
        MessageAction.Import -> IconPack.Medium.Thin.Outline.CloudUpload
        MessageAction.SaveToDevice -> IconPack.Medium.Thin.Outline.Download
        MessageAction.AvailableOffline -> IconPack.Medium.Thin.Outline.ArrowDownCircle
        MessageAction.Retry -> IconPack.Medium.Thin.Outline.RotateCcw
        MessageAction.ResumeTransfers -> IconPack.Medium.Thin.Outline.RotateCw
        MessageAction.Delete -> IconPack.Medium.Thin.Outline.Trash
    }

/**
 * Test tag of a message action in the app bar in select mode.
 */
internal fun selectionActionTag(action: MessageAction) =
    "$CHAT_ROOM_SELECTION_APP_BAR_TAG:action_${action.name}"

private data class MessageActionMenuItem(
    val action: MessageAction,
    val texts: ChatMessageActionTexts,
) : MenuActionWithIcon {

    override val testTag: String = selectionActionTag(action)

    // The overflow menu keeps the order of MessageAction.
    override val orderInCategory: Int = action.ordinal

    @Composable
    override fun getDescription(): String = action.label(texts)

    @Composable
    override fun getIconPainter() = rememberVectorPainter(action.icon)
}

@CombinedThemePreviews
@Composable
private fun ChatRoomSelectionAppBarPreview() {
    AndroidThemeForPreviews {
        ChatRoomSelectionAppBar(
            selectedCount = 2,
            actions = persistentListOf(
                MessageAction.Copy,
                MessageAction.Forward,
                MessageAction.Delete,
            ),
            texts = previewChatMessageActionTexts(),
            onActionClick = {},
            onClose = {},
        )
    }
}

internal fun previewChatMessageActionTexts() = ChatMessageActionTexts(
    selectMessagesTitle = "Select messages",
    sendMessage = "Send message",
    retry = "Retry",
    resumeTransfers = "Resume transfers",
)

/**
 * Test tag of the [ChatRoomSelectionAppBar].
 */
const val CHAT_ROOM_SELECTION_APP_BAR_TAG = "chat_room_screen:selection_app_bar"
