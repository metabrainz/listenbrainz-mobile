package org.listenbrainz.shared.ui.screens.profile.createdforyou

import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.playlist.AdditionalMetadataTrack
import org.listenbrainz.shared.model.playlist.PlaylistData
import org.listenbrainz.shared.model.playlist.PlaylistTrack
import org.listenbrainz.shared.model.playlist.TrackExtension
import org.listenbrainz.shared.model.playlist.TrackExtensionData
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.model.userPlaylist.UserPlaylists
import org.listenbrainz.shared.ui.screens.profile.CreatedForTabUIState
import org.listenbrainz.shared.ui.screens.profile.CreatedForYouPlaylistDetails

object CreatedForYouScreenMockData {

    private const val PREVIEW_PLAYLIST_MBID = "66d1b8fb-f5ed-4f82-b8e2-eac48f2fd278"

    private val previewPlaylists = listOf(
        UserPlaylists(
            playlist = UserPlaylist(
                annotation = "<p>The ListenBrainz Weekly Exploration playlist helps you discover new music!</p>",
                creator = "listenbrainz",
                date = "2025-01-20T00:09:28.012627+00:00",
                identifier = "https://listenbrainz.org/playlist/$PREVIEW_PLAYLIST_MBID",
                title = "Weekly Exploration for hemang-mishra, week of 2025-01-20 Mon"
            )
        ),
        UserPlaylists(
            playlist = UserPlaylist(
                annotation = "<p>The ListenBrainz Weekly Jams playlist.</p>",
                creator = "listenbrainz",
                date = "2025-01-20T00:09:28.012627+00:00",
                identifier = "https://listenbrainz.org/playlist/66d1b8fb-f5ed-4f82-b8e2-eac48f2fd279",
                title = "Weekly Jams for hemang-mishra, week of 2025-01-20 Mon"
            )
        ),
    )

    private val previewTrack = PlaylistTrack(
        title = "Goodbyes",
        identifier = listOf("https://musicbrainz.org/recording/c8162486-f1a6-4673-88a2-e70c2112c221"),
        duration = 174853,
        extension = TrackExtension(
            trackExtensionData = TrackExtensionData(
                additionalMetadata = AdditionalMetadataTrack(
                    caaId = 24593316652,
                    caaReleaseMbid = "0b751b1b-f420-46e9-b2b5-108615b8427f"
                )
            )
        )
    )

    val loadingState = CreatedForTabUIState(isLoading = true)

    val emptyState = CreatedForTabUIState(
        isLoading = false,
        createdForYouPlaylists = emptyList()
    )

    val successState = CreatedForTabUIState(
        isLoading = false,
        createdForYouPlaylists = previewPlaylists,
        playlistDetails = mapOf(
            PREVIEW_PLAYLIST_MBID to CreatedForYouPlaylistDetails.Loaded(
                PlaylistData(
                    title = "Weekly Exploration for hemang-mishra, week of 2025-01-20 Mon",
                    track = listOf(
                        previewTrack,
                        previewTrack,
                        previewTrack
                    ),
                    date = "2025-01-13T00:07:44.741098+00:00",
                    annotation = "<p>The ListenBrainz Weekly Exploration playlist helps you discover new music! It may require active listening and skips. The playlist features tracks you haven't heard before, selected by a collaborative filtering algorithm.</p><p>Updated every Monday morning based on your timezone.</p>"
                )
            )
        ),
        selectedPlaylistMbid = PREVIEW_PLAYLIST_MBID
    )

    val failureState = CreatedForTabUIState(
        isLoading = false,
        error = ResponseError.NetworkError()
    )

    val playlistFailureState = CreatedForTabUIState(
        isLoading = false,
        createdForYouPlaylists = previewPlaylists,
        playlistDetails = mapOf(
            PREVIEW_PLAYLIST_MBID to CreatedForYouPlaylistDetails.Failed(ResponseError.NetworkError())
        ),
        selectedPlaylistMbid = PREVIEW_PLAYLIST_MBID
    )
}
