package org.listenbrainz.shared.ui.components.snackbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** Action shown in a snackbar, which handles its own click and can [dismiss] the snackbar.*/
typealias SnackbarAction = @Composable (dismiss: () -> Unit) -> Unit

val LocalSnackbarController = staticCompositionLocalOf<SnackbarController> {
    error("No SnackbarController provided")
}

/** Shows messages one at a time on the topmost registered [SnackbarHostArea].*/
@Stable
class SnackbarController internal constructor() {
    private val hosts = mutableStateListOf<SnackbarHostState>()
    private val queue = Channel<QueuedMessage>(Channel.UNLIMITED)

    fun show(message: SnackbarMessage, action: SnackbarAction? = null) {
        queue.trySend(QueuedMessage(message, action))
    }

    internal fun register(host: SnackbarHostState) {
        hosts += host
    }

    internal fun unregister(host: SnackbarHostState) {
        hosts -= host
        // A host leaving composition can't time its snackbar out, which would stall the queue.
        host.currentSnackbarData?.dismiss()
    }

    internal suspend fun showQueuedMessages() {
        for ((message, action) in queue) {
            val text = message.message()
            val host = snapshotFlow { hosts.lastOrNull() }.filterNotNull().first()
            host.showSnackbar(MessageVisuals(text, message, action))
        }
    }

    private data class QueuedMessage(val message: SnackbarMessage, val action: SnackbarAction?)
}

@Composable
fun rememberSnackbarController(): SnackbarController {
    val controller = remember { SnackbarController() }
    LaunchedEffect(controller) {
        controller.showQueuedMessages()
    }
    return controller
}

/** Area where [LocalSnackbarController] shows snackbars while this is the topmost one composed.*/
@Composable
fun SnackbarHostArea(modifier: Modifier = Modifier) {
    // Previews have no controller, and nothing to show.
    if (LocalInspectionMode.current) return

    val controller = LocalSnackbarController.current
    val hostState = remember { SnackbarHostState() }

    DisposableEffect(controller, hostState) {
        controller.register(hostState)
        onDispose { controller.unregister(hostState) }
    }

    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val visuals = data.visuals as MessageVisuals
        val colors = visuals.source.colors()

        Snackbar(
            modifier = Modifier.padding(12.dp),
            action = visuals.action?.let { action -> { action(data::dismiss) } },
            containerColor = colors.containerColor,
            contentColor = colors.contentColor,
            actionContentColor = colors.actionContentColor,
            dismissActionContentColor = colors.dismissActionContentColor,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                visuals.source.icon?.let { icon ->
                    Icon(imageVector = icon, contentDescription = null, tint = colors.iconColor)
                }
                Text(text = visuals.message)
            }
        }
    }
}

private class MessageVisuals(
    override val message: String,
    val source: SnackbarMessage,
    val action: SnackbarAction?,
) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = source.duration
}
