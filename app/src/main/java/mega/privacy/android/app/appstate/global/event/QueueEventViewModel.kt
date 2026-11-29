package mega.privacy.android.app.appstate.global.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import mega.privacy.android.core.coroutine.logTypeName
import mega.privacy.android.navigation.contract.queue.NavigationQueueEvent
import mega.privacy.android.navigation.contract.queue.QueueEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class QueueEventViewModel @Inject constructor(
    private val navigationEventQueueReceiver: NavigationEventQueueReceiver,
) : ViewModel() {
    private var eventHandledSignal: CompletableDeferred<Unit>? = null
    private var eventDisplayedSignal: CompletableDeferred<Unit>? = null
    private var currentDialog: NavKey? = null

    val navigationEvents: StateFlow<StateEventWithContent<QueueEvent>> by lazy {
        flow {
            for (event in navigationEventQueueReceiver.events) {
                val queueEvent = event()
                Timber.d("Collected event from queue: ${queueEvent.logTypeName()}")

                if (queueEvent != null) {
                    eventDisplayedSignal = CompletableDeferred()
                }

                when (queueEvent) {
                    is NavigationQueueEvent -> {
                        emit(triggered(queueEvent))
                        eventDisplayedSignal?.await()
                        emit(consumed())
                    }

                    is AppDialogEvent -> {
                        eventHandledSignal = CompletableDeferred()
                        currentDialog = queueEvent.dialogDestination
                        emit(triggered(queueEvent))
                        eventDisplayedSignal?.await()
                        emit(consumed())
                        eventHandledSignal?.await()
                        currentDialog = null
                    }

                    else -> {}
                }

            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(500),
            initialValue = consumed()
        )
    }

    fun eventDisplayed() {
        eventDisplayedSignal?.complete(Unit)
    }

    fun eventHandled() {
        eventHandledSignal?.complete(Unit)
    }

    /**
     * Marks the current dialog event as handled when [dialogs] contains its dialog, because a
     * dialog that is removed from the back stack without being closed does not call
     * [eventHandled], and the queue then waits for it forever.
     */
    fun dialogsRemoved(dialogs: List<NavKey>) {
        if (currentDialog != null && currentDialog in dialogs) eventHandled()
    }
}