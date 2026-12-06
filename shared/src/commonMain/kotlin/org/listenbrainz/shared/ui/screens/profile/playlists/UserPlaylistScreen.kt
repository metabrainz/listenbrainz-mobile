package org.listenbrainz.shared.ui.screens.profile.playlists

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.components.snackbar.LocalSnackbarController
import org.listenbrainz.shared.resources.playlist_collab
import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.playlist_gridview
import org.listenbrainz.shared.resources.playlist_listview
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.PullRefreshState
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import org.jetbrains.compose.resources.painterResource
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.ui.components.ToggleChips
import org.listenbrainz.shared.ui.screens.playlist.CreateEditPlaylistScreen
import org.listenbrainz.shared.ui.components.EmptyState
import org.listenbrainz.shared.ui.components.ErrorState
import org.listenbrainz.shared.ui.screens.profile.createdforyou.formatDateLegacy
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.util.PreviewSurface
import org.listenbrainz.shared.util.SHIMMER_ITEM_COUNT
import org.listenbrainz.shared.util.shareLink
import org.listenbrainz.shared.util.toResponseError
import org.listenbrainz.shared.viewmodel.PlaylistDataViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel
import org.listenbrainz.shared.ui.components.rememberUserRefreshState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.paging.LoadStates
import androidx.paging.PagingData
import kotlinx.coroutines.flow.MutableStateFlow
import org.listenbrainz.shared.ui.components.pagedItems
import org.listenbrainz.shared.ui.components.rememberUnloadedTopPullConsumer
import org.listenbrainz.shared.util.isLoadingFirstPage
import androidx.compose.foundation.lazy.rememberLazyListState
import org.listenbrainz.shared.ui.navigation.ScrollToTopHandler
import androidx.compose.foundation.lazy.grid.rememberLazyGridState

// Lets the last row scroll clear of the create-playlist FAB.
private val BottomPaddingAboveFab = 88.dp

private sealed interface PlaylistSectionState {
    data object Empty : PlaylistSectionState
    data class Failed(val error: ResponseError?) : PlaylistSectionState
    class Paged(val playlists: LazyPagingItems<UserPlaylist>) : PlaylistSectionState
}

private fun LazyPagingItems<UserPlaylist>.toSectionState(): PlaylistSectionState {
    val refresh = loadState.refresh
    return when {
        isLoadingFirstPage || itemCount > 0 -> PlaylistSectionState.Paged(this)

        refresh is LoadState.Error -> PlaylistSectionState.Failed(
            error = refresh.toResponseError()
        )

        else -> PlaylistSectionState.Empty
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun UserPlaylistScreen(
    userViewModel: UserViewModel,
    playlistViewModel: PlaylistDataViewModel,
    goToPlaylist: (String) -> Unit
) {
    val snackbarController = LocalSnackbarController.current
    val uiState by userViewModel.uiState.collectAsState()
    val userPlaylistsData = userViewModel.userPlaylists.collectAsLazyPagingItems()
    val collabPlaylistsData = userViewModel.collabPlaylists.collectAsLazyPagingItems()
    var currentPlaylistView by rememberSaveable { mutableStateOf(PlaylistView.GRID) }
    var currentPlaylistType by rememberSaveable { mutableStateOf(PlaylistType.USER_PLAYLIST) }
    var isBottomSheetVisible by rememberSaveable { mutableStateOf(false) }
    var currentMBID by rememberSaveable { mutableStateOf<String?>(null) }

    fun playlistsDataOf(playlistType: PlaylistType): LazyPagingItems<UserPlaylist> =
        when (playlistType) {
            PlaylistType.USER_PLAYLIST -> userPlaylistsData
            PlaylistType.COLLABORATIVE -> collabPlaylistsData
        }

    val playlistsRefresh = rememberUserRefreshState()
    val isRefreshing = playlistsRefresh.isRefreshing

    val pullRefreshState = rememberPullRefreshState(
        refreshing = isRefreshing,
        onRefresh = {
            val playlistType = currentPlaylistType
            playlistsRefresh.start {
                val error = when (playlistType) {
                    PlaylistType.USER_PLAYLIST -> userViewModel.refreshUserPlaylists()
                    PlaylistType.COLLABORATIVE -> userViewModel.refreshCollabPlaylists()
                }
                error?.let { snackbarController.show(it) }
            }
        }
    )

    UserPlaylistScreenBase(
        pullRefreshState = pullRefreshState,
        isRefreshing = isRefreshing,
        isUserSelf = uiState.isSelf,
        currentPlaylistType = currentPlaylistType,
        currentPlaylistView = currentPlaylistView,
        userPlaylists = userPlaylistsData.toSectionState(),
        collabPlaylists = collabPlaylistsData.toSectionState(),
        cachedCoverArt = userViewModel::cachedCoverArt,
        getPlaylistCoverArt = userViewModel::fetchCoverArt,
        onPlaylistTypeChange = { currentPlaylistType = it },
        onClickPlaylistViewChange = {
            currentPlaylistView = when (currentPlaylistView) {
                PlaylistView.LIST -> PlaylistView.GRID
                PlaylistView.GRID -> PlaylistView.LIST
            }
        },
        onClickPlaylist = { playlist ->
            playlist.getPlaylistMBID()?.let { goToPlaylist(it) }
        },
        onRetry = { playlistType ->
            playlistsDataOf(playlistType).retry()
        },
        onCreatePlaylistClick = {
            isBottomSheetVisible = true
        },
        onDropdownItemClick = { menuItem, playlist ->
            when (menuItem) {
                PlaylistDropdownItems.DUPLICATE -> {
                    userViewModel.saveCreatedForPlaylist(
                        playlist.getPlaylistMBID(),
                        onCompletion = {
                            snackbarController.show(SnackbarMessage.success(it))
                            collabPlaylistsData.refresh()
                            userPlaylistsData.refresh()
                        }
                    )
                }

                PlaylistDropdownItems.DELETE -> {
                    userViewModel.deletePlaylist(
                        playlist.getPlaylistMBID(),
                        onCompletion = {
                            snackbarController.show(SnackbarMessage.success(it))
                            collabPlaylistsData.refresh()
                            userPlaylistsData.refresh()
                        }
                    )
                }

                PlaylistDropdownItems.SHARE -> {
                    playlist.identifier?.let {
                        shareLink(it)
                    } ?: run {
                        snackbarController.show(SnackbarMessage.error("Link not found"))
                    }
                }

                PlaylistDropdownItems.EDIT -> {
                    currentMBID = playlist.getPlaylistMBID()
                    isBottomSheetVisible = true
                }
            }
        }
    )

    CreateEditPlaylistScreen(
        viewModel = playlistViewModel,
        isVisible = isBottomSheetVisible,
        mbid = currentMBID
    ) {
        currentMBID = null
        isBottomSheetVisible = false
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun UserPlaylistScreenBase(
    pullRefreshState: PullRefreshState,
    isRefreshing: Boolean,
    isUserSelf: Boolean,
    currentPlaylistType: PlaylistType,
    currentPlaylistView: PlaylistView,
    userPlaylists: PlaylistSectionState,
    collabPlaylists: PlaylistSectionState,
    cachedCoverArt: (UserPlaylist) -> String?,
    getPlaylistCoverArt: suspend (UserPlaylist) -> String?,
    onPlaylistTypeChange: (PlaylistType) -> Unit,
    onClickPlaylistViewChange: () -> Unit,
    onClickPlaylist: (UserPlaylist) -> Unit,
    onRetry: (PlaylistType) -> Unit,
    onDropdownItemClick: (PlaylistDropdownItems, UserPlaylist) -> Unit,
    onCreatePlaylistClick: () -> Unit
) {
    val shimmerInstance = rememberShimmer(
        shimmerBounds = ShimmerBounds.View
    )
    val contentPadding = PaddingValues(
        start = ListenBrainzTheme.paddings.horizontal,
        end = ListenBrainzTheme.paddings.horizontal,
        top = ListenBrainzTheme.paddings.vertical,
        bottom = if (isUserSelf) {
            BottomPaddingAboveFab
        } else {
            ListenBrainzTheme.paddings.vertical
        }
    )

    val currentSection = when (currentPlaylistType) {
        PlaylistType.USER_PLAYLIST -> userPlaylists
        PlaylistType.COLLABORATIVE -> collabPlaylists
    }

    val isFirstLoad = currentSection is PlaylistSectionState.Paged &&
            currentSection.playlists.isLoadingFirstPage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullRefresh(
                state = pullRefreshState,
                enabled = !isFirstLoad
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            PlaylistScreenTopSection(
                modifier = Modifier.fillMaxWidth(),
                playlistType = currentPlaylistType,
                playlistView = currentPlaylistView,
                onPlaylistTypeChange = onPlaylistTypeChange,
                onClickPlaylistViewChange = onClickPlaylistViewChange,
            )
            AnimatedContent(currentPlaylistType) { playlistType ->
                val sectionState = when (playlistType) {
                    PlaylistType.USER_PLAYLIST -> userPlaylists
                    PlaylistType.COLLABORATIVE -> collabPlaylists
                }
                when (sectionState) {
                    PlaylistSectionState.Empty -> PlaylistSectionMessage {
                        PlaylistSectionEmptyState(
                            modifier = Modifier.fillParentMaxSize(),
                            playlistType = playlistType,
                            isUserSelf = isUserSelf
                        )
                    }

                    is PlaylistSectionState.Failed -> PlaylistSectionMessage {
                        ErrorState(
                            modifier = Modifier.fillParentMaxSize(),
                            error = sectionState.error,
                            onRetry = { onRetry(playlistType) },
                            title = when (playlistType) {
                                PlaylistType.USER_PLAYLIST -> "Couldn't load playlists"
                                PlaylistType.COLLABORATIVE -> "Couldn't load collaborative playlists"
                            }
                        )
                    }

                    is PlaylistSectionState.Paged -> PlaylistItems(
                        playlists = sectionState.playlists,
                        playlistView = currentPlaylistView,
                        contentPadding = contentPadding,
                        canUserEdit = isUserSelf && playlistType == PlaylistType.USER_PLAYLIST,
                        shimmer = shimmerInstance,
                        cachedCoverArt = cachedCoverArt,
                        getPlaylistCoverArt = getPlaylistCoverArt,
                        onClickPlaylist = onClickPlaylist,
                        onDropdownItemClick = onDropdownItemClick
                    )
                }
            }
        }

        PullRefreshIndicator(
            modifier = Modifier.align(Alignment.TopCenter),
            refreshing = isRefreshing,
            contentColor = ListenBrainzTheme.colorScheme.lbSignatureInverse,
            backgroundColor = ListenBrainzTheme.colorScheme.level1,
            state = pullRefreshState
        )

        if (isUserSelf) {
            FloatingActionButton(
                onClick = onCreatePlaylistClick,
                backgroundColor = ListenBrainzTheme.colorScheme.lbSignature,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(ListenBrainzTheme.paddings.defaultPadding)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Create playlist",
                    tint = ListenBrainzTheme.colorScheme.onLbSignature
                )
            }
        }
    }
}

@Composable
private fun PlaylistItems(
    playlists: LazyPagingItems<UserPlaylist>,
    playlistView: PlaylistView,
    contentPadding: PaddingValues,
    canUserEdit: Boolean,
    shimmer: Shimmer,
    cachedCoverArt: (UserPlaylist) -> String?,
    getPlaylistCoverArt: suspend (UserPlaylist) -> String?,
    onClickPlaylist: (UserPlaylist) -> Unit,
    onDropdownItemClick: (PlaylistDropdownItems, UserPlaylist) -> Unit,
) {
    val unloadedTopPullConsumer = rememberUnloadedTopPullConsumer(playlists)
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    ScrollToTopHandler {
        when (playlistView) {
            PlaylistView.LIST -> listState.scrollToItem(0)
            PlaylistView.GRID -> gridState.scrollToItem(0)
        }
    }

    AnimatedContent(playlistView) { playlistView ->
        when (playlistView) {
            PlaylistView.LIST -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(unloadedTopPullConsumer),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(ListenBrainzTheme.paddings.lazyListAdjacent)
                ) {
                    pagedItems(
                        items = playlists,
                        firstLoadCount = SHIMMER_ITEM_COUNT,
                        loading = { ShimmerListItem(shimmer) },
                        failed = { error, onRetry ->
                            LoadMoreErrorState(
                                error = error,
                                onRetry = onRetry
                            )
                        }
                    ) { _, playlist ->
                        PlaylistListViewCard(
                            modifier = Modifier,
                            title = playlist.title ?: "",
                            updatedDate = playlist.updatedDateText(),
                            onClickCard = { onClickPlaylist(playlist) },
                            coverArt = rememberPlaylistCoverArt(
                                playlist = playlist,
                                cachedCoverArt = cachedCoverArt,
                                getPlaylistCoverArt = getPlaylistCoverArt
                            ),
                            onDropdownClick = {
                                onDropdownItemClick(it, playlist)
                            },
                            canUserEdit = canUserEdit
                        )
                    }
                }
            }

            PlaylistView.GRID -> {
                LazyVerticalGrid(
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(unloadedTopPullConsumer),
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(ListenBrainzTheme.paddings.smallPadding),
                    verticalArrangement = Arrangement.spacedBy(ListenBrainzTheme.paddings.smallPadding)
                ) {
                    pagedItems(
                        items = playlists,
                        firstLoadCount = SHIMMER_ITEM_COUNT,
                        loading = { ShimmerGridItem(shimmer) },
                        failed = { error, onRetry ->
                            LoadMoreErrorState(
                                error = error,
                                onRetry = onRetry
                            )
                        }
                    ) { _, playlist ->
                        PlaylistGridViewCard(
                            modifier = Modifier,
                            title = playlist.title ?: "",
                            updatedDate = playlist.updatedDateText(),
                            onClickCard = { onClickPlaylist(playlist) },
                            coverArt = rememberPlaylistCoverArt(
                                playlist = playlist,
                                cachedCoverArt = cachedCoverArt,
                                getPlaylistCoverArt = getPlaylistCoverArt
                            ),
                            onDropdownClick = {
                                onDropdownItemClick(it, playlist)
                            },
                            canUserEdit = canUserEdit
                        )
                    }
                }
            }
        }
    }
}

// Cover art is a separate request per playlist, so it loads only for items that get composed.
@Composable
private fun rememberPlaylistCoverArt(
    playlist: UserPlaylist,
    cachedCoverArt: (UserPlaylist) -> String?,
    getPlaylistCoverArt: suspend (UserPlaylist) -> String?
): String? {
    val coverArt by produceState(
        initialValue = cachedCoverArt(playlist),
        key1 = playlist
    ) {
        value = getPlaylistCoverArt(playlist)
    }
    return coverArt
}

@Composable
private fun LoadMoreErrorState(
    error: ResponseError,
    onRetry: () -> Unit
) {
    ErrorState(
        error = error,
        onRetry = onRetry,
        title = "Couldn't load more playlists"
    )
}

private fun UserPlaylist.updatedDateText(): String =
    formatDateLegacy(
        extension.createdForYouExtensionData.lastModifiedAt ?: "",
        showTime = false
    )

// Scrollable so pull-to-refresh still reaches empty and error messages.
@Composable
private fun PlaylistSectionMessage(
    content: @Composable LazyItemScope.() -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize()
    ) {
        item(content = content)
    }
}

@Composable
private fun PlaylistSectionEmptyState(
    playlistType: PlaylistType,
    isUserSelf: Boolean,
    modifier: Modifier = Modifier,
) {
    when (playlistType) {
        PlaylistType.USER_PLAYLIST -> EmptyState(
            modifier = modifier,
            title = "No playlists yet",
            message = if (isUserSelf) {
                "Playlists you create will show up here. Tap + to create one."
            } else {
                "This user hasn't created any public playlists."
            }
        )

        PlaylistType.COLLABORATIVE -> EmptyState(
            modifier = modifier,
            title = "No collaborative playlists",
            message = if (isUserSelf) {
                "Playlists you collaborate on with others will show up here."
            } else {
                "Playlists this user collaborates on will show up here."
            }
        )
    }
}

@Composable
private fun ShimmerListItem(
    shimmer: Shimmer,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ListenBrainzTheme.sizes.listenCardHeight)
            .background(
                Color.Gray.copy(alpha = 0.1f),
                ListenBrainzTheme.shapes.listenCardSmall
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(ListenBrainzTheme.sizes.listenCardHeight)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)
                )
        )
        Spacer(modifier = Modifier.width(ListenBrainzTheme.paddings.coverArtAndTextGap))
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(10.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        RoundedCornerShape(2.dp)
                    )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(8.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
private fun ShimmerGridItem(
    shimmer: Shimmer,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Color.Gray.copy(alpha = 0.1f),
                shape = ListenBrainzTheme.shapes.listenCardSmall,
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(12.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        RoundedCornerShape(2.dp)
                    )
            )
            // Matches the height of the card's date and options-button row.
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .height(48.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(8.dp)
                        .shimmer(shimmer)
                        .background(
                            Color.Gray.copy(alpha = 0.8f),
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun PlaylistScreenTopSection(
    modifier: Modifier,
    playlistType: PlaylistType,
    playlistView: PlaylistView,
    onPlaylistTypeChange: (PlaylistType) -> Unit,
    onClickPlaylistViewChange: () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToggleChips(
            modifier = Modifier.weight(1f),
            currentPageStateProvider = { playlistType.ordinal },
            chips = remember {
                listOf("User Playlist", "Collaborative")
            },
            onClick = { index ->
                onPlaylistTypeChange(PlaylistType.entries[index])
            },
            icons = remember {
                listOf(null, Res.drawable.playlist_collab)
            }
        )

        IconButton(
            modifier = Modifier,
            onClick = onClickPlaylistViewChange
        ) {
            AnimatedContent(playlistView) {
                when (it) {
                    PlaylistView.GRID -> {
                        Icon(
                            painter = painterResource(Res.drawable.playlist_listview),
                            tint = ListenBrainzTheme.colorScheme.followerChipSelected,
                            contentDescription = "List View of Playlist Screen"
                        )
                    }

                    PlaylistView.LIST -> {
                        Icon(
                            painter = painterResource(Res.drawable.playlist_gridview),
                            tint = ListenBrainzTheme.colorScheme.followerChipSelected,
                            contentDescription = "Grid View of Playlist Screen"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun UserPlaylistScreenPreview(
    userPlaylists: PlaylistSectionState,
    currentPlaylistView: PlaylistView = PlaylistView.GRID,
) {
    PreviewSurface {
        UserPlaylistScreenBase(
            pullRefreshState = rememberPullRefreshState(
                refreshing = false,
                onRefresh = {}
            ),
            isRefreshing = false,
            isUserSelf = true,
            currentPlaylistType = PlaylistType.USER_PLAYLIST,
            currentPlaylistView = currentPlaylistView,
            userPlaylists = userPlaylists,
            collabPlaylists = PlaylistSectionState.Empty,
            cachedCoverArt = { null },
            getPlaylistCoverArt = { null },
            onPlaylistTypeChange = {},
            onClickPlaylistViewChange = {},
            onClickPlaylist = {},
            onRetry = {},
            onDropdownItemClick = { _, _ -> },
            onCreatePlaylistClick = {},
        )
    }
}

@Composable
private fun rememberPreviewPlaylists(pagingData: PagingData<UserPlaylist>): LazyPagingItems<UserPlaylist> =
    remember { MutableStateFlow(pagingData) }.collectAsLazyPagingItems()

private val previewPlaylists = PagingData.from(
    (0 until 20).map { index -> UserPlaylist(title = "Playlist $index") }
)

@PreviewLightDark
@Composable
private fun UserPlaylistScreenLoadingPreview() {
    val firstLoad = PagingData.empty<UserPlaylist>(
        sourceLoadStates = LoadStates(
            refresh = LoadState.Loading,
            prepend = LoadState.NotLoading(endOfPaginationReached = false),
            append = LoadState.NotLoading(endOfPaginationReached = false)
        )
    )
    UserPlaylistScreenPreview(
        userPlaylists = PlaylistSectionState.Paged(rememberPreviewPlaylists(firstLoad))
    )
}

@PreviewLightDark
@Composable
private fun UserPlaylistScreenEmptyPreview() {
    UserPlaylistScreenPreview(
        userPlaylists = PlaylistSectionState.Empty
    )
}

@PreviewLightDark
@Composable
private fun UserPlaylistScreenSuccessPreview() {
    UserPlaylistScreenPreview(
        userPlaylists = PlaylistSectionState.Paged(rememberPreviewPlaylists(previewPlaylists))
    )
}

@PreviewLightDark
@Composable
private fun UserPlaylistScreenSuccessListPreview() {
    UserPlaylistScreenPreview(
        userPlaylists = PlaylistSectionState.Paged(rememberPreviewPlaylists(previewPlaylists)),
        currentPlaylistView = PlaylistView.LIST
    )
}

@PreviewLightDark
@Composable
private fun UserPlaylistScreenFailurePreview() {
    UserPlaylistScreenPreview(
        userPlaylists = PlaylistSectionState.Failed(
            error = ResponseError.NetworkError()
        )
    )
}
