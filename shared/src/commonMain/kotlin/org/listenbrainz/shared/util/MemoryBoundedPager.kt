package org.listenbrainz.shared.util

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.listenbrainz.shared.model.ResponseError

private const val MAX_PAGES_IN_MEMORY = 8

class MemoryBoundedPager<Cursor : Any, Value : Any>(
    private val lowMemorySignal: LowMemorySignal,
    pageSize: Int,
    createSource: (PageHistory<Cursor>) -> CursorPagingSource<Cursor, Value>
) {

    private val history = PageHistory<Cursor>()
    private val sourceFactory = InvalidatingPagingSourceFactory { createSource(history) }
    private val pager = Pager<Int, Value>(
        config = PagingConfig(
            pageSize = pageSize,
            enablePlaceholders = true,
            maxSize = pageSize * MAX_PAGES_IN_MEMORY,
            // Saves a request per page skipped on a long fling.
            jumpThreshold = pageSize * 3
        ),
        pagingSourceFactory = { sourceFactory() }
    )

    val pagingData: Flow<PagingData<Value>> = channelFlow {
        launch {
            lowMemorySignal.releaseRequests.collect { sourceFactory.invalidate() }
        }
        pager.flow.collect { pagingData -> send(pagingData) }
    }

    suspend fun refresh(): ResponseError? = coroutineScope {
        // Listens before invalidating, so it can't miss a refresh that finishes at once.
        val result = async(start = CoroutineStart.UNDISPATCHED) {
            history.refreshResults.first()
        }
        sourceFactory.invalidate()
        result.await()?.toResponseError()
    }
}
