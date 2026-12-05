package org.listenbrainz.shared.ui.screens.profile.createdforyou

import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.playlist_play_btn
import org.listenbrainz.shared.resources.playlist_share_btn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.ui.theme.lb_purple
import org.listenbrainz.shared.util.PreviewSurface
import org.listenbrainz.shared.util.Utils.removeHtmlTags
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import org.listenbrainz.shared.util.parseIsoTimestamp
import kotlin.time.Clock

// PlaylistHeadingAndDescription composable is used to display the heading and description of a playlist.
@Composable
fun PlaylistHeadingAndDescription(
    title: String?,
    tracksCount: Int,
    lastUpdatedDate: String?,
    description: String?,
    onShareClick: () -> Unit,
    onPlayAllClick: () -> Unit
) {
    var isHeadingExpanded by remember {
        mutableStateOf(false)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ListenBrainzTheme.paddings.horizontal,
                vertical = ListenBrainzTheme.paddings.defaultPadding
            )
            .animateContentSize()
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = TextStyle(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                maxLines = if (isHeadingExpanded) {
                    Int.MAX_VALUE
                } else {
                    1
                },
                color = ListenBrainzTheme.colorScheme.listenText,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable {
                    isHeadingExpanded = !isHeadingExpanded
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        PlaylistTracksCountAndDate(
            tracksCount = tracksCount,
            lastUpdatedDate = lastUpdatedDate
        )
        if (!description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            PlaylistDescription(description = description)
        }
        Spacer(modifier = Modifier.height(16.dp))
        PlayAndShareButtons(
            modifier = Modifier.align(Alignment.End),
            onShareClick = onShareClick,
            onPlayAllClick = onPlayAllClick
        )
    }
}

@Composable
private fun PlaylistTracksCountAndDate(
    tracksCount: Int,
    lastUpdatedDate: String?
) {
    val formattedDate = remember(lastUpdatedDate) {
        lastUpdatedDate?.let { formatDateLegacy(it) }
    }
    Row {
        Text(
            text = if (tracksCount == 1) {
                "1 track"
            } else {
                "$tracksCount tracks"
            },
            color = ListenBrainzTheme.colorScheme.listenText
        )
        if (!formattedDate.isNullOrEmpty()) {
            Text(
                text = " | Updated $formattedDate",
                color = ListenBrainzTheme.colorScheme.listenText.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun PlaylistDescription(description: String) {
    var isExpanded by remember(description) {
        mutableStateOf(false)
    }
    var isTruncated by remember(description) {
        mutableStateOf(false)
    }
    Column(
        modifier = Modifier.clickable(enabled = isTruncated || isExpanded) {
            isExpanded = !isExpanded
        }
    ) {
        Text(
            text = remember(description) {
                removeExcessiveSpaces(removeHtmlTags(description)).trim()
            },
            color = ListenBrainzTheme.colorScheme.listenText.copy(0.5f),
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            letterSpacing = 0.1.sp,
            maxLines = if (isExpanded) {
                Int.MAX_VALUE
            } else {
                2
            },
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                if (!isExpanded) {
                    isTruncated = layoutResult.hasVisualOverflow
                }
            }
        )
        if (isTruncated || isExpanded) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isExpanded) {
                    "read less"
                } else {
                    "read more"
                },
                style = TextStyle(
                    fontWeight = FontWeight.Medium,
                    fontStyle = FontStyle.Italic
                ),
                color = ListenBrainzTheme.colorScheme.listenText
            )
        }
    }
}

// PlayAndShareButtons composable is used to display the Play All and Share buttons.
@Composable
fun PlayAndShareButtons(
    modifier: Modifier = Modifier,
    onPlayAllClick: () -> Unit,
    onShareClick: () -> Unit
) {
    Row(modifier = modifier) {
        //Hiding play all button for now
//        Button(
//            onClick = onPlayAllClick,
//            colors = ButtonColors(
//                contentColor = Color.White,
//                containerColor = lb_purple,
//                disabledContentColor = Color.Gray,
//                disabledContainerColor = Color.Gray
//            )
//        ) {
//            Image(
//                painter = painterResource(Res.drawable.playlist_play_btn),
//                contentDescription = "Play All",
//                modifier = Modifier.size(20.dp)
//            )
//            Spacer(modifier = Modifier.width(8.dp))
//            Text(text = "Play All")
//        }
//        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onShareClick,
            colors = ButtonColors(
                contentColor = Color.White,
                containerColor = lb_purple,
                disabledContentColor = Color.Gray,
                disabledContainerColor = Color.Gray
            )
        ) {
            Row {
                Icon(
                    painter = painterResource(Res.drawable.playlist_share_btn),
                    contentDescription = "Share",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share")
            }
        }

    }
}


fun formatDateLegacy(inputDate: String, showTime: Boolean = true): String {
    val timeZone = TimeZone.currentSystemDefault()
    val date = parseIsoTimestamp(inputDate)?.toLocalDateTime(timeZone) ?: return ""
    val isThisYear = date.year == Clock.System.now().toLocalDateTime(timeZone).year

    return date.format(LocalDateTime.Format {
        monthName(MonthNames.ENGLISH_ABBREVIATED)
        char(' ')
        day()
        if (!isThisYear) {
            chars(", ")
            year()
        }
        if (showTime) {
            chars(", ")
            amPmHour(Padding.NONE)
            char(':')
            minute()
            char(' ')
            amPmMarker("AM", "PM")
        }
    })
}


fun removeExcessiveSpaces(input: String): String {
    return input.trim().replace(Regex("\\s+"), " ")
}


@PreviewLightDark
@Composable
private fun PlaylistHeadingAndDescriptionPreview() {
    PreviewSurface {
        PlaylistHeadingAndDescription(
            title = "Weekly Exploration",
            tracksCount = 10,
            lastUpdatedDate = "2025-01-06T00:14:18.151711+00:00",
            description = "This is a weekly exploration playlist. It contains tracks that you might like. This is a weekly exploration playlist. It contains tracks that you might like.",
            onShareClick = {},
            onPlayAllClick = {}
        )
    }
}
