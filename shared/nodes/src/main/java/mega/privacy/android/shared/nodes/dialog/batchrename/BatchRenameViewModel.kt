package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import mega.privacy.android.domain.exception.InvalidNodeNameException
import mega.privacy.android.domain.exception.NodeNameException
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.domain.usecase.node.ValidateNodeNameCharactersUseCase
import mega.privacy.android.domain.usecase.node.batchrename.BatchRenameNodesUseCase
import mega.privacy.android.domain.usecase.node.batchrename.GetBatchRenameExtensionChangeCountUseCase
import mega.privacy.android.domain.usecase.node.batchrename.GetBatchRenameNameUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.nodes.dialog.batchrename.mapper.BatchRenameResultMessageMapper
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameInput
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameMode
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameTextField
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameUiState
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BatchRenamePartiallyFailedEvent
import timber.log.Timber

@HiltViewModel(assistedFactory = BatchRenameViewModel.Factory::class)
internal class BatchRenameViewModel @AssistedInject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase,
    private val getBatchRenameNameUseCase: GetBatchRenameNameUseCase,
    private val getBatchRenameExtensionChangeCountUseCase: GetBatchRenameExtensionChangeCountUseCase,
    private val batchRenameNodesUseCase: BatchRenameNodesUseCase,
    private val validateNodeNameCharactersUseCase: ValidateNodeNameCharactersUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val batchRenameResultMessageMapper: BatchRenameResultMessageMapper,
    launchSourceHolder: BatchRenameLaunchSourceHolder,
    @Assisted launchId: String,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(launchId: String): BatchRenameViewModel
    }

    /**
     * The handles are consumed here and not in the dialog, because the ViewModel survives a
     * configuration change and a second [BatchRenameLaunchSourceHolder.consume] returns null.
     */
    private val nodeIds: List<Long> = launchSourceHolder.consume(launchId).orEmpty()

    private val input = MutableStateFlow(BatchRenameInput())

    private val renameStartedEvent = MutableStateFlow<StateEvent>(consumed)

    private val nodes: SharedFlow<List<Node>> = flow { emit(loadNodes()) }
        .shareIn(viewModelScope, SharingStarted.Lazily, replay = 1)

    val uiState: StateFlow<BatchRenameUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            nodes,
            input,
            renameStartedEvent,
        ) { nodes, input, startedEvent ->
            buildUiState(nodes, input).copy(renameStartedEvent = startedEvent)
        }
            .catch { Timber.e(it, "Failed to build the batch rename state") }
            .asUiStateFlow(viewModelScope, BatchRenameUiState(itemCount = nodeIds.size))
    }

    fun onModeSelected(mode: BatchRenameMode) = input.update { it.copy(mode = mode) }

    fun onAddTextChanged(text: String) = input.update { it.copy(addText = text) }

    fun onAddTextPositionSelected(position: BatchRenameTextPosition) =
        input.update { it.copy(addTextPosition = position) }

    fun onFindTextChanged(text: String) = input.update { it.copy(findText = text) }

    fun onReplaceWithTextChanged(text: String) = input.update { it.copy(replaceWithText = text) }

    private var isRenameStarted = false

    /**
     * Starts the rename in `applicationScope`, so that the rename completes after the dialog
     * closes. The dialog closes when [BatchRenameUiState.renameStartedEvent] is triggered, and a
     * snackbar shows the result at the end. The dialog shows no progress and no Cancel button,
     * because all renames are sent at the same time: 500 items take about 5 s, and the requests
     * cannot be stopped after they are sent.
     */
    fun onRenameConfirmed() {
        if (isRenameStarted) return
        val currentInput = input.value
        if (currentInput.texts().values.any { it.hasInvalidCharacters() }) return
        val rule = currentInput.toRule() ?: return
        val nodesToRename = nodes.replayCache.firstOrNull().orEmpty()
        if (nodesToRename.isEmpty()) return
        isRenameStarted = true
        renameStartedEvent.value = triggered
        applicationScope.launch {
            try {
                val result = batchRenameNodesUseCase(nodesToRename, rule)
                if (result.failedCount > 0) {
                    Analytics.tracker.trackEvent(BatchRenamePartiallyFailedEvent)
                }
                snackbarEventQueue.queueMessage(batchRenameResultMessageMapper(result))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to rename the nodes")
                snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
            }
        }
    }

    fun onRenameStartedEventConsumed() {
        renameStartedEvent.value = consumed
    }

    private suspend fun loadNodes(): List<Node> = nodeIds.mapNotNull { handle ->
        runCatching { getNodeByHandleUseCase(handle) }
            .onFailure { Timber.e(it, "Failed to get the node $handle") }
            .getOrNull()
    }

    private fun buildUiState(nodes: List<Node>, input: BatchRenameInput): BatchRenameUiState {
        val fieldsWithInvalidCharacters = input.texts()
            .filterValues { it.hasInvalidCharacters() }
            .keys
        val rule = input.toRule()
        val example = rule?.let { rule ->
            nodes.firstOrNull()?.let {
                getBatchRenameNameUseCase(name = it.name, isFolder = it is FolderNode, rule = rule)
            }
        }
        return BatchRenameUiState(
            itemCount = nodes.size,
            input = input,
            example = example,
            fieldsWithInvalidCharacters = fieldsWithInvalidCharacters,
            extensionChangeCount = rule?.let { getBatchRenameExtensionChangeCountUseCase(nodes, it) }
                ?: 0,
            isRenameEnabled = rule != null && nodes.isNotEmpty() &&
                    fieldsWithInvalidCharacters.isEmpty(),
        )
    }

    private fun BatchRenameInput.texts(): Map<BatchRenameTextField, String> = when (mode) {
        BatchRenameMode.AddText -> mapOf(BatchRenameTextField.AddText to addText)
        BatchRenameMode.ReplaceText -> mapOf(
            BatchRenameTextField.Find to findText,
            BatchRenameTextField.ReplaceWith to replaceWithText,
        )
    }

    private fun String.hasInvalidCharacters(): Boolean {
        if (isEmpty()) return false
        return try {
            validateNodeNameCharactersUseCase(this)
            false
        } catch (_: InvalidNodeNameException) {
            true
        } catch (_: NodeNameException) {
            false
        } catch (e: Exception) {
            Timber.e(e, "Failed to validate the name characters")
            false
        }
    }

    private fun BatchRenameInput.toRule(): BatchRenameRule? = when (mode) {
        BatchRenameMode.AddText ->
            addText.takeIf { it.isNotEmpty() }
                ?.let { BatchRenameRule.AddText(text = it, position = addTextPosition) }

        BatchRenameMode.ReplaceText ->
            findText.takeIf { it.isNotEmpty() }
                ?.let { BatchRenameRule.ReplaceText(find = it, replaceWith = replaceWithText) }
    }
}
