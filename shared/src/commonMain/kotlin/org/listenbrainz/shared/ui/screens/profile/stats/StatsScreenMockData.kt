package org.listenbrainz.shared.ui.screens.profile.stats

import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.user.Artist
import org.listenbrainz.shared.model.user.ListeningActivity
import org.listenbrainz.shared.model.user.ListeningActivityPayload
import org.listenbrainz.shared.model.user.TopArtists
import org.listenbrainz.shared.model.user.TopArtistsPayload
import org.listenbrainz.shared.model.user.UserListeningActivity
import org.listenbrainz.shared.ui.screens.profile.StatsTabUIState
import org.listenbrainz.shared.util.Resource

object StatsScreenMockData {

    private const val DAY_SECONDS = 86_400
    private const val WEEK_START_TS = 1_704_672_000

    private val weeklyListenCounts = listOf(23, 45, 67, 89, 112, 134, 78)

    private val mockArtists = listOf(
        "Radiohead" to 1234,
        "Pink Floyd" to 987,
        "The Beatles" to 876,
        "Led Zeppelin" to 654,
        "Queen" to 543,
        "Portishead" to 432,
    ).mapIndexed { index, (name, listenCount) ->
        Artist(
            artistMbid = "artist-mbid-$index",
            artistName = name,
            listenCount = listenCount
        )
    }

    private fun listeningActivity(
        listenCounts: List<Int>
    ): Resource<UserListeningActivity?> {
        val activity = listenCounts.mapIndexed { day, listenCount ->
            ListeningActivity(
                fromTs = WEEK_START_TS + day * DAY_SECONDS,
                toTs = WEEK_START_TS + (day + 1) * DAY_SECONDS - 1,
                listenCount = listenCount,
                timeRange = "Day ${day + 1}"
            )
        }
        return Resource.success(
            UserListeningActivity(
                payload = ListeningActivityPayload(listeningActivity = activity)
            )
        )
    }

    private fun topArtists(artists: List<Artist>): Resource<TopArtists?> = Resource.success(
        TopArtists(
            payload = TopArtistsPayload(
                artists = artists,
                count = artists.size,
                range = StatsRange.THIS_WEEK.apiIdenfier,
                totalArtistCount = artists.size,
                userId = "test_user"
            )
        )
    )

    val loadingState = StatsTabUIState()

    val emptyState = StatsTabUIState(
        isLoading = false,
        listeningActivity = mapOf(
            (DataScope.USER to StatsRange.THIS_WEEK) to Resource.success(null)
        ),
        topArtists = mapOf((DataScope.USER to StatsRange.THIS_WEEK) to Resource.success(null))
    )

    val successState = StatsTabUIState(
        isLoading = false,
        listeningActivity = mapOf(
            (DataScope.USER to StatsRange.THIS_WEEK) to listeningActivity(weeklyListenCounts)
        ),
        topArtists = mapOf((DataScope.USER to StatsRange.THIS_WEEK) to topArtists(mockArtists))
    )

    val failureState = StatsTabUIState(
        isLoading = false,
        listeningActivity = mapOf(
            (DataScope.USER to StatsRange.THIS_WEEK) to Resource.failure(ResponseError.NetworkError())
        ),
        topArtists = mapOf((DataScope.USER to StatsRange.THIS_WEEK) to Resource.failure(ResponseError.NetworkError()))
    )
}
