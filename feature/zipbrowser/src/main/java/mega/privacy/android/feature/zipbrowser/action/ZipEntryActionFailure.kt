package mega.privacy.android.feature.zipbrowser.action

import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Tells the user that an action on an entry did not run, because the action was started from a
 * menu and nothing else on screen changes when it fails.
 */
internal fun postZipEntryActionFailure(provider: SingleNodeActionProvider, cause: Throwable) {
    val messageId = when (cause) {
        ZipArchiveException.PasswordRequired ->
            sharedR.string.zip_browser_password_dialog_message

        ZipArchiveException.WrongPassword ->
            sharedR.string.zip_browser_password_dialog_error_incorrect

        is ZipArchiveException.InsufficientStorage ->
            sharedR.string.zip_browser_error_insufficient_storage_title

        else -> sharedR.string.general_text_error
    }
    provider.postMessage(provider.context.getString(messageId))
}
