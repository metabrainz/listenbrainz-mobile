package org.listenbrainz.shared.ui.screens.profile.playlists

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.model.userPlaylist.UserPlaylistPayload
import org.listenbrainz.shared.util.CursorPage
import org.listenbrainz.shared.util.CursorPagingSource
import org.listenbrainz.shared.util.PageHistory
import org.listenbrainz.shared.util.PagingLoadException
import org.listenbrainz.shared.util.Resource

class PlaylistsPagingSource(
    private val usernameProvider: suspend () -> String?,
    private val fetchPlaylists: suspend (username: String, offset: Int, count: Int) -> Resource<UserPlaylistPayload>,
    private val ioDispatcher: CoroutineDispatcher,
    history: PageHistory<Int>
) : CursorPagingSource<Int, UserPlaylist>(history) {

    override fun itemKey(item: UserPlaylist): Any = item.identifier ?: item

    override suspend fun fetch(cursor: Int?, count: Int): Result<CursorPage<Int, UserPlaylist>> {
        val username = usernameProvider()
        if (username.isNullOrEmpty()) {
            val error = ResponseError.BadRequest(
                actualResponse = "Some error occurred! Username not found"
            )
            return Result.failure(PagingLoadException(error))
        }

        val offset = cursor ?: 0
        val result = withContext(ioDispatcher) {
            fetchPlaylists(username, offset, count)
        }

        return when (result.status) {
            Resource.Status.SUCCESS -> {
                val data = (result.data?.playlists ?: emptyList()).map { it.playlist }
                val nextCursor = if (data.isEmpty()) {
                    null
                } else {
                    offset + data.size
                }
                Result.success(
                    CursorPage(
                        items = data,
                        nextCursor = nextCursor
                    )
                )
            }

            else -> Result.failure(PagingLoadException(result.error))
        }
    }
}
