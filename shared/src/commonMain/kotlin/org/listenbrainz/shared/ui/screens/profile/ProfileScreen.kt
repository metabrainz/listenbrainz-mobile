package org.listenbrainz.shared.ui.screens.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.listenbrainz.shared.model.AppNavigationItem
import org.listenbrainz.shared.ui.components.LoadingAnimation
import org.listenbrainz.shared.ui.navigation.TopBar
import org.listenbrainz.shared.ui.navigation.TopBarActions
import org.listenbrainz.shared.ui.screens.onboarding.auth.login.LoginCard
import org.listenbrainz.shared.util.Constants.Strings.STATUS_LOGGED_IN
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

    val uiState by viewModel.uiState.collectAsState()
    val loginStatus by viewModel.loginStatusFlow.collectAsState()

    Column {
        TopBar(
            modifier = Modifier.statusBarsPadding(),
            topBarActions = topBarActions,
            title = AppNavigationItem.Profile.title
        )

        AnimatedContent(
            targetState = loginStatus,
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                fadeIn() togetherWith fadeOut()
            }
        ) { status ->
            when (status) {
                null -> {
                    LoadingAnimation()
                }
                STATUS_LOGGED_IN if uiState.username == null -> {
                    LoadingAnimation()
                }
                STATUS_LOGGED_IN -> {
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
                else -> {
                    LoginCard(
                        modifier = Modifier
                            .fillMaxHeight()
                            .wrapContentHeight(),
                        onLoginFinished = goToOwnProfile
                    )
                }
            }
        }
    }
}