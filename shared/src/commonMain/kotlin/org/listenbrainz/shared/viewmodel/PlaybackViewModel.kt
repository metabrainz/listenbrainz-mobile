package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.TrackMetadata
import org.listenbrainz.shared.repository.remoteplayer.RemotePlaybackHandler
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage

class PlaybackViewModel(
    private val remotePlaybackHandler: RemotePlaybackHandler,
    private val ioDispatcher: CoroutineDispatcher,
) : BaseViewModel<Unit, ResponseError, SnackbarMessage>() {

    override val uiState: StateFlow<Unit> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<Unit> = MutableStateFlow(Unit).asStateFlow()

    /** Plays on Spotify when the track has a Spotify ID, otherwise on YouTube Music.*/
    fun playListen(trackMetadata: TrackMetadata) {
        val spotifyTrackId = trackMetadata.additionalInfo?.spotifyId
            ?.substringBefore('?')
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')

        if (spotifyTrackId.isNullOrBlank()) {
            playFromYoutubeMusic(trackMetadata)
        } else {
            remotePlaybackHandler.playUri(
                trackId = spotifyTrackId,
                onFailure = { playFromYoutubeMusic(trackMetadata) }
            )
        }
    }

    private fun playFromYoutubeMusic(trackMetadata: TrackMetadata) {
        val trackName = trackMetadata.trackName ?: return emitError(playbackError())

        viewModelScope.launch {
            val result = remotePlaybackHandler.playOnYoutube {
                withContext(ioDispatcher) {
                    remotePlaybackHandler.searchYoutubeMusicVideoId(
                        trackName,
                        trackMetadata.artistName.orEmpty()
                    )
                }
            }

            if (result.isFailed) {
                emitError(playbackError())
            }
        }
    }

    private fun playbackError() =
        ResponseError.RemotePlayerError(actualResponse = "Could not play the requested track.")
}
