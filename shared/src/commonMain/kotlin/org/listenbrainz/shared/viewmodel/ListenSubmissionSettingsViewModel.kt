package org.listenbrainz.shared.viewmodel

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.UiMode
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.ui.screens.settings.PreferencesUiState
import org.listenbrainz.shared.model.LinkedService
import kotlinx.coroutines.flow.onStart

class ListenSubmissionSettingsViewModel(
    private val repository: ListensRepository,
    private val appPreferences: AppPreferences,
    private val ioDispatcher: CoroutineDispatcher,
) : BaseViewModel<PreferencesUiState, ResponseError, SnackbarMessage>() {

    override val uiState: StateFlow<PreferencesUiState> = createUiStateFlow()

    @Suppress("UNCHECKED_CAST")
    override fun createUiStateFlow(): StateFlow<PreferencesUiState> {
        val preferences = combine(
            appPreferences.linkedServices.getFlow().map { it.contains(LinkedService.SPOTIFY) },
            appPreferences.username.getFlow(),
            appPreferences.lbAccessToken.getFlow(),
            flowOf(appPreferences.isNotificationServiceAllowed),
            appPreferences.listeningWhitelist.getFlow(),
            appPreferences.listeningApps.getFlow(),
            appPreferences.themePreference.getFlow()
        ) { array ->
            PreferencesUiState(
                isSpotifyLinked = array[0] as Boolean,
                username = array[1] as String,
                accessToken = array[2] as String,
                isNotificationServiceAllowed = array[3] as Boolean,
                listeningWhitelist = array[4] as List<String>,
                listeningApps = array[5] as List<String>,
                theme = array[6] as UiMode,
            )
        }
        return preferences
            .onStart {
                viewModelScope.launch {
                    fetchLinkedServices()
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = PreferencesUiState()
            )
    }

    fun getPackageIcon(packageName: String): Any? = repository.getPackageIcon(packageName)
    fun getPackageLabel(packageName: String): String = repository.getPackageLabel(packageName)
    
    fun setWhitelist(list: List<String>) {
        viewModelScope.launch {
            appPreferences.listeningWhitelist.set(list)
        }
    }

    private suspend fun fetchLinkedServices() {
        val result = withContext(ioDispatcher) {
            repository.getLinkedServices(
                token = appPreferences.lbAccessToken.get(),
                username = appPreferences.username.get()
            )
        }
        if (result.status.isSuccessful()) {
            result.data!!.toLinkedServicesList().also { services ->
                appPreferences.linkedServices.set(services)
            }
        }
    }
}
