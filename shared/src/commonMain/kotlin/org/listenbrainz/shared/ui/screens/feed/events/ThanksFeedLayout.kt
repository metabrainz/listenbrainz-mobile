package org.listenbrainz.shared.ui.screens.feed.events

import androidx.compose.foundation.layout.Column
import androidx.compose.material.Text
import androidx.compose.runtime.*
import org.listenbrainz.shared.model.feed.FeedData
import org.listenbrainz.shared.model.feed.FeedEvent
import org.listenbrainz.shared.model.feed.FeedEventType
import org.listenbrainz.shared.ui.screens.feed.BaseFeedLayout
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.util.Resource

@Composable
fun ThanksFeedLayout(
    event: FeedEvent,
    parentUser: String,
    isHidden: Boolean,
    onDeleteOrHide: () -> Unit,
    goToUserPage: (String) -> Unit,
    getOriginalFeedEvent: suspend (Int) -> Resource<FeedData>
) {
    var originalEvent by remember(event.id) {
        mutableStateOf<FeedEvent?>(null)
    }

    LaunchedEffect(event.id) {
        val originalId = event.metadata.originalEventId
        if (originalId != null) {
            val result = getOriginalFeedEvent(originalId)
            if (result.isSuccess) {
                originalEvent = result.data?.payload?.events?.firstOrNull()
            }
        }
    }

    BaseFeedLayout(
        eventType = FeedEventType.THANKS,
        event = event,
        isHidden = isHidden,
        parentUser = parentUser,
        onDeleteOrHide = onDeleteOrHide,
        goToUserPage = goToUserPage
    ) {
        Column {
            val track = originalEvent?.metadata?.trackMetadata
            Text(
                text = track?.trackName ?: "Original recommendation unavailable",
                color = ListenBrainzTheme.colorScheme.text
            )

            track?.artistName?.let {
                Text(it, color = ListenBrainzTheme.colorScheme.text)
            }

            if (!event.blurbContent.isNullOrBlank()) {
                Text(
                    text = event.blurbContent!!,
                    style = ListenBrainzTheme.textStyles.feedBlurbContent,
                    color = ListenBrainzTheme.colorScheme.text
                )
            }
        }
    }
}