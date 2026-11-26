package mega.privacy.android.feature.sync.domain.usecase.sync

import mega.privacy.android.domain.usecase.sync.StopSyncUseCase
import javax.inject.Inject

/**
 * Implementation of [StopSyncUseCase] that removes the folder pair.
 */
internal class StopSyncUseCaseImpl @Inject constructor(
    private val removeFolderPairUseCase: RemoveFolderPairUseCase,
) : StopSyncUseCase {

    override suspend fun invoke(syncId: Long) = removeFolderPairUseCase(syncId)
}
