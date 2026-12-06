package org.listenbrainz.shared.ui.screens.profile.createdforyou

import org.listenbrainz.shared.viewmodel.PlaybackViewModel
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.components.snackbar.LocalSnackbarController
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.userPlaylist.UserPlaylist
import org.listenbrainz.shared.model.userPlaylist.UserPlaylists
import org.listenbrainz.shared.model.playlist.PlaylistData
import org.listenbrainz.shared.model.playlist.PlaylistTrack
import org.listenbrainz.shared.ui.components.ListenCardSmallDefault
import org.listenbrainz.shared.ui.screens.profile.CreatedForTabUIState
import org.listenbrainz.shared.ui.screens.profile.CreatedForYouPlaylistDetails
import org.listenbrainz.shared.ui.components.EmptyState
import org.listenbrainz.shared.ui.components.ErrorState
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.util.PreviewSurface
import org.listenbrainz.shared.util.SHIMMER_ITEM_COUNT
import org.listenbrainz.shared.util.formatDurationSeconds
import org.listenbrainz.shared.util.Utils.getCoverArtUrl
import org.listenbrainz.shared.util.shareLink
import org.listenbrainz.shared.viewmodel.UserViewModel
import androidx.compose.foundation.lazy.rememberLazyListState
import org.listenbrainz.shared.ui.navigation.ScrollToTopHandler

@Composable
fun CreatedForYouScreen(
    playbackViewModel: PlaybackViewModel,
    userViewModel: UserViewModel,
    goToArtistPage: (String) -> Unit,
) {
    val uiState by userViewModel.createdForYouTabUiState.collectAsState()
    val snackbarController = LocalSnackbarController.current
    CreatedForYouScreen(
        uiState = uiState,
        onRefresh = userViewModel::refreshCreatedForYouTab,
        onPlaylistSelect = userViewModel::selectCreatedForYouPlaylist,
        onPlaylistRetry = userViewModel::reloadCreatedForYouPlaylist,
        onPlaylistSaveClick = { playlist ->
            userViewModel.saveCreatedForPlaylist(playlist.getPlaylistMBID()) {
                snackbarController.show(SnackbarMessage.success(it))
            }
        },
        onPlayAllClick = {
            //TODO: Implement this
        },
        onShareClick = { playlist ->
            playlist.identifier?.let { identifier ->
                shareLink(identifier)
            } ?: run {
                snackbarController.show(SnackbarMessage.error("Link not found"))
            }
        },
        onTrackClick = { track ->
            track.toMetadata().trackMetadata?.let { playbackViewModel.playListen(it) }
        },
        goToArtistPage = goToArtistPage
    )
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun CreatedForYouScreen(
    uiState: CreatedForTabUIState,
    onRefresh: () -> Unit,
    onPlaylistSelect: (playlistMbid: String) -> Unit,
    onPlaylistRetry: (playlistMbid: String) -> Unit,
    onPlaylistSaveClick: (UserPlaylist) -> Unit,
    onPlayAllClick: () -> Unit,
    onShareClick: (UserPlaylist) -> Unit,
    onTrackClick: (PlaylistTrack) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val playlists = uiState.createdForYouPlaylists
    // Initial load shows the shimmer instead of the indicator.
    val isRefreshing = uiState.isLoading && uiState.hasContent

    val pullRefreshState = rememberPullRefreshState(
        refreshing = isRefreshing,
        onRefresh = onRefresh
    )

    val shimmerInstance = rememberShimmer(
        shimmerBounds = ShimmerBounds.View
    )

    val listState = rememberLazyListState()
    ScrollToTopHandler {
        listState.scrollToItem(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullRefresh(
                state = pullRefreshState,
                enabled = uiState.hasContent || uiState.error != null
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                uiState.error != null -> item {
                    ErrorState(
                        modifier = Modifier.fillParentMaxSize(),
                        error = uiState.error,
                        onRetry = onRefresh,
                        title = "Couldn't load your playlists"
                    )
                }

                playlists == null -> createdForYouShimmer(shimmerInstance)

                playlists.isEmpty() -> item {
                    EmptyState(
                        modifier = Modifier.fillParentMaxSize(),
                        title = "No playlists yet",
                        message = "Weekly playlists generated for this user by ListenBrainz will show up here."
                    )
                }

                else -> createdForYouContent(
                    uiState = uiState,
                    playlists = playlists,
                    shimmer = shimmerInstance,
                    onPlaylistSelect = onPlaylistSelect,
                    onPlaylistRetry = onPlaylistRetry,
                    onPlaylistSaveClick = onPlaylistSaveClick,
                    onPlayAllClick = onPlayAllClick,
                    onShareClick = onShareClick,
                    onTrackClick = onTrackClick,
                    goToArtistPage = goToArtistPage
                )
            }
        }
        PullRefreshIndicator(
            modifier = Modifier.align(Alignment.TopCenter),
            refreshing = isRefreshing,
            contentColor = ListenBrainzTheme.colorScheme.lbSignatureInverse,
            backgroundColor = ListenBrainzTheme.colorScheme.level1,
            state = pullRefreshState
        )
    }
}

private fun LazyListScope.createdForYouContent(
    uiState: CreatedForTabUIState,
    playlists: List<UserPlaylists>,
    shimmer: Shimmer,
    onPlaylistSelect: (playlistMbid: String) -> Unit,
    onPlaylistRetry: (playlistMbid: String) -> Unit,
    onPlaylistSaveClick: (UserPlaylist) -> Unit,
    onPlayAllClick: () -> Unit,
    onShareClick: (UserPlaylist) -> Unit,
    onTrackClick: (PlaylistTrack) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val selectedPlaylist = uiState.selectedPlaylist

    item(key = "playlist_cards") {
        PlaylistSelectionCardRow(
            modifier = Modifier.padding(vertical = ListenBrainzTheme.paddings.defaultPadding),
            playlists = remember(playlists) { playlists.map { it.playlist } },
            selectedPlaylist = selectedPlaylist,
            onPlaylistSelect = { playlist ->
                playlist.getPlaylistMBID()?.let(onPlaylistSelect)
            },
            onSaveClick = onPlaylistSaveClick
        )
    }

    when (val details = uiState.selectedPlaylistDetails) {
        null -> item {
            EmptyState(title = "Select a playlist to see its tracks")
        }

        CreatedForYouPlaylistDetails.Loading -> playlistDetailsShimmer(shimmer)

        is CreatedForYouPlaylistDetails.Failed -> item {
            ErrorState(
                error = details.error,
                onRetry = {
                    uiState.selectedPlaylistMbid?.let(onPlaylistRetry)
                },
                title = "Couldn't load this playlist"
            )
        }

        is CreatedForYouPlaylistDetails.Loaded -> playlistDetails(
            playlist = details.playlist,
            onPlayAllClick = onPlayAllClick,
            onShareClick = {
                selectedPlaylist?.let(onShareClick)
            },
            onTrackClick = onTrackClick,
            goToArtistPage = goToArtistPage
        )
    }
}

private fun LazyListScope.playlistDetails(
    playlist: PlaylistData,
    onPlayAllClick: () -> Unit,
    onShareClick: () -> Unit,
    onTrackClick: (PlaylistTrack) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    item(key = "playlist_heading") {
        AnimatedContent(
            targetState = playlist,
            modifier = Modifier
                .fillMaxWidth()
                .background(brush = ListenBrainzTheme.colorScheme.userPageGradient)
        ) { targetPlaylist ->
            PlaylistHeadingAndDescription(
                title = targetPlaylist.title,
                tracksCount = targetPlaylist.track.size,
                lastUpdatedDate = targetPlaylist.date,
                description = targetPlaylist.annotation,
                onPlayAllClick = onPlayAllClick,
                onShareClick = onShareClick
            )
        }
    }

    if (playlist.track.isEmpty()) {
        item {
            EmptyState(title = "This playlist has no tracks")
        }
    } else {
        items(playlist.track) { track ->
            PlaylistTrackItem(
                track = track,
                onTrackClick = onTrackClick,
                goToArtistPage = goToArtistPage
            )
        }
    }
}

@Composable
private fun PlaylistTrackItem(
    track: PlaylistTrack,
    onTrackClick: (PlaylistTrack) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val additionalMetadata = track.extension.trackExtensionData.additionalMetadata
    ListenCardSmallDefault(
        modifier = Modifier.padding(
            horizontal = ListenBrainzTheme.paddings.horizontal,
            vertical = ListenBrainzTheme.paddings.lazyListAdjacent
        ),
        metadata = track.toMetadata(),
        coverArtUrl = getCoverArtUrl(
            caaReleaseMbid = additionalMetadata.caaReleaseMbid,
            caaId = additionalMetadata.caaId
        ),
        goToArtistPage = goToArtistPage,
        onClick = {
            onTrackClick(track)
        },
        trailingContent = {
            Text(
                modifier = Modifier.padding(bottom = 4.dp),
                text = formatDurationSeconds(
                    track.duration?.div(1000) ?: 0
                ),
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = ListenBrainzTheme.colorScheme.listenText.copy(
                    alpha = 0.8f
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
    )
}

private fun LazyListScope.createdForYouShimmer(shimmer: Shimmer) {
    item {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = ListenBrainzTheme.paddings.defaultPadding),
            contentPadding = PaddingValues(horizontal = ListenBrainzTheme.paddings.horizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(SHIMMER_ITEM_COUNT, contentType = { "shimmer" }) {
                ShimmerPlaylistTitleCardItem(shimmer)
            }
        }
    }
    playlistDetailsShimmer(shimmer)
}

private fun LazyListScope.playlistDetailsShimmer(shimmer: Shimmer) {
    item {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush = ListenBrainzTheme.colorScheme.userPageGradient)
        ) {
            ShimmerPlaylistDescriptionItem(shimmer)
        }
    }
    items(SHIMMER_ITEM_COUNT, contentType = { "shimmer" }) {
        ShimmerPlaylistDataItem(shimmer)
    }
}

@Composable
fun ShimmerPlaylistTitleCardItem(
    shimmer: Shimmer,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(PLAYLIST_TITLE_CARD_SIZE)
            .clip(shape = ListenBrainzTheme.shapes.listenCardSmall)
            .shimmer(shimmer)
            .background(
                color = Color.Gray.copy(alpha = 0.8f),
                shape = ListenBrainzTheme.shapes.listenCardSmall
            )
    )
}

@Composable
fun ShimmerPlaylistDescriptionItem(shimmer: Shimmer) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ListenBrainzTheme.paddings.horizontal,
                vertical = ListenBrainzTheme.paddings.defaultPadding
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(30.dp)
                .shimmer(shimmer)
                .background(
                    color = Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(4.dp)
                )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(16.dp)
                .shimmer(shimmer)
                .background(
                    color = Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(4.dp)
                )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .shimmer(shimmer)
                .background(
                    color = Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(4.dp)
                )
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .align(alignment = Alignment.End)
                .size(
                    width = 100.dp,
                    height = 40.dp
                )
                .shimmer(shimmer)
                .background(
                    color = Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(20.dp)
                )
        )
    }
}

@Composable
fun ShimmerPlaylistDataItem(shimmer: Shimmer) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ListenBrainzTheme.paddings.horizontal,
                vertical = ListenBrainzTheme.paddings.lazyListAdjacent
            )
            .height(ListenBrainzTheme.sizes.listenCardHeight)
            .clip(ListenBrainzTheme.shapes.listenCardSmall)
            .background(Color.Gray.copy(alpha = 0.1f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(ListenBrainzTheme.sizes.listenCardHeight)
                .shimmer(shimmer)
                .background(Color.Gray.copy(alpha = 0.8f))
        )
        Spacer(modifier = Modifier.width(ListenBrainzTheme.paddings.coverArtAndTextGap))
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(10.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        RoundedCornerShape(2.dp)
                    )
            )
            Spacer(modifier = Modifier.height(5.dp))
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
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .padding(end = ListenBrainzTheme.paddings.insideCard)
                .width(32.dp)
                .height(10.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(2.dp)
                )
        )
    }
}

@Composable
private fun CreatedForYouScreenPreview(uiState: CreatedForTabUIState) {
    PreviewSurface {
        CreatedForYouScreen(
            uiState = uiState,
            onRefresh = {},
            onPlaylistSelect = {},
            onPlaylistRetry = {},
            onPlaylistSaveClick = {},
            onPlayAllClick = {},
            onShareClick = {},
            onTrackClick = {},
            goToArtistPage = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun CreatedForYouScreenLoadingPreview() {
    CreatedForYouScreenPreview(
        uiState = CreatedForYouScreenMockData.loadingState
    )
}

@PreviewLightDark
@Composable
private fun CreatedForYouScreenEmptyPreview() {
    CreatedForYouScreenPreview(
        uiState = CreatedForYouScreenMockData.emptyState
    )
}

@PreviewLightDark
@Composable
private fun CreatedForYouScreenSuccessPreview() {
    CreatedForYouScreenPreview(
        uiState = CreatedForYouScreenMockData.successState
    )
}

@PreviewLightDark
@Composable
private fun CreatedForYouScreenFailurePreview() {
    CreatedForYouScreenPreview(
        uiState = CreatedForYouScreenMockData.failureState
    )
}

@PreviewLightDark
@Composable
private fun CreatedForYouScreenPlaylistFailurePreview() {
    CreatedForYouScreenPreview(
        uiState = CreatedForYouScreenMockData.playlistFailureState
    )
}
