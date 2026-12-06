package org.listenbrainz.shared.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import org.listenbrainz.shared.util.Constants
import kotlinx.coroutines.launch
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.repository.remoteplayer.RemotePlaybackHandler
import org.listenbrainz.shared.util.Log
import org.listenbrainz.shared.model.AppNavigationItem
import org.listenbrainz.shared.onboarding.OnboardingState
import org.listenbrainz.shared.permission.PermissionManager
import org.listenbrainz.shared.permission.PermissionScope
import org.listenbrainz.shared.permission.missing
import org.listenbrainz.shared.util.LogSubmitter

data class DashBoardUiState(
    val username: String? = null,
    val navBarOrder: List<AppNavigationItem>? = null,
    val onBoardingCompleted: Boolean = false,
    val isSubmittingLogs: Boolean = false
)

class DashBoardViewModel(
    val appPreferences: AppPreferences,
    private val remotePlaybackHandler: RemotePlaybackHandler,
    private val logSubmitter: LogSubmitter,
    private val permissionManager: PermissionManager,
    private val listensRepository: ListensRepository,
    private val logger: Log = Log
) : ViewModel() {

    /** Null until the stored values have loaded. */
    val onboardingState: StateFlow<OnboardingState?> = combine(
        appPreferences.onboardingCompleted.getFlow(),
        appPreferences.getLoginStatusFlow(),
        permissionManager.statuses
    ) { isOnboardingCompleted, loginStatus, statuses ->
        OnboardingState(
            isOnboardingCompleted = isOnboardingCompleted,
            isUserLoggedIn = loginStatus == Constants.Strings.STATUS_LOGGED_IN,
            isPermissionMissing = statuses
                .missing(permissionManager.permissionsFor(PermissionScope.ONBOARDING))
                .isNotEmpty()
        )
    }
        .onStart { revalidateLogin() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val usernameFlow = appPreferences.username.getFlow()

    private val navBarOrderFlow = appPreferences.navBarOrder
        .getFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    private val _onboardingCompletedState = appPreferences.onboardingCompleted.getFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _submittingLogs = MutableStateFlow(false)

    val uiState: StateFlow<DashBoardUiState> = combine(
        usernameFlow,
        navBarOrderFlow,
        _onboardingCompletedState,
        _submittingLogs
    ) { flows ->
        DashBoardUiState(
            username = flows[0] as? String,
            navBarOrder = flows[1] as? List<AppNavigationItem>,
            onBoardingCompleted = flows[2] as Boolean,
            isSubmittingLogs = flows[3] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = DashBoardUiState()
    )

    fun logSubmit() {
        if (_submittingLogs.value) {
            return
        }
        viewModelScope.launch {
            _submittingLogs.value = true
            try {
                logSubmitter.submitLogs()
            } catch (e: Exception) {
                logger.e("Unable to submit logs: $e")
            } finally {
                _submittingLogs.value = false
            }
        }
    }

    private fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            appPreferences.onboardingCompleted.set(completed)
        }
    }

    // Only a definite "invalid" logs out, so being offline or a server outage at launch keeps the login.
    private fun revalidateLogin() {
        viewModelScope.launch {
            val token = appPreferences.lbAccessToken.get()
            if (token.isEmpty())
                return@launch

            val validation = listensRepository.validateToken(token)
            if (validation.isSuccess && validation.data?.valid == false) {
                logger.w("Stored token is no longer valid, logging out")
                appPreferences.logoutUser()
            }
        }
    }

    fun markOnboardingCompleted() {
        setOnboardingCompleted(true)
    }

    fun resetOnboardingCompleted() {
        setOnboardingCompleted(false)
    }

    fun connectToSpotify() {
        viewModelScope.launch {
            remotePlaybackHandler.connectToSpotify {
                // TODO: Propagate error to UI
            }
        }
    }

    fun disconnectSpotify() {
        viewModelScope.launch { remotePlaybackHandler.disconnectSpotify() }
    }
}
