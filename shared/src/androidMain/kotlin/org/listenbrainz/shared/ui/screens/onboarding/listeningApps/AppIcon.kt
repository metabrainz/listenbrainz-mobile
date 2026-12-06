package org.listenbrainz.shared.ui.screens.onboarding.listeningApps

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(
    packageName: String,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val packageManager = LocalContext.current.packageManager
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName, sizePx) {
        value = withContext(Dispatchers.IO) {
            packageManager.loadAppIcon(packageName, sizePx)
        }
    }

    val loadedIcon = icon
    if (loadedIcon == null) {
        Spacer(modifier = modifier.size(size))
    } else {
        Image(
            bitmap = loadedIcon,
            contentDescription = contentDescription,
            modifier = modifier.size(size)
        )
    }
}

private fun PackageManager.loadAppIcon(packageName: String, sizePx: Int): ImageBitmap? =
    try {
        getApplicationIcon(packageName)
            .toBitmap(width = sizePx, height = sizePx)
            .asImageBitmap()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }
