package org.listenbrainz.shared.ui.screens.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import org.koin.compose.viewmodel.koinViewModel
import org.listenbrainz.shared.model.AppNavigationItem
import org.listenbrainz.shared.ui.navigation.TopBar
import org.listenbrainz.shared.ui.navigation.TopBarActions
import org.listenbrainz.shared.viewmodel.SocialViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel

@Composable
fun ProfileScreen(
    viewModel: UserViewModel,
    scrollRequestState: Boolean,
    onScrollToTop: (suspend () -> Unit) -> Unit,
    topBarActions: TopBarActions,
    goToUserProfile: (String) -> Unit,
    goToOwnProfile: () -> Unit,
    goToArtistPage: (String) -> Unit,
    goToPlaylist: (String) -> Unit,
    socialViewModel: SocialViewModel = koinViewModel(),
) {
    val scrollState = rememberScrollState()
    // Scroll to the top when shouldScrollToTop becomes true
    LaunchedEffect(scrollRequestState) {
        onScrollToTop {
            scrollState.animateScrollTo(0)
        }
    }

    Column {
        TopBar(
            modifier = Modifier.statusBarsPadding(),
            topBarActions = topBarActions,
            title = AppNavigationItem.Profile.title
        )

        BaseProfileScreen(
            viewModel = viewModel,
            onScrollToTop = onScrollToTop,
            scrollRequestState = scrollRequestState,
            goToUserProfile = goToUserProfile,
            goToOwnProfile = goToOwnProfile,
            goToArtistPage = goToArtistPage,
            goToPlaylist = goToPlaylist,
            socialViewModel = socialViewModel,
        )
    }
}
