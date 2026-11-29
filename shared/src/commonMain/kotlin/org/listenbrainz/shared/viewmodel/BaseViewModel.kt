package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage

abstract class BaseViewModel<UiState, Error : SnackbarMessage, Success : SnackbarMessage>: ViewModel() {

    // Re-queue events received by a subscriber that lost ownership before handling them.
    private val errorChannel: Channel<Error> = Channel(Channel.BUFFERED) { errorChannel.trySend(it) }
    private val successMsgChannel: Channel<Success> = Channel(Channel.BUFFERED) { successMsgChannel.trySend(it) }

    private val messageSubscribers = MutableStateFlow<List<Any>>(emptyList())

    /** Visible Ui-State for UI to consume.*/
    abstract val uiState: StateFlow<UiState>

    /** Create Ui state's flow in this function using combine and assign to [uiState].*/
    protected abstract fun createUiStateFlow(): StateFlow<UiState>

    protected fun emitError(error: Error?) {
        if (error != null) errorChannel.trySend(error)
    }

    protected fun emitMsg(message: Success) {
        successMsgChannel.trySend(message)
    }

    /** Delivers error and success messages while this is the newest active call.*/
    internal suspend fun collectMessages(
        onError: (Error) -> Unit,
        onSuccess: (Success) -> Unit,
    ) {
        val subscriber = Any()
        messageSubscribers.update { it + subscriber }
        try {
            messageSubscribers
                .map { it.lastOrNull() === subscriber }
                .distinctUntilChanged()
                .collectLatest { isOwner ->
                    if (!isOwner) return@collectLatest
                    coroutineScope {
                        launch { errorChannel.receiveAsFlow().collect(onError) }
                        successMsgChannel.receiveAsFlow().collect(onSuccess)
                    }
                }
        } finally {
            messageSubscribers.update { it - subscriber }
        }
    }
}
