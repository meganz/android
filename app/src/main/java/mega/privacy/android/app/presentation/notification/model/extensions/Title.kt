package mega.privacy.android.app.presentation.notification.model.extensions

import android.content.Context
import mega.privacy.android.app.R
import mega.privacy.android.app.utils.FileUtil
import mega.privacy.android.app.utils.Util.toCDATAOrNull
import mega.privacy.android.domain.entity.ContactChangeAccountDeletedAlert
import mega.privacy.android.domain.entity.ContactChangeBlockedYouAlert
import mega.privacy.android.domain.entity.ContactChangeContactEstablishedAlert
import mega.privacy.android.domain.entity.ContactChangeDeletedYouAlert
import mega.privacy.android.domain.entity.DeletedShareAlert
import mega.privacy.android.domain.entity.FileRequestUploadAlert
import mega.privacy.android.domain.entity.IncomingPendingContactCancelledAlert
import mega.privacy.android.domain.entity.IncomingPendingContactReminderAlert
import mega.privacy.android.domain.entity.IncomingPendingContactRequestAlert
import mega.privacy.android.domain.entity.LinkActivityAlert
import mega.privacy.android.domain.entity.NewShareAlert
import mega.privacy.android.domain.entity.NewSharedNodesAlert
import mega.privacy.android.domain.entity.PaymentFailedAlert
import mega.privacy.android.domain.entity.PaymentReminderAlert
import mega.privacy.android.domain.entity.PaymentSucceededAlert
import mega.privacy.android.domain.entity.RemovedFromShareByOwnerAlert
import mega.privacy.android.domain.entity.RemovedSharedNodesAlert
import mega.privacy.android.domain.entity.ScheduledMeetingAlert
import mega.privacy.android.domain.entity.TakeDownAlert
import mega.privacy.android.domain.entity.TakeDownReinstatedAlert
import mega.privacy.android.domain.entity.UnknownAlert
import mega.privacy.android.domain.entity.UpdatedPendingContactIncomingAcceptedAlert
import mega.privacy.android.domain.entity.UpdatedPendingContactIncomingDeniedAlert
import mega.privacy.android.domain.entity.UpdatedPendingContactIncomingIgnoredAlert
import mega.privacy.android.domain.entity.UpdatedPendingContactOutgoingAcceptedAlert
import mega.privacy.android.domain.entity.UpdatedPendingContactOutgoingDeniedAlert
import mega.privacy.android.domain.entity.UpdatedSharedNodesAlert
import mega.privacy.android.domain.entity.UserAlert
import mega.privacy.android.shared.resources.R as SharedR

private const val SECONDS_IN_A_DAY = 86400L

internal fun UserAlert.title(): (Context) -> String = when (this) {
    is IncomingPendingContactRequestAlert -> { context ->
        context.getString(R.string.title_contact_request_notification)
    }

    is IncomingPendingContactReminderAlert -> { context ->
        context.getString(R.string.title_contact_request_notification)
    }

    is IncomingPendingContactCancelledAlert -> { context ->
        context.getString(R.string.title_contact_request_notification_cancelled)
    }

    is ContactChangeContactEstablishedAlert -> { context ->
        context.getString(R.string.title_acceptance_contact_request_notification)
    }

    is ContactChangeAccountDeletedAlert -> { context ->
        context.getString(R.string.title_account_notification_deleted)
    }

    is ContactChangeDeletedYouAlert -> { context ->
        context.getString(R.string.title_contact_notification_deleted)
    }

    is ContactChangeBlockedYouAlert -> { context ->
        context.getString(R.string.title_contact_notification_blocked)
    }

    is UpdatedPendingContactOutgoingAcceptedAlert -> { context ->
        context.getString(R.string.title_outgoing_contact_request)
    }

    is UpdatedPendingContactOutgoingDeniedAlert -> { context ->
        context.getString(R.string.title_outgoing_contact_request)
    }

    is UpdatedPendingContactIncomingIgnoredAlert -> { context ->
        context.getString(R.string.title_incoming_contact_request)
    }

    is UpdatedPendingContactIncomingAcceptedAlert -> { context ->
        context.getString(R.string.title_incoming_contact_request)
    }

    is UpdatedPendingContactIncomingDeniedAlert -> { context ->
        context.getString(R.string.title_incoming_contact_request)
    }

    is PaymentSucceededAlert -> { context ->
        context.getString(SharedR.string.notifications_payment_succeeded_title, planName ?: "")
    }

    is PaymentFailedAlert -> { context ->
        context.getString(SharedR.string.notifications_payment_failed_title, planName ?: "")
    }

    is PaymentReminderAlert -> { context ->
        val nowInSeconds = System.currentTimeMillis() / 1000
        val days = ((endTimestamp - nowInSeconds) / SECONDS_IN_A_DAY).toInt()
        if (endTimestamp < nowInSeconds) {
            val daysAgo = -days
            context.resources.getQuantityString(
                SharedR.plurals.notifications_payment_reminder_expired,
                daysAgo,
                daysAgo,
            )
        } else {
            context.resources.getQuantityString(
                SharedR.plurals.notifications_payment_reminder_will_expire,
                days,
                days,
            )
        }
    }

    is TakeDownAlert -> { context ->
        val name = name
        val path = path
        if (path != null && FileUtil.isFile(path)) {
            String.format(
                context.getString(R.string.subtitle_file_takedown_notification),
                name.toCDATAOrNull(context)
            )
        } else {
            String.format(
                context.getString(R.string.subtitle_folder_takedown_notification),
                name.toCDATAOrNull(context)
            )
        }
    }

    is TakeDownReinstatedAlert -> { context ->
        if (path != null && FileUtil.isFile(path)) {
            String.format(
                context.getString(R.string.subtitle_file_takedown_reinstated_notification),
                name.toCDATAOrNull(context)
            )
        } else {
            String.format(
                context.getString(R.string.subtitle_folder_takedown_reinstated_notification),
                name.toCDATAOrNull(context)
            )
        }
    }

    is LinkActivityAlert -> { context ->
        name?.takeIf { it.isNotBlank() } ?: countsText()(context)
    }

    is FileRequestUploadAlert -> { context ->
        name?.takeIf { it.isNotBlank() } ?: countsText()(context)
    }

    is NewShareAlert -> { context ->
        String.format(
            context.getString(R.string.notification_new_shared_folder),
            contact.getNicknameStringOrEmail(context)
        )
    }

    is DeletedShareAlert -> { context ->
        nodeName?.let { name ->
            String.format(
                context.getString(R.string.notification_left_shared_folder_with_name),
                contact.getNicknameStringOrEmail(context),
                name
            )
        } ?: String.format(
            context.getString(R.string.notification_left_shared_folder),
            contact.getNicknameStringOrEmail(context)
        )
    }

    is RemovedFromShareByOwnerAlert -> { context ->
        String.format(
            context.getString(R.string.notification_deleted_shared_folder),
            contact.getNicknameStringOrEmail(context)
        )
    }

    is NewSharedNodesAlert -> { context ->
        when {
            contact.nickname == null && contact.email == null -> countsText()(context)

            folderCount > 0 && fileCount > 0 -> {
                val files =
                    context.resources.getQuantityString(
                        SharedR.plurals.num_of_files_with_parameter,
                        fileCount,
                        fileCount
                    )
                val folders =
                    context.resources.getQuantityString(
                        SharedR.plurals.num_of_folders_with_parameter,
                        folderCount,
                        folderCount
                    )
                String.format(
                    context.getString(R.string.subtitle_notification_added_folders_and_files),
                    contact.getNicknameStringOrEmail(context),
                    folders,
                    files
                )
            }

            folderCount > 0 -> {
                context.resources.getQuantityString(
                    R.plurals.subtitle_notification_added_folders,
                    folderCount,
                    contact.getNicknameStringOrEmail(context),
                    folderCount
                )
            }

            else -> {
                context.resources.getQuantityString(
                    R.plurals.subtitle_notification_added_files,
                    fileCount,
                    contact.getNicknameStringOrEmail(context),
                    fileCount
                )
            }
        }
    }

    is RemovedSharedNodesAlert -> { context ->
        context.resources.getQuantityString(
            R.plurals.subtitle_notification_deleted_items,
            itemCount,
            contact.getNicknameStringOrEmail(context),
            itemCount
        )
    }

    is UpdatedSharedNodesAlert -> { context ->
        context.resources.getQuantityString(
            SharedR.plurals.notifications_history_updated_items_subtitle,
            itemCount,
            contact.getNicknameStringOrEmail(context),
            itemCount
        )
    }

    is ScheduledMeetingAlert -> { _ ->
        title
    }

    is UnknownAlert -> { _ ->
        title ?: ""
    }
}
