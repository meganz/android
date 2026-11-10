package mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetRootNodeIdUseCase
import mega.privacy.android.domain.usecase.file.GetDocumentEntityUseCase
import mega.privacy.android.shared.nodes.extension.orInvalid
import timber.log.Timber

@HiltViewModel(assistedFactory = ShareFilesToMegaViewModel.Factory::class)
class ShareFilesToMegaViewModel @AssistedInject constructor(
    private val getRootNodeIdUseCase: GetRootNodeIdUseCase,
    private val getDocumentEntityUseCase: GetDocumentEntityUseCase,
    @Assisted val args: Args,
) : ViewModel() {

    val uiState: StateFlow<ShareFilesToMegaUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            flow { emit(getRootNodeIdUseCase.orInvalid()) },
            flow { emit(hasNoFilesToUpload()) },
        ) { rootNodeId, hasNoFilesToUpload ->
            ShareFilesToMegaUiState.Data(
                rootNodeId = rootNodeId,
                shareUris = args.shareUris,
                hasNoFilesToUpload = hasNoFilesToUpload,
                localPaths = args.localPaths,
            )
        }.catch { Timber.e(it) }
            .asUiStateFlow(viewModelScope, ShareFilesToMegaUiState.Loading)
    }

    /**
     * Local paths are not resolved, because document resolution rejects files inside the app
     * private storage, and the upload checks that the paths exist.
     */
    private suspend fun hasNoFilesToUpload(): Boolean =
        if (args.localPaths.isNotEmpty()) {
            false
        } else {
            // Resolving a document costs several ContentResolver IPC round-trips per uri,
            // so short-circuit on the first uploadable one instead of preparing all of them.
            args.shareUris.none { getDocumentEntityUseCase(it) != null }
        }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): ShareFilesToMegaViewModel
    }

    /**
     * @property localPaths see [mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey.localPaths]
     */
    data class Args(
        val shareUris: List<UriPath>,
        val localPaths: List<String> = emptyList(),
    )
}