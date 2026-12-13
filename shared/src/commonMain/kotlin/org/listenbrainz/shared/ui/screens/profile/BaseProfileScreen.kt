package org.listenbrainz.shared.ui.screens.profile

import org.listenbrainz.shared.viewmodel.PlaybackViewModel
import org.listenbrainz.shared.ui.components.snackbar.RegisterSnackbars
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.ElevatedSuggestionChip
import androidx.compose.material3.Icon
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import org.koin.compose.viewmodel.koinViewModel
import kotlinx.coroutines.launch
import org.listenbrainz.shared.ui.components.EmptyState
import org.listenbrainz.shared.ui.navigation.LocalScrollToTopRequest
import org.listenbrainz.shared.ui.navigation.ScrollToTopHandler
import org.listenbrainz.shared.ui.navigation.ScrollToTopRequest
import org.listenbrainz.shared.ui.screens.profile.createdforyou.CreatedForYouScreen
import org.listenbrainz.shared.ui.screens.profile.listens.ListensScreen
import org.listenbrainz.shared.ui.screens.profile.playlists.UserPlaylistScreen
import org.listenbrainz.shared.ui.screens.profile.stats.StatsScreen
import org.listenbrainz.shared.ui.screens.profile.taste.TasteScreen
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.ui.theme.lb_orange
import org.listenbrainz.shared.ui.theme.lb_purple
import org.listenbrainz.shared.ui.theme.new_app_bg_light
import org.listenbrainz.shared.viewmodel.SocialViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel

@Composable
fun BaseProfileScreen(
    viewModel: UserViewModel,
    goToUserProfile: (String) -> Unit,
    goToOwnProfile: () -> Unit,
    socialViewModel: SocialViewModel = koinViewModel(),
    playbackViewModel: PlaybackViewModel = koinViewModel(),
    goToPlaylist: (String) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    viewModel.RegisterSnackbars()
    socialViewModel.RegisterSnackbars()
    playbackViewModel.RegisterSnackbars()

    val uiState by viewModel.uiState.collectAsState()

    if (uiState.userNotFound) {
        EmptyState(
            title = "User not found",
            message = "There's no ListenBrainz user called \"${uiState.username.orEmpty()}\".",
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val pagerState = rememberPagerState { ProfileScreenTab.entries.size }

    val scope = rememberCoroutineScope()
    val shimmer = rememberShimmer(shimmerBounds = ShimmerBounds.View)

    // One request per tab: the pager also composes the tabs next to the current one.
    val tabScrollToTopRequests = remember { ProfileScreenTab.entries.map { ScrollToTopRequest() } }
    ScrollToTopHandler {
        tabScrollToTopRequests[pagerState.currentPage].request()
    }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ListenBrainzTheme.colorScheme.background,
                            Color.Transparent
                        )
                    )
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(ListenBrainzTheme.paddings.chipsHorizontal / 2))

            val nameChipBringIntoViewRequester = remember { BringIntoViewRequester() }

            val nameChipModifier = Modifier
                .bringIntoViewRequester(nameChipBringIntoViewRequester)
                .padding(ListenBrainzTheme.paddings.chipsHorizontal)
                .clip(shape = RoundedCornerShape(4.dp))

            val username = uiState.username
            if (username == null) {
                Box(
                    modifier = nameChipModifier
                        .size(
                            width = 88.dp,
                            height = 32.dp
                        )
                        .shimmer(shimmer)
                        .background(Color.Gray.copy(alpha = 0.8f))
                )
            } else {
                Box(
                    modifier = nameChipModifier
                        .background(
                            when (uiState.isSelf) {
                                true -> lb_purple
                                false -> lb_orange
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(
                            end = 8.dp,
                            top = when (uiState.isSelf) {
                                true -> 4.dp
                                false -> 0.dp
                            },
                            bottom = when (uiState.isSelf) {
                                true -> 4.dp
                                false -> 0.dp
                            }
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!uiState.isSelf) {
                            Box(
                                modifier = Modifier
                                    .background(lb_purple)
                                    .padding(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Home,
                                    contentDescription = "",
                                    tint = new_app_bg_light,
                                    modifier = Modifier.clickable(onClick = goToOwnProfile)
                                )
                            }
                        }
                        Text(
                            text = username,
                            color = when (uiState.isSelf) {
                                true -> Color.White
                                false -> Color.Black
                            },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            repeat(ProfileScreenTab.entries.size) { position ->
                val bringIntoViewRequester = remember { BringIntoViewRequester() }

                LaunchedEffect(pagerState.currentPage) {
                    if (position == pagerState.currentPage) {
                        if (position == 0) {
                            nameChipBringIntoViewRequester.bringIntoView()
                        } else {
                            bringIntoViewRequester.bringIntoView()
                        }
                    }
                }

                ElevatedSuggestionChip(
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .padding(ListenBrainzTheme.paddings.chipsHorizontal),
                    colors = SuggestionChipDefaults.elevatedSuggestionChipColors(
                        if (position == pagerState.currentPage) {
                            ListenBrainzTheme.colorScheme.chipSelected
                        } else {
                            ListenBrainzTheme.colorScheme.chipUnselected
                        }
                    ),
                    shape = ListenBrainzTheme.shapes.chips,
                    elevation = SuggestionChipDefaults.elevatedSuggestionChipElevation(
                        elevation = 4.dp
                    ),
                    label = {
                        Text(
                            text = ProfileScreenTab.entries.firstOrNull { it.index == position }?.value
                                ?: "",
                            style = ListenBrainzTheme.textStyles.chips,
                            color = ListenBrainzTheme.colorScheme.text
                        )
                    },
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(position)
                        }
                    }
                )
            }
        }

        HorizontalPager(
            modifier = Modifier.fillMaxSize(),
            state = pagerState,
            verticalAlignment = Alignment.Top,
            key = { ProfileScreenTab.entries[it] }
        ) { index ->
            CompositionLocalProvider(LocalScrollToTopRequest provides tabScrollToTopRequests[index]) {
                when (index) {
                    ProfileScreenTab.LISTENS.index ->
                        ListensScreen(
                            userViewModel = viewModel,
                            socialViewModel = socialViewModel,
                            playbackViewModel = playbackViewModel,
                            goToArtistPage = goToArtistPage,
                            goToUserProfile = goToUserProfile,
                        )

                    ProfileScreenTab.STATS.index ->
                        StatsScreen(
                            playbackViewModel = playbackViewModel,
                            viewModel = viewModel,
                            goToArtistPage = goToArtistPage
                        )

                    ProfileScreenTab.TASTE.index ->
                        TasteScreen(
                            playbackViewModel = playbackViewModel,
                            viewModel = viewModel,
                            goToArtistPage = goToArtistPage
                        )

                    ProfileScreenTab.PLAYLISTS.index ->
                        UserPlaylistScreen(
                            userViewModel = viewModel,
                            goToPlaylist = goToPlaylist
                        )

                    ProfileScreenTab.CREATED_FOR_YOU.index ->
                        CreatedForYouScreen(
                            userViewModel = viewModel,
                            goToArtistPage = goToArtistPage,
                            playbackViewModel = playbackViewModel
                        )
                }
            }
        }
    }
}
