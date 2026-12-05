package org.listenbrainz.shared.ui.screens.profile.playlists

import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.repository.playlists.PlaylistDataRepository
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.PagingLoadException

class CollabPlaylistPagingSource(
    private val usernameProvider: suspend () -> String?,
    private val onError: (error: ResponseError?) -> Unit = {},
    private val playlistDataRepository: PlaylistDataRepository,
    private val ioDispatcher: CoroutineDispatcher
) : PagingSource<Int, UserPlaylist>() {
    // Pages never load backwards (prevKey is always null), so a refresh must restart from the top.
    override fun getRefreshKey(state: PagingState<Int, UserPlaylist>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, UserPlaylist> {
        val username = usernameProvider()
        if (username.isNullOrEmpty()) {
            val error = ResponseError.BadRequest(
                actualResponse = "Some error occurred! Username not found"
            )
            onError(error)
            return LoadResult.Error(PagingLoadException(error))
        }

        val offset = params.key ?: 0

        val result = withContext(ioDispatcher) {
            playlistDataRepository.getUserCollabPlaylists(
                username = username,
                offset = offset,
                count = params.loadSize
            )
        }

        return when (result.status) {
            Resource.Status.SUCCESS -> {
                val data = (result.data?.playlists ?: emptyList()).map { it.playlist }
                val nextKey = if (data.isEmpty()) {
                    null
                } else {
                    offset + data.size
                }
                LoadResult.Page(
                    data = data,
                    prevKey = null,
                    nextKey = nextKey
                )
            }

            else -> {
                onError(result.error)
                LoadResult.Error(PagingLoadException(result.error))
            }
        }
    }

}