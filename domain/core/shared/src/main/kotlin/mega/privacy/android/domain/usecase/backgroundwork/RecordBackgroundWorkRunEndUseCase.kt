package mega.privacy.android.domain.usecase.backgroundwork

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject

/**
 * Records the end of a background work run. The next run is due one interval after this end.
 */
class RecordBackgroundWorkRunEndUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
    private val environmentRepository: EnvironmentRepository,
) {

    /**
     * Invoke
     *
     * @param kind The kind of background work that ends.
     */
    suspend operator fun invoke(kind: BackgroundWorkKind) =
        backgroundWorkRunTimingRepository.recordRunEnd(
            kind = kind,
            finishedAt = environmentRepository.now,
            finishedElapsedRealtime = environmentRepository.getElapsedRealtime(),
        )
}
