package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.User
import org.listenbrainz.shared.model.playlist.Extension
import org.listenbrainz.shared.model.playlist.PlaylistData
import org.listenbrainz.shared.model.playlist.PlaylistExtensionData
import org.listenbrainz.shared.model.playlist.PlaylistPayload
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.playlists.PlaylistDataRepository
import org.listenbrainz.shared.repository.social.SocialRepository
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.screens.playlist.CreateEditScreenUIState
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.Utils
import kotlin.time.Duration.Companion.milliseconds

private class UserSearch(
    val isSearching: Boolean = false,
    val users: List<User> = emptyList()
)

class PlaylistEditorViewModel(
    private val playlistMbid: String?,
    private val loadedPlaylist: PlaylistData?,
    appPreferences: AppPreferences,
    private val repository: PlaylistDataRepository,
    private val socialRepository: SocialRepository,
    private val ioDispatcher: CoroutineDispatcher
) : BaseViewModel<CreateEditScreenUIState, ResponseError, SnackbarMessage>() {

    private val username = appPreferences
        .username
        .getFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    private val editorState = MutableStateFlow(CreateEditScreenUIState(playlistMBID = playlistMbid))
    private val collaboratorQuery = MutableStateFlow("")

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val userSearches: Flow<UserSearch> = collaboratorQuery
        .debounce(500.milliseconds)
        .distinctUntilChanged()
        .transformLatest { query ->
            if (query.isEmpty()) {
                emit(UserSearch())
                return@transformLatest
            }
            emit(UserSearch(isSearching = true))
            val result = withContext(ioDispatcher) { socialRepository.searchUser(query) }
            if (result.status == Resource.Status.SUCCESS) {
                emit(UserSearch(users = result.data?.users ?: emptyList()))
            } else {
                emitError(result.error)
                emit(UserSearch())
            }
        }

    override val uiState: StateFlow<CreateEditScreenUIState> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<CreateEditScreenUIState> =
        combine(
            editorState,
            collaboratorQuery,
            userSearches.onStart { emit(UserSearch()) }
        ) { editor, query, search ->
            editor.copy(
                collaboratorQueryText = query,
                isSearching = search.isSearching,
                usersSearched = search.users
            )
        }
            .onStart { load() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = editorState.value
            )

    fun retry() {
        viewModelScope.launch {
            load()
        }
    }

    private suspend fun load() {
        if (playlistMbid == null) {
            editorState.update { it.copy(isLoading = false) }
            return
        }
        if (loadedPlaylist != null) {
            showPlaylist(loadedPlaylist)
            return
        }
        editorState.update { it.copy(isLoading = true) }
        val result = withContext(ioDispatcher) { repository.fetchPlaylist(playlistMbid) }
        val playlist = result.data?.playlist
        if (result.status != Resource.Status.SUCCESS || playlist == null) {
            emitError(result.error ?: ResponseError.Unknown())
            editorState.update { it.copy(isLoading = false) }
            return
        }
        showPlaylist(playlist)
    }

    private fun showPlaylist(playlist: PlaylistData) {
        editorState.update {
            it.copy(
                playlistData = playlist,
                isLoading = false,
                name = playlist.title ?: "",
                description = Utils.removeHtmlTags(playlist.annotation ?: ""),
                isPublic = playlist.extension.playlistExtensionData.public ?: false,
                collaboratorSelected = playlist.extension.playlistExtensionData.collaborators
            )
        }
    }

    fun edit(
        name: String? = null,
        description: String? = null,
        isPublic: Boolean? = null,
        collaborators: List<String>? = null
    ) {
        editorState.update { state ->
            state.copy(
                name = name ?: state.name,
                description = description ?: state.description,
                isPublic = isPublic ?: state.isPublic,
                collaboratorSelected = collaborators?.distinct()?.filter { it != username.value }
                    ?: state.collaboratorSelected,
                emptyTitleFieldError = false
            )
        }
    }

    fun queryCollaborators(query: String) {
        collaboratorQuery.value = query
    }

    fun save(onSuccess: (String) -> Unit) {
        val state = editorState.value
        if (state.name.isEmpty()) {
            editorState.update { it.copy(emptyTitleFieldError = true) }
            return
        }
        editorState.update { it.copy(isSaving = true) }
        val playlist = PlaylistData(
            title = state.name,
            annotation = state.description,
            extension = Extension(
                playlistExtensionData = PlaylistExtensionData(
                    public = state.isPublic,
                    collaborators = state.collaboratorSelected
                )
            )
        )
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                if (playlistMbid == null) {
                    repository.addPlaylist(PlaylistPayload(playlist = playlist))
                } else {
                    repository.editPlaylist(
                        PlaylistPayload(playlist = playlist),
                        playlistMbid = playlistMbid
                    )
                }
            }
            editorState.update { it.copy(isSaving = false) }
            if (result.status == Resource.Status.SUCCESS) {
                onSuccess("Playlist Saved Successfully!!")
            } else {
                emitError(result.error)
            }
        }
    }
}
