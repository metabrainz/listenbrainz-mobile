package org.listenbrainz.shared.ui.screens.profile.listens

import org.listenbrainz.shared.viewmodel.PlaybackViewModel
import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.ui.components.snackbar.LocalSnackbarController
import org.listenbrainz.shared.resources.load_more
import org.listenbrainz.shared.resources.load_less
import org.listenbrainz.shared.resources.cannot_delete
import org.listenbrainz.shared.resources.Res
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import org.listenbrainz.shared.model.Listen
import org.listenbrainz.shared.model.Metadata
import org.listenbrainz.shared.model.TrackMetadata
import org.listenbrainz.shared.model.user.Artist
import org.listenbrainz.shared.ui.components.ButtonLB
import org.listenbrainz.shared.ui.components.FollowButton
import org.listenbrainz.shared.ui.components.ListenCardSmallDefault
import org.listenbrainz.shared.ui.components.MusicBrainzButton
import org.listenbrainz.shared.ui.components.SimilarUserCard
import org.listenbrainz.shared.ui.screens.profile.ListensTabUiState
import org.listenbrainz.shared.ui.components.EmptyState
import org.listenbrainz.shared.ui.components.ErrorState
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.ui.theme.app_bg_mid
import org.listenbrainz.shared.ui.theme.compatibilityMeterColor
import org.listenbrainz.shared.util.Constants
import org.listenbrainz.shared.util.PreviewSurface
import org.listenbrainz.shared.util.SHIMMER_ITEM_COUNT
import org.listenbrainz.shared.util.RefreshFailureSnackbar
import org.listenbrainz.shared.util.toResponseError
import org.listenbrainz.shared.util.Spacer
import org.listenbrainz.shared.util.Utils.getCoverArtUrl
import org.listenbrainz.shared.util.consumeHorizontalDrag
import org.listenbrainz.shared.util.isLoadingFirstPage
import org.listenbrainz.shared.util.optionalSharedElement
import org.listenbrainz.shared.viewmodel.SocialViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel

private const val COLLAPSED_ITEM_COUNT = 5

@Composable
fun ListensScreen(
    userViewModel: UserViewModel,
    socialViewModel: SocialViewModel,
    playbackViewModel: PlaybackViewModel,
    scrollRequestState: Boolean,
    onScrollToTop: (suspend () -> Unit) -> Unit,
    goToArtistPage: (String) -> Unit,
    goToUserProfile: (String) -> Unit,
) {
    val profileUiState by userViewModel.uiState.collectAsState()
    val uiState by userViewModel.listensTabUiState.collectAsState()

    ListensScreen(
        uiState = uiState,
        isSelf = profileUiState.isSelf,
        loggedInUser = profileUiState.loggedInUser,
        username = profileUiState.username,
        scrollRequestState = scrollRequestState,
        onScrollToTop = onScrollToTop,
        onRefresh = userViewModel::refreshListensTab,
        playListen = playbackViewModel::playListen,
        onDeleteListen = socialViewModel::deleteListen,
        onProfileFollowChange = userViewModel::setProfileFollowed,
        onFollowButtonClick = { targetUsername, isFollowing ->
            if (isFollowing) {
                userViewModel.unfollowUser(targetUsername)
            } else {
                userViewModel.followUser(targetUsername)
            }
        },
        goToArtistPage = goToArtistPage,
        goToUserProfile = goToUserProfile,
    )
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun ListensScreen(
    uiState: ListensTabUiState,
    isSelf: Boolean,
    loggedInUser: String?,
    username: String?,
    scrollRequestState: Boolean,
    onScrollToTop: (suspend () -> Unit) -> Unit,
    onRefresh: () -> Unit,
    playListen: (TrackMetadata) -> Unit,
    onDeleteListen: (Metadata) -> Unit,
    onProfileFollowChange: (followed: Boolean) -> Unit,
    onFollowButtonClick: (username: String?, isFollowing: Boolean) -> Unit,
    goToArtistPage: (String) -> Unit,
    goToUserProfile: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val listensPagingItems = uiState.recentListens.collectAsLazyPagingItems()
    RefreshFailureSnackbar(listensPagingItems)

    val isRefreshingListens = listensPagingItems.loadState.refresh is LoadState.Loading &&
        listensPagingItems.itemCount > 0
    val isRefreshing = uiState.hasContent &&
        (uiState.isLoading || isRefreshingListens)

    val pullRefreshState = rememberPullRefreshState(
        refreshing = isRefreshing,
        onRefresh = {
            listensPagingItems.refresh()
            onRefresh()
        }
    )

    val shimmerInstance = rememberShimmer(
        shimmerBounds = ShimmerBounds.View
    )

    LaunchedEffect(scrollRequestState) {
        onScrollToTop {
            listState.scrollToItem(0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullRefresh(
                state = pullRefreshState,
                enabled = uiState.hasContent || uiState.error != null
            )
    ) {
        when {
            uiState.hasContent -> ListensTabContent(
                uiState = uiState,
                isSelf = isSelf,
                loggedInUser = loggedInUser,
                username = username,
                listState = listState,
                listensPagingItems = listensPagingItems,
                shimmer = shimmerInstance,
                playListen = playListen,
                onDeleteListen = onDeleteListen,
                onProfileFollowChange = onProfileFollowChange,
                onFollowButtonClick = onFollowButtonClick,
                goToArtistPage = goToArtistPage,
                goToUserProfile = goToUserProfile,
            )

            uiState.error != null -> LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    ErrorState(
                        modifier = Modifier.fillParentMaxSize(),
                        error = uiState.error,
                        onRetry = onRefresh
                    )
                }
            }

            else -> ListensTabShimmer(
                isSelf = isSelf,
                shimmer = shimmerInstance
            )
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

// A failed refresh keeps the previous data, so the tab stays on content rather than the error state.
@Composable
private fun ListensTabContent(
    uiState: ListensTabUiState,
    isSelf: Boolean,
    loggedInUser: String?,
    username: String?,
    listState: LazyListState,
    listensPagingItems: LazyPagingItems<Listen>,
    shimmer: Shimmer,
    playListen: (TrackMetadata) -> Unit,
    onDeleteListen: (Metadata) -> Unit,
    onProfileFollowChange: (followed: Boolean) -> Unit,
    onFollowButtonClick: (username: String?, isFollowing: Boolean) -> Unit,
    goToArtistPage: (String) -> Unit,
    goToUserProfile: (String) -> Unit,
) {
    var isSimilarUsersCollapsed by rememberSaveable {
        mutableStateOf(true)
    }

    var showFollowers by rememberSaveable {
        mutableStateOf(true)
    }

    var isFollowListCollapsed by rememberSaveable {
        mutableStateOf(true)
    }

    var showAllListens by rememberSaveable {
        mutableStateOf(false)
    }

    val snackbarController = LocalSnackbarController.current

    SharedTransitionScope { sharedTransitionModifier ->
        AnimatedContent(
            modifier = Modifier
                .then(sharedTransitionModifier),
            targetState = showAllListens
        ) { allListensVisible ->

            @Composable
            fun AnimatedVisibilityScope.ListenCardItem(
                listen: Listen,
                modifier: Modifier = Modifier
            ) {
                val metadata = remember(listen) {
                    listen.toMetadata()
                }
                val listenedAt = metadata.listenedAt
                val msid = metadata.trackMetadata?.additionalInfo?.recordingMsid

                ListenCardSmallDefault(
                    modifier = modifier
                        .zIndex(0f)
                        .padding(
                            horizontal = ListenBrainzTheme.paddings.horizontal,
                            vertical = ListenBrainzTheme.paddings.lazyListAdjacent
                        )
                        .optionalSharedElement(
                            sharedTransitionScope = this@SharedTransitionScope,
                            animatedVisibilityScope = this,
                            key = listen.sharedTransitionId
                        ),
                    metadata = metadata,
                    coverArtUrl = getCoverArtUrl(
                        caaReleaseMbid = listen.trackMetadata?.mbidMapping?.caaReleaseMbid,
                        caaId = listen.trackMetadata?.mbidMapping?.caaId
                    ),
                    onDelete = {
                        if (listenedAt != null && msid != null) {
                            onDeleteListen(metadata)
                        } else {
                            snackbarController.show(SnackbarMessage.error(Res.string.cannot_delete))
                        }
                    },
                    goToArtistPage = goToArtistPage,
                    onClick = {
                        listen.trackMetadata?.let(playListen)
                    },
                )
            }

            @Composable
            fun RecentListensText(modifier: Modifier = Modifier) {
                SectionHeaderText(
                    text = "Recent Listens",
                    modifier = modifier
                        .sharedElement(
                            sharedContentState = this@SharedTransitionScope
                                .rememberSharedContentState("recent listens"),
                            animatedVisibilityScope = this,
                        )
                )
            }

            if (allListensVisible) {
                NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None)) {
                    showAllListens = false
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .consumeHorizontalDrag()
                ) {
                    Row(
                        modifier = Modifier.padding(
                            top = 16.dp,
                            bottom = 10.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecentListensText(modifier = Modifier.weight(1f))

                        ButtonLB(
                            modifier = Modifier
                                .padding(end = ListenBrainzTheme.paddings.horizontal)
                                .sharedBounds(
                                    sharedContentState = rememberSharedContentState("listens back"),
                                    animatedVisibilityScope = this@AnimatedContent,
                                ),
                            onClick = {
                                showAllListens = false
                            }
                        ) {
                            Text(
                                modifier = Modifier.zIndex(1f),
                                text = "Back",
                                fontSize = 14.sp,
                            )
                        }
                    }

                    val allListensState = rememberLazyListState()
                    LazyColumn(
                        state = allListensState,
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        recentListens(
                            listens = listensPagingItems,
                            displayCount = listensPagingItems.itemCount,
                            shimmerCount = SHIMMER_ITEM_COUNT,
                            shimmer = shimmer,
                        ) { listen ->
                            ListenCardItem(listen = listen)
                        }

                        item(contentType = "loader") {
                            when (val append = listensPagingItems.loadState.append) {
                                is LoadState.Loading -> CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(top = 16.dp)
                                        .size(24.dp),
                                    color = ListenBrainzTheme.colorScheme.lbSignature
                                )

                                is LoadState.Error -> ErrorState(
                                    error = append.toResponseError(),
                                    onRetry = listensPagingItems::retry
                                )

                                is LoadState.NotLoading -> Unit
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .testTag("listensScreenScrollableContainer"),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                ) {
                    item {
                        ProfileActionsRow(
                            isSelf = isSelf,
                            isFollowing = uiState.isFollowing,
                            onFollowButtonClick = {
                                onProfileFollowChange(!uiState.isFollowing)
                            },
                            onMusicBrainzButtonClick = { openUri ->
                                try {
                                    openUri(Constants.MB_BASE_URL + "user/${username}")
                                } catch (e: Exception) {
                                    snackbarController.show(SnackbarMessage.error("Some Error Occurred"))
                                }
                            }
                        )
                    }

                    if (uiState.listenCount != null) {
                        item {
                            ListenCountCard {
                                SongsListened(
                                    username = username,
                                    listenCount = uiState.listenCount,
                                    isSelf = isSelf,
                                )
                            }
                        }
                    }

                    item {
                        RecentListensText(modifier = Modifier.headerTextVerticalPadding())
                    }

                    recentListens(
                        listens = listensPagingItems,
                        displayCount = listensPagingItems.itemCount.coerceAtMost(COLLAPSED_ITEM_COUNT),
                        shimmerCount = COLLAPSED_ITEM_COUNT,
                        shimmer = shimmer,
                    ) { listen ->
                        ListenCardItem(listen = listen)
                    }

                    if (listensPagingItems.itemCount > COLLAPSED_ITEM_COUNT) {
                        item(contentType = "LoadMoreButton") {
                            LoadMoreButton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .wrapContentSize()
                                    .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
                                    .padding(top = 16.dp)
                                    .zIndex(1f)
                                    .sharedBounds(
                                        sharedContentState = rememberSharedContentState("listens back"),
                                        animatedVisibilityScope = this@AnimatedContent,
                                    ),
                                state = true,
                                onClick = {
                                    showAllListens = true
                                }
                            )
                        }
                    }

                    if (!isSelf) {
                        item {
                            SectionBand {
                                SectionHeaderText(
                                    text = "Your Compatibility",
                                    modifier = Modifier.headerTextVerticalPadding()
                                )
                                CompatibilityCard(
                                    compatibility = uiState.compatibility ?: 0f,
                                    similarArtists = uiState.similarArtists,
                                    goToArtistPage = goToArtistPage,
                                )
                            }
                        }
                    }

                    item {
                        val followList = if (showFollowers) {
                            uiState.followers.orEmpty()
                        } else {
                            uiState.following.orEmpty()
                        }

                        SectionBand {
                            SectionHeaderText(
                                text = if (showFollowers) {
                                    "Followers"
                                } else {
                                    "Following"
                                },
                                modifier = Modifier.headerTextVerticalPadding()
                            )
                            FollowersCard(
                                loggedInUser = loggedInUser,
                                followersCount = uiState.followersCount ?: 0,
                                followingCount = uiState.followingCount ?: 0,
                                showFollowers = showFollowers,
                                users = if (isFollowListCollapsed) {
                                    followList.take(COLLAPSED_ITEM_COUNT)
                                } else {
                                    followList
                                },
                                onShowFollowersChange = { showFollowers = it },
                                onFollowButtonClick = onFollowButtonClick,
                                goToUserPage = { name ->
                                    if (name != null) {
                                        goToUserProfile(name)
                                    }
                                },
                            )
                            if (followList.size > COLLAPSED_ITEM_COUNT) {
                                CenteredLoadMoreButton(
                                    isCollapsed = isFollowListCollapsed,
                                    onClick = {
                                        isFollowListCollapsed = !isFollowListCollapsed
                                    }
                                )
                            }
                        }
                    }

                    item {
                        SectionHeaderText(
                            text = "Similar Users",
                            modifier = Modifier.headerTextVerticalPadding()
                        )
                    }

                    val similarUsers = uiState.similarUsers.orEmpty()
                    if (similarUsers.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No similar users yet",
                                message = "Users with a similar taste show up once there are enough listens to compare."
                            )
                        }
                    } else {
                        itemsIndexed(
                            if (isSimilarUsersCollapsed) {
                                similarUsers.take(COLLAPSED_ITEM_COUNT)
                            } else {
                                similarUsers
                            },
                            contentType = { _, _ -> "SimilarUserCard" }
                        ) { index, item ->
                            SimilarUserCard(
                                index = index,
                                userName = item.username,
                                similarity = item.similarity.toFloat(),
                                modifier = Modifier.padding(
                                    horizontal = ListenBrainzTheme.paddings.horizontal,
                                    vertical = ListenBrainzTheme.paddings.lazyListAdjacent
                                ),
                                goToUserPage = goToUserProfile
                            )
                        }

                        if (similarUsers.size > COLLAPSED_ITEM_COUNT) {
                            item {
                                CenteredLoadMoreButton(
                                    isCollapsed = isSimilarUsersCollapsed,
                                    onClick = {
                                        isSimilarUsersCollapsed = !isSimilarUsersCollapsed
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.recentListens(
    listens: LazyPagingItems<Listen>,
    displayCount: Int,
    shimmerCount: Int,
    shimmer: Shimmer,
    listenCard: @Composable LazyItemScope.(Listen) -> Unit,
) {
    val refreshState = listens.loadState.refresh
    when {
        listens.isLoadingFirstPage -> items(shimmerCount, contentType = { "shimmer" }) {
            ShimmerListensItem(
                shimmer = shimmer,
                modifier = Modifier.padding(vertical = ListenBrainzTheme.paddings.lazyListAdjacent)
            )
        }

        listens.itemCount == 0 && refreshState is LoadState.Error -> item {
            ErrorState(
                error = refreshState.toResponseError(),
                onRetry = listens::retry
            )
        }

        listens.itemCount == 0 -> item {
            EmptyState(
                title = "No listens yet",
                message = "Listens submitted to ListenBrainz will show up here."
            )
        }

        else -> items(
            count = displayCount,
            key = listens.itemKey { it.sharedTransitionId },
            contentType = { "listen" }
        ) { index ->
            listenCard(listens[index] ?: return@items)
        }
    }
}

@Composable
private fun ProfileActionsRow(
    isSelf: Boolean,
    isFollowing: Boolean,
    onFollowButtonClick: () -> Unit,
    onMusicBrainzButtonClick: (openUri: (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = ListenBrainzTheme.paddings.sectionSeparation)
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        horizontalArrangement = Arrangement.spacedBy(
            space = 8.dp,
            alignment = Alignment.End
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelf) {
            AddListensButton()
        } else {
            FollowButton(
                isFollowedState = isFollowing,
                onClick = onFollowButtonClick
            )
        }

        MusicBrainzButton {
            onMusicBrainzButtonClick(uriHandler::openUri)
        }
    }
}

@Composable
private fun ListenCountCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
            .shadow(
                elevation = 4.dp,
                shape = ListenBrainzTheme.shapes.listenCardSmall
            )
            .background(
                color = ListenBrainzTheme.colorScheme.level1,
                shape = ListenBrainzTheme.shapes.listenCardSmall
            )
            .padding(
                horizontal = ListenBrainzTheme.paddings.insideCard,
                vertical = ListenBrainzTheme.paddings.insideCard * 2
            ),
        content = content
    )
}

@Composable
private fun SectionBand(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = ListenBrainzTheme.paddings.sectionSeparation)
            .background(ListenBrainzTheme.colorScheme.songsListenedToBG)
            .padding(bottom = ListenBrainzTheme.paddings.sectionSeparation),
        content = content
    )
}

@Composable
private fun SectionHeaderText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        text = text,
        color = ListenBrainzTheme.colorScheme.text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp),
    )
}

@Composable
private fun CenteredLoadMoreButton(
    isCollapsed: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        LoadMoreButton(
            modifier = Modifier
                .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
                .padding(top = 16.dp),
            state = isCollapsed,
            onClick = onClick
        )
    }
}

@Composable
private fun CommonArtistsText(
    similarArtists: List<Artist>,
    onArtistClick: (String) -> Unit,
) {
    val textColor = ListenBrainzTheme.colorScheme.text
    val linkColor = ListenBrainzTheme.colorScheme.lbSignature
    val modifier = Modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal)

    if (similarArtists.isEmpty()) {
        Text(
            text = "You have no artists in common yet.",
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            modifier = modifier,
        )
        return
    }

    val shownArtists = similarArtists.take(COLLAPSED_ITEM_COUNT)
    val text = buildAnnotatedString {
        withStyle(style = SpanStyle(color = textColor)) {
            append("You both listen to ")
        }
        shownArtists.forEachIndexed { index, artist ->
            artist.artistMbid?.let {
                pushStringAnnotation(tag = "ARTIST", annotation = it)
            }
            withStyle(style = SpanStyle(color = linkColor)) {
                append(artist.artistName.orEmpty())
            }
            if (artist.artistMbid != null) {
                pop()
            }
            if (index < shownArtists.lastIndex) {
                withStyle(style = SpanStyle(color = textColor)) {
                    append(", ")
                }
            }
        }
        if (similarArtists.size > shownArtists.size) {
            withStyle(style = SpanStyle(color = textColor)) {
                append(" and more.")
            }
        }
    }
    ClickableText(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        onClick = { offset ->
            text.getStringAnnotations(tag = "ARTIST", start = offset, end = offset)
                .firstOrNull()?.let { annotation ->
                    onArtistClick(annotation.item)
                }
        }
    )
}

@Composable
fun LoadMoreButton(
    modifier: Modifier = Modifier,
    state: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick, modifier = modifier.border(
            border = BorderStroke(
                1.dp,
                app_bg_mid
            ), shape = RoundedCornerShape(7.dp)
        )
    ) {
        Text(
            when (state) {
                true -> stringResource(Res.string.load_more)
                false -> stringResource(Res.string.load_less)
            }, color = app_bg_mid, style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun SongsListened(
    username: String?,
    listenCount: Int,
    isSelf: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when (isSelf) {
                true -> "You have listened to"
                false -> "$username has listened to"
            },
            color = ListenBrainzTheme.colorScheme.text,
            fontSize = 18.sp
        )

        SongsListenedDivider()

        Text(
            listenCount.toString(),
            color = ListenBrainzTheme.colorScheme.text,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )

        Text(
            "songs so far",
            color = ListenBrainzTheme.colorScheme.hint,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SongsListenedDivider() {
    HorizontalDivider(
        modifier = Modifier
            .padding(vertical = 8.dp)
            .fillMaxWidth(0.8f),
        color = ListenBrainzTheme.colorScheme.hint.copy(0.4f)
    )
}

@Composable
private fun ColumnScope.CompatibilityCard(
    compatibility: Float,
    similarArtists: List<Artist>,
    goToArtistPage: (String) -> Unit,
) {
    Row(
        modifier = Modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LinearProgressIndicator(
            progress = { compatibility },
            color = compatibilityMeterColor,
            trackColor = ListenBrainzTheme.colorScheme.level2,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .height(17.dp)
                .fillMaxWidth(0.7f)
        )
        Spacer(modifier = Modifier.width(9.dp))
        Text(
            "${(compatibility * 100).toInt()} %",
            color = ListenBrainzTheme.colorScheme.hint,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp)
        )
    }
    Spacer(10.dp)
    CommonArtistsText(
        similarArtists = similarArtists,
        onArtistClick = goToArtistPage
    )
}

@Composable
private fun FollowersCard(
    loggedInUser: String?,
    followersCount: Int,
    followingCount: Int,
    showFollowers: Boolean,
    users: List<Pair<String, Boolean>>,
    onShowFollowersChange: (Boolean) -> Unit,
    onFollowButtonClick: (String?, Boolean) -> Unit,
    goToUserPage: (String?) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FollowListChip(
                text = "Followers ($followersCount)",
                isSelected = showFollowers,
                onClick = { onShowFollowersChange(true) }
            )
            FollowListChip(
                text = "Following ($followingCount)",
                isSelected = !showFollowers,
                onClick = { onShowFollowersChange(false) }
            )
        }
        Spacer(10.dp)

        if (users.isEmpty()) {
            EmptyState(
                title = if (showFollowers) {
                    "No followers yet"
                } else {
                    "Not following anyone yet"
                }
            )
        }

        users.forEach { (name, isFollowing) ->
            FollowCard(
                loggedInUser = loggedInUser,
                username = name,
                onFollowButtonClick = onFollowButtonClick,
                followStatus = isFollowing,
                goToUserPage = goToUserPage
            )
            Spacer(10.dp)
        }
    }
}

@Composable
private fun FollowListChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val selectedColor = ListenBrainzTheme.colorScheme.followerChipSelected
    val unselectedColor = ListenBrainzTheme.colorScheme.followerChipUnselected

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                selectedColor
            } else {
                unselectedColor
            },
        ),
        border = if (isSelected) {
            null
        } else {
            BorderStroke(
                width = 1.dp,
                color = selectedColor
            )
        },
        modifier = Modifier
            .width(120.dp)
            .height(30.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (isSelected) {
                    unselectedColor
                } else {
                    selectedColor
                },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FollowCard(
    loggedInUser: String?,
    username: String?,
    onFollowButtonClick: (String?, Boolean) -> Unit,
    followStatus: Boolean,
    goToUserPage: (String?) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = ListenBrainzTheme.colorScheme.followerCardColor)) {
        Row(
            modifier = Modifier
                .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
                .fillMaxWidth()
                .heightIn(min = 60.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        goToUserPage(username)
                    },
                text = username ?: "",
                color = ListenBrainzTheme.colorScheme.followerCardTextColor,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
            )
            if (loggedInUser != username) {
                FollowButton(
                    modifier = Modifier,
                    isFollowedState = followStatus,
                    onClick = {
                        onFollowButtonClick(username, followStatus)
                    }
                )
            }
        }
    }
}

@Composable
private fun AddListensButton(modifier: Modifier = Modifier) {
    ButtonLB(
        modifier = modifier,
        onClick = { /*TODO*/ }
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(5.dp)
        Text(text = "Add Listens")
    }
}

fun Modifier.headerTextVerticalPadding() =
    padding(top = 30.dp, bottom = 10.dp)

/** Mirrors [ListensTabContent]'s section order so the first load doesn't jump when data arrives. */
@Composable
private fun ListensTabShimmer(
    isSelf: Boolean,
    shimmer: Shimmer,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
        userScrollEnabled = false
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = ListenBrainzTheme.paddings.sectionSeparation)
                    .padding(horizontal = ListenBrainzTheme.paddings.horizontal),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.End
                )
            ) {
                ShimmerBlock(
                    shimmer = shimmer,
                    width = 100.dp,
                    height = 36.dp,
                    shape = ListenBrainzTheme.shapes.lbButton
                )
                ShimmerBlock(
                    shimmer = shimmer,
                    width = 150.dp,
                    height = 36.dp,
                    shape = ListenBrainzTheme.shapes.lbButton
                )
            }
        }

        item {
            ListenCountCard {
                ShimmerSongsListened(shimmer)
            }
        }

        item {
            ShimmerSectionHeader(shimmer)
        }

        items(COLLAPSED_ITEM_COUNT, contentType = { "shimmer" }) {
            ShimmerListensItem(
                shimmer = shimmer,
                modifier = Modifier.padding(vertical = ListenBrainzTheme.paddings.lazyListAdjacent)
            )
        }

        if (!isSelf) {
            item {
                SectionBand {
                    ShimmerSectionHeader(shimmer)
                    ShimmerCompatibilityCard(shimmer)
                }
            }
        }

        item {
            SectionBand {
                ShimmerSectionHeader(shimmer)
                ShimmerFollowersCard(shimmer)
            }
        }

        item {
            ShimmerSectionHeader(shimmer)
        }

        items(COLLAPSED_ITEM_COUNT, contentType = { "shimmer" }) {
            ShimmerSimilarUsersItem(
                shimmer = shimmer,
                modifier = Modifier.padding(vertical = ListenBrainzTheme.paddings.lazyListAdjacent)
            )
        }
    }
}

@Composable
private fun ShimmerBlock(
    shimmer: Shimmer,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(2.dp),
) {
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shimmer(shimmer)
            .background(
                color = Color.Gray.copy(alpha = 0.8f),
                shape = shape
            )
    )
}

@Composable
private fun ShimmerSectionHeader(shimmer: Shimmer) {
    ShimmerBlock(
        shimmer = shimmer,
        width = 140.dp,
        height = 22.dp,
        modifier = Modifier
            .headerTextVerticalPadding()
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        shape = RoundedCornerShape(4.dp)
    )
}

@Composable
private fun ShimmerSongsListened(shimmer: Shimmer) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShimmerBlock(
            shimmer = shimmer,
            width = 150.dp,
            height = 18.dp
        )
        SongsListenedDivider()
        ShimmerBlock(
            shimmer = shimmer,
            width = 100.dp,
            height = 35.dp,
            modifier = Modifier.padding(vertical = 2.dp),
            shape = RoundedCornerShape(6.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        ShimmerBlock(
            shimmer = shimmer,
            width = 100.dp,
            height = 14.dp
        )
    }
}

@Composable
private fun ColumnScope.ShimmerCompatibilityCard(shimmer: Shimmer) {
    Row(
        modifier = Modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(17.dp)
                .fillMaxWidth(0.7f)
                .shimmer(shimmer)
                .background(
                    color = Color.Gray.copy(alpha = 0.8f),
                    shape = CircleShape
                )
        )
        Spacer(modifier = Modifier.width(9.dp))
        ShimmerBlock(
            shimmer = shimmer,
            width = 40.dp,
            height = 20.dp,
            shape = RoundedCornerShape(6.dp)
        )
    }
    Spacer(10.dp)
    Box(
        modifier = Modifier
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
            .height(16.dp)
            .fillMaxWidth()
            .shimmer(shimmer)
            .background(
                color = Color.Gray.copy(alpha = 0.8f),
                shape = RoundedCornerShape(2.dp)
            )
    )
}

@Composable
private fun ShimmerFollowersCard(shimmer: Shimmer) {
    Column(modifier = Modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                ShimmerBlock(
                    shimmer = shimmer,
                    width = 120.dp,
                    height = 30.dp,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
        Spacer(10.dp)
        repeat(COLLAPSED_ITEM_COUNT) {
            ShimmerFollowingCard(shimmer)
            Spacer(10.dp)
        }
    }
}

@Composable
fun ShimmerListensItem(
    shimmer: Shimmer,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = ListenBrainzTheme.paddings.horizontal,
            )
            .height(ListenBrainzTheme.sizes.listenCardHeight)
            .background(
                Color.Gray.copy(alpha = 0.1f),
                RoundedCornerShape(6.dp)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(ListenBrainzTheme.sizes.listenCardHeight)
                .width(60.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(
                        topStart = 6.dp,
                        bottomStart = 6.dp
                    )
                )
        )
        Spacer(modifier = Modifier.padding(6.dp))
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

@Composable
private fun ShimmerFollowingCard(shimmer: Shimmer) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ListenBrainzTheme.sizes.listenCardHeight)
            .background(
                Color.Gray.copy(alpha = 0.1f),
                RoundedCornerShape(6.dp)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(start = 10.dp)
                .width(100.dp)
                .height(10.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(2.dp)
                )
        )
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .width(80.dp)
                .height(20.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(2.dp)
                )
        )
    }
}

@Composable
private fun ShimmerSimilarUsersItem(
    shimmer: Shimmer,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
            .height(50.dp)
            .background(
                Color.Gray.copy(alpha = 0.1f),
                RoundedCornerShape(6.dp)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(start = 10.dp)
                .height(10.dp)
                .width(20.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(4.dp)
                )
        )
        Spacer(modifier = Modifier.padding(6.dp))
        Box(
            modifier = Modifier
                .width(100.dp)
                .height(10.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(4.dp)
                )
        )
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .width(100.dp)
                .height(10.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(4.dp)
                )
        )
    }
}

@Composable
private fun ListensScreenPreview(uiState: ListensTabUiState) {
    PreviewSurface {
        ListensScreen(
            uiState = uiState,
            isSelf = false,
            loggedInUser = ListensScreenMockData.LOGGED_IN_USER,
            username = "musiclover123",
            scrollRequestState = false,
            onScrollToTop = {},
            onRefresh = {},
            playListen = {},
            onDeleteListen = {},
            onProfileFollowChange = {},
            onFollowButtonClick = { _, _ -> },
            goToArtistPage = {},
            goToUserProfile = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ListensScreenLoadingPreview() {
    ListensScreenPreview(uiState = ListensScreenMockData.loadingState)
}

@PreviewLightDark
@Composable
private fun ListensScreenEmptyPreview() {
    ListensScreenPreview(uiState = ListensScreenMockData.emptyState)
}

@PreviewLightDark
@Composable
private fun ListensScreenSuccessPreview() {
    ListensScreenPreview(uiState = ListensScreenMockData.successState)
}

@PreviewLightDark
@Composable
private fun ListensScreenFailurePreview() {
    ListensScreenPreview(uiState = ListensScreenMockData.failureState)
}
