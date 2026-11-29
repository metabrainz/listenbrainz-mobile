package org.listenbrainz.shared.util

import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager.OnActiveSessionsChangedListener
import android.media.session.PlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.listenbrainz.shared.repository.listenservicemanager.ListenServiceManager
import org.listenbrainz.shared.repository.AppPreferences
import java.util.concurrent.ConcurrentHashMap

class ListenSessionListener(
    val appPreferences: AppPreferences,
    val listenServiceManager: ListenServiceManager,
    private val serviceScope: CoroutineScope,
    private val logger:Log = Log
) : OnActiveSessionsChangedListener {
    private val availableSessions: ConcurrentHashMap<MediaController, ListenCallback?> = ConcurrentHashMap()
    private val activeSessions: ConcurrentHashMap<MediaController, ListenCallback?> = ConcurrentHashMap()
    val isMediaPlaying get() = activeSessions.any { it.key.playbackState?.isPlaying == true }

    @Synchronized
    override fun onActiveSessionsChanged(controllers: List<MediaController>?) {
        // d("onActiveSessionsChanged: EXECUTED")
        if (controllers == null) return
        clearSessions()
        registerControllers(controllers)
    }

    init {
        serviceScope.launch {
            appPreferences
                .listeningWhitelist.getFlow()
                .distinctUntilChanged()
                .collectLatest { whitelist ->
                    // Unregistering callback is reactive.
                    for ((key, value) in activeSessions) {
                        if (key.packageName !in whitelist) {
                            // Unregister listen callback
                            key.unregisterCallback(value!!)

                            // remove the active session.
                            activeSessions.remove(key)
                            logger.d("### UNREGISTERED MediaController Callback for ${key.packageName}.")
                        }
                    }

                    // Registering callback is reactive.
                    for ((controller, callback) in availableSessions) {
                        if (!activeSessions.containsKey(controller) && controller.packageName in whitelist) {
                            registerCallback(controller, callback!!)
                        }
                    }
                }
        }
    }

    private fun registerControllers(controllers: List<MediaController>) {
        val whitelist = runBlocking { appPreferences.listeningWhitelist.get() }

        fun MediaController.shouldListen(): Boolean = packageName in whitelist

        for (controller in controllers) {
            val callback = ListenCallback(controller.packageName)
            // Kept even when not whitelisted, so whitelisting it later can register it.
            availableSessions[controller] = callback
            if (controller.shouldListen()) {
                registerCallback(controller, callback)
            }
        }

        updateAppsList(controllers)
    }

    private fun registerCallback(controller: MediaController, callback: ListenCallback) {
        activeSessions[controller] = callback
        controller.registerCallback(callback)

        // Force call the callback for the first time a controller is registered.
        callback.onMetadataChanged(controller.metadata)
        callback.onPlaybackStateChanged(controller.playbackState)

        logger.d("### REGISTERED MediaController callback for ${controller.packageName}.")
    }

    private fun updateAppsList(controllers: List<MediaController>) {
        // Adding any new app packages found in the notification.
        serviceScope.launch(Dispatchers.Default) {
            val shouldListenNewPlayer = appPreferences.shouldListenNewPlayers.get()
            fun addToWhiteList(packageName: String) {
                launch {
                    appPreferences.listeningWhitelist.getAndUpdate { whitelist ->
                        whitelist.toMutableList().plus(packageName)
                    }
                }
            }

            appPreferences.listeningApps.getAndUpdate {
                val appList = it.toMutableList()
                controllers.forEach { controller ->
                    if (controller.packageName !in appList){
                        if (shouldListenNewPlayer)
                            addToWhiteList(controller.packageName)
                        appList.add(controller.packageName)
                    }
                }
                return@getAndUpdate appList
            }
        }
    }

    fun clearSessions() {
        for ((controller, callback) in activeSessions) {
            controller.unregisterCallback(callback!!)
            logger.d("### UNREGISTERED MediaController Callback for ${controller.packageName}.")
        }
        activeSessions.clear()
        availableSessions.clear()
    }

    private inner class ListenCallback(private val player: String) : MediaController.Callback() {

        @Synchronized
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            listenServiceManager.onMetadataChanged(
                metadata = metadata,
                packageName = player,
                isMediaPlaying = isMediaPlaying
            )
        }

        @Synchronized
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            listenServiceManager.onPlaybackStateChanged(state)
        }
    }

    companion object {
        inline val PlaybackState.isPlaying: Boolean
            get() = state in listOf(
                PlaybackState.STATE_PLAYING,
                PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_FAST_FORWARDING,
                PlaybackState.STATE_REWINDING,
                PlaybackState.STATE_SKIPPING_TO_NEXT,
                PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
                PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM
            )
    }
}
