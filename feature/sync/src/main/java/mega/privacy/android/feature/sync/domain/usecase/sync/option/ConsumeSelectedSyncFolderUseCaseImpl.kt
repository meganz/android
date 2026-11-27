package mega.privacy.android.feature.sync.domain.usecase.sync.option

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.sync.ConsumeSelectedSyncFolderUseCase
import javax.inject.Inject

/**
 * Implementation of [ConsumeSelectedSyncFolderUseCase] that reads the folder that the MEGA folder
 * pickers save.
 */
internal class ConsumeSelectedSyncFolderUseCaseImpl @Inject constructor(
    private val monitorSelectedMegaFolderUseCase: MonitorSelectedMegaFolderUseCase,
    private val clearSelectedMegaFolderUseCase: ClearSelectedMegaFolderUseCase,
) : ConsumeSelectedSyncFolderUseCase {

    override suspend fun invoke(): NodeId? =
        monitorSelectedMegaFolderUseCase().first()?.id.also { clearSelectedMegaFolderUseCase() }
}
