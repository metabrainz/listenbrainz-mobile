package org.listenbrainz.shared.viewmodel

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.model.ResponseError
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.Listen
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.repository.playlists.PlaylistDataRepository
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.social.SocialRepository
import org.listenbrainz.shared.repository.user.UserRepository
import org.listenbrainz.shared.ui.screens.profile.CreatedForTabUIState
import org.listenbrainz.shared.ui.screens.profile.CreatedForYouPlaylistDetails
import org.listenbrainz.shared.ui.screens.profile.ListensTabUiState
import org.listenbrainz.shared.ui.screens.profile.ProfileTabUiState
import org.listenbrainz.shared.ui.screens.profile.ProfileUiState
import org.listenbrainz.shared.ui.screens.profile.StatsTabUIState
import org.listenbrainz.shared.ui.screens.profile.TasteTabUIState
import org.listenbrainz.shared.ui.screens.profile.listens.UserListensPagingSource
import org.listenbrainz.shared.ui.screens.profile.stats.CategoryState
import org.listenbrainz.shared.ui.screens.profile.stats.DataScope
import org.listenbrainz.shared.ui.screens.profile.stats.StatsRange
import org.listenbrainz.shared.model.user.Artist
import org.listenbrainz.shared.model.user.TopSongs
import org.listenbrainz.shared.model.user.UserListeningActivity
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.LowMemorySignal
import org.listenbrainz.shared.util.PageHistory
import org.listenbrainz.shared.util.MemoryBoundedPager
import org.listenbrainz.shared.ui.screens.profile.playlists.PlaylistsPagingSource
import org.listenbrainz.shared.util.CursorPagingSource

class UserViewModel(
    private val profileUsername: String?,
    val appPreferences: AppPreferences,
    private val userRepository: UserRepository,
    private val listensRepository: ListensRepository,
    private val socialRepository: SocialRepository,
    private val playlistDataRepository: PlaylistDataRepository,
    private val lowMemorySignal: LowMemorySignal,
    val ioDispatcher: CoroutineDispatcher,
) : BaseViewModel<ProfileUiState, ResponseError, SnackbarMessage>() {

    private val loggedInUser = appPreferences
        .username
        .getFlow()
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            null
        )

    private val profileUsernames: Flow<String> = if (profileUsername != null) {
        flowOf(profileUsername)
    } else {
        appPreferences.username.getFlow()
    }
    private val userSession = MutableStateFlow<ProfileUserSession?>(null)

    //Semaphore to limit the number of concurrent cover art fetches
    private val coverArtSemaphore = Semaphore(2)

    //Caching the fetched cover arts
    private val coverArtCache = mutableMapOf<UserPlaylist, String?>()

    private val recentListensPagers = sessionPagers(
        pageSize = 30,
        createSource = ::createNewUserListensPagingSource
    )
    private val recentListensPager: Flow<PagingData<Listen>> = recentListensPagers.cachedPagingData()

    private val userPlaylistPagers = sessionPagers(
        pageSize = PlaylistDataRepository.USER_PLAYLISTS_FETCH_COUNT,
        createSource = ::createNewUserPlaylistPagingSource
    )
    val userPlaylists: Flow<PagingData<UserPlaylist>> = userPlaylistPagers.cachedPagingData()

    private val collabPlaylistPagers = sessionPagers(
        pageSize = PlaylistDataRepository.COLLAB_PLAYLISTS_FETCH_COUNT,
        createSource = ::createNewCollabPlaylistPagingSource
    )
    val collabPlaylists: Flow<PagingData<UserPlaylist>> = collabPlaylistPagers.cachedPagingData()

    private val listenStateFlow: MutableStateFlow<ListensTabUiState> =
        MutableStateFlow(ListensTabUiState(recentListens = recentListensPager))
    private val statsStateFlow: MutableStateFlow<StatsTabUIState> =
        MutableStateFlow(StatsTabUIState())
    private val tasteStateFlow: MutableStateFlow<TasteTabUIState> =
        MutableStateFlow(TasteTabUIState())
    private val createdForFlow: MutableStateFlow<CreatedForTabUIState> =
        MutableStateFlow(CreatedForTabUIState())

    private fun <Cursor : Any, Value : Any> sessionPagers(
        pageSize: Int,
        createSource: (username: String, history: PageHistory<Cursor>) -> CursorPagingSource<Cursor, Value>
    ): StateFlow<MemoryBoundedPager<Cursor, Value>?> = userSession
        .map { session ->
            session?.let {
                MemoryBoundedPager(
                    lowMemorySignal = lowMemorySignal,
                    pageSize = pageSize,
                    createSource = { history -> createSource(session.username, history) }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <Cursor : Any, Value : Any> StateFlow<MemoryBoundedPager<Cursor, Value>?>.cachedPagingData(): Flow<PagingData<Value>> =
        flatMapLatest { pager -> pager?.pagingData ?: emptyFlow() }
            // Cached outside flatMapLatest otherwise every new collector builds a fresh pager
            .cachedIn(viewModelScope)

    private fun createNewUserListensPagingSource(username: String, history: PageHistory<Long>) =
        UserListensPagingSource(
            usernameProvider = { username },
            ioDispatcher = ioDispatcher,
            listensRepository = listensRepository,
            history = history
        )

    private fun createNewUserPlaylistPagingSource(username: String, history: PageHistory<Int>) =
        PlaylistsPagingSource(
            usernameProvider = { username },
            fetchPlaylists = playlistDataRepository::getUserPlaylists,
            ioDispatcher = ioDispatcher,
            history = history
        )

    private fun createNewCollabPlaylistPagingSource(username: String, history: PageHistory<Int>) =
        PlaylistsPagingSource(
            usernameProvider = { username },
            fetchPlaylists = playlistDataRepository::getUserCollabPlaylists,
            ioDispatcher = ioDispatcher,
            history = history
        )

    suspend fun refreshRecentListens(): ResponseError? = recentListensPagers.value?.refresh()

    suspend fun refreshUserPlaylists(): ResponseError? = userPlaylistPagers.value?.refresh()

    suspend fun refreshCollabPlaylists(): ResponseError? = collabPlaylistPagers.value?.refresh()

    fun cachedCoverArt(userPlaylist: UserPlaylist): String? = coverArtCache[userPlaylist]

    suspend fun fetchCoverArt(userPlaylist: UserPlaylist): String? {
        if (coverArtCache.containsKey(userPlaylist)) {
            return coverArtCache[userPlaylist]
        }
        val coverArt = coverArtSemaphore.withPermit {
            withContext(ioDispatcher) {
                userPlaylist.getPlaylistMBID()?.let {
                    playlistDataRepository.getPlaylistCoverArt(it).data
                }
            }
        }
        // Written after leaving ioDispatcher so concurrent fetches never mutate the map in parallel.
        coverArtCache[userPlaylist] = coverArt
        return coverArt
    }

    private suspend fun getSimilarArtists(username: String?): List<Artist> {
        val currentUsername = appPreferences.username.get()
        val currentUserTopArtists = userRepository.getTopArtists(currentUsername, count = 100)
        val userTopArtists = userRepository.getTopArtists(username, count = 100)
        val similarArtists = mutableListOf<Artist>()
        currentUserTopArtists.data?.payload?.artists?.map { currentUserTopArtist ->
            userTopArtists.data?.payload?.artists?.map { userTopArtist ->
                if (currentUserTopArtist.artistName == userTopArtist.artistName) {
                    similarArtists.add(currentUserTopArtist)
                }
            }
        }
        return similarArtists.distinct()
    }

    fun followUser(username: String?) {
        if (username.isNullOrEmpty()) return
        updateFollowState(username, true)

        viewModelScope.launch(ioDispatcher) {
            val result = socialRepository.followUser(username)
            if (result.status == Resource.Status.FAILED) {
                updateFollowState(username, false)
            }
        }
    }

    fun unfollowUser(username: String?) {
        if (username.isNullOrEmpty()) return
        updateFollowState(username, false)

        viewModelScope.launch(ioDispatcher) {
            val result = socialRepository.unfollowUser(username)
            if (result.status == Resource.Status.FAILED) {
                updateFollowState(username, true)
            }
        }
    }

    fun setProfileFollowed(followed: Boolean) {
        val username = userSession.value?.username ?: return
        if (followed) {
            followUser(username)
        } else {
            unfollowUser(username)
        }
    }

    private fun updateFollowState(username: String, isFollowing: Boolean) {
        val updatedFollowers = listenStateFlow.value.followers?.map { (user, status) ->
            if (user == username) user to isFollowing else user to status
        }
        val updatedFollowing = listenStateFlow.value.following?.map { (user, status) ->
            if (user == username) user to isFollowing else user to status
        }
        val isProfileUser = username == userSession.value?.username
        listenStateFlow.value = listenStateFlow.value.copy(
            followers = updatedFollowers,
            following = updatedFollowing,
            isFollowing = if (isProfileUser) {
                isFollowing
            } else {
                listenStateFlow.value.isFollowing
            }
        )
    }

    private fun startSession(username: String) {
        userSession.value?.scope?.cancel()
        // Reset before publishing the new session so its loads never see the previous user's state.
        listenStateFlow.value = ListensTabUiState(recentListens = recentListensPager)
        statsStateFlow.value = StatsTabUIState()
        tasteStateFlow.value = TasteTabUIState()
        createdForFlow.value = CreatedForTabUIState()
        userSession.value = ProfileUserSession(
            username = username,
            scope = CoroutineScope(
                viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext.job)
            )
        )
    }

    fun refreshListensTab() {
        launchTabFetch(
            tabState = listenStateFlow,
            fetch = ::fetchListensTab
        )
    }

    private suspend fun fetchListensTab(username: String) {
        val hadContent = listenStateFlow.value.hasContent
        listenStateFlow.update {
            it.copy(
                isLoading = true,
                error = null
            )
        }

        val listenCountResult = userRepository.fetchUserListenCount(username)
        if (listenCountResult.status == Resource.Status.FAILED) {
            val tabError = reportLoadFailure(
                error = listenCountResult.error,
                hasDataOnScreen = hadContent
            )
            listenStateFlow.update {
                it.copy(
                    isLoading = false,
                    error = tabError
                )
            }
            return
        }
        val listenCount = listenCountResult.data?.payload?.count
        val currentUsername = appPreferences.username.get()
        val isSelf = username == currentUsername
        val followers = socialRepository.getFollowers(username).data?.followers
        val currentUserFollowing = socialRepository.getFollowing(currentUsername).data?.following
        val followersCount = followers?.size
        val following = if (isSelf) {
            currentUserFollowing
        } else {
            socialRepository.getFollowing(username).data?.following
        }
        val currentUserFollowingSet = currentUserFollowing?.toSet() ?: emptySet()
        val followersState = followers.orEmpty().map { user ->
            user to currentUserFollowingSet.contains(user)
        }
        val followingState = following.orEmpty().map { user ->
            user to currentUserFollowingSet.contains(user)
        }
        val followingCount = following?.size
        val similarUsers = socialRepository.getSimilarUsers(username).data?.payload
        val currentPins = userRepository.fetchUserCurrentPins(username).data?.pinnedRecording
        // Compatibility and shared artists only show on someone else's profile.
        val compatibility = if (isSelf) {
            0f
        } else {
            userRepository.fetchUserSimilarity(
                currentUsername,
                username
            ).data?.userSimilarity?.similarity
        }
        val similarArtists = if (isSelf) {
            emptyList()
        } else {
            getSimilarArtists(username)
        }
        val isFollowing = currentUserFollowingSet.contains(username)
        val listensTabState = ListensTabUiState(
            isLoading = false,
            error = null,
            listenCount = listenCount,
            followersCount = followersCount,
            followers = followersState,
            followingCount = followingCount,
            following = followingState,
            recentListens = recentListensPager,
            compatibility = compatibility,
            similarUsers = similarUsers,
            pinnedSong = currentPins,
            similarArtists = similarArtists,
            isFollowing = isFollowing
        )
        listenStateFlow.emit(listensTabState)
    }

    fun refreshStatsTab() {
        launchTabFetch(statsStateFlow) { username ->
            if (statsStateFlow.value.isLoaded) {
                refreshSelectedStats(username)
            } else {
                fetchStatsTab(username)
            }
        }
    }

    fun selectStatsRange(range: StatsRange) {
        statsStateFlow.update { it.copy(selectedRange = range) }
        loadMissingStats()
    }

    fun selectStatsDataScope(dataScope: DataScope) {
        statsStateFlow.update { it.copy(selectedDataScope = dataScope) }
        loadMissingStats()
    }

    fun selectStatsCategory(category: CategoryState) {
        statsStateFlow.update { it.copy(selectedCategory = category) }
        loadMissingStats()
    }

    fun loadMissingStats() {
        val session = userSession.value ?: return
        session.scope.launch {
            fetchMissingSelectedStats(session.username)
        }
    }

    private suspend fun fetchStatsTab(username: String) {
        statsStateFlow.update { it.copy(isLoading = true) }
        fetchMissingSelectedStats(username)
        statsStateFlow.update { it.copy(isLoading = false) }
    }

    private suspend fun fetchMissingSelectedStats(username: String) = coroutineScope {
        val state = statsStateFlow.value
        if (state.selectedListeningActivity.needsFetch()) {
            launch {
                fetchListeningActivity(
                    username = username,
                    dataScope = state.selectedDataScope,
                    range = state.selectedRange
                )
            }
        }
        if (state.selectedTopItems.needsFetch()) {
            launch {
                fetchTopItems(
                    username = username,
                    category = state.selectedCategory,
                    range = state.selectedRange,
                    dataScope = state.selectedDataScope
                )
            }
        }
    }

    private suspend fun refreshSelectedStats(username: String) = coroutineScope {
        statsStateFlow.update { it.retainingSelectedStats() }
        val state = statsStateFlow.value
        launch {
            fetchListeningActivity(
                username = username,
                dataScope = state.selectedDataScope,
                range = state.selectedRange
            )
        }
        launch {
            fetchTopItems(
                username = username,
                category = state.selectedCategory,
                range = state.selectedRange,
                dataScope = state.selectedDataScope,
            )
        }
    }

    private fun Resource<*>?.needsFetch(): Boolean = this == null || isFailed

    // Stats answer 204 until they're calculated for a range, which the screen shows as empty.
    private fun <T> Resource<T>.emptyIfNoContent(): Resource<T?> =
        if (isNoContent) {
            Resource.success(null)
        } else {
            Resource(
                status = status,
                data = data,
                error = error
            )
        }

    private suspend fun fetchListeningActivity(
        username: String,
        dataScope: DataScope,
        range: StatsRange,
    ): Resource<UserListeningActivity?> = fetchStatsSection(
        key = dataScope to range,
        section = { it.listeningActivity },
        withSection = { copy(listeningActivity = it) },
    ) {
        when (dataScope) {
            DataScope.USER -> userRepository.getUserListeningActivity(
                username = username,
                rangeString = range.apiIdenfier
            )

            DataScope.GLOBAL -> userRepository.getGlobalListeningActivity(
                rangeString = range.apiIdenfier
            )
        }
    }

    private suspend fun fetchTopItems(
        username: String,
        category: CategoryState,
        range: StatsRange,
        dataScope: DataScope,
    ): Resource<*> = when (category) {
        CategoryState.ARTISTS -> fetchStatsSection(
            key = range,
            section = { it.topArtists },
            withSection = { copy(topArtists = it) },
        ) {
            userRepository.getTopArtists(
                username = username,
                rangeString = range.apiIdenfier
            )
        }

        CategoryState.ALBUMS -> fetchStatsSection(
            key = range,
            section = { it.topAlbums },
            withSection = { copy(topAlbums = it) },
        ) {
            userRepository.getTopAlbums(
                username = username,
                rangeString = range.apiIdenfier
            )
        }

        CategoryState.SONGS ->
            when(dataScope){
                DataScope.USER->fetchStatsSection(
                    key = range,
                    section = { it.userTopSongs },
                    withSection = { copy(userTopSongs = it) },
                    ){ if(username.isNullOrEmpty()){
                        ResponseError.BadRequest().asResource<TopSongs>()
                    }else{
                        userRepository.getTopSongsOfUser(
                            username = username,
                            rangeString = range.apiIdenfier
                        )
                    }
                }
                DataScope.GLOBAL -> fetchStatsSection(
                    key = range,
                    section = { it.globalTopSongs },
                    withSection = { copy(globalTopSongs = it) },
                ){
                    userRepository.getTopSongsGlobally(
                        rangeString = range.apiIdenfier
                    )
                }
            }
        }


    private suspend fun <K, T> fetchStatsSection(
        key: K,
        section: (StatsTabUIState) -> Map<K, Resource<T?>>,
        withSection: StatsTabUIState.(Map<K, Resource<T?>>) -> StatsTabUIState,
        fetch: suspend () -> Resource<T>,
    ): Resource<T?> {
        val previousData = section(statsStateFlow.value)[key]?.data
        statsStateFlow.update { state ->
            state.withSection(section(state) + (key to Resource.loading(previousData)))
        }
        val result = fetch().emptyIfNoContent()
        if (result.isFailed && previousData != null) {
            emitError(result.error)
        }
        val stored: Resource<T?> = if (result.isFailed) {
            Resource.failure(
                error = result.error,
                data = previousData
            )
        } else {
            result
        }
        statsStateFlow.update { state ->
            state.withSection(section(state) + (key to stored))
        }
        return result
    }

    fun refreshTasteTab() {
        launchTabFetch(
            tabState = tasteStateFlow,
            fetch = ::fetchTasteTab
        )
    }

    private suspend fun fetchTasteTab(username: String) {
        val previous = tasteStateFlow.value
        // The error stays until the result arrives so sections that failed don't read as empty meanwhile.
        tasteStateFlow.value = previous.copy(isLoading = true)

        val lovedSongs = userRepository.getUserFeedback(username, 1)
        val hatedSongs = userRepository.getUserFeedback(username, -1)
        val userPins = userRepository.fetchUserPins(username)
        val failure = listOf(lovedSongs, hatedSongs, userPins)
            .firstOrNull { it.status == Resource.Status.FAILED }
            ?.error
        val loaded = TasteTabUIState(
            isLoading = false,
            lovedSongs = lovedSongs.data ?: previous.lovedSongs,
            hatedSongs = hatedSongs.data ?: previous.hatedSongs,
            pins = userPins.data ?: previous.pins,
        )
        val isEverySectionShown = loaded.lovedSongs != null &&
            loaded.hatedSongs != null &&
            loaded.pins != null
        val tabError = reportLoadFailure(
            error = failure,
            hasDataOnScreen = isEverySectionShown
        )
        tasteStateFlow.value = loaded.copy(error = tabError)
    }

    fun refreshCreatedForYouTab() {
        launchTabFetch(
            tabState = createdForFlow,
            fetch = ::fetchCreatedForYouTab
        )
    }

    private suspend fun fetchCreatedForYouTab(username: String) {
        val hadContent = createdForFlow.value.hasContent
        createdForFlow.update {
            it.copy(
                isLoading = true,
                error = null
            )
        }
        val createdForYouResult = userRepository.getCreatedForYouPlaylists(username)
        if (createdForYouResult.status == Resource.Status.FAILED) {
            val tabError = reportLoadFailure(
                error = createdForYouResult.error,
                hasDataOnScreen = hadContent
            )
            createdForFlow.update {
                it.copy(
                    isLoading = false,
                    error = tabError
                )
            }
            return
        }
        val playlists = createdForYouResult.data?.playlists.orEmpty()
        val playlistMbids = playlists.mapNotNull { it.getPlaylistMBID() }
        val playlistDetails = coroutineScope {
            playlistMbids
                .map { playlistMbid ->
                    async { playlistMbid to fetchCreatedForYouPlaylistDetails(playlistMbid) }
                }
                .awaitAll()
                .toMap()
        }

        val previouslySelectedMbid = createdForFlow.value.selectedPlaylistMbid
        val selectedPlaylistMbid = if (previouslySelectedMbid in playlistMbids) {
            previouslySelectedMbid
        } else {
            playlistMbids.firstOrNull()
        }

        createdForFlow.value = CreatedForTabUIState(
            isLoading = false,
            createdForYouPlaylists = playlists,
            playlistDetails = playlistDetails,
            selectedPlaylistMbid = selectedPlaylistMbid
        )
    }

    fun selectCreatedForYouPlaylist(playlistMbid: String) {
        createdForFlow.update { it.copy(selectedPlaylistMbid = playlistMbid) }
    }

    fun reloadCreatedForYouPlaylist(playlistMbid: String) {
        val session = userSession.value ?: return
        session.scope.launch {
            setCreatedForYouPlaylistDetails(
                playlistMbid = playlistMbid,
                details = CreatedForYouPlaylistDetails.Loading
            )
            setCreatedForYouPlaylistDetails(
                playlistMbid = playlistMbid,
                details = fetchCreatedForYouPlaylistDetails(playlistMbid)
            )
        }
    }

    private suspend fun fetchCreatedForYouPlaylistDetails(
        playlistMbid: String
    ): CreatedForYouPlaylistDetails {
        val result = playlistDataRepository.fetchPlaylist(playlistMbid)
        val playlist = result.data?.playlist
        return if (result.status == Resource.Status.SUCCESS && playlist != null) {
            CreatedForYouPlaylistDetails.Loaded(playlist)
        } else {
            CreatedForYouPlaylistDetails.Failed(result.error)
        }
    }

    private fun setCreatedForYouPlaylistDetails(
        playlistMbid: String,
        details: CreatedForYouPlaylistDetails
    ) {
        createdForFlow.update { state ->
            state.copy(playlistDetails = state.playlistDetails + (playlistMbid to details))
        }
    }

    //This function saves the createdForYou playlist to the user's account
    fun saveCreatedForPlaylist(
        playlistMbid: String?,
        onCompletion: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = playlistDataRepository.copyPlaylist(playlistMbid)
            if (result.status == Resource.Status.SUCCESS) {
                //Show a snackbar with the playlist id
                onCompletion("Playlist saved successfully with id ${result.data?.playlistMbid}")
            } else {
                emitError(result.error)
            }
        }
    }

    fun deletePlaylist(
        playlistMbid: String?,
        onCompletion: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = playlistDataRepository.deletePlaylist(playlistMbid)
            if (result.status == Resource.Status.SUCCESS) {
                onCompletion("Playlist deleted successfully")
            } else {
                emitError(result.error)
            }
        }
    }

    override val uiState: StateFlow<ProfileUiState> = createUiStateFlow()

    val listensTabUiState: StateFlow<ListensTabUiState> =
        listenStateFlow.loadedOnCollection(::fetchListensTab)

    val statsTabUiState: StateFlow<StatsTabUIState> =
        statsStateFlow.loadedOnCollection(::fetchStatsTab)

    val tasteTabUiState: StateFlow<TasteTabUIState> =
        tasteStateFlow.loadedOnCollection(::fetchTasteTab)

    val createdForYouTabUiState: StateFlow<CreatedForTabUIState> =
        createdForFlow.loadedOnCollection(::fetchCreatedForYouTab)

    override fun createUiStateFlow(): StateFlow<ProfileUiState> {
        return combine(
            loggedInUser,
            userSession,
        ) { loggedInUser, session ->
            ProfileUiState(
                username = session?.username,
                loggedInUser = loggedInUser,
                isSelf = session != null && session.username == loggedInUser,
            )
        }.stateIn(
            viewModelScope,
            started = SharingStarted.Eagerly,
            ProfileUiState()
        )
    }

    // A snackbar instead of the error state keeps data already on screen visible.
    private fun reportLoadFailure(
        error: ResponseError?,
        hasDataOnScreen: Boolean
    ): ResponseError? {
        if (error == null || !hasDataOnScreen) return error

        emitError(error)
        return null
    }

    private fun launchTabFetch(
        tabState: MutableStateFlow<out ProfileTabUiState>,
        fetch: suspend (username: String) -> Unit
    ) {
        val session = userSession.value ?: return
        session.launchLoad(key = tabState) {
            fetch(session.username)
        }
    }

    // Last in the class so every state flow it resets is initialised before the first session starts.
    init {
        profileUsernames
            .filter { it.isNotEmpty() }
            .distinctUntilChanged()
            .onEach(::startSession)
            .launchIn(viewModelScope)
        lowMemorySignal.releaseRequests
            .onEach { coverArtCache.clear() }
            .launchIn(viewModelScope)
    }

    // Tabs load only once someone collects them, so off-screen pager pages don't fetch eagerly.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T : ProfileTabUiState> MutableStateFlow<T>.loadedOnCollection(
        fetch: suspend (username: String) -> Unit
    ): StateFlow<T> {
        val tabState = this
        return userSession
            .filterNotNull()
            .flatMapLatest { session ->
                tabState.onStart {
                    if (!tabState.value.isLoaded) {
                        session.launchLoad(key = tabState) {
                            fetch(session.username)
                        }
                    }
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                tabState.value
            )
    }
}

// Loads run in the session's scope, so switching profile user cancels whatever the previous one started.
private class ProfileUserSession(
    val username: String,
    val scope: CoroutineScope,
) {
    private val runningLoads = mutableMapOf<Any, Job>()

    // Skips while the same key's load still runs, so a refresh during the first load doesn't duplicate it.
    fun launchLoad(
        key: Any,
        load: suspend () -> Unit
    ) {
        if (runningLoads[key]?.isActive == true) return

        runningLoads[key] = scope.launch { load() }
    }
}