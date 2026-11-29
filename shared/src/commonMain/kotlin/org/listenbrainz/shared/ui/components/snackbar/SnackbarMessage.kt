package org.listenbrainz.shared.ui.components.snackbar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Base for every message shown in a snackbar.*/
interface SnackbarMessage {
    suspend fun message(): String

    val icon: ImageVector? get() = null

    val duration: SnackbarDuration get() = SnackbarDuration.Short

    @Composable
    fun colors(): SnackbarColors

    companion object {
        fun success(
            message: String,
            icon: ImageVector? = SnackbarMessageDefaults.successIcon,
            duration: SnackbarDuration = SnackbarDuration.Short,
            colors: @Composable () -> SnackbarColors = { SnackbarColors.success() },
        ): SnackbarMessage = DefaultSnackbarMessage({ message }, icon, duration, colors)

        fun success(
            message: StringResource,
            icon: ImageVector? = SnackbarMessageDefaults.successIcon,
            duration: SnackbarDuration = SnackbarDuration.Short,
            colors: @Composable () -> SnackbarColors = { SnackbarColors.success() },
        ): SnackbarMessage = DefaultSnackbarMessage({ getString(message) }, icon, duration, colors)

        fun error(
            message: String,
            icon: ImageVector? = SnackbarMessageDefaults.errorIcon,
            duration: SnackbarDuration = SnackbarDuration.Short,
            colors: @Composable () -> SnackbarColors = { SnackbarColors.error() },
        ): SnackbarMessage = DefaultSnackbarMessage({ message }, icon, duration, colors)

        fun error(
            message: StringResource,
            icon: ImageVector? = SnackbarMessageDefaults.errorIcon,
            duration: SnackbarDuration = SnackbarDuration.Short,
            colors: @Composable () -> SnackbarColors = { SnackbarColors.error() },
        ): SnackbarMessage = DefaultSnackbarMessage({ getString(message) }, icon, duration, colors)
    }
}

object SnackbarMessageDefaults {
    val successIcon: ImageVector get() = Icons.Rounded.CheckCircle
    val errorIcon: ImageVector get() = Icons.Rounded.Error
}

private class DefaultSnackbarMessage(
    private val text: suspend () -> String,
    override val icon: ImageVector?,
    override val duration: SnackbarDuration,
    private val colors: @Composable () -> SnackbarColors,
) : SnackbarMessage {
    override suspend fun message(): String = text()

    @Composable
    override fun colors(): SnackbarColors = colors.invoke()
}
