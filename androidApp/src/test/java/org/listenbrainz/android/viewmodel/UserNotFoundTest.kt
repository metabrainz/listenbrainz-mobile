package org.listenbrainz.android.viewmodel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.listenbrainz.android.BaseUnitTest
import org.listenbrainz.shared.model.Listens
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.preferences.DataStorePreference
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.repository.playlists.PlaylistDataRepository
import org.listenbrainz.shared.repository.social.SocialRepository
import org.listenbrainz.shared.repository.user.UserRepository
import org.listenbrainz.shared.util.LowMemorySignal
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.viewmodel.UserViewModel
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.stubbing.Answer

@OptIn(ExperimentalCoroutinesApi::class)
class UserNotFoundTest : BaseUnitTest() {

    private fun viewModelFor(listenCount: Resource<Listens?>, vararg laterListenCounts: Resource<Listens?>): UserViewModel {
        val usernamePref = mock<DataStorePreference<String>> {
            on { getFlow() } doReturn flowOf("me")
        }
        val appPreferences = mock<AppPreferences> { on { username } doReturn usernamePref }
        // Every other repository call fails without data, which the success path tolerates.
        val failingCalls = Answer<Any> { Resource.failure<Any>() }
        val userRepository = mock<UserRepository>(defaultAnswer = failingCalls) {
            onBlocking { fetchUserListenCount(anyOrNull()) }.doReturn(listenCount, *laterListenCounts)
        }
        val lowMemorySignal = mock<LowMemorySignal> { on { releaseRequests } doReturn emptyFlow() }
        return UserViewModel(
            profileUsername = "ghost",
            appPreferences = appPreferences,
            userRepository = userRepository,
            listensRepository = mock<ListensRepository>(),
            socialRepository = mock<SocialRepository>(defaultAnswer = failingCalls),
            playlistDataRepository = mock<PlaylistDataRepository>(),
            lowMemorySignal = lowMemorySignal,
            ioDispatcher = testDispatcher(),
        )
    }

    @Test
    fun `404 for the profile user marks the profile as not found`() = test {
        val viewModel = viewModelFor(Resource.failure(ResponseError.DoesNotExist("Cannot find user: ghost")))

        backgroundScope.launch { viewModel.listensTabUiState.collect {} }

        assertTrue(viewModel.uiState.value.userNotFound)
        assertEquals("ghost", viewModel.uiState.value.username)
    }

    @Test
    fun `other load failures are not treated as a missing user`() = test {
        val viewModel = viewModelFor(Resource.failure(ResponseError.NetworkError()))

        backgroundScope.launch { viewModel.listensTabUiState.collect {} }

        assertFalse(viewModel.uiState.value.userNotFound)
        assertTrue(viewModel.listensTabUiState.value.error is ResponseError.NetworkError)
    }

    @Test
    fun `a successful refresh after a 404 clears not found`() = test {
        val viewModel = viewModelFor(
            Resource.failure(ResponseError.DoesNotExist("Cannot find user: ghost")),
            Resource.success(Listens()),
        )
        backgroundScope.launch { viewModel.listensTabUiState.collect {} }
        assertTrue(viewModel.uiState.value.userNotFound)

        viewModel.refreshListensTab()

        assertFalse(viewModel.uiState.value.userNotFound)
    }
}
