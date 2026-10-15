package mega.privacy.android.feature.sync.ui.progress.toolbar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorRetryingSyncTransferOverQuotaUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncEngineStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressToolbarActionUiStateMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressToolbarActionUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * Exposes the top-bar sync progress action.
 *
 * The `ApiFeatures.SyncProgress` flag is read again each time collection starts, so when the
 * flag is turned off remotely, the action is hidden at the next collection. With the flag off,
 * no monitor use case is invoked.
 */
@HiltViewModel
internal class SyncProgressToolbarActionViewModel @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorSyncProgressStatusUseCase: MonitorSyncProgressStatusUseCase,
    private val monitorSyncProgressBlockersUseCase: MonitorSyncProgressBlockersUseCase,
    private val monitorSyncEngineStatusUseCase: MonitorSyncEngineStatusUseCase,
    private val monitorRetryingSyncTransferOverQuotaUseCase: MonitorRetryingSyncTransferOverQuotaUseCase,
    private val syncProgressToolbarActionUiStateMapper: SyncProgressToolbarActionUiStateMapper,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SyncProgressToolbarActionUiState> by lazy(LazyThreadSafetyMode.NONE) {
        flow { emit(isSyncProgressEnabled()) }
            .flatMapLatest { isEnabled ->
                if (isEnabled) {
                    combine(
                        monitorSyncProgressStatusUseCase(),
                        monitorSyncProgressBlockersUseCase(),
                        monitorSyncEngineStatusUseCase(),
                        monitorRetryingSyncTransferOverQuotaUseCase(),
                    ) { status, blockers, engine, isRetryingTransferOverQuota ->
                        syncProgressToolbarActionUiStateMapper(
                            status,
                            blockers,
                            engine,
                            isRetryingTransferOverQuota,
                        )
                    }
                } else {
                    flowOf(SyncProgressToolbarActionUiState.Hidden)
                }
            }
            .distinctUntilChanged()
            .catch { Timber.e(it, "Failed to monitor sync progress for the toolbar action") }
            .asUiStateFlow(viewModelScope, SyncProgressToolbarActionUiState.Hidden)
    }

    private suspend fun isSyncProgressEnabled(): Boolean = try {
        getFeatureFlagValueUseCase(ApiFeatures.SyncProgress)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Failed to read the sync progress flag")
        false
    }
}
