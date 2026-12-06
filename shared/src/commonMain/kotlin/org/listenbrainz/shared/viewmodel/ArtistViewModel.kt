package org.listenbrainz.shared.viewmodel

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.model.ResponseError
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.listenbrainz.shared.repository.artist.ArtistRepository
import org.listenbrainz.shared.ui.screens.artist.ArtistUIState
import org.listenbrainz.shared.util.LinkUtils
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.listenbrainz.shared.util.Resource

class ArtistViewModel(
    private val artistMbid: String,
    private val repository: ArtistRepository,
    private val ioDispatcher: CoroutineDispatcher
) : BaseViewModel<ArtistUIState, ResponseError, SnackbarMessage>() {
    private val artistUIStateFlow: MutableStateFlow<ArtistUIState> = MutableStateFlow(ArtistUIState())

    fun retry() {
        viewModelScope.launch {
            artistUIStateFlow.update {
                it.copy(
                    isLoading = true,
                    error = null
                )
            }
            fetchArtistData()
        }
    }

    private suspend fun fetchArtistData() {
        val artistResult = repository.fetchArtistData(artistMbid)
        if (artistResult.status != Resource.Status.SUCCESS) {
            artistUIStateFlow.value = ArtistUIState(
                isLoading = false,
                error = artistResult.error ?: ResponseError.Unknown()
            )
            return
        }
        val artistData = artistResult.data
        val artistReviews = repository.fetchArtistReviews(artistMbid).data
        val artistWikiExtract = repository.fetchArtistWikiExtract(artistMbid).data
        val appearsOn = artistData?.releaseGroups?.filter { releaseGroup ->
            releaseGroup?.artists?.get(0)?.artistMbid != artistMbid
        }
        val linksMap = LinkUtils.parseLinks(artistMbid, artistData?.artist?.rels)
        val artistUiState = ArtistUIState(
            isLoading = false,
            name = artistData?.artist?.name,
            coverArt = artistData?.coverArt,
            beginYear = artistData?.artist?.beginYear,
            area = artistData?.artist?.area,
            totalPlays = artistData?.listeningStats?.totalListenCount,
            totalListeners = artistData?.listeningStats?.totalUserCount,
            wikiExtract = artistWikiExtract,
            tags = artistData?.artist?.tag,
            links = artistData?.artist?.rels,
            linksMap = linksMap,
            popularTracks = artistData?.popularRecordings,
            albums = artistData?.releaseGroups,
            appearsOn = appearsOn,
            similarArtists = artistData?.similarArtists?.artists,
            topListeners = artistData?.listeningStats?.listeners,
            reviews = artistReviews,
            artistMbid = artistMbid
        )
        artistUIStateFlow.emit(artistUiState)
    }


    override val uiState: StateFlow<ArtistUIState> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<ArtistUIState> {
        return artistUIStateFlow
            .onStart { fetchArtistData() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = ArtistUIState()
            )
    }
}