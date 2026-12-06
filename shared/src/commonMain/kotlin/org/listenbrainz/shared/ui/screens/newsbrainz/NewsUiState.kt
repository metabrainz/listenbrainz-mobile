package org.listenbrainz.shared.ui.screens.newsbrainz

import org.listenbrainz.shared.model.BlogPost
import org.listenbrainz.shared.model.ResponseError

data class NewsUiState(
    val isLoading: Boolean = true,
    val posts: List<BlogPost> = emptyList(),
    val error: ResponseError? = null
)
