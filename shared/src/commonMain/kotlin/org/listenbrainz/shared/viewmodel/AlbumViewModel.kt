package org.listenbrainz.shared.viewmodel

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.model.ResponseError
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.listenbrainz.shared.repository.album.AlbumRepository
import org.listenbrainz.shared.ui.screens.album.AlbumUiState
import org.listenbrainz.shared.util.Utils
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.listenbrainz.shared.util.Resource

class AlbumViewModel(
    private val albumMbid: String,
    private val repository: AlbumRepository,
    private val ioDispatcher: CoroutineDispatcher
) : BaseViewModel<AlbumUiState, ResponseError, SnackbarMessage>() {
    private val albumUIStateFlow: MutableStateFlow<AlbumUiState> = MutableStateFlow(AlbumUiState())

    fun retry() {
        viewModelScope.launch {
            albumUIStateFlow.update {
                it.copy(
                    isLoading = true,
                    error = null
                )
            }
            fetchAlbumData()
        }
    }

    private suspend fun fetchAlbumData() {
        val albumResult = repository.fetchAlbum(albumMbid)
        if (albumResult.status != Resource.Status.SUCCESS) {
            albumUIStateFlow.value = AlbumUiState(
                isLoading = false,
                error = albumResult.error ?: ResponseError.Unknown()
            )
            return
        }
        val albumData = albumResult.data
        val albumInfo = repository.fetchAlbumInfo(albumMbid).data
        val albumReviews = repository.fetchAlbumReviews(albumMbid).data

        val albumUiState = AlbumUiState(
            isLoading = false,
            name = albumInfo?.title,
            coverArt = org.listenbrainz.shared.util.Utils.getCoverArtUrl(albumData?.caaReleaseMbid, albumData?.caaId),
            artists = albumData?.releaseGroupMetadata?.artist?.artists ?: listOf(),
            releaseDate = albumInfo?.firstReleaseDate,
            totalPlays = albumData?.listeningStats?.totalListenCount,
            totalListeners = albumData?.listeningStats?.totalUserCount,
            tags = albumData?.releaseGroupMetadata?.tag?.releaseGroup ?: listOf(),
            links = albumData?.releaseGroupMetadata?.artist?.artists?.get(0)?.rels,
            trackList = albumData?.mediums?.get(0)?.tracks ?: listOf(),
            topListeners = albumData?.listeningStats?.listeners ?: listOf(),
            reviews = albumReviews,
            type = albumData?.type
        )
        albumUIStateFlow.emit(albumUiState)
    }

    override val uiState: StateFlow<AlbumUiState> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<AlbumUiState> {
        return albumUIStateFlow
            .onStart { fetchAlbumData() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = AlbumUiState()
            )
    }
}