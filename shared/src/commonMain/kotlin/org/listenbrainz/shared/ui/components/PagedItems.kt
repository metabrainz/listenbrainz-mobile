package org.listenbrainz.shared.ui.components

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.util.isLoadingFirstPage
import org.listenbrainz.shared.util.toResponseError

private sealed interface PagedRow<out T : Any> {
    class Item<T : Any>(val value: T) : PagedRow<T>
    data object Loading : PagedRow<Nothing>
    class Failed(val error: ResponseError) : PagedRow<Nothing>
}

private sealed interface PagedListEnd {
    data object Loading : PagedListEnd
    class Failed(val error: ResponseError) : PagedListEnd
    data object Reached : PagedListEnd
}

private class PagedRows(
    val startIndex: Int,
    val endIndex: Int,
    val firstLoadedIndex: Int,
    val prependState: LoadState,
    val appendState: LoadState,
    private val failedRowIndexes: Set<Int>,
    val listEnd: PagedListEnd?
) {
    val count: Int
        get() = endIndex - startIndex

    fun isFailedRow(index: Int): Boolean = index in failedRowIndexes
}

private fun LazyPagingItems<*>.pagedRows(maxCount: Int): PagedRows {
    val refresh = loadState.refresh
    // A failed refresh keeps the old rows, but nothing will load their placeholders until a retry.
    val prepend = if (refresh is LoadState.Error) {
        refresh
    } else {
        loadState.prepend
    }
    val append = if (refresh is LoadState.Error) {
        refresh
    } else {
        loadState.append
    }
    return pagedRows(
        itemCount = itemCount,
        placeholdersBefore = itemSnapshotList.placeholdersBefore,
        placeholdersAfter = itemSnapshotList.placeholdersAfter,
        prepend = prepend,
        append = append,
        maxCount = maxCount
    )
}

private fun pagedRows(
    itemCount: Int,
    placeholdersBefore: Int,
    placeholdersAfter: Int,
    prepend: LoadState,
    append: LoadState,
    maxCount: Int
): PagedRows {
    val shownCount = minOf(itemCount, maxCount)
    val firstLoadedIndex = placeholdersBefore
    val afterLastLoadedIndex = itemCount - placeholdersAfter

    // A failed side ends at its error row: the placeholders past it can't load until a retry.
    val isPrependFailed = prepend is LoadState.Error && firstLoadedIndex > 0
    val isAppendFailed = append is LoadState.Error && afterLastLoadedIndex < shownCount
    val startIndex = if (isPrependFailed) {
        // A list cut short above the loaded items still shows the error, on its last row.
        minOf(firstLoadedIndex, shownCount) - 1
    } else {
        0
    }
    val endIndex = if (isAppendFailed) {
        afterLastLoadedIndex + 1
    } else {
        shownCount
    }
    val failedRowIndexes = buildSet {
        if (isPrependFailed) {
            add(startIndex)
        }
        if (isAppendFailed) {
            add(endIndex - 1)
        }
    }

    // Placeholders after the shown rows report the append state themselves.
    val reachesEnd = shownCount == itemCount && placeholdersAfter == 0
    val listEnd = when {
        !reachesEnd -> null
        append is LoadState.Loading -> PagedListEnd.Loading
        append is LoadState.Error -> PagedListEnd.Failed(append.toResponseError())
        append.endOfPaginationReached -> PagedListEnd.Reached
        else -> null
    }

    return PagedRows(
        startIndex = startIndex,
        endIndex = endIndex,
        firstLoadedIndex = firstLoadedIndex,
        prependState = prepend,
        appendState = append,
        failedRowIndexes = failedRowIndexes,
        listEnd = listEnd
    )
}

private fun <T : Any> LazyPagingItems<T>.loadRow(index: Int, rows: PagedRows): PagedRow<T> {
    // Unlike peek, get also asks Paging to load the pages around the row.
    val item = get(index)
    if (item != null) {
        return PagedRow.Item(item)
    }
    val sideState = if (index < rows.firstLoadedIndex) {
        rows.prependState
    } else {
        rows.appendState
    }
    return if (sideState is LoadState.Error) {
        PagedRow.Failed(sideState.toResponseError())
    } else {
        PagedRow.Loading
    }
}

private fun <T : Any> LazyPagingItems<T>.rowKey(
    key: ((item: T) -> Any)?,
    keyPrefix: String?
): (index: Int) -> Any {
    val itemKey = itemKey(key)
    return if (keyPrefix == null) {
        itemKey
    } else {
        { index -> "$keyPrefix:${itemKey(index)}" }
    }
}

private class LazyItemsAdder<Scope>(
    val addItems: (
        count: Int,
        key: ((row: Int) -> Any)?,
        contentType: (row: Int) -> Any?,
        isFullLine: (row: Int) -> Boolean,
        content: @Composable Scope.(row: Int) -> Unit
    ) -> Unit,
    val addItem: (
        contentType: Any?,
        isFullLine: Boolean,
        content: @Composable Scope.() -> Unit
    ) -> Unit
)

private fun <T : Any, Scope> LazyItemsAdder<Scope>.addPagedItems(
    items: LazyPagingItems<T>,
    firstLoadCount: Int,
    loading: @Composable Scope.() -> Unit,
    failed: @Composable Scope.(error: ResponseError, onRetry: () -> Unit) -> Unit,
    maxCount: Int,
    key: ((item: T) -> Any)?,
    keyPrefix: String?,
    contentType: ((item: T) -> Any?)?,
    endReached: (@Composable Scope.() -> Unit)?,
    itemContent: @Composable Scope.(index: Int, item: T) -> Unit
) {
    val refresh = items.loadState.refresh
    if (items.isLoadingFirstPage) {
        addItems(firstLoadCount, null, { PagedRow.Loading }, { false }) {
            loading()
        }
        return
    }
    if (items.itemCount == 0 && refresh is LoadState.Error) {
        addItem(null, true) {
            failed(refresh.toResponseError(), items::retry)
        }
        return
    }

    val rows = items.pagedRows(maxCount)
    val rowKey = items.rowKey(key, keyPrefix)
    val rowContentType = items.itemContentType(contentType)
    addItems(
        rows.count,
        { row -> rowKey(rows.startIndex + row) },
        { row -> rowContentType(rows.startIndex + row) },
        { row -> rows.isFailedRow(rows.startIndex + row) }
    ) { row ->
        val index = rows.startIndex + row
        when (val pagedRow = items.loadRow(index, rows)) {
            is PagedRow.Item -> itemContent(index, pagedRow.value)
            PagedRow.Loading -> loading()
            is PagedRow.Failed -> failed(pagedRow.error, items::retry)
        }
    }

    when (val listEnd = rows.listEnd) {
        PagedListEnd.Loading -> addItem(PagedRow.Loading, false) {
            loading()
        }

        is PagedListEnd.Failed -> addItem(null, true) {
            failed(listEnd.error, items::retry)
        }

        PagedListEnd.Reached -> if (endReached != null) {
            addItem(null, true) {
                endReached()
            }
        }

        null -> Unit
    }
}

fun <T : Any> LazyListScope.pagedItems(
    items: LazyPagingItems<T>,
    firstLoadCount: Int,
    loading: @Composable LazyItemScope.() -> Unit,
    failed: @Composable LazyItemScope.(error: ResponseError, onRetry: () -> Unit) -> Unit,
    maxCount: Int = Int.MAX_VALUE,
    key: ((item: T) -> Any)? = null,
    keyPrefix: String? = null,
    contentType: ((item: T) -> Any?)? = null,
    endReached: (@Composable LazyItemScope.() -> Unit)? = null,
    itemContent: @Composable LazyItemScope.(index: Int, item: T) -> Unit
) {
    val adder = LazyItemsAdder<LazyItemScope>(
        addItems = { count, rowKey, rowContentType, _, content ->
            items(
                count = count,
                key = rowKey,
                contentType = rowContentType
            ) { row ->
                content(row)
            }
        },
        addItem = { rowContentType, _, content ->
            item(contentType = rowContentType) {
                content()
            }
        }
    )
    adder.addPagedItems(
        items = items,
        firstLoadCount = firstLoadCount,
        loading = loading,
        failed = failed,
        maxCount = maxCount,
        key = key,
        keyPrefix = keyPrefix,
        contentType = contentType,
        endReached = endReached,
        itemContent = itemContent
    )
}

fun <T : Any> LazyGridScope.pagedItems(
    items: LazyPagingItems<T>,
    firstLoadCount: Int,
    loading: @Composable LazyGridItemScope.() -> Unit,
    failed: @Composable LazyGridItemScope.(error: ResponseError, onRetry: () -> Unit) -> Unit,
    maxCount: Int = Int.MAX_VALUE,
    key: ((item: T) -> Any)? = null,
    keyPrefix: String? = null,
    contentType: ((item: T) -> Any?)? = null,
    endReached: (@Composable LazyGridItemScope.() -> Unit)? = null,
    itemContent: @Composable LazyGridItemScope.(index: Int, item: T) -> Unit
) {
    val adder = LazyItemsAdder<LazyGridItemScope>(
        addItems = { count, rowKey, rowContentType, isFullLine, content ->
            items(
                count = count,
                key = rowKey,
                span = { row ->
                    if (isFullLine(row)) {
                        GridItemSpan(maxLineSpan)
                    } else {
                        GridItemSpan(1)
                    }
                },
                contentType = rowContentType
            ) { row ->
                content(row)
            }
        },
        addItem = { rowContentType, isFullLine, content ->
            item(
                span = {
                    if (isFullLine) {
                        GridItemSpan(maxLineSpan)
                    } else {
                        GridItemSpan(1)
                    }
                },
                contentType = rowContentType
            ) {
                content()
            }
        }
    )
    adder.addPagedItems(
        items = items,
        firstLoadCount = firstLoadCount,
        loading = loading,
        failed = failed,
        maxCount = maxCount,
        key = key,
        keyPrefix = keyPrefix,
        contentType = contentType,
        endReached = endReached,
        itemContent = itemContent
    )
}

@Composable
fun rememberUnloadedTopPullConsumer(items: LazyPagingItems<*>): NestedScrollConnection =
    remember(items) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // The real top is still above the placeholders, so this pull is a scroll, not a refresh.
                val isTopUnloaded = items.itemCount > 0 && items.peek(0) == null
                return if (available.y > 0 && isTopUnloaded) {
                    Offset(
                        x = 0f,
                        y = available.y
                    )
                } else {
                    Offset.Zero
                }
            }
        }
    }

// Only refreshes the user started show the pull spinner, not Paging's own jumps and memory releases.
@Stable
class UserRefreshState(private val scope: CoroutineScope) {

    var isRefreshing by mutableStateOf(false)
        private set

    fun start(refresh: suspend () -> Unit) {
        if (isRefreshing) {
            return
        }
        isRefreshing = true
        scope.launch {
            try {
                refresh()
            } finally {
                isRefreshing = false
            }
        }
    }
}

@Composable
fun rememberUserRefreshState(): UserRefreshState {
    val scope = rememberCoroutineScope()
    return remember(scope) { UserRefreshState(scope) }
}
