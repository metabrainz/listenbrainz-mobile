package org.listenbrainz.shared.ui.screens.profile.listens

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.Listen
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.util.CursorPage
import org.listenbrainz.shared.util.CursorPagingSource
import org.listenbrainz.shared.util.PageHistory
import org.listenbrainz.shared.util.PagingLoadException
import org.listenbrainz.shared.util.Resource

class UserListensPagingSource(
    private val usernameProvider: suspend () -> String?,
    private val listensRepository: ListensRepository,
    private val ioDispatcher: CoroutineDispatcher,
    history: PageHistory<Long>
) : CursorPagingSource<Long, Listen>(history) {

    override fun itemKey(item: Listen): Any = item.sharedTransitionId

    override suspend fun fetch(cursor: Long?, count: Int): Result<CursorPage<Long, Listen>> {
        val username = usernameProvider()
        if (username.isNullOrEmpty()) {
            val error = ResponseError.BadRequest(
                actualResponse = "Some error occurred! Username not found"
            )
            return Result.failure(PagingLoadException(error))
        }

        val result = withContext(ioDispatcher) {
            listensRepository.fetchUserListens(
                username = username,
                count = count,
                maxTs = cursor
            )
        }

        return when (result.status) {
            Resource.Status.SUCCESS -> {
                val listens = result.data?.payload?.listens ?: emptyList()
                val nextCursor = listens
                    .mapNotNull { it.listenedAt ?: it.insertedAt }
                    .minOrNull()
                Result.success(
                    CursorPage(
                        items = listens,
                        nextCursor = nextCursor
                    )
                )
            }

            else -> Result.failure(PagingLoadException(result.error))
        }
    }
}
