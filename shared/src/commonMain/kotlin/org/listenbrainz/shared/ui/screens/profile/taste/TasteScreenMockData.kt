package org.listenbrainz.shared.ui.screens.profile.taste

import org.listenbrainz.shared.model.MbidMapping
import org.listenbrainz.shared.model.PinnedRecording
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.TrackMetadata
import org.listenbrainz.shared.model.feed.FeedListenArtist
import org.listenbrainz.shared.model.user.AllPinnedRecordings
import org.listenbrainz.shared.model.user.UserFeedback
import org.listenbrainz.shared.model.user.UserFeedbackEntry
import org.listenbrainz.shared.ui.screens.profile.TasteTabUIState

object TasteScreenMockData {

    private fun createTrackMetadata(
        artistName: String,
        artistMbid: String,
        trackName: String,
        releaseName: String,
        recordingMbid: String,
        caaId: Long? = null,
        caaReleaseMbid: String? = null,
    ) = TrackMetadata(
        additionalInfo = null,
        artistName = artistName,
        mbidMapping = MbidMapping(
            artistMbids = listOf(artistMbid),
            artists = listOf(
                FeedListenArtist(
                    artistCreditName = artistName,
                    artistMbid = artistMbid,
                    joinPhrase = null
                )
            ),
            caaId = caaId,
            caaReleaseMbid = caaReleaseMbid,
            recordingMbid = recordingMbid,
            recordingName = trackName,
            releaseMbid = caaReleaseMbid
        ),
        releaseName = releaseName,
        trackName = trackName
    )

    val mockLovedSongs = UserFeedback(
        count = 3,
        feedback = listOf(
            UserFeedbackEntry(
                created = 1234567890,
                recordingMBID = "mbid1",
                score = 1,
                trackMetadata = createTrackMetadata(
                    artistName = "The Beatles",
                    artistMbid = "artist-mbid-1",
                    trackName = "Yesterday",
                    releaseName = "Help!",
                    recordingMbid = "recording-mbid-1",
                    caaId = 123456L,
                    caaReleaseMbid = "release-mbid-1"
                )
            ),
            UserFeedbackEntry(
                created = 1234567891,
                recordingMBID = "mbid2",
                score = 1,
                trackMetadata = createTrackMetadata(
                    artistName = "Pink Floyd",
                    artistMbid = "artist-mbid-2",
                    trackName = "Comfortably Numb",
                    releaseName = "The Wall",
                    recordingMbid = "recording-mbid-2",
                    caaId = 789012L,
                    caaReleaseMbid = "release-mbid-2"
                )
            ),
            UserFeedbackEntry(
                created = 1234567892,
                recordingMBID = "mbid3",
                score = 1,
                trackMetadata = createTrackMetadata(
                    artistName = "Led Zeppelin",
                    artistMbid = "artist-mbid-3",
                    trackName = "Stairway to Heaven",
                    releaseName = "Led Zeppelin IV",
                    recordingMbid = "recording-mbid-3",
                    caaId = 345678L,
                    caaReleaseMbid = "release-mbid-3"
                )
            )
        )
    )

    val mockHatedSongs = UserFeedback(
        count = 1,
        feedback = listOf(
            UserFeedbackEntry(
                created = 1234567893,
                recordingMBID = "mbid4",
                score = -1,
                trackMetadata = createTrackMetadata(
                    artistName = "Artist A",
                    artistMbid = "artist-mbid-4",
                    trackName = "Annoying Song",
                    releaseName = "Bad Album",
                    recordingMbid = "recording-mbid-4"
                )
            )
        )
    )

    val mockPins = AllPinnedRecordings(
        pinnedRecordings = listOf(
            PinnedRecording(
                created = 123456894,
                rowId = 1,
                trackMetadata = createTrackMetadata(
                    artistName = "Queen",
                    artistMbid = "artist-mbid-5",
                    trackName = "Bohemian Rhapsody",
                    releaseName = "A Night at the Opera",
                    recordingMbid = "recording-mbid-5",
                    caaId = 901234L,
                    caaReleaseMbid = "release-mbid-5"
                ),
                blurbContent = "This is my favorite song of all time!"
            ),
            PinnedRecording(
                created = 1234567895,
                rowId = 2,
                trackMetadata = createTrackMetadata(
                    artistName = "David Bowie",
                    artistMbid = "artist-mbid-6",
                    trackName = "Space Oddity",
                    releaseName = "Space Oddity",
                    recordingMbid = "recording-mbid-6",
                    caaId = 567890L,
                    caaReleaseMbid = "release-mbid-6"
                ),
                blurbContent = "A timeless classic that never gets old."
            )
        ),
        totalCount = 2,
        userName = "preview_user",
        count = 2,
        offset = 0
    )

    val loadingState = TasteTabUIState(isLoading = true)

    val emptyState = TasteTabUIState(
        isLoading = false,
        lovedSongs = UserFeedback(
            count = 0,
            feedback = emptyList()
        ),
        hatedSongs = UserFeedback(
            count = 0,
            feedback = emptyList()
        ),
        pins = AllPinnedRecordings(
            pinnedRecordings = emptyList(),
            totalCount = 0,
            userName = "preview_user",
            count = 0,
            offset = 0
        )
    )

    val successState = TasteTabUIState(
        isLoading = false,
        lovedSongs = mockLovedSongs,
        hatedSongs = mockHatedSongs,
        pins = mockPins
    )

    val failureState = TasteTabUIState(
        isLoading = false,
        error = ResponseError.NetworkError()
    )
}
