package org.listenbrainz.shared.ui.components.snackbar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import org.listenbrainz.shared.viewmodel.MessagingViewModel

/**
 * Shows this view model's error and success messages while in composition. When registered in
 * several places, the newest registration owns the messages until it leaves composition.
 * @param errorAction Action to show with an error, or null for none.
 * @param successAction Action to show with a success message, or null for none.
 */
@Composable
fun <E : SnackbarMessage, S : SnackbarMessage> MessagingViewModel<E, S>.RegisterSnackbars(
    errorAction: (E) -> SnackbarAction? = { null },
    successAction: (S) -> SnackbarAction? = { null },
) {
    val controller = LocalSnackbarController.current
    val currentErrorAction by rememberUpdatedState(errorAction)
    val currentSuccessAction by rememberUpdatedState(successAction)

    LaunchedEffect(this, controller) {
        collectMessages(
            onError = { controller.show(it, currentErrorAction(it)) },
            onSuccess = { controller.show(it, currentSuccessAction(it)) },
        )
    }
}
