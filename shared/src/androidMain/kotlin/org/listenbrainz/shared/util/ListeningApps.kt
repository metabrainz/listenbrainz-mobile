package org.listenbrainz.shared.util

import android.content.Context
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.util.AndroidUtils.getListeningApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun AppPreferences.addInstalledListeningApps(context: Context) {
    val installedApps = withContext(Dispatchers.IO) {
        context.getListeningApps().map { it.packageName }
    }
    listeningApps.getAndUpdate { savedApps ->
        savedApps + installedApps.filter { it !in savedApps }.distinct()
    }
}
