package org.listenbrainz.shared.ui.screens.feed

import org.listenbrainz.shared.util.CursorPage

// A page that isn't older than its cursor means the feed has run out.
internal fun feedPage(events: List<FeedUiEventItem>, cursor: Long?): CursorPage<Long, FeedUiEventItem> {
    val oldestCreated = events.lastOrNull()?.event?.created
    val isPastEnd = cursor != null &&
            oldestCreated != null &&
            oldestCreated >= cursor
    return if (isPastEnd) {
        CursorPage(
            items = emptyList(),
            nextCursor = null
        )
    } else {
        CursorPage(
            items = events,
            nextCursor = oldestCreated
        )
    }
}
