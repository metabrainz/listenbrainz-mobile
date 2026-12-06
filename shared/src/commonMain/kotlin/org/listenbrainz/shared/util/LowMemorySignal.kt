package org.listenbrainz.shared.util

import kotlinx.coroutines.flow.Flow

interface LowMemorySignal {
    val releaseRequests: Flow<Unit>
}
