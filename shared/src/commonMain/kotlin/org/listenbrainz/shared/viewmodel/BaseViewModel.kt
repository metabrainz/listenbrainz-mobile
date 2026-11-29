package org.listenbrainz.shared.viewmodel

import kotlinx.coroutines.flow.StateFlow
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage

abstract class BaseViewModel<UiState, Error : SnackbarMessage, Success : SnackbarMessage> :
    MessagingViewModel<Error, Success>() {

    /** Visible Ui-State for UI to consume.*/
    abstract val uiState: StateFlow<UiState>

    /** Create Ui state's flow in this function using combine and assign to [uiState].*/
    protected abstract fun createUiStateFlow(): StateFlow<UiState>
}
