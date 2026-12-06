package org.listenbrainz.shared.ui.screens.feed

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.repository.feed.FeedRepository
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.PagingLoadException
import org.listenbrainz.shared.util.CursorPage
import org.listenbrainz.shared.util.CursorPagingSource
import org.listenbrainz.shared.util.PageHistory

class SimilarListensPagingSource(
    private val username: suspend () -> String,
    private val feedRepository: FeedRepository,
    private val ioDispatcher: CoroutineDispatcher,
    history: PageHistory<Long>
): CursorPagingSource<Long, FeedUiEventItem>(history) {

    override fun itemKey(item: FeedUiEventItem): Any = item.event.id ?: item.event.created
    
    override suspend fun fetch(cursor: Long?, count: Int): Result<CursorPage<Long, FeedUiEventItem>> {
        val username = username()
        val result = withContext(ioDispatcher) {
            feedRepository.getFeedSimilarListens(username = username, maxTs = cursor, count = count)
        }
        return when (result.status) {
            Resource.Status.SUCCESS -> {
                val processedEvents = FollowListensPagingSource.processFeedEvents(result.data)
                Result.success(feedPage(processedEvents, cursor))
            }
            else -> Result.failure(PagingLoadException(result.error))
        }
    }
}