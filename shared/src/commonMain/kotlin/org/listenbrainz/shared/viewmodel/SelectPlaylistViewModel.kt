package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.listenbrainz.shared.model.Metadata
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.playlist.PlaylistTrack
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.playlists.PlaylistDataRepository
import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.track_added_successfully
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.screens.profile.playlists.PlaylistsPagingSource
import org.listenbrainz.shared.util.LowMemorySignal
import org.listenbrainz.shared.util.MemoryBoundedPager
import org.listenbrainz.shared.util.Resource

class SelectPlaylistViewModel(
    appPreferences: AppPreferences,
    private val repository: PlaylistDataRepository,
    lowMemorySignal: LowMemorySignal,
    private val ioDispatcher: CoroutineDispatcher
) : MessagingViewModel<ResponseError, SnackbarMessage>() {

    private val username = appPreferences
        .username
        .getFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    val isLoadingWhileAddingTrack = MutableStateFlow(false)

    private val userPlaylists = MemoryBoundedPager(
        lowMemorySignal = lowMemorySignal,
        pageSize = PlaylistDataRepository.USER_PLAYLISTS_FETCH_COUNT
    ) { history ->
        PlaylistsPagingSource(
            usernameProvider = { username.value },
            fetchPlaylists = repository::getUserPlaylists,
            ioDispatcher = ioDispatcher,
            history = history
        )
    }
    val userPlaylistPager: Flow<PagingData<UserPlaylist>> = userPlaylists.pagingData.cachedIn(viewModelScope)

    private val collabPlaylists = MemoryBoundedPager(
        lowMemorySignal = lowMemorySignal,
        pageSize = PlaylistDataRepository.COLLAB_PLAYLISTS_FETCH_COUNT
    ) { history ->
        PlaylistsPagingSource(
            usernameProvider = { username.value },
            fetchPlaylists = repository::getUserCollabPlaylists,
            ioDispatcher = ioDispatcher,
            history = history
        )
    }
    val collabPlaylistPager: Flow<PagingData<UserPlaylist>> = collabPlaylists.pagingData.cachedIn(viewModelScope)

    suspend fun refreshSelectablePlaylists(): ResponseError? = coroutineScope {
        val userResult = async { userPlaylists.refresh() }
        val collabResult = async { collabPlaylists.refresh() }
        userResult.await() ?: collabResult.await()
    }

    fun addTrack(
        songMetadata: Metadata,
        playlistMbid: String?,
        onSuccess: ()->Unit
    ) {
        viewModelScope.launch {
            if (playlistMbid == null) {
                return@launch
            }
            isLoadingWhileAddingTrack.emit(true)
            val result = repository.addTracks(
                playlistMbid,
                listOf(
                    PlaylistTrack.fromMetadata(songMetadata)
                )
            )
            isLoadingWhileAddingTrack.emit(false)
            when (result.status) {
                Resource.Status.SUCCESS -> {
                    if (result.data?.status != "ok") {
                        emitError(ResponseError.Unknown(
                            actualResponse = "Some error occurred while adding the track"
                        ))
                    } else {
                        emitMsg(SnackbarMessage.success(Res.string.track_added_successfully))
                        onSuccess()
                    }
                }

                Resource.Status.FAILED -> emitError(result.error)
                else -> return@launch
            }
        }
    }
}
