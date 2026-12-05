package org.listenbrainz.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.util.PreviewSurface

@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    StateMessage(
        modifier = modifier,
        title = title,
        message = message,
    )
}

@Composable
fun ErrorState(
    error: ResponseError?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Couldn't load this",
) {
    StateMessage(
        modifier = modifier,
        title = title,
        message = error?.toast,
        action = { RetryButton(onClick = onRetry) },
    )
}

@Composable
private fun StateMessage(
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = ListenBrainzTheme.paddings.horizontal,
                vertical = 48.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            space = 8.dp,
            alignment = Alignment.CenterVertically
        )
    ) {
        Text(
            text = title,
            color = ListenBrainzTheme.colorScheme.listenText,
            style = ListenBrainzTheme.textStyles.listenTitle,
            textAlign = TextAlign.Center
        )
        if (message != null) {
            Text(
                text = message,
                color = ListenBrainzTheme.colorScheme.listenText.copy(alpha = 0.7f),
                style = ListenBrainzTheme.textStyles.listenSubtitle,
                textAlign = TextAlign.Center
            )
        }
        action?.invoke()
    }
}

@Composable
fun RetryButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        modifier = modifier,
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = ListenBrainzTheme.colorScheme.lbSignature)
    ) {
        Text(
            text = "Retry",
            color = ListenBrainzTheme.colorScheme.onLbSignature,
            fontWeight = FontWeight.Medium
        )
    }
}

@PreviewLightDark
@Composable
private fun EmptyStatePreview() {
    PreviewSurface {
        EmptyState(
            title = "No listens yet",
            message = "Listens submitted to ListenBrainz will show up here."
        )
    }
}

@PreviewLightDark
@Composable
private fun ErrorStatePreview() {
    PreviewSurface {
        ErrorState(
            error = ResponseError.NetworkError(),
            onRetry = {}
        )
    }
}
