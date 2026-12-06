package org.listenbrainz.shared.util

import androidx.paging.PagingSource
import androidx.paging.PagingState

class CursorPage<Cursor : Any, Value : Any>(
    val items: List<Value>,
    val nextCursor: Cursor?
)

// Keys are page indexes, so a forward-only cursor API can still page backwards through the history.
abstract class CursorPagingSource<Cursor : Any, Value : Any>(
    private val history: PageHistory<Cursor>
) : PagingSource<Int, Value>() {

    override val jumpingSupported: Boolean = true

    protected abstract suspend fun fetch(cursor: Cursor?, count: Int): Result<CursorPage<Cursor, Value>>

    // Tells a reloaded page apart from the one first loaded at its place, when the data moved since.
    protected abstract fun itemKey(item: Value): Any

    override fun getRefreshKey(state: PagingState<Int, Value>): Int? =
        state.anchorPosition?.let(history::pageIndexAt)

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Value> {
        val index = params.key ?: 0
        val isRefresh = params is LoadParams.Refresh
        val request = history.requestFor(index, params.loadSize)
            ?: return LoadResult.Invalid()

        val result = fetch(request.cursor, request.count)
        if (isRefresh) {
            history.reportRefreshResult(result.exceptionOrNull())
        }
        val page = result.getOrElse { error ->
            return LoadResult.Error(error)
        }

        val fitsHistory = history.tryRecord(
            index = index,
            record = PageRecord(
                requestedCount = request.count,
                size = page.items.size,
                nextCursor = page.nextCursor,
                lastItemKey = page.items.lastOrNull()?.let(::itemKey)
            ),
            isRefresh = isRefresh
        )
        if (!fitsHistory) {
            return LoadResult.Invalid()
        }

        val prevKey = if (index == 0) {
            null
        } else {
            index - 1
        }
        val nextKey = if (page.nextCursor == null) {
            null
        } else {
            index + 1
        }
        return LoadResult.Page(
            data = page.items,
            prevKey = prevKey,
            nextKey = nextKey,
            itemsBefore = request.itemsBefore,
            itemsAfter = LoadResult.Page.COUNT_UNDEFINED
        )
    }
}
