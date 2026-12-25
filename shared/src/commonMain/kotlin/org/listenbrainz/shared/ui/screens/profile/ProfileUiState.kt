package org.listenbrainz.shared.ui.screens.profile

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.listenbrainz.shared.model.Listen
import org.listenbrainz.shared.model.ListenBitmap
import org.listenbrainz.shared.model.PinnedRecording
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.SimilarUser
import org.listenbrainz.shared.model.playback.SharedPlayerState
import org.listenbrainz.shared.model.playlist.PlaylistData
import org.listenbrainz.shared.model.user.AllPinnedRecordings
import org.listenbrainz.shared.model.user.Artist
import org.listenbrainz.shared.model.user.TopAlbums
import org.listenbrainz.shared.model.user.TopArtists
import org.listenbrainz.shared.model.user.TopSongs
import org.listenbrainz.shared.model.user.UserFeedback
import org.listenbrainz.shared.model.user.UserListeningActivity
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.model.userPlaylist.UserPlaylists
import org.listenbrainz.shared.ui.screens.profile.listens.ListeningNowUiState
import org.listenbrainz.shared.ui.screens.profile.stats.CategoryState
import org.listenbrainz.shared.ui.screens.profile.stats.DataScope
import org.listenbrainz.shared.ui.screens.profile.stats.StatsRange
import org.listenbrainz.shared.util.Resource

data class ProfileUiState(
    val username: String? = null,
    val loggedInUser: String? = null,
    val isSelf: Boolean = false,
)

interface ProfileTabUiState {
    val isLoading: Boolean
    val error: ResponseError?

    val isLoaded: Boolean
        get() = !isLoading && error == null
}

data class ListensTabUiState(
    override val isLoading: Boolean = true,
    override val error: ResponseError? = null,
    val listenCount: Int? = null,
    val followersCount: Int? = null,
    val followingCount: Int? = null,
    val listeningNow: ListeningNowUiState? = null,
    val pinnedSong: PinnedRecording? = null,
    val compatibility: Float? = null,
    val recentListens: Flow<PagingData<Listen>> = emptyFlow(),
    val followers: List<Pair<String, Boolean>>? = emptyList(),
    val following: List<Pair<String, Boolean>>? = emptyList(),
    val similarUsers: List<SimilarUser>? = emptyList(),
    val similarArtists: List<Artist> = emptyList(),
    val isFollowing: Boolean = false
) : ProfileTabUiState {
    val hasContent: Boolean
        get() = isLoaded || listenCount != null
}

data class TasteTabUIState(
    override val isLoading: Boolean = true,
    override val error: ResponseError? = null,
    val lovedSongs: UserFeedback? = null,
    val hatedSongs: UserFeedback? = null,
    val pins: AllPinnedRecordings? = null,
) : ProfileTabUiState {
    val hasContent: Boolean
        get() = lovedSongs != null || hatedSongs != null || pins != null
}

// isLoading covers only the initial load, so switching sections never blanks the whole tab.
data class StatsTabUIState(
    override val isLoading: Boolean = true,
    val selectedRange: StatsRange = StatsRange.THIS_WEEK,
    val selectedDataScope: DataScope = DataScope.USER,
    val selectedCategory: CategoryState = CategoryState.ARTISTS,
    val listeningActivity: Map<Pair<DataScope, StatsRange>, Resource<UserListeningActivity?>> = emptyMap(),
    val topArtists: Map<StatsRange, Resource<TopArtists?>> = emptyMap(),
    val topAlbums: Map<StatsRange, Resource<TopAlbums?>> = emptyMap(),
    val userTopSongs: Map<StatsRange, Resource<TopSongs?>> = emptyMap(),
    val globalTopSongs: Map<StatsRange, Resource<TopSongs?>> = emptyMap(),
) : ProfileTabUiState {
    // Failures stay on their sections so the selectors are always there to pick another range.
    override val error: ResponseError?
        get() = null

    val selectedListeningActivity: Resource<UserListeningActivity?>?
        get() = listeningActivity[selectedDataScope to selectedRange]

    val selectedTopItems: Resource<*>?
        get() = when (selectedCategory) {
            CategoryState.ARTISTS -> topArtists[selectedRange]
            CategoryState.ALBUMS -> topAlbums[selectedRange]
            CategoryState.SONGS -> when (selectedDataScope) {
                DataScope.USER -> userTopSongs[selectedRange]
                DataScope.GLOBAL -> globalTopSongs[selectedRange]
            }
        }

    val isRefreshing: Boolean
        get() = listOfNotNull(selectedListeningActivity, selectedTopItems)
            .any { it.isLoading && it.data != null }

    fun retainingSelectedStats(): StatsTabUIState = copy(
        listeningActivity = listeningActivity.filterKeys { it == selectedDataScope to selectedRange },
        topArtists = topArtists.filterKeys {
            selectedCategory == CategoryState.ARTISTS && it == selectedRange
        },
        topAlbums = topAlbums.filterKeys {
            selectedCategory == CategoryState.ALBUMS && it == selectedRange
        },
        userTopSongs = userTopSongs.filterKeys {
            selectedCategory == CategoryState.SONGS && selectedDataScope == DataScope.USER && it == selectedRange },
        globalTopSongs = globalTopSongs.filterKeys {
            selectedCategory == CategoryState.SONGS && selectedDataScope == DataScope.GLOBAL && it == selectedRange }
    )
}

data class CreatedForTabUIState(
    override val isLoading: Boolean = true,
    override val error: ResponseError? = null,
    // Null rather than empty so the first load can be told apart from a refresh.
    val createdForYouPlaylists: List<UserPlaylists>? = null,
    val playlistDetails: Map<String, CreatedForYouPlaylistDetails> = emptyMap(),
    val selectedPlaylistMbid: String? = null,
) : ProfileTabUiState {
    val hasContent: Boolean
        get() = createdForYouPlaylists != null

    val selectedPlaylist: UserPlaylist?
        get() {
            val playlistMbid = selectedPlaylistMbid ?: return null
            return createdForYouPlaylists
                ?.firstOrNull { it.getPlaylistMBID() == playlistMbid }
                ?.playlist
        }

    val selectedPlaylistDetails: CreatedForYouPlaylistDetails?
        get() = selectedPlaylistMbid?.let { playlistDetails[it] }
}

sealed interface CreatedForYouPlaylistDetails {
    data object Loading : CreatedForYouPlaylistDetails
    data class Loaded(val playlist: PlaylistData) : CreatedForYouPlaylistDetails
    data class Failed(val error: ResponseError?) : CreatedForYouPlaylistDetails
}

data class ListeningNowUiState(
    val listeningNow: Listen? = null,
    val listeningNowBitmap: ListenBitmap = ListenBitmap(),
    val playerState: SharedPlayerState? = null,
    val songDuration: Long = 0L,
    val songCurrentPosition: Long = 0L,
    val progress: Float = 0f
)