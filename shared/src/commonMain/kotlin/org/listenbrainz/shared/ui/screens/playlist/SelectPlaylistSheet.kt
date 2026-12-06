package org.listenbrainz.shared.ui.screens.playlist

import org.listenbrainz.shared.ui.components.snackbar.SnackbarHostArea
import org.listenbrainz.shared.ui.components.snackbar.RegisterSnackbars
import androidx.compose.ui.tooling.preview.AndroidUiModes
import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.add_track_to_playlist
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.PullRefreshState
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import org.koin.compose.viewmodel.koinViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.launch
import org.listenbrainz.shared.model.Metadata
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.ui.components.LoadingAnimation
import org.listenbrainz.shared.util.showToast
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.ui.theme.lb_purple
import org.listenbrainz.shared.viewmodel.PlaylistDataViewModel
import org.listenbrainz.shared.ui.components.rememberUserRefreshState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.flow.MutableStateFlow
import org.listenbrainz.shared.ui.components.ErrorState
import org.listenbrainz.shared.ui.components.pagedItems
import org.listenbrainz.shared.ui.components.snackbar.LocalSnackbarController
import androidx.compose.ui.platform.LocalDensity

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
fun SelectPlaylist(
    modifier: Modifier = Modifier,
    viewModel: PlaylistDataViewModel = koinViewModel(),
    trackMetadata: Metadata,
    onCreateNewPlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val userPlaylistData = viewModel.userPlaylistPager.collectAsLazyPagingItems()
    val collabPlaylistData = viewModel.collabPlaylistPager.collectAsLazyPagingItems()
    val playlistsRefresh = rememberUserRefreshState()
    val isRefreshing = playlistsRefresh.isRefreshing
    val snackbarController = LocalSnackbarController.current
    val refreshPlaylists: suspend () -> Unit = {
        viewModel.refreshSelectablePlaylists()?.let { snackbarController.show(it) }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pullRefreshState = rememberPullRefreshState(
        refreshing = isRefreshing,
        onRefresh = { playlistsRefresh.start(refreshPlaylists) }
    )
    val isAddingTrack by viewModel.isLoadingWhileAddingTrack.collectAsState()

    val dismissWithAnimation: () -> Unit = {
        scope.launch {
            sheetState.hide()
            onDismiss()
        }
    }

    viewModel.RegisterSnackbars()

    // Opening the sheet asks for fresh playlists, so it spins like a pull.
    LaunchedEffect(Unit) {
        playlistsRefresh.start(refreshPlaylists)
    }

    ModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = dismissWithAnimation,
        sheetState = sheetState,
        containerColor = ListenBrainzTheme.colorScheme.background
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            SelectPlaylistBase(
                modifier = Modifier,
                songName = trackMetadata.trackMetadata?.trackName ?: "",
                onSelect = { playlist ->
                    viewModel.addTrackToPlaylistFromSelectPlaylist(
                        trackMetadata,
                        playlist.getPlaylistMBID()
                    ) {
                        dismissWithAnimation()
                        showToast("Track added to playlist")
                    }
                },
                onCreateNewPlaylist = onCreateNewPlaylist,
                userPlaylists = userPlaylistData,
                collabPlaylists = collabPlaylistData,
                isRefreshing = isRefreshing,
                pullRefreshState = pullRefreshState,
            )

            if (isAddingTrack) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ListenBrainzTheme.colorScheme.background.copy(alpha = 0.75f)),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingAnimation()
                }
            }

            SnackbarHostArea(Modifier.align(Alignment.BottomCenter))
        }

    }
}


@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterialApi::class)
@Composable
private fun SelectPlaylistBase(
    songName: String,
    modifier: Modifier = Modifier,
    onSelect: (UserPlaylist) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    userPlaylists: LazyPagingItems<UserPlaylist>,
    collabPlaylists: LazyPagingItems<UserPlaylist>,
    isRefreshing: Boolean,
    pullRefreshState: PullRefreshState,
) {
    val shimmer = rememberShimmer(shimmerBounds = ShimmerBounds.View)
    Box(
        modifier = modifier
            .fillMaxSize()
            .pullRefresh(pullRefreshState)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(ListenBrainzTheme.colorScheme.background)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.add_track_to_playlist),
                    contentDescription = "Add to playlist icon",
                    tint = ListenBrainzTheme.colorScheme.listenText
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Add to playlist",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = ListenBrainzTheme.colorScheme.listenText
                )
            }
            Spacer(Modifier.height(16.dp))

            HorizontalDivider()


            Text(
                modifier = Modifier.padding(16.dp),
                text = buildAnnotatedString {
                    append("Add the track ")
                    withStyle(style = SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(songName)
                    }
                    append(" to one or more of your playlists below:")
                },
                color = ListenBrainzTheme.colorScheme.text
            )

            LazyColumn(modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(1.dp, ListenBrainzTheme.colorScheme.level2)) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(lb_purple.copy(alpha = 0.2f))
                            .clickable { onCreateNewPlaylist() }
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                tint = ListenBrainzTheme.colorScheme.text
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Create new playlist", color = ListenBrainzTheme.colorScheme.text)
                        }
                    }
                }

                playlistItems(
                    playlists = userPlaylists,
                    keyPrefix = "user",
                    shimmer = shimmer,
                    onSelect = onSelect
                )

                if (collabPlaylists.itemCount > 0) {
                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                        Text(
                            text = "Collaborative Playlists",
                            fontWeight = FontWeight.Medium,
                            fontSize = 18.sp,
                            color = ListenBrainzTheme.colorScheme.text,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                playlistItems(
                    playlists = collabPlaylists,
                    keyPrefix = "collab",
                    shimmer = shimmer,
                    onSelect = onSelect
                )
            }
        }

        PullRefreshIndicator(
            modifier = Modifier.align(Alignment.TopCenter),
            refreshing = isRefreshing,
            state = pullRefreshState,
            contentColor = ListenBrainzTheme.colorScheme.lbSignatureInverse,
            backgroundColor = ListenBrainzTheme.colorScheme.level1
        )
    }
}


private fun LazyListScope.playlistItems(
    playlists: LazyPagingItems<UserPlaylist>,
    keyPrefix: String,
    shimmer: Shimmer,
    onSelect: (UserPlaylist) -> Unit
) {
    pagedItems(
        items = playlists,
        // The pull spinner already shows the first load.
        firstLoadCount = 0,
        keyPrefix = keyPrefix,
        loading = { PlaylistItemShimmer(shimmer = shimmer) },
        failed = { error, onRetry ->
            ErrorState(
                error = error,
                onRetry = onRetry
            )
        }
    ) { _, playlist ->
        PlaylistItem(playlist = playlist, onClick = { onSelect(playlist) })
    }
}

@Composable
private fun PlaylistItemShimmer(shimmer: Shimmer) {
    val lineHeight = with(LocalDensity.current) {
        MaterialTheme.typography.bodyLarge.lineHeight.toDp()
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .padding(vertical = 16.dp, horizontal = 16.dp)
                .width(160.dp)
                .height(lineHeight)
                .shimmer(shimmer)
                .background(
                    color = ListenBrainzTheme.colorScheme.text.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(2.dp)
                )
        )
        HorizontalDivider(color = ListenBrainzTheme.colorScheme.text.copy(0.2f))
    }
}

@Composable
fun PlaylistItem(playlist: UserPlaylist, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Text(
            text = playlist.title ?: "Title not available",
            style = MaterialTheme.typography.bodyLarge,
            color = ListenBrainzTheme.colorScheme.text,
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 16.dp)
        )
        HorizontalDivider(color = ListenBrainzTheme.colorScheme.text.copy(0.2f))
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = AndroidUiModes.UI_MODE_NIGHT_YES)
@Composable
fun SelectPlaylistBasePreview() {
    val userPlaylists = remember {
        MutableStateFlow(PagingData.from(List(3) { UserPlaylist("User Playlist ${it + 1}") }))
    }.collectAsLazyPagingItems()
    val collabPlaylists = remember {
        MutableStateFlow(PagingData.from(List(2) { UserPlaylist("Collab Playlist ${it + 1}") }))
    }.collectAsLazyPagingItems()
    val isRefreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullRefreshState(refreshing = isRefreshing, onRefresh = {})

    ListenBrainzTheme {
        SelectPlaylistBase(
            songName = "Mannat",
            onSelect = {},
            onCreateNewPlaylist = {},
            userPlaylists = userPlaylists,
            collabPlaylists = collabPlaylists,
            isRefreshing = isRefreshing,
            pullRefreshState = pullRefreshState,
        )
    }
}
