package org.listenbrainz.shared.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class PageRecord<Cursor : Any>(
    val requestedCount: Int,
    val size: Int,
    val nextCursor: Cursor?,
    val lastItemKey: Any?
) {
    fun hasSameBounds(other: PageRecord<Cursor>): Boolean =
        size == other.size &&
                nextCursor == other.nextCursor &&
                lastItemKey == other.lastItemKey
}

class PageRequest<Cursor : Any>(
    val cursor: Cursor?,
    val count: Int,
    val itemsBefore: Int
)

private class RecordOutcome<Cursor : Any>(
    val pages: List<PageRecord<Cursor>>,
    val fitsHistory: Boolean
)

class PageHistory<Cursor : Any> {

    private val pages = MutableStateFlow<List<PageRecord<Cursor>>>(emptyList())
    private val refreshes = MutableSharedFlow<Throwable?>(extraBufferCapacity = 1)

    val refreshResults: SharedFlow<Throwable?> = refreshes.asSharedFlow()

    fun requestFor(index: Int, loadSize: Int): PageRequest<Cursor>? {
        val loaded = pages.value
        if (index > loaded.size) {
            return null
        }
        val cursor = if (index == 0) {
            null
        } else {
            loaded[index - 1].nextCursor
        }
        return PageRequest(
            cursor = cursor,
            count = loaded.getOrNull(index)?.requestedCount ?: loadSize,
            itemsBefore = loaded.take(index).sumOf { it.size }
        )
    }

    fun tryRecord(index: Int, record: PageRecord<Cursor>, isRefresh: Boolean): Boolean {
        while (true) {
            val loaded = pages.value
            val outcome = loaded.withRecord(
                index = index,
                record = record,
                isRefresh = isRefresh
            )
            if (pages.compareAndSet(loaded, outcome.pages)) {
                return outcome.fitsHistory
            }
        }
    }

    suspend fun reportRefreshResult(error: Throwable?) {
        refreshes.emit(error)
    }

    fun pageIndexAt(position: Int): Int? {
        val loaded = pages.value
        var pageEnd = 0
        loaded.forEachIndexed { index, page ->
            pageEnd += page.size
            if (position < pageEnd) {
                return index
            }
        }
        return loaded.indices.lastOrNull()
    }

    private fun List<PageRecord<Cursor>>.withRecord(
        index: Int,
        record: PageRecord<Cursor>,
        isRefresh: Boolean
    ): RecordOutcome<Cursor> = when {
        // Another load dropped this page's chain while it was loading.
        index > size -> RecordOutcome(
            pages = this,
            fitsHistory = false
        )

        index == size -> RecordOutcome(
            pages = this + record,
            fitsHistory = true
        )

        this[index].hasSameBounds(record) -> RecordOutcome(
            pages = this,
            fitsHistory = true
        )

        // The data moved, so the later pages would overlap this one or leave a gap; a refresh starts a new chain.
        else -> RecordOutcome(
            pages = take(index) + record,
            fitsHistory = isRefresh
        )
    }
}
