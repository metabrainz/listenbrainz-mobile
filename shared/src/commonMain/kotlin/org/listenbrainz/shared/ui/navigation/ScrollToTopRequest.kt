package org.listenbrainz.shared.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** A request to scroll the current screen back to its top, made by reselecting its navigation tab. */
@Stable
class ScrollToTopRequest {
    var isPending: Boolean by mutableStateOf(false)
        private set

    fun request() {
        isPending = true
    }

    /** Runs [scrollToTop] for a pending request, then clears it. */
    suspend fun consume(scrollToTop: suspend () -> Unit) {
        if (!isPending) return

        // Cleared even when the screen leaves mid-scroll, so the next screen doesn't replay it.
        try {
            scrollToTop()
        } finally {
            isPending = false
        }
    }
}

val LocalScrollToTopRequest = staticCompositionLocalOf { ScrollToTopRequest() }

/** Scrolls with [scrollToTop] whenever the nearest [LocalScrollToTopRequest] is requested. */
@Composable
fun ScrollToTopHandler(scrollToTop: suspend () -> Unit) {
    val request = LocalScrollToTopRequest.current
    LaunchedEffect(request, request.isPending) {
        request.consume(scrollToTop)
    }
}
