package org.listenbrainz.shared.ui.components.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.SocialData
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.social.SocialRepository
import org.listenbrainz.shared.ui.components.snackbar.LocalSnackbarController
import org.listenbrainz.shared.util.Resource

/** Searches the user's followers, fetching them once for the lifetime of this state.*/
@Stable
class FollowerSearchState internal constructor(
    private val scope: CoroutineScope,
    private val fetchFollowers: suspend () -> Resource<SocialData>,
    private val onError: (ResponseError) -> Unit,
) {
    var results by mutableStateOf(emptyList<String>())
        private set

    private var followers: Deferred<List<String>?>? = null
    private var searchJob: Job? = null

    fun search(query: String) {
        searchJob?.cancel()
        if (query.isEmpty()) {
            results = emptyList()
            return
        }

        searchJob = scope.launch {
            val allFollowers = loadFollowers().await() ?: return@launch
            results = allFollowers.filter { it.contains(query, ignoreCase = true) }
        }
    }

    // Separate from the search job so typing doesn't cancel the fetch.
    private fun loadFollowers(): Deferred<List<String>?> = followers ?: scope.async {
        val result = fetchFollowers()
        if (result.isSuccess) {
            result.data?.followers.orEmpty()
        } else {
            followers = null
            result.error?.let(onError)
            null
        }
    }.also { followers = it }
}

@Composable
fun rememberFollowerSearchState(
    socialRepository: SocialRepository = koinInject(),
    appPreferences: AppPreferences = koinInject(),
): FollowerSearchState {
    val scope = rememberCoroutineScope()
    val snackbarController = LocalSnackbarController.current
    return remember(scope, socialRepository, appPreferences, snackbarController) {
        FollowerSearchState(
            scope = scope,
            fetchFollowers = { socialRepository.getFollowers(appPreferences.username.get()) },
            onError = { snackbarController.show(it) },
        )
    }
}
