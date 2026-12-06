package org.listenbrainz.shared.ui.screens.onboarding.listeningApps

data class AppInfo(
    val appName: String,
    val packageName: String,
    val isWhitelisted: Boolean,
    val isListening: Boolean
)
