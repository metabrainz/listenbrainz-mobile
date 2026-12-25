package org.listenbrainz.shared.model.feed

import androidx.compose.runtime.Immutable
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.util.Resource

@Immutable
data class FeedCallbacks(
    val onDeleteOrHide: (event: FeedEvent, eventType: FeedEventType, parentUser: String) -> Unit,
    val onRecommend: (event: FeedEvent) -> Unit,
    val onPersonallyRecommend: (event: FeedEvent, users: List<String>, blurbContent: String) -> Unit,
    val onReview: (event: FeedEvent, entityType: ReviewEntityType, blurbContent: String, rating: Int?, locale: String) -> Unit,
    val onPin: (event: FeedEvent, blurbContent: String?) -> Unit,
    val isCritiqueBrainzLinked: suspend () -> Boolean?,
    val onRefresh: suspend (page: Int) -> ResponseError?,
    val onPlay: (event: FeedEvent) -> Unit,
    val goToUserPage: (String) -> Unit,
    val getOriginalFeedEvent: suspend (Int) -> Resource<FeedData>,
    val goToArtistPage: (String) -> Unit
)
