package org.listenbrainz.shared.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.listenbrainz.shared.ui.screens.onboarding.listeningApps.AppInfo
import org.listenbrainz.shared.util.AndroidUtils.getAllInstalledApps
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.util.Log
import kotlinx.coroutines.flow.onStart
import org.listenbrainz.shared.util.addInstalledListeningApps

data class ListeningAppsUiState(
    val listeningApps: List<AppInfo> = emptyList(),
    val allApps: List<AppInfo> = emptyList()
)

class ListeningAppsViewModel(
    private val applicationContext: Context,
    private val appPreferences: AppPreferences,
    private val logger: Log = Log
) : ViewModel() {

    private val _listeningAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    private val _allApps = MutableStateFlow<List<AppInfo>>(emptyList())

    val uiState: StateFlow<ListeningAppsUiState> = combine(
        _listeningAppsFlow,
        _allApps,
        ::ListeningAppsUiState
    )
        .onStart { updateListeningApps() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = ListeningAppsUiState()
        )

    val isListeningAllowed: Flow<Boolean> = appPreferences.isListeningAllowed.getFlow()

    fun addListeningApps(apps: List<AppInfo>) {
        viewModelScope.launch {
            val currentApps = _listeningAppsFlow.value.toMutableList()
            apps.forEach { app ->
                if (!currentApps.any { it.packageName == app.packageName }) {
                    currentApps.add(app)
                }
            }
            _listeningAppsFlow.emit(currentApps)
            appPreferences.listeningApps.set(currentApps.map { it.packageName })
            //Removing from all apps list
            val updatedAllApps =
                _allApps.value.filter { it.packageName !in currentApps.map { app -> app.packageName } }
            _allApps.emit(updatedAllApps)
        }
    }

    private fun updateListeningApps() {
        viewModelScope.launch {
            appPreferences.addInstalledListeningApps(applicationContext)
            val listeningApps = appPreferences.listeningApps.get()
            val whiteListedApps = appPreferences.listeningWhitelist.get()

            val fetchedApps = getAppInfoFromPackageNames(listeningApps).map {
                it.copy(isWhitelisted = it.packageName in whiteListedApps)
            }

            // Sort so that Spotify, YouTube Music, and YouTube are at the top if present
            val preferredOrder = listOf(
                "com.spotify.music",
                "com.google.android.apps.youtube.music",
                "com.google.android.youtube"
            )
            val sortedApps = fetchedApps.sortedWith(compareBy({
                val idx = preferredOrder.indexOf(it.packageName)
                if (idx == -1) Int.MAX_VALUE else idx
            }, { it.appName.lowercase() }))

            _listeningAppsFlow.emit(sortedApps)

            // Adding all installed apps to the list
            val allApps = getAppInfoFromPackageNames(
                packages = this@ListeningAppsViewModel.applicationContext
                    .getAllInstalledApps()
                    .map { it.packageName },
                isListening = false
            )
                .filter {
                    it.packageName !in listeningApps
                }
            _allApps.emit(allApps)
        }
    }

    private fun getAppInfoFromPackageNames(
        packages: List<String>,
        isListening: Boolean = true
    ): List<AppInfo> {
        val pm = applicationContext.packageManager
        val fetchedApps = mutableListOf<AppInfo>()
        packages.forEach { packageName ->
            try {
                val appInfo = pm.getApplicationInfo(packageName, 0)
                val appLabel = pm.getApplicationLabel(appInfo)
                fetchedApps.add(
                    AppInfo(
                        appName = appLabel.toString(),
                        packageName = packageName,
                        isWhitelisted = false,
                        isListening = isListening
                    )
                )
            } catch (e: Exception) {
                logger.d("Couldn't get info for package $packageName")
            }
        }
        return fetchedApps
    }

    fun onAppCheckChange(isChecked: Boolean, appInfo: AppInfo) {
        viewModelScope.launch {
            val whitelist = appPreferences.listeningWhitelist.getFlow().first().toMutableList()
            if (isChecked) {
                if (!whitelist.contains(appInfo.packageName)) {
                    whitelist.add(appInfo.packageName)
                }
            } else {
                whitelist.remove(appInfo.packageName)
            }
            appPreferences.listeningWhitelist.set(whitelist)
            //Update the flow to reflect the changes
            val updatedApps = _listeningAppsFlow.value.map { app ->
                if (app.packageName == appInfo.packageName) {
                    app.copy(isWhitelisted = isChecked)
                } else {
                    app
                }
            }
            _listeningAppsFlow.emit(updatedApps)
        }
    }

    fun onListeningStatusChange(boolean: Boolean) {
        viewModelScope.launch {
            appPreferences.isListeningAllowed.set(boolean)
        }
    }
}
