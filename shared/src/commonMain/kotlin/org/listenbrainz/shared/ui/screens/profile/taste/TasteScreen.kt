package org.listenbrainz.shared.ui.screens.profile.taste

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import org.jetbrains.compose.resources.painterResource
import org.listenbrainz.shared.model.PinnedRecording
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.TrackMetadata
import org.listenbrainz.shared.model.user.AllPinnedRecordings
import org.listenbrainz.shared.model.user.UserFeedback
import org.listenbrainz.shared.model.user.UserFeedbackEntry
import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.heart
import org.listenbrainz.shared.ui.components.ChipItem
import org.listenbrainz.shared.ui.components.ListenCardSmallDefault
import org.listenbrainz.shared.ui.components.SelectionChipBar
import org.listenbrainz.shared.ui.components.EmptyState
import org.listenbrainz.shared.ui.components.ErrorState
import org.listenbrainz.shared.ui.screens.profile.TasteTabUIState
import org.listenbrainz.shared.ui.screens.profile.listens.LoadMoreButton
import org.listenbrainz.shared.ui.screens.profile.listens.headerTextVerticalPadding
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.util.PreviewSurface
import org.listenbrainz.shared.util.Utils.getCoverArtUrl
import org.listenbrainz.shared.viewmodel.PlaybackViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel
import androidx.compose.foundation.lazy.rememberLazyListState
import org.listenbrainz.shared.ui.navigation.ScrollToTopHandler

private const val COLLAPSED_ITEM_COUNT = 5

@Composable
fun TasteScreen(
    viewModel: UserViewModel,
    playbackViewModel: PlaybackViewModel,
    goToArtistPage: (String) -> Unit,
) {
    val uiState by viewModel.tasteTabUiState.collectAsState()

    TasteScreen(
        uiState = uiState,
        onRefresh = viewModel::refreshTasteTab,
        playListen = {
            playbackViewModel.playListen(it)
        },
        goToArtistPage = goToArtistPage,
    )
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun TasteScreen(
    uiState: TasteTabUIState,
    onRefresh: () -> Unit,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    var lovedHated by rememberSaveable { mutableStateOf(LovedHated.Loved) }
    var isFeedbackCollapsed by rememberSaveable { mutableStateOf(true) }
    var arePinsCollapsed by rememberSaveable { mutableStateOf(true) }

    val hasData = uiState.hasContent
    val isInitialLoading = uiState.isLoading && !hasData
    val isRefreshing = uiState.isLoading && hasData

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
                enabled = !isInitialLoading
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            when {
                isInitialLoading -> {
                    item(contentType = "chips") {
                        LovedHatedChipBar(
                            selected = lovedHated,
                            onSelect = { lovedHated = it }
                        )
                    }
                    items(COLLAPSED_ITEM_COUNT, contentType = { "shimmer" }) {
                        ShimmerTasteItem(
                            shimmer = shimmerInstance,
                            modifier = Modifier.tasteItemPadding()
                        )
                    }
                    item(contentType = "header") {
                        PinsHeader()
                    }
                    items(COLLAPSED_ITEM_COUNT, contentType = { "shimmer" }) {
                        ShimmerTasteItem(
                            shimmer = shimmerInstance,
                            modifier = Modifier.tasteItemPadding()
                        )
                    }
                }

                uiState.error != null && !hasData -> {
                    item(contentType = "error") {
                        ErrorState(
                            modifier = Modifier.fillParentMaxSize(),
                            error = uiState.error,
                            onRetry = onRefresh,
                            title = "Couldn't load taste"
                        )
                    }
                }

                else -> {
                    item(contentType = "chips") {
                        LovedHatedChipBar(
                            selected = lovedHated,
                            onSelect = { lovedHated = it }
                        )
                    }
                    feedbackSection(
                        lovedHated = lovedHated,
                        feedback = when (lovedHated) {
                            LovedHated.Loved -> uiState.lovedSongs
                            LovedHated.Hated -> uiState.hatedSongs
                        },
                        error = uiState.error,
                        isCollapsed = isFeedbackCollapsed,
                        onToggleCollapsed = { isFeedbackCollapsed = !isFeedbackCollapsed },
                        onRetry = onRefresh,
                        playListen = playListen,
                        goToArtistPage = goToArtistPage
                    )
                    item(contentType = "header") {
                        PinsHeader()
                    }
                    pinsSection(
                        pins = uiState.pins,
                        error = uiState.error,
                        isCollapsed = arePinsCollapsed,
                        onToggleCollapsed = { arePinsCollapsed = !arePinsCollapsed },
                        onRetry = onRefresh,
                        playListen = playListen,
                        goToArtistPage = goToArtistPage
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
    }
}

@Composable
private fun Modifier.tasteItemPadding() =
    padding(
        horizontal = ListenBrainzTheme.paddings.horizontal,
        vertical = ListenBrainzTheme.paddings.lazyListAdjacent
    )

private fun LazyListScope.feedbackSection(
    lovedHated: LovedHated,
    feedback: UserFeedback?,
    error: ResponseError?,
    isCollapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onRetry: () -> Unit,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val entries = feedback?.feedback.orEmpty()

    when {
        feedback == null && error != null -> item(contentType = "error") {
            ErrorState(
                error = error,
                onRetry = onRetry,
                title = when (lovedHated) {
                    LovedHated.Loved -> "Couldn't load loved tracks"
                    LovedHated.Hated -> "Couldn't load hated tracks"
                }
            )
        }

        entries.isEmpty() -> item(contentType = "empty") {
            when (lovedHated) {
                LovedHated.Loved -> EmptyState(
                    title = "No loved tracks yet",
                    message = "Tracks marked as loved will show up here."
                )

                LovedHated.Hated -> EmptyState(
                    title = "No hated tracks yet",
                    message = "Tracks marked as hated will show up here."
                )
            }
        }

        else -> {
            val visibleEntries = when (isCollapsed) {
                true -> entries.take(COLLAPSED_ITEM_COUNT)
                false -> entries
            }
            items(visibleEntries, contentType = { "feedback" }) { entry ->
                FeedbackItem(
                    entry = entry,
                    playListen = playListen,
                    goToArtistPage = goToArtistPage
                )
            }
            if (entries.size > COLLAPSED_ITEM_COUNT) {
                item(contentType = "loadMore") {
                    LoadMoreRow(
                        isCollapsed = isCollapsed,
                        onClick = onToggleCollapsed
                    )
                }
            }
        }
    }
}

private fun LazyListScope.pinsSection(
    pins: AllPinnedRecordings?,
    error: ResponseError?,
    isCollapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onRetry: () -> Unit,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val recordings = pins?.pinnedRecordings.orEmpty()

    when {
        pins == null && error != null -> item(contentType = "error") {
            ErrorState(
                error = error,
                onRetry = onRetry,
                title = "Couldn't load pins"
            )
        }

        recordings.isEmpty() -> item(contentType = "empty") {
            EmptyState(
                title = "No pinned tracks yet",
                message = "Pinned tracks will show up here."
            )
        }

        else -> {
            val visibleRecordings = when (isCollapsed) {
                true -> recordings.take(COLLAPSED_ITEM_COUNT)
                false -> recordings
            }
            items(visibleRecordings, contentType = { "pin" }) { recording ->
                PinItem(
                    recording = recording,
                    playListen = playListen,
                    goToArtistPage = goToArtistPage
                )
            }
            if (recordings.size > COLLAPSED_ITEM_COUNT) {
                item(contentType = "loadMore") {
                    LoadMoreRow(
                        isCollapsed = isCollapsed,
                        onClick = onToggleCollapsed
                    )
                }
            }
        }
    }
}

@Composable
private fun LovedHatedChipBar(
    selected: LovedHated,
    onSelect: (LovedHated) -> Unit,
) {
    val lovedHatedChips = listOf(
        ChipItem(
            id = LovedHated.Loved,
            label = LovedHated.Loved.name,
            icon = painterResource(Res.drawable.heart)
        ),
        ChipItem(
            id = LovedHated.Hated,
            label = LovedHated.Hated.name,
            icon = rememberVectorPainter(Icons.Default.HeartBroken)
        )
    )

    SelectionChipBar(
        items = lovedHatedChips,
        selectedItemId = selected,
        onItemSelected = { onSelect(it.id) }
    )
}

@Composable
private fun PinsHeader() {
    Text(
        modifier = Modifier
            .headerTextVerticalPadding()
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        text = "Pins",
        color = ListenBrainzTheme.colorScheme.text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp),
    )
}

@Composable
private fun FeedbackItem(
    entry: UserFeedbackEntry,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    ListenCardSmallDefault(
        modifier = Modifier.tasteItemPadding(),
        metadata = entry.toMetadata(),
        coverArtUrl = getCoverArtUrl(
            caaReleaseMbid = entry.trackMetadata?.mbidMapping?.caaReleaseMbid,
            caaId = entry.trackMetadata?.mbidMapping?.caaId
        ),
        goToArtistPage = goToArtistPage,
    ) {
        entry.trackMetadata?.let {
            playListen(it)
        }
    }
}

@Composable
private fun PinItem(
    recording: PinnedRecording,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val blurb = recording.blurbContent

    ListenCardSmallDefault(
        modifier = Modifier.tasteItemPadding(),
        metadata = recording.toMetadata(),
        coverArtUrl = getCoverArtUrl(
            caaReleaseMbid = recording.trackMetadata?.mbidMapping?.caaReleaseMbid,
            caaId = recording.trackMetadata?.mbidMapping?.caaId
        ),
        blurbContent = if (blurb.isNullOrBlank()) {
            null
        } else {
            { modifier ->
                Text(
                    modifier = modifier,
                    text = blurb,
                    style = ListenBrainzTheme.textStyles.feedBlurbContent,
                    color = ListenBrainzTheme.colorScheme.text
                )
            }
        },
        goToArtistPage = goToArtistPage,
    ) {
        recording.trackMetadata?.let {
            playListen(it)
        }
    }
}

@Composable
private fun LoadMoreRow(
    isCollapsed: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        LoadMoreButton(
            modifier = Modifier.padding(16.dp),
            state = isCollapsed,
            onClick = onClick
        )
    }
}

@Composable
private fun ShimmerTasteItem(
    shimmer: Shimmer,
    modifier: Modifier = Modifier,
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
                    RoundedCornerShape(
                        topStart = 8.dp,
                        bottomStart = 8.dp
                    )
                )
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
                .padding(end = 26.dp)
                .width(80.dp)
                .height(10.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(2.dp)
                )
        )
    }
}

@PreviewLightDark
@Composable
private fun TasteScreenLoadingPreview() {
    PreviewSurface {
        TasteScreen(
            uiState = TasteScreenMockData.loadingState,
            onRefresh = {},
            playListen = {},
            goToArtistPage = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun TasteScreenEmptyPreview() {
    PreviewSurface {
        TasteScreen(
            uiState = TasteScreenMockData.emptyState,
            onRefresh = {},
            playListen = {},
            goToArtistPage = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun TasteScreenSuccessPreview() {
    PreviewSurface {
        TasteScreen(
            uiState = TasteScreenMockData.successState,
            onRefresh = {},
            playListen = {},
            goToArtistPage = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun TasteScreenFailurePreview() {
    PreviewSurface {
        TasteScreen(
            uiState = TasteScreenMockData.failureState,
            onRefresh = {},
            playListen = {},
            goToArtistPage = {}
        )
    }
}
