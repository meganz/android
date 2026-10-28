package mega.privacy.android.domain.usecase.migrationtool

import mega.privacy.android.domain.usecase.login.GetSessionTransferURLUseCase
import javax.inject.Inject

/**
 * Get the URL that opens the mobile-web migration tool, signed in to the current account
 * through session transfer.
 *
 * The URL is a credential: it contains the account master key and the session ID, so it must
 * never be logged.
 */
class GetMigrationToolUrlUseCase @Inject constructor(
    private val getSessionTransferURLUseCase: GetSessionTransferURLUseCase,
) {
    suspend operator fun invoke(): String = getSessionTransferURLUseCase(MIGRATION_TOOL_PATH)

    private companion object {
        const val MIGRATION_TOOL_PATH = "mtool"
    }
}
