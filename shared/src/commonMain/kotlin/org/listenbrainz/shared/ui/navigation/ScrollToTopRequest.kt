package org.listenbrainz.shared.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.channels.Channel

@Stable
class ScrollToTopRequest {
    private val requests = Channel<Unit>(Channel.CONFLATED)

    fun request() {
        requests.trySend(Unit)
    }

    suspend fun handle(scrollToTop: suspend () -> Unit) {
        for (request in requests) {
            scrollToTop()
        }
    }
}

val LocalScrollToTopRequest = staticCompositionLocalOf { ScrollToTopRequest() }

@Composable
fun ScrollToTopHandler(scrollToTop: suspend () -> Unit) {
    val request = LocalScrollToTopRequest.current
    val currentScrollToTop by rememberUpdatedState(scrollToTop)
    LaunchedEffect(request) {
        request.handle { currentScrollToTop() }
    }
}
