package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.repository.blog.BlogRepository
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.screens.newsbrainz.NewsUiState
import org.listenbrainz.shared.util.Resource

class NewsListViewModel(
    private val repository: BlogRepository,
    private val ioDispatcher: CoroutineDispatcher
) : BaseViewModel<NewsUiState, ResponseError, SnackbarMessage>() {

    private val newsState = MutableStateFlow(NewsUiState())

    override val uiState: StateFlow<NewsUiState> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<NewsUiState> =
        newsState
            .onStart { fetchBlogs() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = NewsUiState()
            )

    fun retry() {
        viewModelScope.launch {
            newsState.update {
                it.copy(
                    isLoading = true,
                    error = null
                )
            }
            fetchBlogs()
        }
    }

    private suspend fun fetchBlogs() {
        val response = withContext(ioDispatcher) { repository.fetchBlogs() }
        if (response.status == Resource.Status.SUCCESS) {
            newsState.update {
                it.copy(
                    isLoading = false,
                    posts = response.data?.posts ?: emptyList()
                )
            }
        } else {
            newsState.update {
                it.copy(
                    isLoading = false,
                    error = response.error ?: ResponseError.Unknown()
                )
            }
        }
    }
}
