package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.playlist.DeleteTracks
import org.listenbrainz.shared.model.playlist.MoveTrack
import org.listenbrainz.shared.model.recordingSearch.RecordingData
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.playlists.PlaylistDataRepository
import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.playlist_duplicated_successfully
import org.listenbrainz.shared.resources.track_added_successfully
import org.listenbrainz.shared.resources.track_moved_successfully
import org.listenbrainz.shared.resources.track_removed_from_playlist_successfully
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.screens.playlist.PlaylistDetailUIState
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.Utils.isValidMbidFormat
import kotlin.time.Duration.Companion.milliseconds

private class RecordingSearch(
    val isSearching: Boolean = false,
    val recordings: List<RecordingData> = emptyList()
)

class PlaylistDetailViewModel(
    private val playlistMbid: String,
    appPreferences: AppPreferences,
    private val repository: PlaylistDataRepository,
    private val ioDispatcher: CoroutineDispatcher
) : BaseViewModel<PlaylistDetailUIState, ResponseError, SnackbarMessage>() {

    private val username = appPreferences
        .username
        .getFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    private val detailState = MutableStateFlow(PlaylistDetailUIState(playlistMBID = playlistMbid))
    private val recordingQuery = MutableStateFlow("")

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val recordingSearches: Flow<RecordingSearch> = recordingQuery
        .debounce(500.milliseconds)
        .distinctUntilChanged()
        .transformLatest { query ->
            if (query.isEmpty()) {
                emit(RecordingSearch())
                return@transformLatest
            }
            emit(RecordingSearch(isSearching = true))
            val result = withContext(ioDispatcher) {
                if (isValidMbidFormat(query)) {
                    repository.searchRecording(null, query)
                } else {
                    repository.searchRecording(query)
                }
            }
            if (result.status == Resource.Status.SUCCESS) {
                emit(RecordingSearch(recordings = result.data?.recordings ?: emptyList()))
            } else {
                emitError(result.error)
                emit(RecordingSearch())
            }
        }

    override val uiState: StateFlow<PlaylistDetailUIState> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<PlaylistDetailUIState> =
        combine(
            detailState,
            recordingQuery,
            recordingSearches.onStart { emit(RecordingSearch()) }
        ) { detail, query, search ->
            detail.copy(
                queryText = query,
                isSearching = search.isSearching,
                queriedRecordings = search.recordings
            )
        }
            .onStart { load() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = detailState.value
            )

    fun refresh() {
        viewModelScope.launch {
            reload()
        }
    }

    fun retry() {
        viewModelScope.launch {
            load()
        }
    }

    private suspend fun load() {
        detailState.update { it.copy(isLoading = true) }
        fetchPlaylist()
    }

    private suspend fun reload() {
        detailState.update { it.copy(isRefreshing = true) }
        fetchPlaylist()
    }

    private suspend fun fetchPlaylist() {
        val (result, coverArt) = withContext(ioDispatcher) {
            val coverArt = async { repository.getPlaylistCoverArt(playlistMbid) }
            repository.fetchPlaylist(playlistMbid) to coverArt.await()
        }
        if (coverArt.status != Resource.Status.SUCCESS) {
            emitError(coverArt.error)
        }
        val playlist = result.data?.playlist?.copy(coverArt = coverArt.data)
        if (result.status != Resource.Status.SUCCESS || playlist == null) {
            emitError(result.error ?: ResponseError.Unknown())
            detailState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false
                )
            }
            return
        }
        val isOwner = username.value == playlist.creator ||
                playlist.extension.playlistExtensionData.collaborators.contains(username.value)
        detailState.update {
            it.copy(
                playlistData = playlist,
                isLoading = false,
                isRefreshing = false,
                isUserPlaylistOwner = isOwner
            )
        }
    }

    fun addTrackToPlaylist(recordingData: RecordingData) {
        viewModelScope.launch {
            val tracks = detailState.value.playlistData?.track
            if (tracks?.any { it.getRecordingMBID() == recordingData.id } == true) {
                emitError(
                    ResponseError.BadRequest(
                        actualResponse = "Recording already added to the playlist"
                    )
                )
                return@launch
            }

            // Shown before the request returns, and taken out again if it fails.
            detailState.update { state ->
                state.copy(
                    playlistData = state.playlistData?.let { playlist ->
                        playlist.copy(track = playlist.track + recordingData.toPlaylistTrack())
                    }
                )
            }

            val result = repository.addTracks(
                playlistMbid,
                listOf(recordingData.toPlaylistTrack())
            )
            val isAdded = result.status == Resource.Status.SUCCESS && result.data?.status == "ok"
            if (isAdded) {
                emitMsg(SnackbarMessage.success(Res.string.track_added_successfully))
                // Reloaded for the new track's cover art.
                reload()
                return@launch
            }
            emitError(
                result.error ?: ResponseError.Unknown(
                    actualResponse = "Some error occurred while adding the track"
                )
            )
            detailState.update { state ->
                state.copy(
                    playlistData = state.playlistData?.let { playlist ->
                        playlist.copy(
                            track = playlist.track.filter { it.getRecordingMBID() != recordingData.id }
                        )
                    }
                )
            }
        }
    }

    fun temporarilyMoveTrack(fromIndex: Int, toIndex: Int) {
        if (!detailState.value.isUserPlaylistOwner) {
            return
        }
        detailState.update { state ->
            val playlist = state.playlistData ?: return@update state
            val tracks = playlist.track.toMutableList()
            tracks.add(toIndex, tracks.removeAt(fromIndex))
            state.copy(playlistData = playlist.copy(track = tracks))
        }
    }

    fun reorderPlaylist(moveTrack: MoveTrack) {
        viewModelScope.launch {
            if (!detailState.value.isUserPlaylistOwner || moveTrack.from == moveTrack.to) {
                return@launch
            }
            val result = repository.moveTrack(playlistMbid, moveTrack)
            when (result.status) {
                Resource.Status.SUCCESS -> {
                    if (result.data?.status != "ok") {
                        emitError(
                            ResponseError.Unknown(
                                actualResponse = "Some error occurred while moving the track"
                            )
                        )
                    } else {
                        emitMsg(SnackbarMessage.success(Res.string.track_moved_successfully))
                    }
                    reload()
                }

                Resource.Status.FAILED -> {
                    emitError(result.error)
                    reload()
                }

                else -> return@launch
            }
        }
    }

    fun deleteTrackFromPlaylist(index: Int) {
        viewModelScope.launch {
            if (!detailState.value.isUserPlaylistOwner || index < 0) {
                return@launch
            }
            val result = repository.deleteTracks(
                playlistMbid,
                DeleteTracks(
                    index = index,
                    count = 1
                )
            )
            when (result.status) {
                Resource.Status.SUCCESS -> {
                    if (result.data?.status != "ok") {
                        emitError(
                            ResponseError.Unknown(
                                actualResponse = "Some error occurred while deleting the track"
                            )
                        )
                    } else {
                        emitMsg(SnackbarMessage.success(Res.string.track_removed_from_playlist_successfully))
                    }
                    reload()
                }

                Resource.Status.FAILED -> {
                    emitError(result.error)
                    reload()
                }

                else -> return@launch
            }
        }
    }

    fun changeAddTrackBottomSheetState(isVisible: Boolean) {
        detailState.update { it.copy(isAddTrackBottomSheetVisible = isVisible) }
    }

    fun queryRecordings(query: String) {
        recordingQuery.value = query
    }

    fun duplicatePlaylist() {
        viewModelScope.launch(ioDispatcher) {
            val result = repository.copyPlaylist(playlistMbid)
            if (result.status == Resource.Status.SUCCESS) {
                emitMsg(SnackbarMessage.success(Res.string.playlist_duplicated_successfully))
            } else {
                emitError(result.error)
            }
        }
    }
}
