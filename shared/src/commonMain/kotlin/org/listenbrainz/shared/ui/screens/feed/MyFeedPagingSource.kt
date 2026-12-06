package org.listenbrainz.shared.ui.screens.feed

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.feed.FeedData
import org.listenbrainz.shared.model.feed.FeedEventType
import org.listenbrainz.shared.repository.feed.FeedRepository
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.PagingLoadException
import org.listenbrainz.shared.util.CursorPage
import org.listenbrainz.shared.util.CursorPagingSource
import org.listenbrainz.shared.util.PageHistory

class MyFeedPagingSource (
    private val username: suspend () -> String,
    private val addEntryToMap: (Int, Boolean) -> Unit,
    private val feedRepository: FeedRepository,
    private val ioDispatcher: CoroutineDispatcher,
    history: PageHistory<Long>
): CursorPagingSource<Long, FeedUiEventItem>(history) {

    override fun itemKey(item: FeedUiEventItem): Any = item.event.id ?: item.event.created

    override suspend fun fetch(cursor: Long?, count: Int): Result<CursorPage<Long, FeedUiEventItem>> {
        val username = username()
        val result = withContext(ioDispatcher) {
            feedRepository.getFeedEvents(username = username, maxTs = cursor, count = count)
        }
        return when (result.status) {
            Resource.Status.SUCCESS -> {
                val processedEvents = processFeedEvents(result.data)
                Result.success(feedPage(processedEvents, cursor))
            }
            else -> Result.failure(PagingLoadException(result.error))
        }
    }
    
    private fun processFeedEvents(feedData: FeedData?): List<FeedUiEventItem> {
        return mutableListOf<FeedUiEventItem>().apply {
            feedData?.payload?.events?.forEach { event ->
                // Add the entry to map.
                if (event.hidden == true) {
                    event.id?.let { addEntryToMap(it, true) }
                }
                
                add(
                    FeedUiEventItem(
                        event = event,
                        eventType = FeedEventType.resolveEvent(event),
                        parentUser = feedData.payload.userId
                    )
                )
            }
        }
    }
}