package org.listenbrainz.shared.ui.components.snackbar

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme

@Immutable
data class SnackbarColors(
    val containerColor: Color,
    val contentColor: Color,
    val iconColor: Color,
    val actionContentColor: Color,
    val dismissActionContentColor: Color,
) {
    companion object {
        @Composable
        fun default(
            containerColor: Color = MaterialTheme.colorScheme.background,
            contentColor: Color = MaterialTheme.colorScheme.onSurface,
            iconColor: Color = contentColor,
            actionContentColor: Color = MaterialTheme.colorScheme.inverseOnSurface,
            dismissActionContentColor: Color = contentColor,
        ) = SnackbarColors(
            containerColor = containerColor,
            contentColor = contentColor,
            iconColor = iconColor,
            actionContentColor = actionContentColor,
            dismissActionContentColor = dismissActionContentColor,
        )

        @Composable
        fun success(
            iconColor: Color = ListenBrainzTheme.colorScheme.lbSignature,
        ) = default(iconColor = iconColor)

        @Composable
        fun error(
            containerColor: Color = ListenBrainzTheme.colorScheme.lbSignature,
            contentColor: Color = ListenBrainzTheme.colorScheme.onLbSignature,
            actionContentColor: Color = ListenBrainzTheme.colorScheme.lbSignatureSecondary,
        ) = default(
            containerColor = containerColor,
            contentColor = contentColor,
            actionContentColor = actionContentColor,
        )
    }
}
